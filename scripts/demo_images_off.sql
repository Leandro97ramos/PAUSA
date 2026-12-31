-- ============================================================================
-- PAUSA - Desactivar imágenes de prueba en elementos (volver a versión sin fotos)
-- ============================================================================

UPDATE elementos SET imagen_url = NULL;

SELECT
    COUNT(*) AS total_elementos,
    COUNT(*) FILTER (WHERE imagen_url IS NOT NULL) AS con_imagen,
    COUNT(*) FILTER (WHERE imagen_url IS NULL) AS sin_imagen
FROM elementos;
