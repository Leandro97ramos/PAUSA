package com.pausa.api.sales.application.service;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.contacts.domain.port.out.CustomerCreditPort;
import com.pausa.api.inventory.domain.port.out.PosInventoryPort;
import com.pausa.api.sales.domain.exception.SaleValidationException;
import com.pausa.api.sales.domain.model.*;
import com.pausa.api.sales.domain.port.in.ProcessSaleUseCase;
import com.pausa.api.sales.domain.port.in.ReconcileQuickSaleUseCase;
import com.pausa.api.sales.domain.port.in.ReturnSaleUseCase;
import com.pausa.api.sales.domain.port.out.QuickSaleRepositoryPort;
import com.pausa.api.sales.domain.port.out.SaleRepositoryPort;
import com.pausa.api.sales.domain.port.out.SaleReturnRepositoryPort;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shared.infrastructure.adapter.in.web.GlobalExceptionHandler;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SaleServiceTest {

    @Mock
    private SaleRepositoryPort saleRepository;
    @Mock
    private QuickSaleRepositoryPort quickSaleRepository;
    @Mock
    private SaleReturnRepositoryPort saleReturnRepository;
    @Mock
    private PosInventoryPort posInventoryPort;
    @Mock
    private ActiveShiftPort activeShiftPort;
    @Mock
    private ConfigValidationPort configValidationPort;
    @Mock
    private ConfigLookupPort configLookupPort;
    @Mock
    private CustomerCreditPort customerCreditPort;
    @Mock
    private CurrentUserPort currentUserPort;

    private SaleService saleService;

    @BeforeEach
    void setUp() {
        saleService = new SaleService(
                saleRepository,
                quickSaleRepository,
                saleReturnRepository,
                posInventoryPort,
                activeShiftPort,
                configValidationPort,
                configLookupPort,
                customerCreditPort,
                currentUserPort
        );
    }

    @Test
    void shouldEnforce_RN_POS_01_and_RN_POS_02_neverBlockNegativeStockAndCopyHistoricalCost() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));

        when(posInventoryPort.requireProductSnapshot(1001L, 1L))
                .thenReturn(new PosInventoryPort.ProductPosSnapshot(
                        1001L, "779001", "Alfajor Triple",
                        new BigDecimal("850.0000"), BigDecimal.ZERO, new BigDecimal("5.0000"), true
                ));

        when(configLookupPort.findDetailSummaryById(12L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        12L, "METODOS_PAGO", "EFECTIVO", "Efectivo", true, Map.of()
                )));

        when(saleRepository.save(any())).thenAnswer(inv -> {
            Sale s = inv.getArgument(0);
            List<SaleItem> withIds = new ArrayList<>();
            long idx = 500L;
            for (SaleItem item : s.items()) {
                withIds.add(new SaleItem(
                        idx++, 900L, item.productoId(), item.productoNombre(),
                        item.descripcionManual(), item.esRapido(), item.nroLista(),
                        item.cantidad(), item.precioUnitarioAplicado(), item.descuento(),
                        item.costoUnitarioHistorico(), item.subtotal()
                ));
            }
            return new Sale(
                    900L, s.companyId(), s.turnoId(), s.userId(), s.clienteId(),
                    s.nroComprobante(), s.total(), s.estado(), s.fecha(), withIds, s.pagos()
            );
        });

        // Stock pasa a -1.00 -> NUNCA bloquea, solo emite alerta
        when(posInventoryPort.deductStockAtomically(eq(1001L), eq(1L), any()))
                .thenReturn(new PosInventoryPort.StockDeductionResult(
                        1001L, "Alfajor Triple", new BigDecimal("-1.0000"),
                        new BigDecimal("5.0000"), true,
                        "Alerta de auditoría: 'Alfajor Triple' quedó con stock en cero o negativo (-1.00)"
                ));

        var result = saleService.processSale(new ProcessSaleUseCase.ProcessSaleCommand(
                null,
                null,
                1,
                List.of(new ProcessSaleUseCase.SaleItemInput(
                        1001L, null, false, 1, BigDecimal.ONE, new BigDecimal("1500.00"), BigDecimal.ZERO
                )),
                List.of(new ProcessSaleUseCase.SalePaymentInput(12L, new BigDecimal("2000.00")))
        ));

        assertThat(result.sale().id()).isEqualTo(900L);
        assertThat(result.vuelto()).isEqualByComparingTo("500.00");
        assertThat(result.sale().items().get(0).costoUnitarioHistorico()).isEqualByComparingTo("850.00");
        assertThat(result.alertasStock()).hasSize(1);
        assertThat(result.alertasStock().get(0)).contains("negativo");
    }

    @Test
    void shouldEnforce_RN_POS_04_rejectFiadoWithoutClient() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));

        when(configLookupPort.findDetailSummaryById(16L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        16L, "METODOS_PAGO", "FIADO", "Cuenta Corriente (Fiado)", true, Map.of()
                )));

        var cmd = new ProcessSaleUseCase.ProcessSaleCommand(
                null, // sin cliente_id!
                null,
                1,
                List.of(new ProcessSaleUseCase.SaleItemInput(
                        null, "Varios F10", true, 1, BigDecimal.ONE, new BigDecimal("3000.00"), BigDecimal.ZERO
                )),
                List.of(new ProcessSaleUseCase.SalePaymentInput(16L, new BigDecimal("3000.00")))
        );

        assertThatThrownBy(() -> saleService.processSale(cmd))
                .isInstanceOf(SaleValidationException.class)
                .hasMessageContaining("RN-POS-04");
        verify(saleRepository, never()).save(any());
    }

    @Test
    void shouldEnforce_RN_POS_05_reconcileQuickSaleAsLooseOrImputedToNProducts() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);

        QuickSalePending pending = new QuickSalePending(
                40L, 501L, 901L, 1L, Instant.now(), "Bolsa golosinas F10",
                new BigDecimal("3500.0000"), new BigDecimal("3500.0000"),
                QuickSalePending.QuickSaleStatus.EN_ESPERA, null, null, List.of()
        );
        when(quickSaleRepository.findQuickSaleByIdAndCompanyId(40L, 1L)).thenReturn(Optional.of(pending));
        when(quickSaleRepository.saveReconciliation(any())).thenAnswer(inv -> inv.getArgument(0));

        // Caso A: VENTA_SUELTA -> saldo_pendiente = 0, sin tocar stock
        var looseResult = saleService.reconcile(
                40L,
                new ReconcileQuickSaleUseCase.ReconcileCommand(
                        ReconcileQuickSaleUseCase.ReconcileAction.VENTA_SUELTA, List.of()
                )
        );
        assertThat(looseResult.quickSale().estado()).isEqualTo(QuickSalePending.QuickSaleStatus.VENTA_SUELTA);
        assertThat(looseResult.quickSale().saldoPendiente()).isEqualByComparingTo("0.00");
        verifyNoInteractions(posInventoryPort);

        // Caso B: VINCULAR_PRODUCTOS ($1000 + $1000 + $1500 = $3500) -> CONCILIADA + descuento stock + snapshot costo
        when(posInventoryPort.requireProductSnapshot(201L, 1L))
                .thenReturn(new PosInventoryPort.ProductPosSnapshot(201L, "1", "Caramelos", new BigDecimal("50.00"), BigDecimal.TEN, BigDecimal.ONE, true));
        when(posInventoryPort.requireProductSnapshot(202L, 1L))
                .thenReturn(new PosInventoryPort.ProductPosSnapshot(202L, "2", "Turrón", new BigDecimal("300.00"), BigDecimal.TEN, BigDecimal.ONE, true));
        when(posInventoryPort.requireProductSnapshot(203L, 1L))
                .thenReturn(new PosInventoryPort.ProductPosSnapshot(203L, "3", "Chicles", new BigDecimal("900.00"), BigDecimal.TEN, BigDecimal.ONE, true));
        when(posInventoryPort.deductStockAtomically(anyLong(), eq(1L), any()))
                .thenReturn(new PosInventoryPort.StockDeductionResult(201L, "OK", BigDecimal.TEN, BigDecimal.ONE, false, null));

        var imputedResult = saleService.reconcile(
                40L,
                new ReconcileQuickSaleUseCase.ReconcileCommand(
                        ReconcileQuickSaleUseCase.ReconcileAction.VINCULAR_PRODUCTOS,
                        List.of(
                                new ReconcileQuickSaleUseCase.ImputationInput(201L, new BigDecimal("10"), new BigDecimal("1000.00")),
                                new ReconcileQuickSaleUseCase.ImputationInput(202L, new BigDecimal("2"), new BigDecimal("1000.00")),
                                new ReconcileQuickSaleUseCase.ImputationInput(203L, new BigDecimal("1"), new BigDecimal("1500.00"))
                        )
                )
        );

        assertThat(imputedResult.quickSale().estado()).isEqualTo(QuickSalePending.QuickSaleStatus.CONCILIADA);
        assertThat(imputedResult.quickSale().saldoPendiente()).isEqualByComparingTo("0.00");
        assertThat(imputedResult.quickSale().imputaciones()).hasSize(3);
        assertThat(imputedResult.quickSale().imputaciones().get(1).costoUnitarioHistorico()).isEqualByComparingTo("300.00");
        verify(posInventoryPort, times(3)).deductStockAtomically(anyLong(), eq(1L), any());
    }

    @Test
    void shouldEnforce_RN_POS_06_partialAndFullReturnsWithOptionalStockRestoreAndIndependentRefundMethod() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));

        when(configLookupPort.findDetailSummaryById(91L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        91L, "MOTIVO_DEVOLUCION", "PRODUCTO_DEFECTUOSO", "Producto Defectuoso", true, Map.of()
                )));
        // Venta original pagada por TRANSFERENCIA, pero se reintegra en EFECTIVO (flexible según RN-POS-06)
        when(configLookupPort.findDetailSummaryById(12L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        12L, "METODOS_PAGO", "EFECTIVO", "Efectivo", true, Map.of()
                )));

        SaleItem line = new SaleItem(
                5004L, 900L, 1001L, "Gaseosa 1.5L", null, false, 1,
                new BigDecimal("2.0000"), new BigDecimal("1500.0000"), BigDecimal.ZERO,
                new BigDecimal("1000.0000"), new BigDecimal("3000.0000")
        );
        Sale originalSale = new Sale(
                900L, 1L, 105L, 1L, null, null, new BigDecimal("3000.0000"),
                Sale.SaleStatus.CONFIRMADA, Instant.now(), List.of(line),
                List.of(new SalePayment(1L, 900L, 13L, "TRANSFERENCIA", "Transferencia", new BigDecimal("3000.0000")))
        );

        when(saleRepository.findByIdAndCompanyId(900L, 1L)).thenReturn(Optional.of(originalSale));
        when(saleReturnRepository.sumReturnedQuantitiesByVentaId(900L)).thenReturn(Map.of());
        when(saleReturnRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(saleRepository.updateStatus(eq(900L), any())).thenAnswer(inv ->
                new Sale(900L, 1L, 105L, 1L, null, null, originalSale.total(),
                        inv.getArgument(1), originalSale.fecha(), originalSale.items(), originalSale.pagos())
        );

        // 1) Devolución parcial (1 de 2 unidades) con reintegrarStock = false -> DEVUELTA_PARCIAL y NO toca stock
        var partialRes = saleService.registerReturn(900L, new ReturnSaleUseCase.RegisterReturnCommand(
                91L, 12L, false, "Envase dañado",
                List.of(new ReturnSaleUseCase.ReturnItemInput(5004L, BigDecimal.ONE, new BigDecimal("1500.00")))
        ));

        assertThat(partialRes.updatedSale().estado()).isEqualTo(Sale.SaleStatus.DEVUELTA_PARCIAL);
        verify(posInventoryPort, never()).restoreStockAtomically(anyLong(), anyLong(), any());

        // 2) Devolución de la unidad restante con reintegrarStock = true -> ANULADA y suma stock
        when(saleReturnRepository.sumReturnedQuantitiesByVentaId(900L))
                .thenReturn(Map.of(5004L, new BigDecimal("1.0000")));

        var fullRes = saleService.registerReturn(900L, new ReturnSaleUseCase.RegisterReturnCommand(
                91L, 12L, true, "Devolución segunda unidad sana",
                List.of(new ReturnSaleUseCase.ReturnItemInput(5004L, BigDecimal.ONE, new BigDecimal("1500.00")))
        ));

        assertThat(fullRes.updatedSale().estado()).isEqualTo(Sale.SaleStatus.ANULADA);
        ArgumentCaptor<BigDecimal> qtyCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(posInventoryPort).restoreStockAtomically(eq(1001L), eq(1L), qtyCaptor.capture());
        assertThat(qtyCaptor.getValue()).isEqualByComparingTo("1.00");
    }

    @Test
    void shouldPersistQuickItemF10WithFixedQuantityOneAndAmountOnly() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));
        when(configLookupPort.findDetailSummaryById(12L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        12L, "METODOS_PAGO", "EFECTIVO", "Efectivo", true, Map.of()
                )));
        when(saleRepository.save(any())).thenAnswer(inv -> {
            Sale s = inv.getArgument(0);
            List<SaleItem> withIds = List.of(new SaleItem(
                    701L, 905L, null, null,
                    s.items().get(0).descripcionManual(), true, 1,
                    s.items().get(0).cantidad(), s.items().get(0).precioUnitarioAplicado(),
                    s.items().get(0).descuento(), BigDecimal.ZERO, s.items().get(0).subtotal()
            ));
            return new Sale(
                    905L, s.companyId(), s.turnoId(), s.userId(), s.clienteId(),
                    s.nroComprobante(), s.total(), s.estado(), s.fecha(), withIds, s.pagos()
            );
        });

        // Incluso si llega cantidad null o distinta en un ítem F10, se persiste cantidad = 1 y monto = $5000
        var result = saleService.processSale(new ProcessSaleUseCase.ProcessSaleCommand(
                null,
                null,
                1,
                List.of(new ProcessSaleUseCase.SaleItemInput(
                        null, "Varios rápido", true, 1, null, new BigDecimal("5000.00"), BigDecimal.ZERO
                )),
                List.of(new ProcessSaleUseCase.SalePaymentInput(12L, new BigDecimal("5000.00")))
        ));

        assertThat(result.sale().total()).isEqualByComparingTo("5000.00");
        assertThat(result.sale().items().get(0).cantidad()).isEqualByComparingTo("1.0000");
        assertThat(result.sale().items().get(0).subtotal()).isEqualByComparingTo("5000.00");
        verify(quickSaleRepository).createPending(eq(701L), argThat(m -> m.compareTo(new BigDecimal("5000.00")) == 0));
    }

    @Test
    void shouldDeductExactSubtotalForIntegerQuantityInQuickSaleReconciliation_2x2000From5000Leaves1000() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);

        QuickSalePending pending5000 = new QuickSalePending(
                55L, 701L, 905L, 1L, Instant.now(), "Varios F10",
                new BigDecimal("5000.0000"), new BigDecimal("5000.0000"),
                QuickSalePending.QuickSaleStatus.EN_ESPERA, null, null, List.of()
        );
        when(quickSaleRepository.findQuickSaleByIdAndCompanyId(55L, 1L)).thenReturn(Optional.of(pending5000));
        when(quickSaleRepository.saveReconciliation(any())).thenAnswer(inv -> inv.getArgument(0));
        when(posInventoryPort.requireProductSnapshot(301L, 1L))
                .thenReturn(new PosInventoryPort.ProductPosSnapshot(
                        301L, "779111", "Agua Mineral 500ml",
                        new BigDecimal("1200.0000"), new BigDecimal("10.0000"), new BigDecimal("2.0000"), true
                ));
        when(posInventoryPort.deductStockAtomically(eq(301L), eq(1L), any()))
                .thenReturn(new PosInventoryPort.StockDeductionResult(
                        301L, "Agua Mineral 500ml", new BigDecimal("8.0000"), new BigDecimal("2.0000"), false, null
                ));

        // 2 aguas minerales de $2.000 c/u = $4.000 -> brecha pendiente pasa de $5.000 a $1.000
        var partialResult = saleService.reconcile(
                55L,
                new ReconcileQuickSaleUseCase.ReconcileCommand(
                        ReconcileQuickSaleUseCase.ReconcileAction.VINCULAR_PRODUCTOS,
                        List.of(new ReconcileQuickSaleUseCase.ImputationInput(
                                301L, new BigDecimal("2"), new BigDecimal("4000.00")
                        ))
                )
        );

        assertThat(partialResult.quickSale().estado()).isEqualTo(QuickSalePending.QuickSaleStatus.EN_ESPERA);
        assertThat(partialResult.quickSale().saldoPendiente()).isEqualByComparingTo("1000.00");
        assertThat(partialResult.quickSale().imputaciones()).hasSize(1);
        assertThat(partialResult.quickSale().imputaciones().get(0).cantidad()).isEqualByComparingTo("2");
        assertThat(partialResult.quickSale().imputaciones().get(0).montoImputado()).isEqualByComparingTo("4000.00");

        ArgumentCaptor<BigDecimal> stockQtyCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        verify(posInventoryPort).deductStockAtomically(eq(301L), eq(1L), stockQtyCaptor.capture());
        assertThat(stockQtyCaptor.getValue()).isEqualByComparingTo("2.0000");

        // Imputar los $1.000 restantes -> pasa a CONCILIADA con brecha $0
        when(quickSaleRepository.findQuickSaleByIdAndCompanyId(55L, 1L))
                .thenReturn(Optional.of(partialResult.quickSale()));
        when(posInventoryPort.requireProductSnapshot(302L, 1L))
                .thenReturn(new PosInventoryPort.ProductPosSnapshot(
                        302L, "779222", "Turrón",
                        new BigDecimal("600.0000"), new BigDecimal("20.0000"), new BigDecimal("5.0000"), true
                ));
        when(posInventoryPort.deductStockAtomically(eq(302L), eq(1L), any()))
                .thenReturn(new PosInventoryPort.StockDeductionResult(
                        302L, "Turrón", new BigDecimal("19.0000"), new BigDecimal("5.0000"), false, null
                ));

        var finalResult = saleService.reconcile(
                55L,
                new ReconcileQuickSaleUseCase.ReconcileCommand(
                        ReconcileQuickSaleUseCase.ReconcileAction.VINCULAR_PRODUCTOS,
                        List.of(new ReconcileQuickSaleUseCase.ImputationInput(
                                302L, new BigDecimal("1"), new BigDecimal("1000.00")
                        ))
                )
        );

        assertThat(finalResult.quickSale().estado()).isEqualTo(QuickSalePending.QuickSaleStatus.CONCILIADA);
        assertThat(finalResult.quickSale().saldoPendiente()).isEqualByComparingTo("0.00");
        assertThat(finalResult.quickSale().imputaciones()).hasSize(2);
    }

    @Test
    void shouldValidateCustomerBelongsToCompanyEvenOnCashSale() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(2L);
        when(currentUserPort.getCurrentUserId()).thenReturn(2L);
        when(activeShiftPort.requireOpenShift(2L, 2L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(205L, 2L, 2L, 21L, Instant.now()));
        when(configLookupPort.findDetailSummaryById(12L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        12L, "METODOS_PAGO", "EFECTIVO", "Efectivo", true, Map.of()
                )));
        when(saleRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        saleService.processSale(new ProcessSaleUseCase.ProcessSaleCommand(
                99L,
                null,
                1,
                List.of(new ProcessSaleUseCase.SaleItemInput(
                        null, "Varios F10", true, 1, BigDecimal.ONE, new BigDecimal("1000.00"), BigDecimal.ZERO
                )),
                List.of(new ProcessSaleUseCase.SalePaymentInput(12L, new BigDecimal("1000.00")))
        ));

        verify(customerCreditPort).validateCustomerBelongsToCompany(2L, 99L);
    }

    @Test
    void listSales_shouldRespectPrecedenceTurnoIdOverJornadaIdOverSoloTurnoActualAndPropagateFilters() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(10L);
        when(saleRepository.search(any(SaleRepositoryPort.SaleQueryCriteria.class), anyInt(), anyInt()))
                .thenReturn(new com.pausa.api.sales.domain.port.in.SalesQueryUseCase.PagedSales(
                        List.of(), 0, 20, 0L, 0, BigDecimal.ZERO
                ));

        Instant desde = Instant.parse("2026-12-01T00:00:00Z");
        Instant hasta = Instant.parse("2026-12-31T23:59:59Z");

        // 1) turnoId explícito tiene precedencia sobre jornadaId y soloTurnoActual
        saleService.listSales(new com.pausa.api.sales.domain.port.in.SalesQueryUseCase.SaleSearchFilter(
                true, 200L, 100L, 30L, 12L, "CONFIRMADA", "FAC-1", true, true, desde, hasta
        ), -2, 500);

        ArgumentCaptor<SaleRepositoryPort.SaleQueryCriteria> captor =
                ArgumentCaptor.forClass(SaleRepositoryPort.SaleQueryCriteria.class);
        verify(saleRepository).search(captor.capture(), eq(0), eq(100));
        SaleRepositoryPort.SaleQueryCriteria c1 = captor.getValue();
        assertThat(c1.companyId()).isEqualTo(1L);
        assertThat(c1.turnoId()).isEqualTo(200L);
        assertThat(c1.jornadaId()).isNull();
        assertThat(c1.empleadoId()).isEqualTo(30L);
        assertThat(c1.metodoPagoId()).isEqualTo(12L);
        assertThat(c1.estado()).isEqualTo("CONFIRMADA");
        assertThat(c1.q()).isEqualTo("FAC-1");
        assertThat(c1.conDevolucion()).isTrue();
        assertThat(c1.conF10()).isTrue();
        assertThat(c1.desde()).isEqualTo(desde);
        assertThat(c1.hasta()).isEqualTo(hasta);
        verify(activeShiftPort, never()).findOpenShift(any(), any());

        // 2) jornadaId tiene precedencia sobre soloTurnoActual
        saleService.listSales(new com.pausa.api.sales.domain.port.in.SalesQueryUseCase.SaleSearchFilter(
                true, null, 100L, null, null, null, null, null, null, null, null
        ), 0, 20);
        verify(saleRepository, times(1)).search(captor.capture(), eq(0), eq(20));
        SaleRepositoryPort.SaleQueryCriteria c2 = captor.getValue();
        assertThat(c2.turnoId()).isNull();
        assertThat(c2.jornadaId()).isEqualTo(100L);
        verify(activeShiftPort, never()).findOpenShift(any(), any());

        // 3) Sin turnoId ni jornadaId, soloTurnoActual = true consulta turno abierto
        when(activeShiftPort.findOpenShift(1L, 10L)).thenReturn(Optional.empty());
        saleService.listSales(new com.pausa.api.sales.domain.port.in.SalesQueryUseCase.SaleSearchFilter(
                true, null, null, null, null, null, null, null, null, null, null
        ), 0, 20);
        verify(saleRepository, times(2)).search(captor.capture(), eq(0), eq(20));
        assertThat(captor.getValue().turnoId()).isEqualTo(-1L);
    }

    @Test
    void registerReturn_toAbonoWithoutSaleClient_withValidClienteId_validatesAndCreditsTargetCustomer() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));
        when(configLookupPort.findDetailSummaryById(91L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        91L, "MOTIVO_DEVOLUCION", "CAMBIO", "Cambio", true, Map.of()
                )));
        when(configLookupPort.findDetailSummaryById(16L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        16L, "METODOS_PAGO", "ABONO", "Cuenta Corriente / Abono", true, Map.of()
                )));

        SaleItem line = new SaleItem(
                5004L, 900L, 1001L, "Gaseosa 1.5L", null, false, 1,
                new BigDecimal("1.0000"), new BigDecimal("1500.0000"), BigDecimal.ZERO,
                new BigDecimal("1000.0000"), new BigDecimal("1500.0000")
        );
        Sale originalSale = new Sale(
                900L, 1L, 105L, 1L, null, null, new BigDecimal("1500.0000"),
                Sale.SaleStatus.CONFIRMADA, Instant.now(), List.of(line),
                List.of(new SalePayment(1L, 900L, 12L, "EFECTIVO", "Efectivo", new BigDecimal("1500.0000")))
        );

        when(saleRepository.findByIdAndCompanyId(900L, 1L)).thenReturn(Optional.of(originalSale));
        when(saleReturnRepository.sumReturnedQuantitiesByVentaId(900L)).thenReturn(Map.of());
        when(saleReturnRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(saleRepository.updateStatus(eq(900L), any())).thenAnswer(inv ->
                new Sale(900L, 1L, 105L, 1L, null, null, originalSale.total(),
                        inv.getArgument(1), originalSale.fecha(), originalSale.items(), originalSale.pagos())
        );

        var res = saleService.registerReturn(900L, new ReturnSaleUseCase.RegisterReturnCommand(
                91L, 16L, true, "Acreditar a cliente habitual",
                List.of(new ReturnSaleUseCase.ReturnItemInput(5004L, BigDecimal.ONE, new BigDecimal("1500.00"))),
                77L
        ));

        assertThat(res.updatedSale().estado()).isEqualTo(Sale.SaleStatus.ANULADA);
        verify(customerCreditPort).validateCustomerBelongsToCompany(1L, 77L);
        verify(customerCreditPort).registerRefundCreditNote(
                eq(1L), eq(77L), eq(900L), eq(1L), argThat(m -> m.compareTo(new BigDecimal("1500.00")) == 0)
        );
        verify(posInventoryPort).restoreStockAtomically(eq(1001L), eq(1L), argThat(q -> q.compareTo(BigDecimal.ONE) == 0));
    }

    @Test
    void registerReturn_toAbonoWithoutSaleClient_andWithoutClienteId_returns400() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));
        when(configLookupPort.findDetailSummaryById(91L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        91L, "MOTIVO_DEVOLUCION", "CAMBIO", "Cambio", true, Map.of()
                )));
        when(configLookupPort.findDetailSummaryById(16L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        16L, "METODOS_PAGO", "ABONO", "Cuenta Corriente / Abono", true, Map.of()
                )));

        SaleItem line = new SaleItem(
                5004L, 900L, 1001L, "Gaseosa 1.5L", null, false, 1,
                new BigDecimal("1.0000"), new BigDecimal("1500.0000"), BigDecimal.ZERO,
                new BigDecimal("1000.0000"), new BigDecimal("1500.0000")
        );
        Sale originalSale = new Sale(
                900L, 1L, 105L, 1L, null, null, new BigDecimal("1500.0000"),
                Sale.SaleStatus.CONFIRMADA, Instant.now(), List.of(line),
                List.of(new SalePayment(1L, 900L, 12L, "EFECTIVO", "Efectivo", new BigDecimal("1500.0000")))
        );
        when(saleRepository.findByIdAndCompanyId(900L, 1L)).thenReturn(Optional.of(originalSale));

        SaleValidationException[] thrown = new SaleValidationException[1];
        assertThatThrownBy(() -> saleService.registerReturn(900L, new ReturnSaleUseCase.RegisterReturnCommand(
                91L, 16L, true, "Sin cliente",
                List.of(new ReturnSaleUseCase.ReturnItemInput(5004L, BigDecimal.ONE, new BigDecimal("1500.00"))),
                null
        )))
                .isInstanceOfSatisfying(SaleValidationException.class, ex -> thrown[0] = ex)
                .hasMessageContaining("Debe seleccionar un cliente para acreditar en cuenta corriente");

        var httpResponse = new GlobalExceptionHandler().handleSaleValidation(thrown[0]);
        assertThat(httpResponse.getStatusCode().value()).isEqualTo(400);
        verify(saleReturnRepository, never()).save(any());
        verify(customerCreditPort, never()).registerRefundCreditNote(any(), any(), any(), any(), any());
    }

    @Test
    void registerReturn_toAbonoWithClienteIdFromAnotherCompany_returns404() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(activeShiftPort.requireOpenShift(1L, 1L))
                .thenReturn(new ActiveShiftPort.ActiveShiftInfo(105L, 1L, 1L, 21L, Instant.now()));
        when(configLookupPort.findDetailSummaryById(91L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        91L, "MOTIVO_DEVOLUCION", "CAMBIO", "Cambio", true, Map.of()
                )));
        when(configLookupPort.findDetailSummaryById(16L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        16L, "METODOS_PAGO", "ABONO", "Cuenta Corriente / Abono", true, Map.of()
                )));

        SaleItem line = new SaleItem(
                5004L, 900L, 1001L, "Gaseosa 1.5L", null, false, 1,
                new BigDecimal("1.0000"), new BigDecimal("1500.0000"), BigDecimal.ZERO,
                new BigDecimal("1000.0000"), new BigDecimal("1500.0000")
        );
        Sale originalSale = new Sale(
                900L, 1L, 105L, 1L, null, null, new BigDecimal("1500.0000"),
                Sale.SaleStatus.CONFIRMADA, Instant.now(), List.of(line),
                List.of(new SalePayment(1L, 900L, 12L, "EFECTIVO", "Efectivo", new BigDecimal("1500.0000")))
        );
        when(saleRepository.findByIdAndCompanyId(900L, 1L)).thenReturn(Optional.of(originalSale));
        doThrow(new ResourceNotFoundException("FIA_CLIENT_NOT_FOUND", "Cliente no encontrado: 999"))
                .when(customerCreditPort).validateCustomerBelongsToCompany(1L, 999L);

        ResourceNotFoundException[] thrown = new ResourceNotFoundException[1];
        assertThatThrownBy(() -> saleService.registerReturn(900L, new ReturnSaleUseCase.RegisterReturnCommand(
                91L, 16L, true, "Cliente otro kiosco",
                List.of(new ReturnSaleUseCase.ReturnItemInput(5004L, BigDecimal.ONE, new BigDecimal("1500.00"))),
                999L
        )))
                .isInstanceOfSatisfying(ResourceNotFoundException.class, ex -> thrown[0] = ex);

        var httpResponse = new GlobalExceptionHandler().handleNotFound(thrown[0]);
        assertThat(httpResponse.getStatusCode().value()).isEqualTo(404);
        verify(posInventoryPort, never()).restoreStockAtomically(anyLong(), anyLong(), any());
        verify(saleReturnRepository, never()).save(any());
        verify(customerCreditPort, never()).registerRefundCreditNote(any(), any(), any(), any(), any());
    }

    @Test
    void listQuickSales_returnsPaymentMethodsOfOriginalSale() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        List<QuickSalePending.PaymentMethodSummary> mediosPago = List.of(
                new QuickSalePending.PaymentMethodSummary("EFECTIVO", "Efectivo", new BigDecimal("2000.0000")),
                new QuickSalePending.PaymentMethodSummary("TRANSFERENCIA", "Transferencia", new BigDecimal("1500.0000"))
        );
        QuickSalePending pending = new QuickSalePending(
                40L, 501L, 901L, 1L, Instant.now(), "Varios F10",
                new BigDecimal("3500.0000"), new BigDecimal("3500.0000"),
                QuickSalePending.QuickSaleStatus.EN_ESPERA, null, null, List.of(), mediosPago
        );
        when(quickSaleRepository.findByCompanyAndOptionalStatus(1L, "EN_ESPERA"))
                .thenReturn(List.of(pending));

        List<QuickSalePending> result = saleService.listQuickSales("EN_ESPERA");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).mediosPago()).hasSize(2);
        assertThat(result.get(0).mediosPago().get(0).codigo()).isEqualTo("EFECTIVO");
        assertThat(result.get(0).mediosPago().get(0).metodo()).isEqualTo("Efectivo");
        assertThat(result.get(0).mediosPago().get(0).monto()).isEqualByComparingTo("2000.0000");
        assertThat(result.get(0).mediosPago().get(1).codigo()).isEqualTo("TRANSFERENCIA");
        assertThat(result.get(0).mediosPago().get(1).metodo()).isEqualTo("Transferencia");
        assertThat(result.get(0).mediosPago().get(1).monto()).isEqualByComparingTo("1500.0000");
    }
}
