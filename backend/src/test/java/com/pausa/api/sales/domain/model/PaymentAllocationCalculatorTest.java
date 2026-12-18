package com.pausa.api.sales.domain.model;

import com.pausa.api.sales.domain.exception.SaleValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentAllocationCalculatorTest {

    @Test
    void shouldEnforce_RN_POS_03_exactCombinedPaymentAndChangeOnCashOnly() {
        // Venta $5.000: Transferencia $4.000 + Efectivo entregado $2.000 -> Vuelto $1.000 y pagos netos $4.000 + $1.000
        var result = PaymentAllocationCalculator.allocate(
                new BigDecimal("5000.00"),
                List.of(
                        new PaymentAllocationCalculator.PaymentAttempt(13L, "TRANSFERENCIA", "Transferencia / QR", new BigDecimal("4000.00")),
                        new PaymentAllocationCalculator.PaymentAttempt(12L, "EFECTIVO", "Efectivo", new BigDecimal("2000.00"))
                )
        );

        assertThat(result.vuelto()).isEqualByComparingTo("1000.00");
        assertThat(result.netPayments()).hasSize(2);

        BigDecimal sumNet = result.netPayments().stream()
                .map(SalePayment::monto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sumNet).isEqualByComparingTo("5000.00");

        SalePayment transfer = result.netPayments().stream()
                .filter(p -> "TRANSFERENCIA".equals(p.metodoPagoCode()))
                .findFirst().orElseThrow();
        SalePayment cash = result.netPayments().stream()
                .filter(p -> "EFECTIVO".equals(p.metodoPagoCode()))
                .findFirst().orElseThrow();

        assertThat(transfer.monto()).isEqualByComparingTo("4000.00");
        assertThat(cash.monto()).isEqualByComparingTo("1000.00");
    }

    @Test
    void shouldEnforce_RN_POS_03_rejectElectronicOrFiadoExceedingTotal() {
        assertThatThrownBy(() -> PaymentAllocationCalculator.allocate(
                new BigDecimal("5000.00"),
                List.of(
                        new PaymentAllocationCalculator.PaymentAttempt(13L, "TRANSFERENCIA", "Transferencia", new BigDecimal("5500.00"))
                )
        ))
                .isInstanceOf(SaleValidationException.class)
                .hasMessageContaining("RN-POS-03");
    }

    @Test
    void shouldEnforce_RN_POS_03_rejectInsufficientPayments() {
        assertThatThrownBy(() -> PaymentAllocationCalculator.allocate(
                new BigDecimal("5000.00"),
                List.of(
                        new PaymentAllocationCalculator.PaymentAttempt(12L, "EFECTIVO", "Efectivo", new BigDecimal("4500.00"))
                )
        ))
                .isInstanceOf(SaleValidationException.class);
    }
}
