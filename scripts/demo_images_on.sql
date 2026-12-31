-- ============================================================================
-- PAUSA - Activar imágenes de prueba en elementos (rotación determinística)
-- ~90% con una de las 3 URLs exactas, ~10% NULL (placeholder / filtro "Sin imagen")
-- ============================================================================

WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (ORDER BY id) AS rn
    FROM elementos
)
UPDATE elementos e
SET imagen_url = CASE
    WHEN (r.rn % 10) = 0 THEN NULL
    WHEN (r.rn % 3) = 0 THEN 'https://i.pinimg.com/736x/3c/03/f5/3c03f5a82e27e015fb0b572410651708.jpg'
    WHEN (r.rn % 3) = 1 THEN 'https://masonlineprod.vtexassets.com/arquivos/ids/348873-800-auto?v=638772378469230000&width=800&height=auto&aspect=true'
    ELSE 'https://thefoodmarketar.vtexassets.com/arquivos/ids/160630-1200-auto?v=638167556275930000&width=1200&height=auto&aspect=true'
END
FROM ranked r
WHERE e.id = r.id;

SELECT
    COUNT(*) AS total_elementos,
    COUNT(*) FILTER (WHERE imagen_url IS NOT NULL) AS con_imagen,
    COUNT(*) FILTER (WHERE imagen_url IS NULL) AS sin_imagen
FROM elementos;
