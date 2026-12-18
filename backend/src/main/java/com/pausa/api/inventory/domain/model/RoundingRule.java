package com.pausa.api.inventory.domain.model;

/**
 * Regla de redondeo opcional para cálculo de listas de precios (RN-INV-01).
 */
public record RoundingRule(
        RoundingDirection direction,
        RoundingUnit unit
) {
    public enum RoundingDirection {
        ARRIBA,
        ABAJO,
        NINGUNO
    }

    public enum RoundingUnit {
        DECENA,
        CENTENA,
        NINGUNA
    }

    public static RoundingRule none() {
        return new RoundingRule(RoundingDirection.NINGUNO, RoundingUnit.NINGUNA);
    }
}
