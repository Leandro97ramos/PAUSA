package com.pausa.api.sales.domain.model;

import com.pausa.api.sales.domain.exception.SaleValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Calculadora pura de imputación de pagos combinados y vuelto según RN-POS-03:
 * - Medios electrónicos (TRANSFERENCIA, DEBITO, CREDITO) y FIADO nunca generan vuelto ni exceden el saldo.
 * - Solo EFECTIVO puede superar el saldo pendiente para calcular vuelto.
 * - En pagos_venta se persiste siempre el monto neto imputado (SUM(pagos.monto) == ventas.total).
 */
public final class PaymentAllocationCalculator {

    public static final String CODE_EFECTIVO = "EFECTIVO";
    public static final String CODE_FIADO = "FIADO";

    private PaymentAllocationCalculator() {
    }

    public record PaymentAttempt(
            Long metodoPagoConfigId,
            String metodoCode,
            String metodoNombre,
            BigDecimal montoEntregado
    ) {
    }

    public record AllocationResult(
            List<SalePayment> netPayments,
            BigDecimal vuelto,
            BigDecimal montoFiado
    ) {
    }

    public static AllocationResult allocate(BigDecimal rawTotal, List<PaymentAttempt> attempts) {
        BigDecimal saleTotal = rawTotal.setScale(4, RoundingMode.HALF_UP);
        if (saleTotal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new SaleValidationException("POS_INVALID_TOTAL", "El total de la venta debe ser mayor a cero");
        }
        if (attempts == null || attempts.isEmpty()) {
            throw new SaleValidationException("POS_PAYMENTS_REQUIRED", "Debe informar al menos un medio de pago");
        }

        BigDecimal nonCashSum = BigDecimal.ZERO;
        BigDecimal cashTendered = BigDecimal.ZERO;
        BigDecimal fiadoSum = BigDecimal.ZERO;
        Long cashConfigId = null;
        String cashNombre = "Efectivo";

        List<SalePayment> netPayments = new ArrayList<>();

        for (PaymentAttempt attempt : attempts) {
            if (attempt.montoEntregado() == null || attempt.montoEntregado().compareTo(BigDecimal.ZERO) <= 0) {
                throw new SaleValidationException("POS_INVALID_PAYMENT_AMOUNT", "Todo pago debe tener un monto mayor a cero");
            }
            BigDecimal amount = attempt.montoEntregado().setScale(4, RoundingMode.HALF_UP);
            if (CODE_EFECTIVO.equalsIgnoreCase(attempt.metodoCode())) {
                cashTendered = cashTendered.add(amount);
                cashConfigId = attempt.metodoPagoConfigId();
                cashNombre = attempt.metodoNombre();
            } else {
                nonCashSum = nonCashSum.add(amount);
                if (CODE_FIADO.equalsIgnoreCase(attempt.metodoCode())) {
                    fiadoSum = fiadoSum.add(amount);
                }
                netPayments.add(new SalePayment(
                        null,
                        null,
                        attempt.metodoPagoConfigId(),
                        attempt.metodoCode(),
                        attempt.metodoNombre(),
                        amount
                ));
            }
        }

        if (nonCashSum.compareTo(saleTotal) > 0) {
            throw new SaleValidationException(
                    "POS_NON_CASH_EXCEEDS_TOTAL",
                    "Los medios electrónicos o Cuenta Corriente no pueden superar el total de la venta ni generar vuelto (RN-POS-03)"
            );
        }

        BigDecimal remainingForCash = saleTotal.subtract(nonCashSum).setScale(4, RoundingMode.HALF_UP);

        if (remainingForCash.compareTo(BigDecimal.ZERO) == 0 && cashTendered.compareTo(BigDecimal.ZERO) > 0) {
            throw new SaleValidationException(
                    "POS_REDUNDANT_CASH_PAYMENT",
                    "El total ya fue cubierto por medios no efectivo; no puede agregarse efectivo excedente"
            );
        }

        if (cashTendered.compareTo(remainingForCash) < 0) {
            throw new SaleValidationException(
                    "POS_INSUFFICIENT_PAYMENT",
                    "El total abonado ($" + nonCashSum.add(cashTendered).setScale(2, RoundingMode.HALF_UP)
                            + ") es menor al total de la venta ($" + saleTotal.setScale(2, RoundingMode.HALF_UP) + ")"
            );
        }

        BigDecimal vuelto = cashTendered.subtract(remainingForCash).setScale(4, RoundingMode.HALF_UP);

        if (remainingForCash.compareTo(BigDecimal.ZERO) > 0 && cashConfigId != null) {
            netPayments.add(new SalePayment(
                    null,
                    null,
                    cashConfigId,
                    CODE_EFECTIVO,
                    cashNombre,
                    remainingForCash
            ));
        }

        return new AllocationResult(netPayments, vuelto, fiadoSum);
    }
}
