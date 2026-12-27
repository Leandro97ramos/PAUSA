package com.pausa.api.inventory.application.service;

import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.port.in.GetCatalogueQuery;
import com.pausa.api.config.domain.port.in.ManageConfigDetailUseCase;
import com.pausa.api.config.domain.port.out.ConfigLookupPort;
import com.pausa.api.inventory.domain.exception.InventoryValidationException;
import com.pausa.api.inventory.domain.model.Element;
import com.pausa.api.inventory.domain.model.Product;
import com.pausa.api.inventory.domain.port.out.ElementRepositoryPort;
import com.pausa.api.inventory.domain.port.out.PriceHistoryRepositoryPort;
import com.pausa.api.inventory.domain.port.out.ProductRepositoryPort;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductCsvImportServiceTest {

    @Mock
    private ElementRepositoryPort elementRepository;
    @Mock
    private ProductRepositoryPort productRepository;
    @Mock
    private PriceHistoryRepositoryPort priceHistoryRepository;
    @Mock
    private GetCatalogueQuery getCatalogueQuery;
    @Mock
    private ManageConfigDetailUseCase manageConfigDetailUseCase;
    @Mock
    private ConfigLookupPort configLookupPort;
    @Mock
    private CurrentUserPort currentUserPort;
    @Mock
    private TransactionTemplate transactionTemplate;

    private ProductCsvImportService service;

    @BeforeEach
    void setUp() {
        service = new ProductCsvImportService(
                elementRepository,
                productRepository,
                priceHistoryRepository,
                getCatalogueQuery,
                manageConfigDetailUseCase,
                configLookupPort,
                currentUserPort,
                transactionTemplate
        );

        lenient().when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        lenient().when(currentUserPort.getCurrentUserId()).thenReturn(9L);
        lenient().doAnswer(inv -> {
            Consumer<TransactionStatus> action = inv.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    private void stubBaseCatalogs() {
        when(getCatalogueQuery.getCatalogue("MARCAS", false))
                .thenReturn(new GetCatalogueQuery.CatalogueResult("MARCAS", List.of(
                        new ConfigDetail(10L, 1L, "MARCAS", 1L, "Coca-Cola", "COCA_COLA", null, null, false, Map.of(), true, Instant.now())
                )));
        when(getCatalogueQuery.getCatalogue("CATEGORIAS", false))
                .thenReturn(new GetCatalogueQuery.CatalogueResult("CATEGORIAS", List.of(
                        new ConfigDetail(20L, 2L, "CATEGORIAS", 1L, "Bebidas", "BEBIDAS", null, null, false, Map.of("utilidad_sugerida", 40), true, Instant.now())
                )));
        when(getCatalogueQuery.getCatalogue("UNIDADES_MEDIDA", false))
                .thenReturn(new GetCatalogueQuery.CatalogueResult("UNIDADES_MEDIDA", List.of(
                        new ConfigDetail(30L, 3L, "UNIDADES_MEDIDA", null, "Unidad", "UNIDAD", null, null, false, Map.of(), true, Instant.now())
                )));
        when(getCatalogueQuery.getCatalogue("ALICUOTAS_IVA", false))
                .thenReturn(new GetCatalogueQuery.CatalogueResult("ALICUOTAS_IVA", List.of(
                        new ConfigDetail(40L, 4L, "ALICUOTAS_IVA", null, "IVA 21%", "IVA_21", null, null, false, Map.of("porcentaje", 21.0), true, Instant.now())
                )));
    }

    private void stubPersistenceEcho() {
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
    }

    @Test
    void shouldImportValidCsvWithOnlyRequiredColumns() {
        stubBaseCatalogs();
        stubPersistenceEcho();
        when(elementRepository.findByCodigoBarras("7790001")).thenReturn(Optional.empty());

        String csv = "\uFEFFcodigo_barras,nombre,marca,categoria,unidad_medida\n"
                + "7790001,Coca-Cola 500ml,Coca-Cola,Bebidas,Unidad\n";

        var result = service.importCsv(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)),
                "productos.csv"
        );

        assertThat(result.totalFilas()).isEqualTo(1);
        assertThat(result.importados()).isEqualTo(1);
        assertThat(result.errores()).isZero();
        verify(productRepository, times(1)).save(any());
        verify(priceHistoryRepository, times(1)).save(any());
    }

    @Test
    void shouldImportValidCsvWithAllOptionalColumnsAndSemicolonDelimiterAndAutoCreateBrand() {
        stubBaseCatalogs();
        stubPersistenceEcho();
        when(elementRepository.findByCodigoBarras("7790002")).thenReturn(Optional.empty());
        when(manageConfigDetailUseCase.create(any())).thenReturn(
                new ConfigDetail(11L, 1L, "MARCAS", 1L, "Manaos", "MANAOS", null, null, false, Map.of(), true, Instant.now())
        );

        String csv = "codigo_barras ; nombre ; marca ; categoria ; unidad_medida ; url ; precio_costo ; alicuota_iva ; redondeo ; stock_actual ; stock_minimo ; stock_ideal ; ubicacion ; descripcion\n"
                + "7790002;Manaos Cola 2.25L;Manaos;Bebidas;Unidad;https://img.local/manaos.png;1234,00;21;ARRIBA_DECENA;12;4;24;Góndola 2;Pack familiar\n";

        var result = service.importCsv(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)),
                "productos.csv"
        );

        assertThat(result.totalFilas()).isEqualTo(1);
        assertThat(result.importados()).isEqualTo(1);
        assertThat(result.errores()).isZero();

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(captor.capture());
        Product saved = captor.getValue();

        assertThat(saved.element().imagenUrl()).isEqualTo("https://img.local/manaos.png");
        assertThat(saved.element().marcaConfigId()).isEqualTo(11L);
        assertThat(saved.ivaConfigId()).isEqualTo(40L);
        assertThat(saved.precioCosto()).isEqualByComparingTo("1234.00");
        // Categoría Bebidas tiene utilidad_sugerida = 40% -> 1234 * 1.40 = 1727.60 -> ARRIBA_DECENA = 1730.00
        assertThat(saved.getPrecioLista1()).isEqualByComparingTo("1730.00");
        assertThat(saved.stockActual()).isEqualByComparingTo("12.00");
        assertThat(saved.stockMinimo()).isEqualByComparingTo("4.00");
        assertThat(saved.stockIdeal()).isEqualByComparingTo("24.00");
        assertThat(saved.ubicacion()).isEqualTo("Góndola 2");
    }

    @Test
    void shouldFailWhenRequiredColumnsAreMissing() {
        String csv = "codigo_barras,nombre,marca\n7790001,Coca 500ml,Coca-Cola\n";

        assertThatThrownBy(() -> service.importCsv(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)),
                "incompleto.csv"
        ))
                .isInstanceOf(InventoryValidationException.class)
                .hasMessageContaining("categoria")
                .hasMessageContaining("unidad_medida");
    }

    @Test
    void shouldReportRowErrorsForInvalidDataAndDuplicatesWithoutFailingValidRows() {
        stubBaseCatalogs();
        stubPersistenceEcho();

        when(elementRepository.findByCodigoBarras("7791000")).thenReturn(Optional.empty());
        Element existingElem = new Element(99L, "7799999", "Ya existe", null, 10L, 20L, 30L, null, Instant.now());
        when(elementRepository.findByCodigoBarras("7799999")).thenReturn(Optional.of(existingElem));
        when(productRepository.existsByElementoIdAndCompanyId(99L, 1L)).thenReturn(true);

        String csv = "codigo_barras,nombre,marca,categoria,unidad_medida,precio_costo,redondeo\n"
                + "7791000,Valido 1,Coca-Cola,Bebidas,Unidad,1000,NINGUNO\n"
                + "7791001,Costo Malo,Coca-Cola,Bebidas,Unidad,abc,NINGUNO\n"
                + "7791000,Duplicado Archivo,Coca-Cola,Bebidas,Unidad,500,NINGUNO\n"
                + "7799999,Duplicado BD,Coca-Cola,Bebidas,Unidad,500,NINGUNO\n"
                + "7791002,Redondeo Malo,Coca-Cola,Bebidas,Unidad,500,INVALIDO\n";

        var result = service.importCsv(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)),
                "mixto.csv"
        );

        assertThat(result.totalFilas()).isEqualTo(5);
        assertThat(result.importados()).isEqualTo(1);
        assertThat(result.errores()).isEqualTo(4);
        assertThat(result.detalleErrores()).extracting(err -> err.fila())
                .containsExactly(3, 4, 5, 6);
        assertThat(result.detalleErrores().get(0).motivo()).contains("formato numérico inválido");
        assertThat(result.detalleErrores().get(1).motivo()).contains("duplicado dentro del mismo archivo");
        assertThat(result.detalleErrores().get(2).motivo()).contains("duplicado en la empresa");
        assertThat(result.detalleErrores().get(3).motivo()).contains("redondeo inválido");
    }

    @Test
    void shouldReuseSharedElementFromOtherCompanyAndSanitizePrivateBrandOnCsvImport() {
        when(currentUserPort.getCurrentCompanyId()).thenReturn(2L);
        when(getCatalogueQuery.getCatalogue("MARCAS", false))
                .thenReturn(new GetCatalogueQuery.CatalogueResult("MARCAS", List.of(
                        new ConfigDetail(10L, 1L, "MARCAS", null, "Coca-Cola", "COCA_COLA", null, null, false, Map.of(), true, Instant.now())
                )));
        when(getCatalogueQuery.getCatalogue("CATEGORIAS", false))
                .thenReturn(new GetCatalogueQuery.CatalogueResult("CATEGORIAS", List.of(
                        new ConfigDetail(20L, 2L, "CATEGORIAS", null, "Bebidas", "BEBIDAS", null, null, false, Map.of("utilidad_sugerida", 40), true, Instant.now())
                )));
        when(getCatalogueQuery.getCatalogue("UNIDADES_MEDIDA", false))
                .thenReturn(new GetCatalogueQuery.CatalogueResult("UNIDADES_MEDIDA", List.of(
                        new ConfigDetail(30L, 3L, "UNIDADES_MEDIDA", null, "Unidad", "UNIDAD", null, null, false, Map.of(), true, Instant.now())
                )));
        when(getCatalogueQuery.getCatalogue("ALICUOTAS_IVA", false))
                .thenReturn(new GetCatalogueQuery.CatalogueResult("ALICUOTAS_IVA", List.of()));

        Element existingFromK1 = new Element(77L, "7795555", "Coca 500", null, 999L, 20L, 30L, null, Instant.now());
        when(elementRepository.findByCodigoBarras("7795555")).thenReturn(Optional.of(existingFromK1));
        when(productRepository.existsByElementoIdAndCompanyId(77L, 2L)).thenReturn(false);
        when(configLookupPort.isOwnedByOtherCompany(999L, 2L)).thenReturn(true);
        when(configLookupPort.isOwnedByOtherCompany(20L, 2L)).thenReturn(false);
        when(configLookupPort.isOwnedByOtherCompany(30L, 2L)).thenReturn(false);
        when(elementRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.save(any())).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            return new Product(300L, p.element(), p.companyId(), p.proveedorId(), p.ivaConfigId(),
                    p.precioCosto(), p.stockActual(), p.stockMinimo(), p.stockIdeal(), p.ubicacion(),
                    p.visible(), p.version(), p.precioActualizadoAt(), p.ultimaVentaAt(), p.updatedAt(), p.listasPrecios());
        });

        String csv = "codigo_barras,nombre,marca,categoria,unidad_medida,precio_costo,stock_actual\n"
                + "7795555,Coca 500,Coca-Cola,Bebidas,Unidad,1200,8\n";

        var result = service.importCsv(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)),
                "k2.csv"
        );

        assertThat(result.importados()).isEqualTo(1);
        assertThat(result.errores()).isZero();
        verify(manageConfigDetailUseCase, never()).create(any());
        verify(elementRepository).save(argThat(e -> e.id().equals(77L) && e.marcaConfigId().equals(10L)));
        verify(productRepository).save(argThat(p -> p.companyId().equals(2L)
                && p.element().id().equals(77L)
                && p.precioCosto().compareTo(new BigDecimal("1200")) == 0
                && p.stockActual().compareTo(new BigDecimal("8")) == 0));
    }
}
