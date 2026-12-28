package com.pausa.api.inventory.domain.model;

import java.util.Locale;
import java.util.Optional;

/**
 * Regla de redondeo opcional para cálculo de listas de precios (RN-INV-01).
 * Soporta tanto el formato clásico (direccion, unidad) como múltiplos arbitrarios
 * (direccion, multiplo) o códigos configurados en UNIDADES_REDONDEO.
 */
public record RoundingRule(
        RoundingDirection direction,
        RoundingUnit unit,
        Integer multiplo,
        String codigo
) {
    public enum RoundingDirection {
        ARRIBA,
        ABAJO,
        CERCANO,
        NINGUNO
    }

    public enum RoundingUnit {
        DECENA,
        CENTENA,
        NINGUNA
    }

    public RoundingRule(RoundingDirection direction, RoundingUnit unit) {
        this(direction, unit, multiploFromUnit(unit), null);
    }

    public static RoundingRule none() {
        return new RoundingRule(RoundingDirection.NINGUNO, RoundingUnit.NINGUNA, 1, "NINGUNO");
    }

    public static RoundingRule of(RoundingDirection direction, int multiplo) {
        if (direction == null || direction == RoundingDirection.NINGUNO) {
            return none();
        }
        if (multiplo <= 0) {
            throw new IllegalArgumentException("El múltiplo de redondeo debe ser mayor a 0");
        }
        RoundingUnit mappedUnit = switch (multiplo) {
            case 10 -> RoundingUnit.DECENA;
            case 100 -> RoundingUnit.CENTENA;
            default -> null;
        };
        return new RoundingRule(direction, mappedUnit, multiplo, null);
    }

    public static RoundingRule fromCode(String codigo) {
        return new RoundingRule(null, null, null, codigo != null ? codigo.trim().toUpperCase(Locale.ROOT) : null);
    }

    public static Optional<RoundingRule> fromClassicCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return Optional.of(none());
        }
        return switch (rawCode.trim().toUpperCase(Locale.ROOT)) {
            case "NINGUNO", "NINGUNA", "SIN_REDONDEO", "NONE" -> Optional.of(none());
            case "ARRIBA_DECENA", "DECENA_ARRIBA", "DECENA" ->
                    Optional.of(new RoundingRule(RoundingDirection.ARRIBA, RoundingUnit.DECENA, 10, "ARRIBA_DECENA"));
            case "ABAJO_DECENA", "DECENA_ABAJO" ->
                    Optional.of(new RoundingRule(RoundingDirection.ABAJO, RoundingUnit.DECENA, 10, "ABAJO_DECENA"));
            case "ARRIBA_CENTENA", "CENTENA_ARRIBA", "CENTENA" ->
                    Optional.of(new RoundingRule(RoundingDirection.ARRIBA, RoundingUnit.CENTENA, 100, "ARRIBA_CENTENA"));
            case "ABAJO_CENTENA", "CENTENA_ABAJO" ->
                    Optional.of(new RoundingRule(RoundingDirection.ABAJO, RoundingUnit.CENTENA, 100, "ABAJO_CENTENA"));
            default -> Optional.empty();
        };
    }

    public int effectiveMultiplo() {
        if (multiplo != null && multiplo > 0) {
            return multiplo;
        }
        return multiploFromUnit(unit);
    }

    private static int multiploFromUnit(RoundingUnit unit) {
        if (unit == null) {
            return 1;
        }
        return switch (unit) {
            case DECENA -> 10;
            case CENTENA -> 100;
            case NINGUNA -> 1;
        };
    }
}
