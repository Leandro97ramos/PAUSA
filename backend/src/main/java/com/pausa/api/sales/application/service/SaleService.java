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
import com.pausa.api.sales.domain.port.in.SalesQueryUseCase;
import com.pausa.api.sales.domain.port.out.QuickSaleRepositoryPort;
import com.pausa.api.sales.domain.port.out.SaleRepositoryPort;
import com.pausa.api.sales.domain.port.out.SaleReturnRepositoryPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import com.pausa.api.shifts.domain.port.out.ActiveShiftPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class SaleService implements
        ProcessSaleUseCase,
        SalesQueryUseCase,
        ReconcileQuickSaleUseCase,
        ReturnSaleUseCase {

    private static final String HEADER_METODOS_PAGO = "METODOS_PAGO";
    private static final String HEADER_MOTIVO_DEVOLUCION = "MOTIVO_DEVOLUCION";
    private static final Set<String> ALLOWED_REFUND_METHOD_CODES = Set.of("EFECTIVO", "TRANSFERENCIA", "FIADO", "ABONO");

    private final SaleRepositoryPort saleRepository;
    private final QuickSaleRepositoryPort quickSaleRepository;
    private final SaleReturnRepositoryPort saleReturnRepository;
    private final PosInventoryPort posInventoryPort;
    private final ActiveShiftPort activeShiftPort;
    private final ConfigValidationPort configValidationPort;
    private final ConfigLookupPort configLookupPort;
    private final CustomerCreditPort customerCreditPort;
    private final CurrentUserPort currentUserPort;

    public SaleService(
            SaleRepositoryPort saleRepository,
            QuickSaleRepositoryPort quickSaleRepository,
            SaleReturnRepositoryPort saleReturnRepository,
            PosInventoryPort posInventoryPort,
            ActiveShiftPort activeShiftPort,
            ConfigValidationPort configValidationPort,
            ConfigLookupPort configLookupPort,
            CustomerCreditPort customerCreditPort,
            CurrentUserPort currentUserPort
    ) {
        this.saleRepository = saleRepository;
        this.quickSaleRepository = quickSaleRepository;
        this.saleReturnRepository = saleReturnRepository;
        this.posInventoryPort = posInventoryPort;
        this.activeShiftPort = activeShiftPort;
        this.configValidationPort = configValidationPort;
        this.configLookupPort = configLookupPort;
        this.customerCreditPort = customerCreditPort;
        this.currentUserPort = currentUserPort;
    }

    @Override
    @Transactional
    public SaleConfirmationResult processSale(ProcessSaleCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        // RN-TUR-01: Turno ABIERTO obligatorio (403 si no existe)
        var activeShift = activeShiftPort.requireOpenShift(companyId, userId);

        if (command.items() == null || command.items().isEmpty()) {
            throw new SaleValidationException("POS_EMPTY_CART", "La venta debe contener al menos un ítem");
        }

        int defaultLista = (command.nroListaDefault() >= 1 && command.nroListaDefault() <= 5)
                ? command.nroListaDefault()
                : 1;

        List<SaleItem> preparedItems = new ArrayList<>();
        BigDecimal calculatedTotal = BigDecimal.ZERO;

        for (SaleItemInput input : command.items()) {
            if (!input.esRapido() && (input.cantidad() == null || input.cantidad().compareTo(BigDecimal.ZERO) <= 0)) {
                throw new SaleValidationException("POS_INVALID_QUANTITY", "La cantidad debe ser mayor a cero");
            }
            if (input.precioUnitario() == null || input.precioUnitario().compareTo(BigDecimal.ZERO) < 0) {
                throw new SaleValidationException("POS_INVALID_PRICE", "El precio unitario no puede ser negativo");
            }
            // Artículo Rápido (F10): se registra por monto único con cantidad fija = 1
            BigDecimal qty = input.esRapido()
                    ? BigDecimal.ONE.setScale(4, RoundingMode.HALF_UP)
                    : input.cantidad().setScale(4, RoundingMode.HALF_UP);
            BigDecimal unitPrice = input.precioUnitario().setScale(4, RoundingMode.HALF_UP);
            BigDecimal discount = input.descuento() != null
                    ? input.descuento().setScale(4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            if (discount.compareTo(BigDecimal.ZERO) < 0) {
                throw new SaleValidationException("POS_INVALID_DISCOUNT", "El descuento no puede ser negativo");
            }

            BigDecimal subtotal = qty.multiply(unitPrice).subtract(discount).setScale(4, RoundingMode.HALF_UP);
            if (subtotal.compareTo(BigDecimal.ZERO) <= 0) {
                throw new SaleValidationException("POS_INVALID_SUBTOTAL", "El subtotal de cada línea debe ser mayor a cero");
            }

            int nroLista = (input.nroLista() != null && input.nroLista() >= 1 && input.nroLista() <= 5)
                    ? input.nroLista()
                    : defaultLista;

            if (input.esRapido()) {
                if (input.descripcionManual() == null || input.descripcionManual().isBlank()) {
                    throw new SaleValidationException(
                            "POS_QUICK_DESC_REQUIRED",
                            "Los artículos rápidos (F10) requieren una descripción manual"
                    );
                }
                preparedItems.add(new SaleItem(
                        null,
                        null,
                        null,
                        null,
                        input.descripcionManual().trim(),
                        true,
                        nroLista,
                        qty,
                        unitPrice,
                        discount,
                        BigDecimal.ZERO,
                        subtotal
                ));
            } else {
                if (input.productoId() == null) {
                    throw new SaleValidationException("POS_PRODUCT_REQUIRED", "Falta producto_id en ítem catalogado");
                }
                var snapshot = posInventoryPort.requireProductSnapshot(input.productoId(), companyId);
                if (!snapshot.visible()) {
                    throw new SaleValidationException(
                            "POS_PRODUCT_INACTIVE",
                            "El producto '" + snapshot.nombre() + "' se encuentra desactivado"
                    );
                }
                // RN-POS-02: Snapshot inmutable O(1) de costo_unitario_historico
                preparedItems.add(new SaleItem(
                        null,
                        null,
                        snapshot.productId(),
                        snapshot.nombre(),
                        null,
                        false,
                        nroLista,
                        qty,
                        unitPrice,
                        discount,
                        snapshot.precioCosto().setScale(4, RoundingMode.HALF_UP),
                        subtotal
                ));
            }

            calculatedTotal = calculatedTotal.add(subtotal).setScale(4, RoundingMode.HALF_UP);
        }

        // Validar medios de pago en catálogo METODOS_PAGO (RN-CFG-03)
        List<PaymentAllocationCalculator.PaymentAttempt> attempts = new ArrayList<>();
        if (command.pagos() != null) {
            for (SalePaymentInput p : command.pagos()) {
                configValidationPort.validateDetailBelongsToHeader(
                        p.metodoPagoConfigId(), HEADER_METODOS_PAGO, companyId
                );
                var detail = configLookupPort.findDetailSummaryById(p.metodoPagoConfigId())
                        .orElseThrow(() -> new SaleValidationException(
                                "POS_PAYMENT_METHOD_NOT_FOUND",
                                "Método de pago no encontrado: " + p.metodoPagoConfigId()
                        ));
                attempts.add(new PaymentAllocationCalculator.PaymentAttempt(
                        detail.id(),
                        detail.code(),
                        detail.name(),
                        p.monto()
                ));
            }
        }

        // RN-POS-03: Imputación exacta de pagos combinados y cálculo de vuelto solo sobre efectivo
        var allocation = PaymentAllocationCalculator.allocate(calculatedTotal, attempts);

        // RN-POS-04: Venta Fiada exige cliente_id
        if (allocation.montoFiado().compareTo(BigDecimal.ZERO) > 0 && command.clienteId() == null) {
            throw new SaleValidationException(
                    "POS_FIADO_REQUIRES_CLIENT",
                    "Las ventas con pago en Cuenta Corriente (Fiado) requieren seleccionar un cliente (RN-POS-04)"
            );
        }

        // Aislamiento multi-kiosco: validar pertenencia del cliente en ventas NO fiadas (las fiadas lo validan en validateAndRegisterCharge)
        if (command.clienteId() != null && allocation.montoFiado().compareTo(BigDecimal.ZERO) == 0) {
            customerCreditPort.validateCustomerBelongsToCompany(companyId, command.clienteId());
        }

        Instant now = Instant.now();
        Sale savedSale = saleRepository.save(new Sale(
                null,
                companyId,
                activeShift.turnoId(),
                userId,
                command.clienteId(),
                command.nroComprobante(),
                calculatedTotal,
                Sale.SaleStatus.CONFIRMADA,
                now,
                preparedItems,
                allocation.netPayments()
        ));

        if (allocation.montoFiado().compareTo(BigDecimal.ZERO) > 0) {
            customerCreditPort.validateAndRegisterCharge(
                    companyId,
                    command.clienteId(),
                    savedSale.id(),
                    userId,
                    allocation.montoFiado()
            );
        }

        // RN-POS-01 y RN-POS-05: Descuento atómico sin bloqueo + alta de ventas rápidas pendientes
        List<String> stockAlerts = new ArrayList<>();
        for (SaleItem savedItem : savedSale.items()) {
            if (savedItem.esRapido()) {
                quickSaleRepository.createPending(savedItem.id(), savedItem.subtotal());
            } else {
                var deduction = posInventoryPort.deductStockAtomically(
                        savedItem.productoId(),
                        companyId,
                        savedItem.cantidad()
                );
                if (deduction.alertaAuditoria() && deduction.mensajeAlerta() != null) {
                    stockAlerts.add(deduction.mensajeAlerta());
                }
            }
        }

        return new SaleConfirmationResult(savedSale, allocation.vuelto(), stockAlerts);
    }

    @Override
    public PagedSales listSales(SaleSearchFilter filter, int page, int size) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        Long turnoFilter = null;
        Long jornadaFilter = null;
        if (filter.turnoId() != null) {
            turnoFilter = filter.turnoId();
        } else if (filter.jornadaId() != null) {
            jornadaFilter = filter.jornadaId();
        } else if (Boolean.TRUE.equals(filter.soloTurnoActual())) {
            turnoFilter = activeShiftPort.findOpenShift(companyId, userId)
                    .map(ActiveShiftPort.ActiveShiftInfo::turnoId)
                    .orElse(-1L);
        }

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return saleRepository.search(
                new SaleRepositoryPort.SaleQueryCriteria(
                        companyId,
                        turnoFilter,
                        jornadaFilter,
                        filter.empleadoId(),
                        filter.metodoPagoId(),
                        filter.estado(),
                        filter.q(),
                        filter.conDevolucion(),
                        filter.conF10(),
                        filter.desde(),
                        filter.hasta()
                ),
                safePage,
                safeSize
        );
    }

    @Override
    public SaleFullDetail getSaleDetail(Long saleId) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Sale sale = saleRepository.findByIdAndCompanyId(saleId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "POS_SALE_NOT_FOUND",
                        "Venta no encontrada: " + saleId
                ));
        List<SaleReturn> returns = saleReturnRepository.findByVentaIdOrderByFechaDesc(sale.id());
        Map<Long, BigDecimal> returnedQtyMap = saleReturnRepository.sumReturnedQuantitiesByVentaId(sale.id());
        return new SaleFullDetail(sale, returns, returnedQtyMap);
    }

    @Override
    public List<QuickSalePending> listQuickSales(String estado) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        String normalizedEstado = (estado == null || estado.isBlank() || "TODOS".equalsIgnoreCase(estado))
                ? null
                : estado.trim().toUpperCase();
        return quickSaleRepository.findByCompanyAndOptionalStatus(companyId, normalizedEstado);
    }

    @Override
    @Transactional
    public ReconcileResult reconcile(Long quickSaleId, ReconcileCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        QuickSalePending existing = quickSaleRepository.findQuickSaleByIdAndCompanyId(quickSaleId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "POS_QUICK_SALE_NOT_FOUND",
                        "Venta rápida pendiente no encontrada: " + quickSaleId
                ));

        if (existing.estado() != QuickSalePending.QuickSaleStatus.EN_ESPERA) {
            throw new ConflictException(
                    "POS_QUICK_SALE_ALREADY_CLOSED",
                    "La venta rápida ya fue cerrada en estado " + existing.estado()
            );
        }

        Instant now = Instant.now();

        if (command.accion() == ReconcileAction.VENTA_SUELTA) {
            QuickSalePending closedLoose = quickSaleRepository.saveReconciliation(new QuickSalePending(
                    existing.id(),
                    existing.detalleVentaId(),
                    existing.ventaId(),
                    existing.companyId(),
                    existing.fechaVenta(),
                    existing.descripcionManual(),
                    existing.montoOriginal(),
                    BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP),
                    QuickSalePending.QuickSaleStatus.VENTA_SUELTA,
                    userId,
                    now,
                    existing.imputaciones(),
                    existing.mediosPago()
            ));
            return new ReconcileResult(closedLoose, List.of());
        }

        if (command.imputaciones() == null || command.imputaciones().isEmpty()) {
            throw new SaleValidationException(
                    "POS_IMPUTATIONS_REQUIRED",
                    "Debe informar al menos un producto para conciliar la venta rápida"
            );
        }

        BigDecimal totalImputado = BigDecimal.ZERO;
        List<QuickSaleImputation> newImputations = new ArrayList<>(
                existing.imputaciones() != null ? existing.imputaciones() : List.of()
        );
        List<String> stockAlerts = new ArrayList<>();

        for (ImputationInput imp : command.imputaciones()) {
            if (imp.productoId() == null
                    || imp.cantidad() == null || imp.cantidad().compareTo(BigDecimal.ZERO) <= 0
                    || imp.montoImputado() == null || imp.montoImputado().compareTo(BigDecimal.ZERO) <= 0) {
                throw new SaleValidationException(
                        "POS_INVALID_IMPUTATION",
                        "Cada imputación requiere producto, cantidad > 0 y monto > 0"
                );
            }
            BigDecimal qty = imp.cantidad().setScale(4, RoundingMode.HALF_UP);
            BigDecimal monto = imp.montoImputado().setScale(4, RoundingMode.HALF_UP);
            totalImputado = totalImputado.add(monto).setScale(4, RoundingMode.HALF_UP);

            var snapshot = posInventoryPort.requireProductSnapshot(imp.productoId(), companyId);

            // RN-POS-01: Descuento atómico sin bloqueo
            var deduction = posInventoryPort.deductStockAtomically(snapshot.productId(), companyId, qty);
            if (deduction.alertaAuditoria() && deduction.mensajeAlerta() != null) {
                stockAlerts.add(deduction.mensajeAlerta());
            }

            // RN-POS-02: Snapshot de costo histórico en la imputación
            newImputations.add(new QuickSaleImputation(
                    null,
                    existing.id(),
                    snapshot.productId(),
                    snapshot.nombre(),
                    qty,
                    monto,
                    snapshot.precioCosto().setScale(4, RoundingMode.HALF_UP),
                    now
            ));
        }

        if (totalImputado.compareTo(existing.saldoPendiente()) > 0) {
            throw new SaleValidationException(
                    "POS_IMPUTATION_EXCEEDS_BALANCE",
                    "La suma imputada ($" + totalImputado.setScale(2, RoundingMode.HALF_UP)
                            + ") supera el saldo pendiente ($"
                            + existing.saldoPendiente().setScale(2, RoundingMode.HALF_UP) + ")"
            );
        }

        BigDecimal newBalance = existing.saldoPendiente().subtract(totalImputado).setScale(4, RoundingMode.HALF_UP);
        QuickSalePending.QuickSaleStatus targetStatus = newBalance.compareTo(BigDecimal.ZERO) == 0
                ? QuickSalePending.QuickSaleStatus.CONCILIADA
                : QuickSalePending.QuickSaleStatus.EN_ESPERA;

        QuickSalePending saved = quickSaleRepository.saveReconciliation(new QuickSalePending(
                existing.id(),
                existing.detalleVentaId(),
                existing.ventaId(),
                existing.companyId(),
                existing.fechaVenta(),
                existing.descripcionManual(),
                existing.montoOriginal(),
                newBalance,
                targetStatus,
                targetStatus == QuickSalePending.QuickSaleStatus.CONCILIADA ? userId : existing.conciliadoPorUserId(),
                targetStatus == QuickSalePending.QuickSaleStatus.CONCILIADA ? now : existing.conciliadoAt(),
                newImputations,
                existing.mediosPago()
        ));

        return new ReconcileResult(saved, stockAlerts);
    }

    @Override
    @Transactional
    public ReturnSaleResult registerReturn(Long saleId, RegisterReturnCommand command) {
        Long companyId = currentUserPort.getCurrentCompanyId();
        Long userId = currentUserPort.getCurrentUserId();

        // RN-TUR-01: Turno ABIERTO obligatorio
        var activeShift = activeShiftPort.requireOpenShift(companyId, userId);

        // RN-POS-06 & RN-CFG-03: Validar motivo obligatorio y medio de reintegro flexible (sin PIN)
        configValidationPort.validateDetailBelongsToHeader(
                command.motivoDevolucionConfigId(), HEADER_MOTIVO_DEVOLUCION, companyId
        );
        configValidationPort.validateDetailBelongsToHeader(
                command.metodoReintegroConfigId(), HEADER_METODOS_PAGO, companyId
        );

        var motivoSummary = configLookupPort.findDetailSummaryById(command.motivoDevolucionConfigId())
                .orElseThrow(() -> new SaleValidationException("POS_RETURN_MOTIVE_NOT_FOUND", "Motivo no encontrado"));
        var metodoSummary = configLookupPort.findDetailSummaryById(command.metodoReintegroConfigId())
                .orElseThrow(() -> new SaleValidationException("POS_REFUND_METHOD_NOT_FOUND", "Medio de reintegro no encontrado"));

        if (!ALLOWED_REFUND_METHOD_CODES.contains(metodoSummary.code().toUpperCase())) {
            throw new SaleValidationException(
                    "POS_INVALID_REFUND_METHOD",
                    "El medio de reintegro debe ser EFECTIVO, TRANSFERENCIA o Cuenta Corriente (ABONO/FIADO)"
            );
        }

        Sale sale = saleRepository.findByIdAndCompanyId(saleId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "POS_SALE_NOT_FOUND",
                        "Venta no encontrada: " + saleId
                ));

        if (sale.estado() == Sale.SaleStatus.ANULADA) {
            throw new ConflictException("POS_SALE_ALREADY_CANCELLED", "La venta ya fue anulada/devuelta al 100%");
        }

        boolean isCreditAbono = "FIADO".equalsIgnoreCase(metodoSummary.code())
                || "ABONO".equalsIgnoreCase(metodoSummary.code());
        Long targetClienteId = null;
        if (isCreditAbono) {
            targetClienteId = command.clienteId() != null ? command.clienteId() : sale.clienteId();
            if (targetClienteId == null) {
                throw new SaleValidationException(
                        "POS_REFUND_ABONO_REQUIRES_CLIENT",
                        "Debe seleccionar un cliente para acreditar en cuenta corriente"
                );
            }
            customerCreditPort.validateCustomerBelongsToCompany(companyId, targetClienteId);
        }

        if (command.itemsDevueltos() == null || command.itemsDevueltos().isEmpty()) {
            throw new SaleValidationException(
                    "POS_RETURN_ITEMS_REQUIRED",
                    "Debe seleccionar al menos un ítem a devolver"
            );
        }

        Map<Long, SaleItem> itemsById = sale.items().stream()
                .collect(Collectors.toMap(SaleItem::id, Function.identity()));
        Map<Long, BigDecimal> returnedSoFar = new HashMap<>(
                saleReturnRepository.sumReturnedQuantitiesByVentaId(sale.id())
        );

        List<SaleReturnItem> returnItems = new ArrayList<>();
        BigDecimal totalRefundAmount = BigDecimal.ZERO;

        for (ReturnItemInput retInput : command.itemsDevueltos()) {
            SaleItem originalLine = itemsById.get(retInput.detalleVentaId());
            if (originalLine == null) {
                throw new SaleValidationException(
                        "POS_RETURN_LINE_NOT_FOUND",
                        "La línea " + retInput.detalleVentaId() + " no pertenece a la venta #" + sale.id()
                );
            }
            if (retInput.cantidad() == null || retInput.cantidad().compareTo(BigDecimal.ZERO) <= 0
                    || retInput.montoReintegro() == null || retInput.montoReintegro().compareTo(BigDecimal.ZERO) <= 0) {
                throw new SaleValidationException(
                        "POS_INVALID_RETURN_AMOUNT",
                        "Cantidad y monto de reintegro deben ser mayores a cero"
                );
            }

            BigDecimal qtyToReturn = retInput.cantidad().setScale(4, RoundingMode.HALF_UP);
            BigDecimal prevReturned = returnedSoFar.getOrDefault(originalLine.id(), BigDecimal.ZERO);
            BigDecimal cumulativeReturned = prevReturned.add(qtyToReturn);

            if (cumulativeReturned.compareTo(originalLine.cantidad()) > 0) {
                throw new SaleValidationException(
                        "POS_RETURN_EXCEEDS_SOLD_QTY",
                        "La cantidad a devolver supera las unidades disponibles de la línea #" + originalLine.id()
                );
            }

            BigDecimal refundLineAmount = retInput.montoReintegro().setScale(4, RoundingMode.HALF_UP);
            if (refundLineAmount.compareTo(originalLine.subtotal()) > 0) {
                throw new SaleValidationException(
                        "POS_RETURN_EXCEEDS_LINE_SUBTOTAL",
                        "El monto a reintegrar supera el subtotal original de la línea"
                );
            }

            returnedSoFar.put(originalLine.id(), cumulativeReturned);
            totalRefundAmount = totalRefundAmount.add(refundLineAmount).setScale(4, RoundingMode.HALF_UP);

            returnItems.add(new SaleReturnItem(
                    null,
                    null,
                    originalLine.id(),
                    originalLine.productoId(),
                    qtyToReturn,
                    refundLineAmount
            ));

            // RN-POS-06: Solo sumar stock si reintegro_stock == true
            if (command.reintegrarStock() && originalLine.productoId() != null) {
                posInventoryPort.restoreStockAtomically(originalLine.productoId(), companyId, qtyToReturn);
            }
        }

        SaleReturn savedReturn = saleReturnRepository.save(new SaleReturn(
                null,
                sale.id(),
                activeShift.turnoId(),
                userId,
                motivoSummary.id(),
                motivoSummary.name(),
                metodoSummary.id(),
                metodoSummary.code(),
                metodoSummary.name(),
                command.reintegrarStock(),
                totalRefundAmount,
                command.observaciones(),
                Instant.now(),
                returnItems
        ));

        if (isCreditAbono) {
            customerCreditPort.registerRefundCreditNote(
                    companyId, targetClienteId, sale.id(), userId, totalRefundAmount
            );
        }

        // RN-POS-06: Actualizar ventas.estado a ANULADA (100% devuelto) o DEVUELTA_PARCIAL
        boolean fullyReturned = sale.items().stream().allMatch(line -> {
            BigDecimal returned = returnedSoFar.getOrDefault(line.id(), BigDecimal.ZERO);
            return returned.compareTo(line.cantidad()) >= 0;
        });

        Sale.SaleStatus targetStatus = fullyReturned
                ? Sale.SaleStatus.ANULADA
                : Sale.SaleStatus.DEVUELTA_PARCIAL;
        Sale updatedSale = saleRepository.updateStatus(sale.id(), targetStatus);

        return new ReturnSaleResult(updatedSale, savedReturn);
    }
}
