package com.pausa.api.inventory.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calculadora pura de listas de precios (RN-INV-01).
 * precio_costo ya incluye IVA; precio_final = redondear(precio_costo * (1 + margen_utilidad / 100)).
 */
public final class PricingCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TEN = BigDecimal.TEN;

    private PricingCalculator() {
    }

    public static BigDecimal calculateFinalPrice(
            BigDecimal precioCosto,
            BigDecimal margenUtilidad,
            RoundingRule roundingRule
    ) {
        if (precioCosto == null || precioCosto.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio de costo no puede ser negativo");
        }
        if (margenUtilidad == null) {
            throw new IllegalArgumentException("El margen de utilidad es obligatorio");
        }

        BigDecimal factor = BigDecimal.ONE.add(margenUtilidad.divide(HUNDRED, 6, RoundingMode.HALF_UP));
        BigDecimal rawPrice = precioCosto.multiply(factor);

        return applyRounding(rawPrice, roundingRule);
    }

    /**
     * Cálculo inverso de margen de utilidad a partir de costo y precio final:
     * margen_utilidad = ((precio_final / precio_costo) - 1) * 100
     */
    public static BigDecimal calculateMarginFromFinalPrice(
            BigDecimal precioCosto,
            BigDecimal precioFinal
    ) {
        if (precioCosto == null || precioCosto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "El precio de costo debe ser mayor a 0 para calcular el margen de utilidad"
            );
        }
        if (precioFinal == null || precioFinal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio final no puede ser negativo");
        }

        return precioFinal
                .divide(precioCosto, 8, RoundingMode.HALF_UP)
                .subtract(BigDecimal.ONE)
                .multiply(HUNDRED)
                .setScale(4, RoundingMode.HALF_UP);
    }

    public static BigDecimal applyPercentageAdjustment(BigDecimal baseAmount, BigDecimal percentage) {
        if (baseAmount == null || percentage == null) {
            throw new IllegalArgumentException("Monto base y porcentaje son obligatorios");
        }
        BigDecimal factor = BigDecimal.ONE.add(percentage.divide(HUNDRED, 6, RoundingMode.HALF_UP));
        return baseAmount.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal applyRounding(BigDecimal amount, RoundingRule rule) {
        if (rule == null
                || rule.direction() == RoundingRule.RoundingDirection.NINGUNO
                || rule.unit() == RoundingRule.RoundingUnit.NINGUNA) {
            return amount.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal step = switch (rule.unit()) {
            case DECENA -> TEN;
            case CENTENA -> HUNDRED;
            case NINGUNA -> BigDecimal.ONE;
        };

        RoundingMode mode = rule.direction() == RoundingRule.RoundingDirection.ARRIBA
                ? RoundingMode.CEILING
                : RoundingMode.FLOOR;

        return amount.divide(step, 0, mode)
                .multiply(step)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
