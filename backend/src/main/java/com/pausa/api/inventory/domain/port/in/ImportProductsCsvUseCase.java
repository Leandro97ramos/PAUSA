package com.pausa.api.inventory.domain.port.in;

import java.io.InputStream;
import java.util.List;

/**
 * Caso de uso para importación masiva de productos desde archivo CSV UTF-8.
 */
public interface ImportProductsCsvUseCase {

    record CsvRowError(
            int fila,
            String codigoBarras,
            String motivo
    ) {
    }

    record CsvImportResult(
            int totalFilas,
            int importados,
            int errores,
            List<CsvRowError> detalleErrores
    ) {
    }

    CsvImportResult importCsv(InputStream inputStream, String filename);
}
