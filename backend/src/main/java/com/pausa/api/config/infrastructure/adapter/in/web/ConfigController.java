package com.pausa.api.config.infrastructure.adapter.in.web;

import com.pausa.api.config.domain.model.ConfigDetail;
import com.pausa.api.config.domain.model.ConfigHeader;
import com.pausa.api.config.domain.port.in.GetCatalogueQuery;
import com.pausa.api.config.domain.port.in.ListConfigHeadersQuery;
import com.pausa.api.config.domain.port.in.ManageConfigDetailUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/configuraciones")
public class ConfigController {

    private final GetCatalogueQuery getCatalogueQuery;
    private final ListConfigHeadersQuery listConfigHeadersQuery;
    private final ManageConfigDetailUseCase manageConfigDetailUseCase;

    public ConfigController(
            GetCatalogueQuery getCatalogueQuery,
            ListConfigHeadersQuery listConfigHeadersQuery,
            ManageConfigDetailUseCase manageConfigDetailUseCase
    ) {
        this.getCatalogueQuery = getCatalogueQuery;
        this.listConfigHeadersQuery = listConfigHeadersQuery;
        this.manageConfigDetailUseCase = manageConfigDetailUseCase;
    }

    public record ConfigHeaderResponse(
            Long id,
            String codigo,
            String nombre
    ) {
        static ConfigHeaderResponse from(ConfigHeader h) {
            return new ConfigHeaderResponse(h.id(), h.code(), h.name());
        }
    }

    public record ConfigDetailItemResponse(
            Long id,
            String codigo,
            String nombre,
            String descripcion,
            Long parentId,
            boolean systemParameter,
            Long companyId,
            Map<String, Object> atributos,
            boolean visible
    ) {
        static ConfigDetailItemResponse from(ConfigDetail d) {
            return new ConfigDetailItemResponse(
                    d.id(),
                    d.code(),
                    d.name(),
                    d.description(),
                    d.parentId(),
                    d.systemParameter(),
                    d.companyId(),
                    d.attribute(),
                    d.visible()
            );
        }
    }

    public record CatalogueResponse(
            String tipo,
            List<ConfigDetailItemResponse> items
    ) {
    }

    public record CreateConfigDetailRequest(
            @NotBlank @Size(max = 50) String headerCode,
            boolean global,
            @NotBlank @Size(max = 255) String nombre,
            @NotBlank @Size(max = 50) String codigo,
            String descripcion,
            Long parentId,
            Map<String, Object> atributos
    ) {
    }

    public record UpdateConfigDetailRequest(
            @Size(max = 255) String nombre,
            @Size(max = 50) String codigo,
            String descripcion,
            Long parentId,
            Map<String, Object> atributos,
            Boolean visible
    ) {
    }

    @GetMapping("/cabeceras")
    public ResponseEntity<List<ConfigHeaderResponse>> listHeaders() {
        List<ConfigHeaderResponse> response = listConfigHeadersQuery.listVisibleHeaders().stream()
                .map(ConfigHeaderResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/catalogo/{headerCode}")
    public ResponseEntity<CatalogueResponse> getCatalogue(
            @PathVariable String headerCode,
            @RequestParam(defaultValue = "false") boolean includeHidden
    ) {
        var result = getCatalogueQuery.getCatalogue(headerCode, includeHidden);
        List<ConfigDetailItemResponse> items = result.items().stream()
                .map(ConfigDetailItemResponse::from)
                .toList();
        return ResponseEntity.ok(new CatalogueResponse(result.tipo(), items));
    }

    @PostMapping("/detalles")
    public ResponseEntity<ConfigDetailItemResponse> createDetail(
            @Valid @RequestBody CreateConfigDetailRequest request
    ) {
        ConfigDetail created = manageConfigDetailUseCase.create(
                new ManageConfigDetailUseCase.CreateConfigDetailCommand(
                        request.headerCode(),
                        request.global(),
                        request.nombre(),
                        request.codigo(),
                        request.descripcion(),
                        request.parentId(),
                        request.atributos()
                )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ConfigDetailItemResponse.from(created));
    }

    @PutMapping("/detalles/{id}")
    public ResponseEntity<ConfigDetailItemResponse> updateDetail(
            @PathVariable Long id,
            @Valid @RequestBody UpdateConfigDetailRequest request
    ) {
        ConfigDetail updated = manageConfigDetailUseCase.update(
                id,
                new ManageConfigDetailUseCase.UpdateConfigDetailCommand(
                        request.nombre(),
                        request.codigo(),
                        request.descripcion(),
                        request.parentId(),
                        request.atributos(),
                        request.visible()
                )
        );
        return ResponseEntity.ok(ConfigDetailItemResponse.from(updated));
    }
}
