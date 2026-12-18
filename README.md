# PAUSA — Sistema de Gestión de Kiosco

Monorepo del proyecto **PAUSA** (POS, inventario, turnos, tesorería, caja fuerte y cuentas corrientes).

## Requisitos Previos
- **Docker** y **Docker Compose** (para PostgreSQL 16)
- **Java 21** (OpenJDK 21+)
- **Node.js 20+** y **npm**

---

## 1. Configuración Inicial de Entorno
Copiá el archivo de ejemplo en la raíz del proyecto (`pausa-kiosco/`):

```bash
cp .env.example .env
```

---

## 2. Levantar Base de Datos (PostgreSQL 16)

```bash
docker compose up -d
```

Verificá que el contenedor esté saludable (`healthy`):

```bash
docker compose ps
```

---

## 3. Levantar Backend (Spring Boot 3 + Flyway)

Desde `pausa-kiosco/backend/`:

```bash
# Windows (PowerShell / CMD)
.\mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
```

Al iniciar, Flyway ejecutará automáticamente `V1__init_schema.sql` y `V2__seed_minimo.sql`.
Podés verificar que la API responde en:

```bash
curl http://localhost:8080/api/v1/health
```

Para correr los tests y compilar el backend:

```bash
# Windows
.\mvnw.cmd test

# Linux / macOS
./mvnw test
```

---

## 4. Levantar Frontend (React + Vite + TailwindCSS)

Desde `pausa-kiosco/frontend/`:

```bash
npm install
npm run dev
```

Abrí `http://localhost:5173` en el navegador. La pantalla inicial consulta `GET /api/v1/health` (vía proxy de Vite hacia `:8080`) para confirmar conectividad.

Para verificar compilación y tipos de TypeScript:

```bash
npm run build
```

---

## Atajos de Navegación Base
| Atajo | Módulo |
| :--- | :--- |
| `Alt + V` | Ventas (POS) |
| `Alt + S` | Inventario |
| `Alt + C` | Tesorería |
| `Alt + T` | Turnos |
| `Alt + F` | Contactos y Fiados |
| `Alt + R` | Reportes |
| `Alt + G` | Configuración |
