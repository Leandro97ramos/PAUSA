package com.pausa.api.inventory.application.service;

import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.config.domain.port.out.ConfigValidationPort;
import com.pausa.api.contacts.domain.port.out.SupplierValidationPort;
import com.pausa.api.inventory.domain.model.*;
import com.pausa.api.inventory.domain.port.in.BulkPriceUpdateUseCase;
import com.pausa.api.inventory.domain.port.in.ManageProductUseCase;
import com.pausa.api.inventory.domain.port.in.RestockProductsUseCase;
import com.pausa.api.inventory.domain.port.out.ElementRepositoryPort;
import com.pausa.api.inventory.domain.port.out.PriceHistoryRepositoryPort;
import com.pausa.api.inventory.domain.port.out.ProductRepositoryPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private ElementRepositoryPort elementRepository;
    @Mock
    private ProductRepositoryPort productRepository;
    @Mock
    private PriceHistoryRepositoryPort priceHistoryRepository;
    @Mock
    private ConfigValidationPort configValidationPort;
    @Mock
    private ConfigLookupPort configLookupPort;
    @Mock
    private SupplierValidationPort supplierValidationPort;
    @Mock
    private CurrentUserPort currentUserPort;

    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(
                elementRepository,
                productRepository,
                priceHistoryRepository,
                configValidationPort,
                configLookupPort,
                supplierValidationPort,
                currentUserPort
        );
    }

    @Test
    void shouldEnforce_RN_INV_02_rejectDuplicateBarcodeInSameCompany() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);

        Element existingElem = new Element(10L, "7791234567890", "7Up 1.5L", null, 5L, 2L, 8L, null, Instant.now());
        when(elementRepository.findByCodigoBarras("7791234567890")).thenReturn(Optional.of(existingElem));
        when(productRepository.existsByElementoIdAndCompanyId(10L, 1L)).thenReturn(true);

        var cmd = new ManageProductUseCase.CreateProductCommand(
                new ManageProductUseCase.IdentityInput("7791234567890", "7Up 1.5L", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("1000.00"), 11L, RoundingRule.none(),
                        List.of(new ManageProductUseCase.PriceListInput(1, new BigDecimal("50.00"), null))
                ),
                new ManageProductUseCase.LogisticsInput(BigDecimal.TEN, BigDecimal.ONE, BigDecimal.TEN, "Heladera", null)
        );

        assertThatThrownBy(() -> service.create(cmd))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("7791234567890");
    }

    @Test
    void shouldEnforce_RN_INV_04_throwOptimisticLockingOnVersionMismatch() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);

        Product existing = sampleProduct(100L, 3L, new BigDecimal("1000.00"), new BigDecimal("5.00"));
        when(productRepository.findByIdAndCompanyId(100L, 1L)).thenReturn(Optional.of(existing));

        var updateCmd = new ManageProductUseCase.UpdateProductCommand(
                2L, // stale version
                new ManageProductUseCase.IdentityInput("7790001", "Coca 500ml", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("1100.00"), 11L, RoundingRule.none(),
                        List.of(new ManageProductUseCase.PriceListInput(1, new BigDecimal("50.00"), null))
                ),
                null,
                "EDICION_MANUAL"
        );

        assertThatThrownBy(() -> service.update(100L, updateCmd))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void shouldEnforce_RN_INV_03_recordPriceHistoryWhenCostChanges() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(7L);

        Product existing = sampleProduct(100L, 1L, new BigDecimal("1000.00"), new BigDecimal("10.00"));
        when(productRepository.findByIdAndCompanyId(100L, 1L)).thenReturn(Optional.of(existing));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var updateCmd = new ManageProductUseCase.UpdateProductCommand(
                1L,
                new ManageProductUseCase.IdentityInput("7790001", "Coca 500ml", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("1200.00"), 11L, RoundingRule.none(),
                        List.of(new ManageProductUseCase.PriceListInput(1, new BigDecimal("50.00"), null))
                ),
                null,
                "SUBA_PROVEEDOR"
        );

        Product updated = service.update(100L, updateCmd);
        assertThat(updated.getPrecioLista1()).isEqualByComparingTo("1800.00");

        ArgumentCaptor<PriceHistoryEntry> historyCaptor = ArgumentCaptor.forClass(PriceHistoryEntry.class);
        verify(priceHistoryRepository).save(historyCaptor.capture());

        PriceHistoryEntry entry = historyCaptor.getValue();
        assertThat(entry.userId()).isEqualTo(7L);
        assertThat(entry.precioCostoAnterior()).isEqualByComparingTo("1000.00");
        assertThat(entry.precioCostoNuevo()).isEqualByComparingTo("1200.00");
        assertThat(entry.precioLista1Anterior()).isEqualByComparingTo("1500.00");
        assertThat(entry.precioLista1Nuevo()).isEqualByComparingTo("1800.00");
        assertThat(entry.motivo()).isEqualTo("SUBA_PROVEEDOR");
    }

    @Test
    void shouldEnforce_RN_INV_05_flagCriticalStock() {
        Product critical = sampleProduct(1L, 0L, new BigDecimal("500.00"), new BigDecimal("5.00"));
        Product zero = sampleProduct(3L, 0L, new BigDecimal("500.00"), BigDecimal.ZERO);
        Product negative = sampleProduct(4L, 0L, new BigDecimal("500.00"), new BigDecimal("-2.00"));
        Product ok = sampleProduct(2L, 0L, new BigDecimal("500.00"), new BigDecimal("6.00"));

        assertThat(critical.isStockCritico()).isTrue();
        assertThat(zero.isStockCritico()).isTrue();
        assertThat(negative.isStockCritico()).isTrue();
        assertThat(ok.isStockCritico()).isFalse();
    }

    @Test
    void shouldApplyBulkPercentageWithRoundingAndHistory() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);

        Product p = sampleProduct(100L, 1L, new BigDecimal("1000.00"), new BigDecimal("10.00"));
        when(productRepository.findForBulkUpdate(1L, 2L, null, null)).thenReturn(List.of(p));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // +12.3% sobre 1000 = 1123.00; Lista 1 (50%) = 1684.50 -> redondeado ARRIBA a DECENA = 1690.00
        var cmd = new BulkPriceUpdateUseCase.BulkPriceUpdateCommand(
                new BigDecimal("12.30"),
                2L,
                null,
                null,
                new RoundingRule(RoundingRule.RoundingDirection.ARRIBA, RoundingRule.RoundingUnit.DECENA),
                "INFLACION_DICIEMBRE"
        );

        var result = service.applyBulkPercentage(cmd);

        assertThat(result.productosActualizados()).isEqualTo(1);
        ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(productCaptor.capture());
        assertThat(productCaptor.getValue().precioCosto()).isEqualByComparingTo("1123.00");
        assertThat(productCaptor.getValue().getPrecioLista1()).isEqualByComparingTo("1690.00");
        verify(priceHistoryRepository, times(1)).save(any());
    }

    @Test
    void shouldComputeInverseMarginWhenFinalPriceProvidedWithoutMargin() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);

        Product existing = sampleProduct(100L, 1L, new BigDecimal("1000.00"), new BigDecimal("10.00"));
        when(productRepository.findByIdAndCompanyId(100L, 1L)).thenReturn(Optional.of(existing));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var updateCmd = new ManageProductUseCase.UpdateProductCommand(
                1L,
                new ManageProductUseCase.IdentityInput("7790001", "Coca 500ml", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("1000.00"),
                        11L,
                        new RoundingRule(RoundingRule.RoundingDirection.ARRIBA, RoundingRule.RoundingUnit.DECENA),
                        List.of(new ManageProductUseCase.PriceListInput(1, null, new BigDecimal("1455.00")))
                ),
                null,
                "EDICION_PRECIO_FINAL"
        );

        Product updated = service.update(100L, updateCmd);
        assertThat(updated.getPrecioLista1()).isEqualByComparingTo("1455.00");
        assertThat(updated.listasPrecios().get(0).margenUtilidad()).isEqualByComparingTo("45.5000");
    }

    @Test
    void shouldResolveCustomRoundingCodeFromConfigLookupPort() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(configLookupPort.findDetailByHeaderAndCode("UNIDADES_REDONDEO", "ARRIBA_50", 1L))
                .thenReturn(Optional.of(new ConfigLookupPort.ConfigDetailSummary(
                        88L, "UNIDADES_REDONDEO", "ARRIBA_50", "Arriba $50", true,
                        Map.of("direccion", "ARRIBA", "multiplo", 50)
                )));

        Product existing = sampleProduct(100L, 1L, new BigDecimal("1000.00"), new BigDecimal("10.00"));
        when(productRepository.findByIdAndCompanyId(100L, 1L)).thenReturn(Optional.of(existing));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1000 * 1.234 = 1234 -> ARRIBA múltiplo 50 = 1250.00
        var updateCmd = new ManageProductUseCase.UpdateProductCommand(
                1L,
                new ManageProductUseCase.IdentityInput("7790001", "Coca 500ml", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("1000.00"),
                        11L,
                        RoundingRule.fromCode("ARRIBA_50"),
                        List.of(new ManageProductUseCase.PriceListInput(1, new BigDecimal("23.40"), null))
                ),
                null,
                "REDONDEO_CUSTOM"
        );

        Product updated = service.update(100L, updateCmd);
        assertThat(updated.getPrecioLista1()).isEqualByComparingTo("1250.00");
    }

    @Test
    void shouldReuseSharedElementAndSanitizePrivateBrandWhenOtherCompanyCreatesSameBarcode() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(2L);
        when(currentUserPort.getCurrentUserId()).thenReturn(2L);

        Element existingElem = new Element(10L, "7791234567890", "Galletitas", null, 99L, 2L, 8L, null, Instant.now());
        when(elementRepository.findByCodigoBarras("7791234567890")).thenReturn(Optional.of(existingElem));
        when(productRepository.existsByElementoIdAndCompanyId(10L, 2L)).thenReturn(false);
        when(configLookupPort.isOwnedByOtherCompany(99L, 2L)).thenReturn(true);
        when(configLookupPort.isGlobalDetail(5L)).thenReturn(true);
        when(configLookupPort.isOwnedByOtherCompany(2L, 2L)).thenReturn(false);
        when(configLookupPort.isOwnedByOtherCompany(8L, 2L)).thenReturn(false);
        when(elementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.save(any())).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            return new Product(201L, p.element(), p.companyId(), p.proveedorId(), p.ivaConfigId(),
                    p.precioCosto(), p.stockActual(), p.stockMinimo(), p.stockIdeal(), p.ubicacion(),
                    p.visible(), p.version(), p.precioActualizadoAt(), p.ultimaVentaAt(), p.updatedAt(), p.listasPrecios());
        });

        var cmd = new ManageProductUseCase.CreateProductCommand(
                new ManageProductUseCase.IdentityInput("7791234567890", "Galletitas", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("1500.00"), 11L, RoundingRule.none(),
                        List.of(new ManageProductUseCase.PriceListInput(1, new BigDecimal("40.00"), null))
                ),
                new ManageProductUseCase.LogisticsInput(new BigDecimal("5.00"), BigDecimal.ONE, BigDecimal.TEN, "Góndola", 77L)
        );

        Product created = service.create(cmd);
        assertThat(created.companyId()).isEqualTo(2L);
        assertThat(created.element().id()).isEqualTo(10L);
        assertThat(created.element().marcaConfigId()).isEqualTo(5L);
        verify(supplierValidationPort).validateSupplierBelongsToCompany(77L, 2L);
        verify(elementRepository).save(argThat(e -> e.id().equals(10L) && e.marcaConfigId().equals(5L)));
    }

    @Test
    void shouldNotSaveSharedElementWhenOnlyProductDataChangesAndShouldRejectMasterIdentityChanges() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);

        Product existing = sampleProduct(100L, 1L, new BigDecimal("1000.00"), new BigDecimal("10.00"));
        when(productRepository.findByIdAndCompanyId(100L, 1L)).thenReturn(Optional.of(existing));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1) Solo cambia costo/stock/proveedor -> NO toca elementos
        var priceOnlyCmd = new ManageProductUseCase.UpdateProductCommand(
                1L,
                new ManageProductUseCase.IdentityInput("7790001", "Coca 500ml", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("1300.00"), 11L, RoundingRule.none(),
                        List.of(new ManageProductUseCase.PriceListInput(1, new BigDecimal("50.00"), null))
                ),
                new ManageProductUseCase.LogisticsInput(new BigDecimal("25.00"), BigDecimal.ONE, BigDecimal.TEN, "Heladera", 55L),
                "CAMBIO_COSTO"
        );
        service.update(100L, priceOnlyCmd);
        verify(elementRepository, never()).save(any());
        verify(supplierValidationPort).validateSupplierBelongsToCompany(55L, 1L);

        // 2) Cambia nombre sobre elemento compartido -> 409 INV_SHARED_ELEMENT_IMMUTABLE
        when(productRepository.existsByElementoIdAndCompanyIdNot(10L, 1L)).thenReturn(true);
        var identityChangeCmd = new ManageProductUseCase.UpdateProductCommand(
                1L,
                new ManageProductUseCase.IdentityInput("7790001", "Coca Renombrada", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("1300.00"), 11L, RoundingRule.none(),
                        List.of(new ManageProductUseCase.PriceListInput(1, new BigDecimal("50.00"), null))
                ),
                null,
                "RENOMBRE"
        );
        assertThatThrownBy(() -> service.update(100L, identityChangeCmd))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("compartidos con otra sucursal");
        verify(elementRepository, never()).save(any());
    }

    @Test
    void shouldRestockMultipleItemsAtomicallyAndRecalculatePricesOnlyWhenCostChanges() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(7L);

        Product p1 = sampleProduct(101L, 1L, new BigDecimal("1000.00"), new BigDecimal("5.00"));
        Product p2 = sampleProduct(102L, 2L, new BigDecimal("500.00"), new BigDecimal("10.00"));
        Product p1AfterAtomicStock = new Product(
                p1.id(), p1.element(), p1.companyId(), p1.proveedorId(), p1.ivaConfigId(),
                p1.precioCosto(), new BigDecimal("17.0000"), p1.stockMinimo(), p1.stockIdeal(),
                p1.ubicacion(), p1.visible(), 2L, p1.precioActualizadoAt(), p1.ultimaVentaAt(),
                p1.updatedAt(), p1.listasPrecios()
        );

        when(productRepository.findByIdAndCompanyId(101L, 1L))
                .thenReturn(Optional.of(p1))
                .thenReturn(Optional.of(p1AfterAtomicStock));
        when(productRepository.findByIdAndCompanyId(102L, 1L)).thenReturn(Optional.of(p2));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var command = new RestockProductsUseCase.RestockCommand(
                55L,
                "Remito #1234",
                List.of(
                        // P1: cambia costo de 1000 -> 1200 con actualizarPrecios = true (margen 50% -> Lista 1 = 1800)
                        new RestockProductsUseCase.RestockItemInput(
                                101L, new BigDecimal("12"), new BigDecimal("1200.00"), true),
                        // P2: mismo costo (500.00) -> NO guarda producto ni inserta en historico_precios
                        new RestockProductsUseCase.RestockItemInput(
                                102L, new BigDecimal("6"), new BigDecimal("500.00"), true)
                )
        );

        var result = service.restock(command);

        assertThat(result.productosActualizados()).isEqualTo(2);
        assertThat(result.totalUnidadesIngresadas()).isEqualByComparingTo("18.0000");
        // 12 * 1200 + 6 * 500 = 14400 + 3000 = 17400
        assertThat(result.montoTotalEstimado()).isEqualByComparingTo("17400.0000");

        verify(supplierValidationPort).validateSupplierBelongsToCompany(55L, 1L);
        verify(productRepository).addStockAtomically(eq(101L), eq(1L), argThat(q -> q.compareTo(new BigDecimal("12")) == 0), any());
        verify(productRepository).addStockAtomically(eq(102L), eq(1L), argThat(q -> q.compareTo(new BigDecimal("6")) == 0), any());

        ArgumentCaptor<Product> savedCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository, times(1)).save(savedCaptor.capture());
        Product savedP1 = savedCaptor.getValue();
        assertThat(savedP1.id()).isEqualTo(101L);
        assertThat(savedP1.precioCosto()).isEqualByComparingTo("1200.00");
        assertThat(savedP1.stockActual()).isEqualByComparingTo("17.00");
        assertThat(savedP1.getPrecioLista1()).isEqualByComparingTo("1800.00");

        ArgumentCaptor<PriceHistoryEntry> historyCaptor = ArgumentCaptor.forClass(PriceHistoryEntry.class);
        verify(priceHistoryRepository, times(1)).save(historyCaptor.capture());
        PriceHistoryEntry hist = historyCaptor.getValue();
        assertThat(hist.productoId()).isEqualTo(101L);
        assertThat(hist.userId()).isEqualTo(7L);
        assertThat(hist.precioCostoAnterior()).isEqualByComparingTo("1000.00");
        assertThat(hist.precioCostoNuevo()).isEqualByComparingTo("1200.00");
        assertThat(hist.precioLista1Anterior()).isEqualByComparingTo("1500.00");
        assertThat(hist.precioLista1Nuevo()).isEqualByComparingTo("1800.00");
        assertThat(hist.motivo()).isEqualTo("Remito #1234");
    }

    @Test
    void shouldRejectRestockForForeignProductOrForeignSupplierWith404() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(2L);
        when(currentUserPort.getCurrentUserId()).thenReturn(2L);

        // Caso 1: proveedor de otro kiosco -> 404
        doThrow(new ResourceNotFoundException("FIA_SUPPLIER_NOT_FOUND", "Proveedor no encontrado: 99"))
                .when(supplierValidationPort).validateSupplierBelongsToCompany(99L, 2L);

        var foreignSupplierCmd = new RestockProductsUseCase.RestockCommand(
                99L,
                "Remito K2",
                List.of(new RestockProductsUseCase.RestockItemInput(101L, BigDecimal.ONE, null, true))
        );

        assertThatThrownBy(() -> service.restock(foreignSupplierCmd))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Proveedor no encontrado");
        verify(productRepository, never()).addStockAtomically(any(), any(), any(), any());

        // Caso 2: producto de otro kiosco -> 404
        when(productRepository.findByIdAndCompanyId(101L, 2L)).thenReturn(Optional.empty());
        var foreignProductCmd = new RestockProductsUseCase.RestockCommand(
                null,
                "Remito K2",
                List.of(new RestockProductsUseCase.RestockItemInput(101L, BigDecimal.TEN, null, true))
        );

        assertThatThrownBy(() -> service.restock(foreignProductCmd))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Producto no encontrado");
        verify(productRepository, never()).addStockAtomically(any(), any(), any(), any());
    }

    @Test
    void shouldReactivateHiddenProductAndRejectForeignCompanyWith404() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        Product hidden = new Product(
                50L,
                new Element(10L, "INT-1-000001", "Pan Casero", null, 5L, 2L, 8L, null, Instant.now()),
                1L, null, 11L,
                new BigDecimal("500.00"), new BigDecimal("5.00"), BigDecimal.ONE, BigDecimal.TEN,
                "Mostrador", false, 1L, Instant.now(), null, Instant.now(),
                List.of(new ProductPrice(1L, 50L, 1, new BigDecimal("40.00"), new BigDecimal("700.00")))
        );
        when(productRepository.findByIdAndCompanyId(50L, 1L)).thenReturn(Optional.of(hidden));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Product reactivated = service.reactivate(50L);
        assertThat(reactivated.visible()).isTrue();
        verify(productRepository).save(argThat(p -> p.id().equals(50L) && p.visible()));

        // Idempotente si ya está visible = true
        when(productRepository.findByIdAndCompanyId(50L, 1L)).thenReturn(Optional.of(reactivated));
        Product alreadyActive = service.reactivate(50L);
        assertThat(alreadyActive.visible()).isTrue();
        verify(productRepository, times(1)).save(any());

        // Otro kiosco no puede reactivar producto ajeno (404)
        when(currentUserPort.getCurrentCompanyId()).thenReturn(2L);
        when(productRepository.findByIdAndCompanyId(50L, 2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.reactivate(50L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldGenerateIndependentSequentialInternalBarcodesPerCompany() {
        when(elementRepository.save(any())).thenAnswer(inv -> {
            Element e = inv.getArgument(0);
            return new Element(100L, e.codigoBarras(), e.nombre(), e.descripcion(),
                    e.marcaConfigId(), e.categoriaConfigId(), e.unidadConfigId(), e.imagenUrl(), e.createdAt());
        });
        when(productRepository.save(any())).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            return new Product(200L, p.element(), p.companyId(), p.proveedorId(), p.ivaConfigId(),
                    p.precioCosto(), p.stockActual(), p.stockMinimo(), p.stockIdeal(), p.ubicacion(),
                    p.visible(), p.version(), p.precioActualizadoAt(), p.ultimaVentaAt(), p.updatedAt(), p.listasPrecios());
        });

        var cmdWithoutBarcode = new ManageProductUseCase.CreateProductCommand(
                new ManageProductUseCase.IdentityInput("   ", "Artículo Suelto", null, 5L, 2L, 8L, null),
                new ManageProductUseCase.FinanceInput(
                        new BigDecimal("100.00"), 11L, RoundingRule.none(),
                        List.of(new ManageProductUseCase.PriceListInput(1, new BigDecimal("50.00"), null))
                ),
                new ManageProductUseCase.LogisticsInput(BigDecimal.TEN, BigDecimal.ONE, BigDecimal.TEN, "Mostrador", null)
        );

        // Kiosco 1 -> INT-1-000001
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.getCurrentUserId()).thenReturn(1L);
        when(elementRepository.findCodigoBarrasByPrefix("INT-1-")).thenReturn(List.of());
        when(elementRepository.existsByCodigoBarras("INT-1-000001")).thenReturn(false);
        when(elementRepository.findByCodigoBarras("INT-1-000001")).thenReturn(Optional.empty());
        Product k1First = service.create(cmdWithoutBarcode);
        assertThat(k1First.element().codigoBarras()).isEqualTo("INT-1-000001");

        // Kiosco 1 segundo -> INT-1-000002
        when(elementRepository.findCodigoBarrasByPrefix("INT-1-")).thenReturn(List.of("INT-1-000001"));
        when(elementRepository.existsByCodigoBarras("INT-1-000002")).thenReturn(false);
        when(elementRepository.findByCodigoBarras("INT-1-000002")).thenReturn(Optional.empty());
        Product k1Second = service.create(cmdWithoutBarcode);
        assertThat(k1Second.element().codigoBarras()).isEqualTo("INT-1-000002");

        // Kiosco 2 primero -> INT-2-000001 (independiente de Kiosco 1)
        when(currentUserPort.getCurrentCompanyId()).thenReturn(2L);
        when(currentUserPort.getCurrentUserId()).thenReturn(2L);
        when(elementRepository.findCodigoBarrasByPrefix("INT-2-")).thenReturn(List.of());
        when(elementRepository.existsByCodigoBarras("INT-2-000001")).thenReturn(false);
        when(elementRepository.findByCodigoBarras("INT-2-000001")).thenReturn(Optional.empty());
        Product k2First = service.create(cmdWithoutBarcode);
        assertThat(k2First.element().codigoBarras()).isEqualTo("INT-2-000001");
    }

    private Product sampleProduct(Long id, Long version, BigDecimal costo, BigDecimal stockActual) {
        Element elem = new Element(10L, "7790001", "Coca 500ml", null, 5L, 2L, 8L, null, Instant.now());
        List<ProductPrice> prices = List.of(
                new ProductPrice(1L, id, 1, new BigDecimal("50.00"),
                        costo.multiply(new BigDecimal("1.50")))
        );
        return new Product(
                id, elem, 1L, null, 11L,
                costo, stockActual, new BigDecimal("5.00"), new BigDecimal("20.00"),
                "Heladera 1", true, version, Instant.now(), null, Instant.now(), prices
        );
    }
}
