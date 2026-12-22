package com.pausa.api.contacts.application.service;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.contacts.domain.exception.ContactsValidationException;
import com.pausa.api.contacts.domain.model.AccountMovement;
import com.pausa.api.contacts.domain.model.Customer;
import com.pausa.api.contacts.domain.model.Supplier;
import com.pausa.api.contacts.domain.port.in.ManageCustomersUseCase;
import com.pausa.api.contacts.domain.port.out.AccountMovementRepositoryPort;
import com.pausa.api.contacts.domain.port.out.CustomerRepositoryPort;
import com.pausa.api.contacts.domain.port.out.SupplierRepositoryPort;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import com.pausa.api.treasury.domain.port.out.ActiveCashSessionPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContactsServiceTest {

    @Mock
    private SupplierRepositoryPort supplierRepository;
    @Mock
    private CustomerRepositoryPort customerRepository;
    @Mock
    private AccountMovementRepositoryPort movementRepository;
    @Mock
    private ConfigValidationPort configValidationPort;
    @Mock
    private ConfigLookupPort configLookupPort;
    @Mock
    private ActiveShiftPort activeShiftPort;
    @Mock
    private ActiveCashSessionPort activeCashSessionPort;
    @Mock
    private CurrentUserPort currentUserPort;

    private ContactsService contactsService;

    @BeforeEach
    void setUp() {
        contactsService = new ContactsService(
                supplierRepository,
                customerRepository,
                movementRepository,
                configValidationPort,
                configLookupPort,
                activeShiftPort,
                activeCashSessionPort,
                currentUserPort
        );
    }

    @Test
    void shouldEnforce_RN_POS_04_blockFiadoWhenCustomerIsSuspended() {
        Customer suspended = new Customer(
                7L, 1L, "Gastón", "+5491122334455", 30L, null,
                41L, null, null,
                new BigDecimal("20000.0000"), new BigDecimal("2000.0000"),
                true, Instant.now(), Instant.now()
        );
        when(customerRepository.findCustomerByIdAndCompanyId(7L, 1L)).thenReturn(Optional.of(suspended));
        when(configLookupPort.findDetailNameById(30L)).thenReturn(Optional.of("Vecino"));
        when(configLookupPort.findDetailSummaryById(41L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        41L, "ESTADO_CREDITO", "SUSPENDIDO", "Suspendido por Morosidad", true, Map.of()
                )));

        assertThatThrownBy(() -> contactsService.validateAndRegisterCharge(
                1L, 7L, 901L, 1L, new BigDecimal("1500.00")
        ))
                .isInstanceOf(ContactsValidationException.class)
                .hasMessageContaining("ACTIVO")
                .hasMessageContaining("RN-POS-04");

        verify(movementRepository, never()).save(any());
        verify(customerRepository, never()).saveCustomer(any());
    }

    @Test
    void shouldEnforce_RN_POS_04_blockFiadoWhenChargeExceedsCreditLimit() {
        Customer activeNearLimit = new Customer(
                8L, 1L, "Lucía", "+5491199887766", 30L, null,
                40L, null, null,
                new BigDecimal("10000.0000"), new BigDecimal("8500.0000"),
                true, Instant.now(), Instant.now()
        );
        when(customerRepository.findCustomerByIdAndCompanyId(8L, 1L)).thenReturn(Optional.of(activeNearLimit));
        when(configLookupPort.findDetailNameById(30L)).thenReturn(Optional.of("Vecino"));
        when(configLookupPort.findDetailSummaryById(40L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        40L, "ESTADO_CREDITO", "ACTIVO", "Activo", true, Map.of()
                )));

        // Saldo 8500 + nuevo cargo 2000 = 10500 > límite 10000 -> bloqueado
        assertThatThrownBy(() -> contactsService.validateAndRegisterCharge(
                1L, 8L, 902L, 1L, new BigDecimal("2000.00")
        ))
                .isInstanceOf(ContactsValidationException.class)
                .hasMessageContaining("Límite de crédito excedido")
                .hasMessageContaining("RN-POS-04");

        verify(movementRepository, never()).save(any());
    }

    @Test
    void shouldEnforce_RN_FIA_01_and_RN_POS_04_approveFiadoWithinLimitAndSyncBalance() {
        Customer activeOk = new Customer(
                8L, 1L, "Lucía", "+5491199887766", 30L, null,
                40L, null, null,
                new BigDecimal("10000.0000"), new BigDecimal("6000.0000"),
                true, Instant.now(), Instant.now()
        );
        when(customerRepository.findCustomerByIdAndCompanyId(8L, 1L)).thenReturn(Optional.of(activeOk));
        when(configLookupPort.findDetailNameById(30L)).thenReturn(Optional.of("Vecino"));
        when(configLookupPort.findDetailSummaryById(40L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        40L, "ESTADO_CREDITO", "ACTIVO", "Activo", true, Map.of()
                )));

        contactsService.validateAndRegisterCharge(1L, 8L, 903L, 2L, new BigDecimal("3500.00"));

        ArgumentCaptor<AccountMovement> movCaptor = ArgumentCaptor.forClass(AccountMovement.class);
        verify(movementRepository).save(movCaptor.capture());
        assertThat(movCaptor.getValue().tipoMovimiento()).isEqualTo(AccountMovement.MovementType.CARGO);
        assertThat(movCaptor.getValue().ventaId()).isEqualTo(903L);
        assertThat(movCaptor.getValue().monto()).isEqualByComparingTo("3500.00");

        ArgumentCaptor<Customer> custCaptor = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).saveCustomer(custCaptor.capture());
        assertThat(custCaptor.getValue().saldoActual()).isEqualByComparingTo("9500.00");
    }

    @Test
    void shouldEnforce_RN_FIA_02_registerPaymentAssociatedWithOpenCashSessionAndRejectFiadoMethod() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(3L);
        when(activeShiftPort.requireOpenShift(1L, 3L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 3L, 21L, Instant.now()));
        when(activeCashSessionPort.requireOpenCashSessionIdByTurno(105L)).thenReturn(205L);

        // 1) Rechazar intento de pagar deuda con FIADO
        when(configLookupPort.findDetailSummaryById(16L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        16L, "METODOS_PAGO", "FIADO", "Cuenta Corriente (Fiado)", true, Map.of()
                )));

        assertThatThrownBy(() -> contactsService.registerPayment(
                8L,
                new ManageCustomersUseCase.RegisterAccountPaymentCommand(
                        new BigDecimal("2000.00"), 16L, "Intento inválido"
                )
        )).isInstanceOf(ContactsValidationException.class);

        // 2) Abono válido en EFECTIVO -> guarda caja_sesion_id = 205 y descuenta deuda
        when(configLookupPort.findDetailSummaryById(12L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        12L, "METODOS_PAGO", "EFECTIVO", "Efectivo", true, Map.of()
                )));

        Customer debtor = new Customer(
                8L, 1L, "Lucía", "+5491199887766", 30L, null,
                40L, "ACTIVO", "Activo",
                new BigDecimal("10000.0000"), new BigDecimal("5000.0000"),
                true, Instant.now(), Instant.now()
        );
        when(customerRepository.findCustomerByIdAndCompanyId(8L, 1L)).thenReturn(Optional.of(debtor));
        when(movementRepository.save(any())).thenAnswer(inv -> {
            AccountMovement m = inv.getArgument(0);
            return new AccountMovement(
                    77L, m.clienteId(), m.ventaId(), m.cajaSesionId(), m.metodoPagoConfigId(),
                    m.metodoPagoCodigo(), m.metodoPagoNombre(), m.userId(), m.tipoMovimiento(),
                    m.monto(), m.descripcion(), m.fecha()
            );
        });
        when(customerRepository.saveCustomer(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = contactsService.registerPayment(
                8L,
                new ManageCustomersUseCase.RegisterAccountPaymentCommand(
                        new BigDecimal("2000.00"), 12L, "Entrega quincena"
                )
        );

        assertThat(result.movement().cajaSesionId()).isEqualTo(205L);
        assertThat(result.movement().tipoMovimiento()).isEqualTo(AccountMovement.MovementType.ABONO);
        assertThat(result.customer().saldoActual()).isEqualByComparingTo("3000.00");
    }

    @Test
    void shouldEnforce_RN_GEN_02_logicalDeactivationForSupplierWithoutPhysicalDelete() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        Supplier active = new Supplier(4L, 1L, "Arcor Directo", "1144445555", "30-11111111-9", null, null, true, Instant.now());
        when(supplierRepository.findSupplierByIdAndCompanyId(4L, 1L)).thenReturn(Optional.of(active));
        when(supplierRepository.saveSupplier(any())).thenAnswer(inv -> inv.getArgument(0));

        Supplier deactivated = contactsService.deactivateSupplier(4L);
        assertThat(deactivated.visible()).isFalse();
        assertThat(deactivated.nombre()).isEqualTo("Arcor Directo");
    }
}
