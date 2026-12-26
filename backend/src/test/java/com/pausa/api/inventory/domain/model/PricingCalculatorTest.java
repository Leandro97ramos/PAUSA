package com.pausa.api.inventory.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingCalculatorTest {

    @Test
    void shouldEnforce_RN_INV_01_calculateWithoutRoundingUsingIvaIncludedCost() {
        // Costo = 1234.00 (IVA incluido), Margen = 35% -> 1234 * 1.35 = 1665.90
        BigDecimal price = PricingCalculator.calculateFinalPrice(
                new BigDecimal("1234.00"),
                new BigDecimal("35.00"),
                RoundingRule.none()
        );

        assertThat(price).isEqualByComparingTo("1665.90");
    }

    @Test
    void shouldEnforce_RN_INV_01_roundUpAndDownToTenAndHundred() {
        BigDecimal cost = new BigDecimal("1234.00");
        BigDecimal margin = new BigDecimal("35.00"); // raw = 1665.90

        BigDecimal upTen = PricingCalculator.calculateFinalPrice(
                cost, margin,
                new RoundingRule(RoundingRule.RoundingDirection.ARRIBA, RoundingRule.RoundingUnit.DECENA)
        );
        BigDecimal downTen = PricingCalculator.calculateFinalPrice(
                cost, margin,
                new RoundingRule(RoundingRule.RoundingDirection.ABAJO, RoundingRule.RoundingUnit.DECENA)
        );
        BigDecimal upHundred = PricingCalculator.calculateFinalPrice(
                cost, margin,
                new RoundingRule(RoundingRule.RoundingDirection.ARRIBA, RoundingRule.RoundingUnit.CENTENA)
        );
        BigDecimal downHundred = PricingCalculator.calculateFinalPrice(
                cost, margin,
                new RoundingRule(RoundingRule.RoundingDirection.ABAJO, RoundingRule.RoundingUnit.CENTENA)
        );

        assertThat(upTen).isEqualByComparingTo("1670.00");
        assertThat(downTen).isEqualByComparingTo("1660.00");
        assertThat(upHundred).isEqualByComparingTo("1700.00");
        assertThat(downHundred).isEqualByComparingTo("1600.00");
    }

    @Test
    void shouldCalculateInverseMarginFromFinalPrice() {
        // Costo = 1000.00, Precio final = 1350.00 -> margen = ((1350 / 1000) - 1) * 100 = 35.0000
        BigDecimal margin = PricingCalculator.calculateMarginFromFinalPrice(
                new BigDecimal("1000.00"),
                new BigDecimal("1350.00")
        );
        assertThat(margin).isEqualByComparingTo("35.0000");

        // Caso no exacto: Costo = 1234.00, Precio final = 1670.00 -> 35.3323
        BigDecimal roundedMargin = PricingCalculator.calculateMarginFromFinalPrice(
                new BigDecimal("1234.00"),
                new BigDecimal("1670.00")
        );
        assertThat(roundedMargin).isEqualByComparingTo("35.3323");
    }

    @Test
    void shouldRejectInverseMarginWhenCostIsZeroOrNegative() {
        assertThatThrownBy(() -> PricingCalculator.calculateMarginFromFinalPrice(
                BigDecimal.ZERO,
                new BigDecimal("500.00")
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mayor a 0");

        assertThatThrownBy(() -> PricingCalculator.calculateMarginFromFinalPrice(
                new BigDecimal("-10.00"),
                new BigDecimal("500.00")
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mayor a 0");
    }

    @Test
    void shouldSupportGenericRoundingDirectionAndMultiple() {
        // ARRIBA múltiplo 50: 1234 -> 1250
        assertThat(PricingCalculator.applyRounding(
                new BigDecimal("1234.00"), RoundingRule.RoundingDirection.ARRIBA, 50
        )).isEqualByComparingTo("1250.00");

        // CERCANO múltiplo 50: 1224 -> 1200, 1225 -> 1250, 1234 -> 1250
        assertThat(PricingCalculator.applyRounding(
                new BigDecimal("1224.00"), RoundingRule.RoundingDirection.CERCANO, 50
        )).isEqualByComparingTo("1200.00");
        assertThat(PricingCalculator.applyRounding(
                new BigDecimal("1225.00"), RoundingRule.RoundingDirection.CERCANO, 50
        )).isEqualByComparingTo("1250.00");
        assertThat(PricingCalculator.applyRounding(
                new BigDecimal("1234.00"), RoundingRule.RoundingDirection.CERCANO, 50
        )).isEqualByComparingTo("1250.00");

        // ABAJO múltiplo 100: 1665.90 -> 1600
        assertThat(PricingCalculator.applyRounding(
                new BigDecimal("1665.90"), RoundingRule.RoundingDirection.ABAJO, 100
        )).isEqualByComparingTo("1600.00");

        // NINGUNO: mantiene escala estándar 2 decimales
        assertThat(PricingCalculator.applyRounding(
                new BigDecimal("1665.90"), RoundingRule.RoundingDirection.NINGUNO, 1
        )).isEqualByComparingTo("1665.90");

        // Múltiplo 500 ARRIBA vía calculateFinalPrice
        BigDecimal up500 = PricingCalculator.calculateFinalPrice(
                new BigDecimal("1000.00"), new BigDecimal("23.40"),
                RoundingRule.RoundingDirection.ARRIBA, 500
        );
        assertThat(up500).isEqualByComparingTo("1500.00");
    }

    @Test
    void shouldPreserveAllFiveClassicRoundingCodes() {
        BigDecimal amount = new BigDecimal("1665.90");

        assertThat(PricingCalculator.applyRounding(amount, RoundingRule.fromClassicCode("NINGUNO").orElseThrow()))
                .isEqualByComparingTo("1665.90");
        assertThat(PricingCalculator.applyRounding(amount, RoundingRule.fromClassicCode("ARRIBA_DECENA").orElseThrow()))
                .isEqualByComparingTo("1670.00");
        assertThat(PricingCalculator.applyRounding(amount, RoundingRule.fromClassicCode("ABAJO_DECENA").orElseThrow()))
                .isEqualByComparingTo("1660.00");
        assertThat(PricingCalculator.applyRounding(amount, RoundingRule.fromClassicCode("ARRIBA_CENTENA").orElseThrow()))
                .isEqualByComparingTo("1700.00");
        assertThat(PricingCalculator.applyRounding(amount, RoundingRule.fromClassicCode("ABAJO_CENTENA").orElseThrow()))
                .isEqualByComparingTo("1600.00");
    }
}
