package com.pausa.api.inventory.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calculadora pura de listas de precios (RN-INV-01).
 * precio_costo ya incluye IVA; precio_final = redondear(precio_costo * (1 + margen_utilidad / 100)).
 */
public final class PricingCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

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

    public static BigDecimal calculateFinalPrice(
            BigDecimal precioCosto,
            BigDecimal margenUtilidad,
            RoundingRule.RoundingDirection direction,
            int multiplo
    ) {
        return calculateFinalPrice(precioCosto, margenUtilidad, RoundingRule.of(direction, multiplo));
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
                || rule.direction() == null
                || rule.direction() == RoundingRule.RoundingDirection.NINGUNO
                || (rule.multiplo() == null && rule.unit() == RoundingRule.RoundingUnit.NINGUNA)) {
            return amount.setScale(2, RoundingMode.HALF_UP);
        }
        return applyRounding(amount, rule.direction(), rule.effectiveMultiplo());
    }

    public static BigDecimal applyRounding(
            BigDecimal amount,
            RoundingRule.RoundingDirection direction,
            int multiplo
    ) {
        if (amount == null) {
            throw new IllegalArgumentException("El monto a redondear es obligatorio");
        }
        if (direction == null || direction == RoundingRule.RoundingDirection.NINGUNO) {
            return amount.setScale(2, RoundingMode.HALF_UP);
        }
        if (multiplo <= 0) {
            throw new IllegalArgumentException("El múltiplo de redondeo debe ser mayor a 0");
        }

        BigDecimal step = BigDecimal.valueOf(multiplo);
        RoundingMode mode = switch (direction) {
            case ARRIBA -> RoundingMode.CEILING;
            case ABAJO -> RoundingMode.FLOOR;
            case CERCANO -> RoundingMode.HALF_UP;
            case NINGUNO -> RoundingMode.HALF_UP;
        };

        return amount.divide(step, 0, mode)
                .multiply(step)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
