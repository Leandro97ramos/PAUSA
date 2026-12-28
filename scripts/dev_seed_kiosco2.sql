-- ============================================================================
-- PAUSA - Semilla manual de respaldo para Kiosco 2 (SOLO entorno local DEV)
-- NOTA: Al iniciar el backend con perfil Spring 'dev', DevKiosco2SeedInitializer
--       crea automáticamente esta empresa, el usuario 'admin2' (clave 'admin123'
--       con hash BCrypt real) y su empleado inicial.
--       NO modificar migraciones V1..V5.
-- ============================================================================

INSERT INTO companies (nombre, direccion, activo)
SELECT 'PAUSA Kiosco 2', 'Sucursal 2 (Dev)', TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM companies WHERE nombre = 'PAUSA Kiosco 2'
);

-- Hash BCrypt de ejemplo: reemplazar si se ejecuta sin DevKiosco2SeedInitializer
INSERT INTO usuarios (company_id, nombre, username, email, password_hash, rol, visible)
SELECT c.id,
       'Administrador Kiosco 2',
       'admin2',
       'admin2@pausa.local',
       '$2a$10$REEMPLAZAR_CON_HASH_BCRYPT_REAL',
       'ADMIN',
       TRUE
FROM companies c
WHERE c.nombre = 'PAUSA Kiosco 2'
  AND NOT EXISTS (
      SELECT 1 FROM usuarios WHERE LOWER(username) = 'admin2'
  );

INSERT INTO empleados (company_id, nombre, rol_operativo, visible)
SELECT c.id,
       'Administrador Kiosco 2',
       'ADMIN',
       TRUE
FROM companies c
WHERE c.nombre = 'PAUSA Kiosco 2'
ON CONFLICT (company_id, LOWER(TRIM(nombre))) WHERE visible = TRUE DO NOTHING;
