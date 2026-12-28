import { useRef, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  Upload,
  X,
} from 'lucide-react';
import { useImportProductsCsv } from '../hooks/useInventory';
import type { CsvImportResponse } from '../types/inventory.types';

interface ImportCsvModalProps {
  onClose: () => void;
}

const CSV_HEADERS = [
  'codigo_barras',
  'nombre',
  'marca',
  'categoria',
  'unidad_medida',
  'url',
  'precio_costo',
  'alicuota_iva',
  'redondeo',
  'stock_actual',
  'stock_minimo',
  'stock_ideal',
  'ubicacion',
  'descripcion',
];

const CSV_EXAMPLE_ROW = [
  '7790895000123',
  'Coca-Cola 500ml',
  'Coca-Cola',
  'Bebidas',
  'Unidad',
  '',
  '950.00',
  '21',
  'ARRIBA_DECENA',
  '24',
  '6',
  '36',
  'Heladera 1',
  'Botella PET 500ml',
];

function downloadCsvTemplate() {
  const csvContent = '\uFEFF' + [CSV_HEADERS.join(','), CSV_EXAMPLE_ROW.join(',')].join('\r\n');
  const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.setAttribute('download', 'plantilla_productos_pausa.csv');
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

export function ImportCsvModal({ onClose }: ImportCsvModalProps) {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [result, setResult] = useState<CsvImportResponse | null>(null);

  const importMutation = useImportProductsCsv();

  const handleFileChange = (file: File | null) => {
    setErrorMsg(null);
    setResult(null);
    if (!file) {
      setSelectedFile(null);
      return;
    }
    if (!file.name.toLowerCase().endsWith('.csv')) {
      setErrorMsg('Seleccioná un archivo con extensión .csv (UTF-8).');
      setSelectedFile(null);
      return;
    }
    setSelectedFile(file);
  };

  const handleUpload = async () => {
    if (!selectedFile) {
      setErrorMsg('Seleccioná un archivo CSV antes de importar.');
      return;
    }
    setErrorMsg(null);
    try {
      const response = await importMutation.mutateAsync(selectedFile);
      setResult(response);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Error al importar el archivo CSV.');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-2 sm:p-4">
      <div className="flex max-h-[92dvh] w-full max-w-2xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl">
        <div className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-200 px-4 py-3 sm:px-6 sm:py-4">
          <div className="flex min-w-0 items-center gap-2.5">
            <FileSpreadsheet className="h-5 w-5 shrink-0 text-emerald-700" />
            <div className="min-w-0">
              <h2 className="truncate text-lg font-bold text-slate-900">Importar Productos por CSV</h2>
              <p className="text-xs text-slate-500">
                UTF-8 · Separador <code>,</code> o <code>;</code> · Reutiliza o crea marcas,
                categorías y unidades automáticamente.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="shrink-0 rounded-lg p-1.5 text-slate-500 hover:bg-slate-100"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
          {/* Información de columnas y plantilla */}
          <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-xs text-slate-700">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="font-bold text-slate-900">Formato de columnas CSV</span>
              <button
                type="button"
                onClick={downloadCsvTemplate}
                className="inline-flex items-center gap-1.5 rounded-lg border border-emerald-300 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
              >
                <Download className="h-3.5 w-3.5" />
                Descargar plantilla CSV
              </button>
            </div>
            <p className="mt-2">
              <strong className="text-slate-900">Obligatorias:</strong>{' '}
              <code className="rounded bg-white px-1 py-0.5 text-[11px]">
                codigo_barras, nombre, marca, categoria, unidad_medida
              </code>
            </p>
            <p className="mt-1">
              <strong className="text-slate-900">Opcionales:</strong>{' '}
              <code className="rounded bg-white px-1 py-0.5 text-[11px]">
                url, precio_costo, alicuota_iva, redondeo, stock_actual, stock_minimo, stock_ideal,
                ubicacion, descripcion
              </code>
            </p>
            <p className="mt-1 text-[11px] text-slate-500">
              Redondeo válido: <code>NINGUNO</code>, <code>ARRIBA_DECENA</code>,{' '}
              <code>ABAJO_DECENA</code>, <code>ARRIBA_CENTENA</code>, <code>ABAJO_CENTENA</code>.
              Los códigos de barras duplicados se informan por fila sin frenar el resto del archivo.
            </p>
          </div>

          {/* Selector de archivo */}
          <div className="rounded-lg border-2 border-dashed border-slate-300 bg-white p-6 text-center">
            <input
              ref={fileInputRef}
              type="file"
              accept=".csv,text/csv"
              className="hidden"
              onChange={(e) => handleFileChange(e.target.files?.[0] ?? null)}
            />
            <Upload className="mx-auto h-8 w-8 text-slate-400" />
            <p className="mt-2 text-sm font-medium text-slate-700">
              {selectedFile ? selectedFile.name : 'Seleccioná un archivo .csv desde tu equipo'}
            </p>
            {selectedFile && (
              <p className="mt-0.5 text-xs text-slate-500">
                {(selectedFile.size / 1024).toFixed(1)} KB
              </p>
            )}
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              className="mt-3 rounded-lg border border-slate-300 bg-slate-50 px-4 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              {selectedFile ? 'Cambiar archivo' : 'Elegir archivo CSV'}
            </button>
          </div>

          {errorMsg && (
            <div className="flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs text-rose-800">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          )}

          {/* Resumen de resultado */}
          {result && (
            <div className="space-y-3 rounded-lg border border-slate-200 bg-slate-50 p-4">
              <div className="flex flex-wrap items-center gap-4 text-sm">
                <span className="font-semibold text-slate-700">
                  Total filas: <strong>{result.total_filas}</strong>
                </span>
                <span className="inline-flex items-center gap-1 font-semibold text-emerald-700">
                  <CheckCircle2 className="h-4 w-4" />
                  Importados: {result.importados}
                </span>
                <span
                  className={`inline-flex items-center gap-1 font-semibold ${
                    result.errores > 0 ? 'text-rose-700' : 'text-slate-500'
                  }`}
                >
                  <AlertCircle className="h-4 w-4" />
                  Con error: {result.errores}
                </span>
              </div>

              {result.detalle_errores.length > 0 && (
                <div className="max-h-52 overflow-auto rounded-lg border border-rose-200 bg-white">
                  <table className="w-full text-left text-xs">
                    <thead className="sticky top-0 border-b border-rose-100 bg-rose-50 text-rose-900">
                      <tr>
                        <th className="px-3 py-2">Fila</th>
                        <th className="px-3 py-2">Código</th>
                        <th className="px-3 py-2">Motivo</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {result.detalle_errores.map((err, idx) => (
                        <tr key={`${err.fila}-${idx}`}>
                          <td className="px-3 py-1.5 font-mono font-semibold text-slate-700">
                            {err.fila}
                          </td>
                          <td className="px-3 py-1.5 font-mono text-slate-600">
                            {err.codigo_barras || '—'}
                          </td>
                          <td className="px-3 py-1.5 text-rose-700">{err.motivo}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}
        </div>

        <footer className="flex shrink-0 flex-wrap justify-end gap-2 border-t border-slate-200 bg-slate-50 px-4 py-3 sm:px-6 sm:py-3.5">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            {result ? 'Cerrar' : 'Cancelar'}
          </button>
          <button
            type="button"
            disabled={!selectedFile || importMutation.isPending}
            onClick={handleUpload}
            className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
          >
            <Upload className="h-4 w-4" />
            {importMutation.isPending ? 'Importando...' : 'Importar CSV'}
          </button>
        </footer>
      </div>
    </div>
  );
}
