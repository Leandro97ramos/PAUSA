package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import com.pausa.api.config.infrastructure.adapter.out.persistence.ConfigDetailEntity;
import com.pausa.api.inventory.domain.port.in.SearchProductsQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductSearchSpecificationTest {

    @Test
    void tokenizeShouldSplitMultiWordQueryIgnoringBlanksAndDuplicates() {
        assertThat(ProductSearchSpecification.tokenize("doritos 77"))
                .containsExactly("doritos", "77");
        assertThat(ProductSearchSpecification.tokenize("  77   Doritos  77 "))
                .containsExactly("77", "doritos");
        assertThat(ProductSearchSpecification.tokenize("coc"))
                .containsExactly("coc");
        assertThat(ProductSearchSpecification.tokenize("   "))
                .isEmpty();
        assertThat(ProductSearchSpecification.tokenize(null))
                .isEmpty();
    }

    @Test
    void tokenizeShouldStripLoosePunctuationAndAccentsWhilePreservingDecimals() {
        assertThat(ProductSearchSpecification.tokenize("dorit 77"))
                .containsExactly("dorit", "77");
        assertThat(ProductSearchSpecification.tokenize("dorit 77."))
                .containsExactly("dorit", "77");
        assertThat(ProductSearchSpecification.tokenize("azúcar, 1.5; / -"))
                .containsExactly("azucar", "1.5");
        assertThat(ProductSearchSpecification.tokenize("azucar 1.5"))
                .containsExactly("azucar", "1.5");
    }

    @Test
    void tokenizeShouldCapAtSixTokens() {
        List<String> tokens = ProductSearchSpecification.tokenize("uno dos tres cuatro cinco seis siete ocho");
        assertThat(tokens)
                .hasSize(ProductSearchSpecification.MAX_TOKENS)
                .containsExactly("uno", "dos", "tres", "cuatro", "cinco", "seis");
    }

    @Test
    void toLikePatternShouldEscapeSqlWildcardsAndAnchorWordStart() {
        assertThat(ProductSearchSpecification.toLikePattern("doritos")).isEqualTo("% doritos%");
        assertThat(ProductSearchSpecification.toLikePattern("50%_off\\x")).isEqualTo("% 50\\%\\_off\\\\x%");
    }

    @Test
    void buildShouldMatchPrefixAndPunctuation_dorit77_and_dorit77Dot() {
        for (String q : List.of("dorit 77", "dorit 77.")) {
            CriteriaFixture fixture = mockCriteria(ProductEntity.class);
            var filter = new SearchProductsQuery.SearchFilter(q, null, null, false, false);

            ProductSearchSpecification.build(42L, filter)
                    .toPredicate(fixture.root, fixture.query, fixture.cb);

            verify(fixture.cb).equal(fixture.companyIdPath, 42L);
            verify(fixture.cb).isTrue(fixture.visiblePath);
            verify(fixture.cb).like(fixture.normalizedHaystackExpr, "% dorit%", '\\');
            verify(fixture.cb).like(fixture.normalizedHaystackExpr, "% 77%", '\\');
            verify(fixture.query).orderBy(any(Order.class));
        }
    }

    @Test
    void buildShouldMatchAccentInsensitiveAndDecimal_azucar15() {
        CriteriaFixture fixture = mockCriteria(ProductEntity.class);
        var filter = new SearchProductsQuery.SearchFilter("azúcar 1.5", null, null, false, false);

        ProductSearchSpecification.build(10L, filter)
                .toPredicate(fixture.root, fixture.query, fixture.cb);

        verify(fixture.cb).equal(fixture.companyIdPath, 10L);
        verify(fixture.cb).isTrue(fixture.visiblePath);
        verify(fixture.cb).like(fixture.normalizedHaystackExpr, "% azucar%", '\\');
        verify(fixture.cb).like(fixture.normalizedHaystackExpr, "% 1.5%", '\\');
        verify(fixture.cb).function(
                eq("concat_ws"),
                eq(String.class),
                any(Expression.class),
                eq(fixture.nombrePath),
                any(Expression.class),
                eq(fixture.barcodePath)
        );
        verify(fixture.cb).function(
                eq("translate"),
                eq(String.class),
                eq(fixture.lowerConcatExpr),
                any(Expression.class),
                any(Expression.class)
        );
        verify(fixture.cb).concat(eq(" "), eq(fixture.translatedHaystackExpr));
    }

    @Test
    void buildShouldMatchFourRequestedPosTokenCases() {
        List<List<String>> cases = List.of(
                List.of("dor 77", "% dor%", "% 77%"),
                List.of("barb 77", "% barb%", "% 77%"),
                List.of("doritos barbac 77g", "% doritos%", "% barbac%", "% 77g%"),
                List.of("77 dor", "% 77%", "% dor%")
        );

        for (List<String> testCase : cases) {
            String queryText = testCase.get(0);
            CriteriaFixture fixture = mockCriteria(ProductEntity.class);
            var filter = new SearchProductsQuery.SearchFilter(queryText, null, null, false, false);

            ProductSearchSpecification.build(1L, filter)
                    .toPredicate(fixture.root, fixture.query, fixture.cb);

            verify(fixture.cb).equal(fixture.companyIdPath, 1L);
            verify(fixture.cb).isTrue(fixture.visiblePath);
            for (int i = 1; i < testCase.size(); i++) {
                verify(fixture.cb).like(fixture.normalizedHaystackExpr, testCase.get(i), '\\');
            }
        }
    }

    @Test
    void buildShouldMatchReversedTokens_77doritos() {
        CriteriaFixture fixture = mockCriteria(ProductEntity.class);
        var filter = new SearchProductsQuery.SearchFilter("77 doritos", null, null, false, false);

        ProductSearchSpecification.build(42L, filter)
                .toPredicate(fixture.root, fixture.query, fixture.cb);

        verify(fixture.cb).equal(fixture.companyIdPath, 42L);
        verify(fixture.cb).isTrue(fixture.visiblePath);
        verify(fixture.cb).like(fixture.normalizedHaystackExpr, "% 77%", '\\');
        verify(fixture.cb).like(fixture.normalizedHaystackExpr, "% doritos%", '\\');
    }

    @Test
    void buildShouldMatchSingleToken_coc() {
        CriteriaFixture fixture = mockCriteria(ProductEntity.class);
        var filter = new SearchProductsQuery.SearchFilter("coc", null, null, false, false);

        ProductSearchSpecification.build(7L, filter)
                .toPredicate(fixture.root, fixture.query, fixture.cb);

        verify(fixture.cb).equal(fixture.companyIdPath, 7L);
        verify(fixture.cb).isTrue(fixture.visiblePath);
        verify(fixture.cb).like(fixture.normalizedHaystackExpr, "% coc%", '\\');
    }

    @Test
    void buildShouldPreserveExactBarcodeLookup() {
        CriteriaFixture fixture = mockCriteria(ProductEntity.class);
        var filter = new SearchProductsQuery.SearchFilter("  7790895000997  ", null, null, false, false);

        ProductSearchSpecification.build(1L, filter)
                .toPredicate(fixture.root, fixture.query, fixture.cb);

        verify(fixture.cb).equal(fixture.companyIdPath, 1L);
        verify(fixture.cb).isTrue(fixture.visiblePath);
        verify(fixture.cb).equal(fixture.lowerBarcodeExpr, "7790895000997");
    }

    @Test
    void buildShouldSkipOrderByOnCountQueryAndAllowHiddenWhenRequested() {
        CriteriaFixture fixture = mockCriteria(Long.class);
        var filter = new SearchProductsQuery.SearchFilter("", null, null, false, true);

        ProductSearchSpecification.build(99L, filter)
                .toPredicate(fixture.root, fixture.query, fixture.cb);

        verify(fixture.cb).equal(fixture.companyIdPath, 99L);
        verify(fixture.cb, never()).isTrue(fixture.visiblePath);
        verify(fixture.query, never()).orderBy(any(Order.class));
    }

    @Test
    void buildShouldIsolateDifferentCompanyIds() {
        CriteriaFixture fixture = mockCriteria(ProductEntity.class);
        var filter = new SearchProductsQuery.SearchFilter("doritos 77", null, null, false, false);

        ProductSearchSpecification.build(123L, filter)
                .toPredicate(fixture.root, fixture.query, fixture.cb);

        ArgumentCaptor<Long> companyCaptor = ArgumentCaptor.forClass(Long.class);
        verify(fixture.cb, atLeastOnce()).equal(eq(fixture.companyIdPath), companyCaptor.capture());
        assertThat(companyCaptor.getAllValues()).contains(123L);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private CriteriaFixture mockCriteria(Class<?> resultType) {
        Root<ProductEntity> root = mock(Root.class);
        CriteriaQuery<ProductEntity> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Join<ProductEntity, ElementEntity> element = mock(Join.class);
        Join<ElementEntity, ConfigDetailEntity> brand = mock(Join.class);

        Path<Long> companyIdPath = mock(Path.class);
        Path<Boolean> visiblePath = mock(Path.class);
        Path<String> nombrePath = mock(Path.class);
        Path<String> barcodePath = mock(Path.class);
        Path<String> brandNamePath = mock(Path.class);

        Expression<String> lowerBarcodeExpr = mock(Expression.class);
        Expression<String> coalesceBrandExpr = mock(Expression.class);
        Expression<String> concatExpr = mock(Expression.class);
        Expression<String> lowerConcatExpr = mock(Expression.class);
        Expression<String> translatedHaystackExpr = mock(Expression.class);
        Expression<String> normalizedHaystackExpr = mock(Expression.class);
        Expression<String> literalExpr = mock(Expression.class);
        Predicate dummyPredicate = mock(Predicate.class);

        when(query.getResultType()).thenReturn((Class) resultType);
        when(root.join("elemento")).thenReturn((Join) element);
        when(element.join("marca", JoinType.LEFT)).thenReturn((Join) brand);
        when(root.get("companyId")).thenReturn((Path) companyIdPath);
        when(root.get("visible")).thenReturn((Path) visiblePath);
        when(element.get("nombre")).thenReturn((Path) nombrePath);
        when(element.get("codigoBarras")).thenReturn((Path) barcodePath);
        when(brand.get("name")).thenReturn((Path) brandNamePath);

        when(cb.literal(anyString())).thenReturn(literalExpr);
        when(cb.coalesce(eq(brandNamePath), eq(""))).thenReturn(coalesceBrandExpr);
        when(cb.lower(barcodePath)).thenReturn(lowerBarcodeExpr);
        when(cb.function(eq("concat_ws"), eq(String.class), any(), any(), any(), any())).thenReturn(concatExpr);
        when(cb.lower(concatExpr)).thenReturn(lowerConcatExpr);
        when(cb.function(eq("translate"), eq(String.class), any(), any(), any())).thenReturn(translatedHaystackExpr);
        when(cb.concat(eq(" "), eq(translatedHaystackExpr))).thenReturn(normalizedHaystackExpr);
        when(cb.equal(any(), any())).thenReturn(dummyPredicate);
        when(cb.isTrue(any())).thenReturn(dummyPredicate);
        when(cb.like(any(Expression.class), anyString(), eq('\\'))).thenReturn(dummyPredicate);
        when(cb.or(any(Predicate[].class))).thenReturn(dummyPredicate);
        when(cb.and(any(Predicate[].class))).thenReturn(dummyPredicate);
        when(cb.asc(any())).thenReturn(mock(Order.class));

        return new CriteriaFixture(
                root, query, cb,
                companyIdPath, visiblePath,
                nombrePath, barcodePath,
                lowerBarcodeExpr, lowerConcatExpr, translatedHaystackExpr, normalizedHaystackExpr
        );
    }

    private record CriteriaFixture(
            Root<ProductEntity> root,
            CriteriaQuery<ProductEntity> query,
            CriteriaBuilder cb,
            Path<Long> companyIdPath,
            Path<Boolean> visiblePath,
            Path<String> nombrePath,
            Path<String> barcodePath,
            Expression<String> lowerBarcodeExpr,
            Expression<String> lowerConcatExpr,
            Expression<String> translatedHaystackExpr,
            Expression<String> normalizedHaystackExpr
    ) {
    }
}
