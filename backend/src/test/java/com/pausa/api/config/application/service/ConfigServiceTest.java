package com.pausa.api.config.application.service;

import com.pausa.api.config.domain.exception.ConfigValidationException;
import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.model.ConfigHeader;
import com.pausa.api.config.domain.port.in.ManageConfigDetailUseCase;
import com.pausa.api.config.domain.port.out.ConfigDetailRepositoryPort;
import com.pausa.api.config.domain.port.out.ConfigHeaderRepositoryPort;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.port.out.CurrentUserPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
    private ConfigHeaderRepositoryPort headerRepository;
    @Mock
    private ConfigDetailRepositoryPort detailRepository;
    @Mock
    private CurrentUserPort currentUserPort;

    private ConfigService service;

    @BeforeEach
    void setUp() {
        service = new ConfigService(headerRepository, detailRepository, currentUserPort);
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
        when(detailRepository.findById(10L)).thenReturn(Optional.of(sysParam));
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
        when(detailRepository.findById(10L)).thenReturn(Optional.of(sysParam));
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
    void shouldEnforce_RN_CFG_03_rejectInactiveOrWrongHeaderDetail() {
        var wrongHeaderDetail = new ConfigDetail(
                5L, 2L, "MARCAS", null, "Arcor", "ARCOR", null, null,
                false, Map.of(), true, Instant.now()
        );
        when(detailRepository.findById(5L)).thenReturn(Optional.of(wrongHeaderDetail));

        assertThatThrownBy(() -> service.validateDetailBelongsToHeader(5L, "CATEGORIAS", 1L))
                .isInstanceOf(ConfigValidationException.class)
                .hasMessageContaining("CATEGORIAS");

        var inactiveDetail = wrongHeaderDetail.withVisible(false);
        when(detailRepository.findById(6L)).thenReturn(Optional.of(inactiveDetail));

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
}
