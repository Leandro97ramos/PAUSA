package com.pausa.api.treasury.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calculadora pura de efectivo teórico según RN-CAJ-01:
 * saldo_final_teorico = saldo_inicial + ventas_efectivo + abonos_fiados_efectivo
 *                     + ingresos_manuales - egresos_manuales - retiros_caja_fuerte - devoluciones_efectivo
 */
public final class TheoreticalCashCalculator {

    private TheoreticalCashCalculator() {
    }

    public record CashComponents(
            BigDecimal saldoInicial,
            BigDecimal ventasEfectivo,
            BigDecimal abonosFiadosEfectivo,
            BigDecimal ingresosManuales,
            BigDecimal egresosManuales,
            BigDecimal retirosCajaFuerte,
            BigDecimal devolucionesEfectivo
    ) {
        public BigDecimal totalIngresos() {
            return nz(ventasEfectivo)
                    .add(nz(abonosFiadosEfectivo))
                    .add(nz(ingresosManuales))
                    .setScale(4, RoundingMode.HALF_UP);
        }

        public BigDecimal totalEgresos() {
            return nz(egresosManuales)
                    .add(nz(retirosCajaFuerte))
                    .add(nz(devolucionesEfectivo))
                    .setScale(4, RoundingMode.HALF_UP);
        }

        public BigDecimal efectivoTeorico() {
            return nz(saldoInicial)
                    .add(totalIngresos())
                    .subtract(totalEgresos())
                    .setScale(4, RoundingMode.HALF_UP);
        }

        private static BigDecimal nz(BigDecimal v) {
            return v != null ? v : BigDecimal.ZERO;
        }
    }
}
