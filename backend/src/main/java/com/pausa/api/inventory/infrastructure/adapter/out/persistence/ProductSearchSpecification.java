package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import com.pausa.api.config.infrastructure.adapter.out.persistence.ConfigDetailEntity;
import com.pausa.api.inventory.domain.port.in.SearchProductsQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Construye el criterio JPA de búsqueda de productos con soporte multi-token:
 * - Coincidencia por inicio de palabra (LIKE '% token%'), evitando falsos positivos internos (ej. "dor" no matchea "desodorante").
 * - Tolera puntuación suelta (. , ; : / -) y tildes/acentos.
 * - Exige AND entre todos los tokens buscando cada uno en concat_ws(' ', nombre, marca, codigo_barras).
 * - Preserva coincidencia exacta por código de barras y aislamiento por company_id y visible = true.
 */
public final class ProductSearchSpecification {

    public static final int MAX_TOKENS = 6;

    // Caracteres con tilde/diéresis/ñ/ç para normalización SQL sin requerir extensión unaccent.
    // Incluye separadores comunes (-, /, () ) convertidos a espacio para respetar inicio de palabra.
    public static final String ACCENTED_CHARS = "áéíóúàèìòùäëïöüâêîôûñç-/()";
    public static final String PLAIN_CHARS = "aeiouaeiouaeiouaeiounc    ";

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    // Quita puntuación suelta al inicio o final de cada token, preservando puntos decimales internos (ej. "1.5")
    private static final Pattern EDGE_PUNCTUATION = Pattern.compile("^[.,;:/-]+|[.,;:/-]+$");

    private ProductSearchSpecification() {
    }

    /**
     * Normaliza texto a minúsculas sin tildes/acentos.
     */
    public static String normalizeText(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return COMBINING_MARKS.matcher(decomposed).replaceAll("").toLowerCase(Locale.ROOT);
    }

    /**
     * Divide el texto de búsqueda en hasta {@value #MAX_TOKENS} tokens en minúsculas,
     * sin tildes y sin signos de puntuación sueltos (. , ; : / -).
     */
    public static List<String> tokenize(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return List.of();
        }
        String[] parts = rawQuery.trim().split("\\s+");
        Set<String> unique = new LinkedHashSet<>();
        for (String part : parts) {
            String normalized = normalizeText(part);
            String cleaned = EDGE_PUNCTUATION.matcher(normalized).replaceAll("");
            if (!cleaned.isBlank()) {
                unique.add(cleaned);
                if (unique.size() >= MAX_TOKENS) {
                    break;
                }
            }
        }
        return List.copyOf(unique);
    }

    /**
     * Escapa los comodines LIKE (\, %, _) y arma el patrón de inicio de palabra '% token%'.
     */
    public static String toLikePattern(String token) {
        String escaped = token
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "% " + escaped + "%";
    }

    private static Expression<String> normalizeSqlExpression(CriteriaBuilder cb, Expression<String> expr) {
        return cb.function(
                "translate",
                String.class,
                cb.lower(expr),
                cb.literal(ACCENTED_CHARS),
                cb.literal(PLAIN_CHARS)
        );
    }

    public static Specification<ProductEntity> build(Long companyId, SearchProductsQuery.SearchFilter filter) {
        return (root, query, cb) -> {
            Join<ProductEntity, ElementEntity> element = root.join("elemento");
            Join<ElementEntity, ConfigDetailEntity> brand = element.join("marca", JoinType.LEFT);
            List<Predicate> predicates = new ArrayList<>();

            // Aislamiento multi-sucursal obligatorio
            predicates.add(cb.equal(root.get("companyId"), companyId));

            if (!filter.includeHidden()) {
                predicates.add(cb.isTrue(root.get("visible")));
            }

            if (filter.categoriaConfigId() != null) {
                predicates.add(cb.equal(element.get("categoriaId"), filter.categoriaConfigId()));
            }

            if (filter.marcaConfigId() != null) {
                predicates.add(cb.equal(element.get("marcaId"), filter.marcaConfigId()));
            }

            if (filter.soloStockCritico()) {
                predicates.add(cb.or(
                        cb.lessThanOrEqualTo(root.get("stockActual"), BigDecimal.ZERO),
                        cb.lessThanOrEqualTo(root.get("stockActual"), root.get("stockMinimo"))
                ));
            }

            String rawQuery = filter.query() != null ? filter.query().trim() : "";
            List<String> tokens = tokenize(rawQuery);
            if (!tokens.isEmpty()) {
                // Coincidencia exacta por código de barras para escáner de caja
                Predicate exactBarcode = cb.equal(
                        cb.lower(element.get("codigoBarras")),
                        rawQuery.toLowerCase(Locale.ROOT)
                );

                // Campo unificado con espacio inicial: permite matchear el comienzo de la primera y cualquier palabra siguiente
                Expression<String> concatExpr = cb.function(
                        "concat_ws",
                        String.class,
                        cb.literal(" "),
                        element.get("nombre"),
                        cb.coalesce(brand.get("name"), ""),
                        element.get("codigoBarras")
                );
                Expression<String> normalizedHaystack = cb.concat(" ", normalizeSqlExpression(cb, concatExpr));

                // Todos los tokens deben coincidir al inicio de alguna palabra (AND entre tokens)
                List<Predicate> tokenPredicates = new ArrayList<>(tokens.size());
                for (String token : tokens) {
                    tokenPredicates.add(cb.like(normalizedHaystack, toLikePattern(token), '\\'));
                }

                Predicate allTokensMatch = cb.and(tokenPredicates.toArray(Predicate[]::new));
                predicates.add(cb.or(exactBarcode, allTokensMatch));
            }

            // Evitar ORDER BY en la consulta de conteo paginada
            if (query != null && query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(cb.asc(element.get("nombre")));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
