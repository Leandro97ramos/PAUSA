package com.pausa.api.config.application.service;

import com.pausa.api.config.domain.exception.ConfigValidationException;
import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.model.ConfigHeader;
import com.pausa.api.config.domain.model.ConfigType;
import com.pausa.api.config.domain.port.in.ManageConfigDetailUseCase;
import com.pausa.api.config.domain.port.in.ManageConfigHeaderUseCase;
import com.pausa.api.config.domain.port.out.ConfigDetailRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigHeaderRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigTypeRepositoryPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConfigServiceTest {

    @Mock
    private ConfigTypeRepositoryPort typeRepository;
    @Mock
    private ConfigHeaderRepositoryPort headerRepository;
    @Mock
    private ConfigDetailRepositoryPort detailRepository;
    @Mock
    private CurrentUserPort currentUserPort;

    private ConfigService service;

    @BeforeEach
    void setUp() {
        service = new ConfigService(typeRepository, headerRepository, detailRepository, currentUserPort);
    }

    @Test
    void shouldEnforce_RN_CFG_01_rejectDuplicateCode() {
        when(headerRepository.findByCode("MARCAS"))
                .thenReturn(Optional.of(new ConfigHeader(2L, 1L, "Marcas", "MARCAS", true, Instant.now())));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(detailRepository.existsActiveByHeaderAndCode(2L, 1L, "ARCOR", null)).thenReturn(true);

        var cmd = new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "MARCAS", false, "Arcor", "arcor", null, null, Map.of()
        );

        assertThatThrownBy(() -> service.create(cmd))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ARCOR");
    }

    @Test
    void shouldEnforce_RN_CFG_02_rejectNonAdminEditOnSystemParameter() {
        var sysParam = new ConfigDetail(
                10L, 13L, "PARAMETROS_SISTEMA", null,
                "Mostrar costo", "POS_SHOW_COST_COLUMN", null, null,
                true, Map.of("enabled", false), true, Instant.now()
        );
        when(detailRepository.findDetailById(10L)).thenReturn(Optional.of(sysParam));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.isAdmin()).thenReturn(false);

        var cmd = new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                "Nuevo nombre", null, null, null, Map.of("enabled", true), true
        );

        assertThatThrownBy(() -> service.update(10L, cmd))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldEnforce_RN_CFG_02_rejectDeactivatingSystemParameter() {
        var sysParam = new ConfigDetail(
                10L, 13L, "PARAMETROS_SISTEMA", null,
                "Mostrar costo", "POS_SHOW_COST_COLUMN", null, null,
                true, Map.of("enabled", false), true, Instant.now()
        );
        when(detailRepository.findDetailById(10L)).thenReturn(Optional.of(sysParam));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.isAdmin()).thenReturn(true);

        var cmd = new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                null, null, null, null, null, false
        );

        assertThatThrownBy(() -> service.update(10L, cmd))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("no pueden desactivarse");
    }

    @Test
    void shouldRejectNonAdminEditingGlobalItem() {
        var globalBrand = new ConfigDetail(
                12L, 2L, "MARCAS", null,
                "Coca-Cola", "COCA_COLA", null, null,
                false, Map.of(), true, Instant.now()
        );
        when(detailRepository.findDetailById(12L)).thenReturn(Optional.of(globalBrand));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.isAdmin()).thenReturn(false);

        var cmd = new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                "Coca", null, null, null, null, null
        );

        assertThatThrownBy(() -> service.update(12L, cmd))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("globales");
        verify(detailRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "METODOS_PAGO, EFECTIVO",
            "METODOS_PAGO, FIADO",
            "ESTADO_CREDITO, ACTIVO",
            "ESTADO_CREDITO, SUSPENDIDO"
    })
    void shouldProtectCriticalBusinessItemsFromCodeChangeOrDeactivation(String headerCode, String itemCode) {
        var criticalItem = new ConfigDetail(
                40L, 5L, headerCode, null,
                itemCode, itemCode, null, null,
                false, Map.of(), true, Instant.now()
        );
        when(detailRepository.findDetailById(40L)).thenReturn(Optional.of(criticalItem));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(currentUserPort.isAdmin()).thenReturn(true);

        // No permite cambiar el código
        var changeCodeCmd = new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                null, "OTRO_CODIGO", null, null, null, null
        );
        assertThatThrownBy(() -> service.update(40L, changeCodeCmd))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("código");

        // No permite desactivar (visible = false)
        var deactivateCmd = new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                null, null, null, null, null, false
        );
        assertThatThrownBy(() -> service.update(40L, deactivateCmd))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("desactivar");

        verify(detailRepository, never()).save(any());
    }

    @Test
    void shouldCreateHeaderOnlyForAdminAndNormalizeUpperSnakeCode() {
        when(currentUserPort.isAdmin()).thenReturn(false);
        assertThatThrownBy(() -> service.createHeader(
                new ManageConfigHeaderUseCase.CreateConfigHeaderCommand(1L, "Sectores Fríos", null)
        )).isInstanceOf(AccessDeniedException.class);

        when(currentUserPort.isAdmin()).thenReturn(true);
        when(typeRepository.findById(1L))
                .thenReturn(Optional.of(new ConfigType(1L, "PRODUCTO", true, Instant.now())));
        when(headerRepository.existsByCodeIgnoreCase("SECTORES_FRIOS")).thenReturn(false);
        when(headerRepository.existsByNameIgnoreCase("Sectores Fríos")).thenReturn(false);
        when(headerRepository.save(any())).thenAnswer(inv -> {
            ConfigHeader h = inv.getArgument(0);
            return new ConfigHeader(50L, h.configTypeId(), h.tipoNombre(), h.esCatalogo(),
                    h.name(), h.code(), h.visible(), h.createdAt());
        });

        var created = service.createHeader(
                new ManageConfigHeaderUseCase.CreateConfigHeaderCommand(1L, "  Sectores Fríos  ", "sectores fríos!!")
        );
        assertThat(created.id()).isEqualTo(50L);
        assertThat(created.code()).isEqualTo("SECTORES_FRIOS");
        assertThat(created.name()).isEqualTo("Sectores Fríos");
        assertThat(created.tipoNombre()).isEqualTo("PRODUCTO");
        assertThat(created.esCatalogo()).isTrue();
    }

    @Test
    void shouldRejectDuplicateHeaderByCodeOrName() {
        when(currentUserPort.isAdmin()).thenReturn(true);
        when(typeRepository.findById(1L))
                .thenReturn(Optional.of(new ConfigType(1L, "PRODUCTO", true, Instant.now())));
        when(headerRepository.existsByCodeIgnoreCase("UBICACIONES")).thenReturn(true);

        assertThatThrownBy(() -> service.createHeader(
                new ManageConfigHeaderUseCase.CreateConfigHeaderCommand(1L, "Ubicaciones", "ubicaciones")
        )).isInstanceOf(ConflictException.class)
                .hasMessageContaining("UBICACIONES");

        when(headerRepository.existsByCodeIgnoreCase("UBICACIONES_EXTRA")).thenReturn(false);
        when(headerRepository.existsByNameIgnoreCase("Ubicaciones")).thenReturn(true);

        assertThatThrownBy(() -> service.createHeader(
                new ManageConfigHeaderUseCase.CreateConfigHeaderCommand(1L, "Ubicaciones", "ubicaciones extra")
        )).isInstanceOf(ConflictException.class)
                .hasMessageContaining("Ubicaciones");

        verify(headerRepository, never()).save(any());
    }

    @Test
    void shouldEnforce_RN_CFG_03_rejectInactiveOrWrongHeaderDetail() {
        var wrongHeaderDetail = new ConfigDetail(
                5L, 2L, "MARCAS", null, "Arcor", "ARCOR", null, null,
                false, Map.of(), true, Instant.now()
        );
        when(detailRepository.findDetailById(5L)).thenReturn(Optional.of(wrongHeaderDetail));

        assertThatThrownBy(() -> service.validateDetailBelongsToHeader(5L, "CATEGORIAS", 1L))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("CATEGORIAS");

        var inactiveDetail = wrongHeaderDetail.withVisible(false);
        when(detailRepository.findDetailById(6L)).thenReturn(Optional.of(inactiveDetail));

        assertThatThrownBy(() -> service.validateDetailBelongsToHeader(6L, "MARCAS", 1L))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("desactivado");
    }

    @Test
    void shouldCreateDetailSuccessfullyWhenValid() {
        when(headerRepository.findByCode("MARCAS"))
                .thenReturn(Optional.of(new ConfigHeader(2L, 1L, "Marcas", "MARCAS", true, Instant.now())));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(detailRepository.existsActiveByHeaderAndCode(2L, 1L, "PEPSI", null)).thenReturn(false);
        when(detailRepository.save(any())).thenAnswer(inv -> {
            ConfigDetail d = inv.getArgument(0);
            return new ConfigDetail(
                    99L, d.configHeaderId(), d.headerCode(), d.companyId(),
                    d.name(), d.code(), d.description(), d.parentId(),
                    d.systemParameter(), d.attribute(), d.visible(), d.createdAt()
            );
        });

        var created = service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "MARCAS", false, "Pepsi", "pepsi", "Bebidas", null, Map.of()
        ));

        assertThat(created.id()).isEqualTo(99L);
        assertThat(created.code()).isEqualTo("PEPSI");
        assertThat(created.companyId()).isEqualTo(1L);
    }

    @Test
    void shouldRejectDuplicateNameCaseInsensitiveAndTrimmedOnCreate() {
        when(headerRepository.findByCode("UBICACIONES"))
                .thenReturn(Optional.of(new ConfigHeader(14L, 1L, "Ubicaciones", "UBICACIONES", true, Instant.now())));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(detailRepository.existsByHeaderAndName(14L, 1L, "Heladera 1", null)).thenReturn(true);

        var cmd = new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "UBICACIONES", false, "  Heladera 1  ", "HELADERA_1", null, null, Map.of()
        );

        assertThatThrownBy(() -> service.create(cmd))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Heladera 1");
        verify(detailRepository, never()).save(any());
    }

    @Test
    void shouldRejectDuplicateNameOnUpdateAndKeepCodeOnValidRename() {
        var existing = new ConfigDetail(
                20L, 14L, "UBICACIONES", 1L,
                "Góndola A", "GONDOLA_A", null, null,
                false, Map.of(), true, Instant.now()
        );
        when(detailRepository.findDetailById(20L)).thenReturn(Optional.of(existing));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(detailRepository.existsByHeaderAndName(14L, 1L, "Heladera 1", 20L)).thenReturn(true);

        var duplicateRename = new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                "  Heladera 1 ", null, null, null, null, null
        );
        assertThatThrownBy(() -> service.update(20L, duplicateRename))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Heladera 1");

        when(detailRepository.existsByHeaderAndName(14L, 1L, "Góndola Principal", 20L)).thenReturn(false);
        when(detailRepository.existsActiveByHeaderAndCode(14L, 1L, "GONDOLA_A", 20L)).thenReturn(false);
        when(detailRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var validRename = service.update(20L, new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                "  Góndola Principal ", null, "Frente", null, null, null
        ));
        assertThat(validRename.name()).isEqualTo("Góndola Principal");
        assertThat(validRename.code()).isEqualTo("GONDOLA_A");
        assertThat(validRename.companyId()).isEqualTo(1L);
    }

    @Test
    void shouldAllowLogicalDeleteAndEnforceCompanyIsolation() {
        var ownItem = new ConfigDetail(
                30L, 15L, "DESTINOS_CAJA", 1L,
                "Banco Galicia", "BANCO_GALICIA", null, null,
                false, Map.of(), true, Instant.now()
        );
        when(detailRepository.findDetailById(30L)).thenReturn(Optional.of(ownItem));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);
        when(detailRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var deactivated = service.update(30L, new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                null, null, null, null, null, false
        ));
        assertThat(deactivated.visible()).isFalse();

        // Otra sucursal no puede modificarlo ni desactivarlo
        when(currentUserPort.getCurrentCompanyId()).thenReturn(2L);
        assertThatThrownBy(() -> service.update(30L, new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                "Hack", null, null, null, null, false
        ))).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldValidateIvaPercentageRangeOnCreateAndUpdate() {
        when(headerRepository.findByCode("ALICUOTAS_IVA"))
                .thenReturn(Optional.of(new ConfigHeader(4L, 1L, "Alícuotas de IVA", "ALICUOTAS_IVA", true, Instant.now())));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);

        // Negativo (-5) rechazado
        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "ALICUOTAS_IVA", false, "IVA Inválido", "IVA_NEG", null, null, Map.of("porcentaje", -5)
        ))).isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("0 y 100");

        // Mayor a 100 (150) rechazado
        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "ALICUOTAS_IVA", false, "IVA Excesivo", "IVA_150", null, null, Map.of("porcentaje", 150)
        ))).isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("0 y 100");

        // Faltante rechazado
        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "ALICUOTAS_IVA", false, "Sin Porcentaje", "IVA_EMPTY", null, null, Map.of()
        ))).isInstanceOf(ConfigValidationException.class);

        // Válido (27%) aceptado
        when(detailRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        var valid = service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "ALICUOTAS_IVA", false, "IVA 27%", "IVA_27", null, null, Map.of("porcentaje", "27")
        ));
        assertThat(valid.attribute().get("porcentaje")).isEqualTo(new java.math.BigDecimal("27"));
    }

    @Test
    void shouldValidateRoundingAttributesDirectionAndMultiple() {
        when(headerRepository.findByCode("UNIDADES_REDONDEO"))
                .thenReturn(Optional.of(new ConfigHeader(16L, 1L, "Unidades de Redondeo", "UNIDADES_REDONDEO", true, Instant.now())));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);

        // Dirección inválida
        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "UNIDADES_REDONDEO", false, "Mala Dir", "MALA_DIR", null, null,
                Map.of("direccion", "DIAGONAL", "multiplo", 50)
        ))).isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("NINGUNO, ARRIBA, ABAJO o CERCANO");

        // Múltiplo = 0
        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "UNIDADES_REDONDEO", false, "Cero", "CERO", null, null,
                Map.of("direccion", "ARRIBA", "multiplo", 0)
        ))).isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("mayor a 0");

        // NINGUNO con múltiplo != 1 rechazado
        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "UNIDADES_REDONDEO", false, "Ninguno Mal", "NINGUNO_MAL", null, null,
                Map.of("direccion", "NINGUNO", "multiplo", 10)
        ))).isInstanceOf(ConfigValidationException.class);

        // Válido: CERCANO 50
        when(detailRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        var valid = service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "UNIDADES_REDONDEO", false, "Cercano $50", "CERCANO_50", null, null,
                Map.of("direccion", "cercano", "multiplo", 50)
        ));
        assertThat(valid.attribute().get("direccion")).isEqualTo("CERCANO");
        assertThat(valid.attribute().get("multiplo")).isEqualTo(50);
    }

    @Test
    void shouldValidateQuickBillsAndCategoryNumericAttributes() {
        when(headerRepository.findByCode("BILLETES_RAPIDOS"))
                .thenReturn(Optional.of(new ConfigHeader(6L, 2L, "Billetes Rápidos", "BILLETES_RAPIDOS", true, Instant.now())));
        when(headerRepository.findByCode("CATEGORIAS"))
                .thenReturn(Optional.of(new ConfigHeader(1L, 1L, "Categorías", "CATEGORIAS", true, Instant.now())));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(1L);

        // Billete <= 0 rechazado
        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "BILLETES_RAPIDOS", false, "Billete 0", "BILLETE_0", null, null, Map.of("valor", 0)
        ))).isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("mayor a 0");

        // Categoría con utilidad_sugerida negativa rechazada
        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "CATEGORIAS", false, "Snacks", "SNACKS", null, null, Map.of("utilidad_sugerida", -10)
        ))).isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("negativo");
    }

    @Test
    void shouldRejectParentFromAnotherCompanyOnCreateAndUpdate() {
        var foreignParent = new ConfigDetail(
                500L, 2L, "MARCAS", 1L,
                "Marca Privada K1", "PRIVADA_K1", null, null,
                false, Map.of(), true, Instant.now()
        );
        when(headerRepository.findByCode("MARCAS"))
                .thenReturn(Optional.of(new ConfigHeader(2L, 1L, "Marcas", "MARCAS", true, Instant.now())));
        when(detailRepository.findDetailById(500L)).thenReturn(Optional.of(foreignParent));
        when(currentUserPort.getCurrentCompanyId()).thenReturn(2L);

        assertThatThrownBy(() -> service.create(new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                "MARCAS", false, "Submarca K2", "SUBMARCA_K2", null, 500L, Map.of()
        )))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("otra sucursal");

        var ownK2Item = new ConfigDetail(
                600L, 2L, "MARCAS", 2L,
                "Propia K2", "PROPIA_K2", null, null,
                false, Map.of(), true, Instant.now()
        );
        when(detailRepository.findDetailById(600L)).thenReturn(Optional.of(ownK2Item));

        assertThatThrownBy(() -> service.update(600L, new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                null, null, null, 500L, null, null
        )))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("otra sucursal");
    }
}
