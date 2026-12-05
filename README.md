# ⚙️ API REST y Microservicio de Telemetría · Nuevo California S.A.

[![Java](https://img.shields.io/badge/Java-21-ED8B00.svg)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0-6DB33F.svg)](https://spring.io/projects/spring-boot)
[![PostgreSQL + PostGIS](https://img.shields.io/badge/PostgreSQL%2016-PostGIS%203.6.4-336791.svg)](https://postgis.net/)
[![Render](https://img.shields.io/badge/Render-Deployed%20Live-46E3B7.svg)](https://transporte-california-api.onrender.com/api/v1/salud)

Backend central de la plataforma **TruxiGo / Nuevo California S.A.** construido con **Spring Boot (Java 21)** y **PostgreSQL 16 + PostGIS 3.6.4**. Gestiona autenticación JWT (conductores, pasajeros y administradores), seguridad por `X-API-Key`, consultas geoespaciales de rutas y paraderos (Líneas A y C, IDA/VUELTA), recepción de telemetría GPS en tiempo real, gestión de vueltas, privacidad anónima de pasajeros en espera y sincronización bidireccional con el Panel Web Django.

---

## 🔗 Ecosistema Completo y URLs en Producción

| Componente | Repositorio GitHub | URL en Producción |
|---|---|---|
| **API REST + Telemetría (este repo)** | [XsosaM/transporte-california-api](https://github.com/XsosaM/transporte-california-api) | https://transporte-california-api.onrender.com/api/v1/ |
| **Documentación Swagger / OpenAPI** | — | https://transporte-california-api.onrender.com/swagger-ui.html |
| **Panel Administrativo + PWA iOS (Django)** | [XsosaM/transporte-california-web](https://github.com/XsosaM/transporte-california-web) | https://gestion-transporte-california.onrender.com/ |
| **App Móvil Android (Kotlin + Compose)** | [XsosaM/truxigo-android](https://github.com/XsosaM/truxigo-android) | APKs `TruxiGo_Pasajero.apk` y `TruxiGo_Conductor.apk` |

---

## 🏛️ Diagrama de Arquitectura del Sistema

```mermaid
flowchart TB
    subgraph Clientes ["📱 Clientes Móviles y Web"]
        AppPasajero["TruxiGo Pasajero\n(Android · Kotlin + Compose)"]
        AppConductor["TruxiGo Conductor\n(Android · Foreground GPS + Room)"]
        PwaIos["TruxiGo Web / iOS PWA\n(/truxigo/ · Safari / Chrome)"]
        PanelWeb["Panel Administrativo Web\n(Django 5 + Gunicorn + WhiteNoise)"]
    end

    subgraph CloudBackend ["☁️ Backend en Render Cloud (Docker)"]
        ApiRest["API REST Spring Boot 4 (Java 21)\nJWT + API Key + PostGIS"]
        Telemetria["Módulo de Telemetría Inteligente\n(/api/telemetria/resumen · Circuit Breaker)"]
        ApiRest <--> Telemetria
    end

    subgraph DatosYServicios ["🗄️ Base de Datos y Servicios Externos"]
        NeonDB[("Neon PostgreSQL 16\n+ PostGIS 3.6.4 (EPSG:4326)")]
        Firebase["Firebase\n(Google Sign-In + FCM Push)"]
    end

    AppPasajero -->|"HTTPS REST + X-API-Key"| ApiRest
    AppConductor -->|"HTTPS REST + JWT Bearer"| ApiRest
    PwaIos -->|"HTTPS"| PanelWeb
    PanelWeb <-->|"Sincronización Bidireccional\n(X-API-Key Django)"| ApiRest
    ApiRest -->|"JDBC / JPA"| NeonDB
    AppPasajero -.-> Firebase
```

---

## 🗂️ Modelo Entidad-Relación (MER — PostgreSQL 16 + PostGIS 3.6.4)

```mermaid
erDiagram
    EMPRESAS ||--o{ LINEAS : opera
    EMPRESAS ||--o{ UNIDADES : posee
    EMPRESAS ||--o{ PERSONAL : emplea
    LINEAS ||--o{ RUTAS : tiene
    LINEAS ||--o{ UNIDADES : asignada_a
    RUTAS ||--o{ RUTA_PARADEROS : contiene
    PARADEROS ||--o{ RUTA_PARADEROS : pertenece_a
    RUTAS ||--o{ PROGRAMACION_TURNOS : programa
    UNIDADES ||--o{ PROGRAMACION_TURNOS : asignada_en
    PERSONAL ||--o{ PROGRAMACION_TURNOS : conduce
    PERSONAL ||--o| USUARIOS_CONDUCTORES : credencial_app
    RUTAS ||--o{ ALERTAS_RUTA : genera
    PROGRAMACION_TURNOS ||--o{ POSICIONES_GPS : registra

    EMPRESAS {
        int id PK
        varchar ruc UK
        varchar razon_social
        varchar estado
    }
    LINEAS {
        int id PK
        int empresa_id FK
        varchar letra_identificador
        varchar color_ruta
    }
    RUTAS {
        int id PK
        int linea_id FK
        varchar sentido
        numeric tarifa_regular
        geometry geom_trazado
        boolean activa
    }
    PARADEROS {
        int id PK
        varchar nombre
        varchar referencia
        geometry geom_ubicacion
    }
    RUTA_PARADEROS {
        int ruta_id FK
        int paradero_id FK
        int orden
    }
    UNIDADES {
        int id PK
        int empresa_id FK
        int linea_id FK
        varchar numero_padron
        varchar placa UK
        int capacidad_pasajeros
        date fecha_soat_vencimiento
        date fecha_revision_tecnica_vencimiento
        varchar estado
    }
    PERSONAL {
        int id PK
        int empresa_id FK
        varchar dni UK
        varchar nombres
        varchar apellidos
        varchar rol
        varchar numero_licencia
        date licencia_vencimiento
        varchar estado
    }
    USUARIOS_CONDUCTORES {
        int id PK
        int personal_id FK
        varchar username UK
        varchar password_hash
        boolean activo
    }
    PROGRAMACION_TURNOS {
        int id PK
        int ruta_id FK
        int unidad_id FK
        int personal_id FK
        date fecha
        time hora_salida_programada
        time hora_llegada_estimada
        time hora_salida_real
        time hora_llegada_real
        varchar estado
    }
    ALERTAS_RUTA {
        int id PK
        int incidencia_django_id
        int ruta_id FK
        varchar categoria
        varchar severidad
        varchar titulo
        text descripcion
        varchar ubicacion
        boolean activa
    }
    POSICIONES_GPS {
        bigint id PK
        int turno_id FK
        double latitud
        double longitud
        float velocidad_kmh
        timestamp registrado_en
    }
    USUARIOS_PASAJEROS {
        int id PK
        varchar email UK
        varchar nombre
        varchar password_hash
        boolean activo
    }
    USUARIOS_ADMIN {
        int id PK
        varchar username UK
        varchar password_hash
        varchar rol
        boolean activo
    }
```

---

## 📅 Diagrama GANTT del Proyecto (Metodología Ágil Scrum — 4 Sprints)

```mermaid
gantt
    title Cronograma de Ejecución Ágil — Sistema de Transporte Nuevo California S.A. (2026)
    dateFormat  YYYY-MM-DD
    axisFormat  %d/%m

    section Sprint 1 · Inception y Viabilidad
    Definición del proyecto y Agile Inception Deck       :done, s1a, 2026-08-28, 7d
    Product Backlog inicial (20 HU / 4 Épicas)           :done, s1b, 2026-09-04, 10d

    section Sprint 2 · Levantamiento y UX/UI
    Levantamiento administrativo Nuevo California        :done, s2a, 2026-09-16, 8d
    Wireframes Panel Web y App Móvil (DoR)               :done, s2b, 2026-09-24, 9d

    section Sprint 3 · BD Central, API e Interfaces
    MER y Base Central PostgreSQL + PostGIS              :done, s3a, 2026-10-05, 8d
    Interfaces Panel Web y App Android Compose           :done, s3b, 2026-10-05, 10d
    API REST Spring Boot (Endpoints iniciales)           :done, s3c, 2026-10-12, 11d
    Sprint Review y Retrospectiva Sprint 3               :milestone, m3, 2026-10-25, 0d

    section Sprint 4 · Integración E2E y Producción
    Seguridad JWT, API Key y Login Corporativo           :done, s4a, 2026-11-02, 5d
    Integración E2E (BD + API + Django + Android)        :done, s4b, 2026-11-07, 7d
    Despliegue en Render Cloud y Neon PostgreSQL         :done, s4c, 2026-11-14, 5d
    Pruebas UAT, Auditoría QA y Cierre Final             :done, s4d, 2026-11-19, 1d
```

---

## 🚀 Guía de Despliegue en Servidor

### 1. Variables de Entorno Requeridas
| Variable | Descripción |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<HOST>/<DB>?sslmode=require` (Neon / PostgreSQL 16 + PostGIS) |
| `SPRING_DATASOURCE_USERNAME` | Usuario de PostgreSQL |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña de PostgreSQL |
| `APP_JWT_SECRET` | Secreto HMAC-SHA256 (mínimo 32 caracteres) |
| `APP_API_KEY` | Clave `X-API-Key` para la App Android |
| `DJANGO_API_KEY` | Clave `X-API-Key` exclusiva para el Panel Web Django |
| `PORT` | Puerto HTTP (por defecto `8080`, inyectado automáticamente por Render) |

### 2. Despliegue con Docker (VPS / Servidor Linux / Render Cloud)
```bash
git clone https://github.com/XsosaM/transporte-california-api.git
cd transporte-california-api

# Construir imagen Docker multi-stage (Maven + Eclipse Temurin Java 21)
docker build -t transporte-california-api .

# Ejecutar contenedor conectado a PostgreSQL + PostGIS
docker run -d -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e SPRING_DATASOURCE_URL="jdbc:postgresql://HOST/neondb?sslmode=require" \
  -e SPRING_DATASOURCE_USERNAME="USER" \
  -e SPRING_DATASOURCE_PASSWORD="PASSWORD" \
  -e APP_JWT_SECRET="SECRETO_SEGURO_32_CHARS" \
  --name transporte-api transporte-california-api
```

### 3. Despliegue en Render Cloud (Producción actual — $0/mes)
1. Crear un **Web Service** en [Render](https://render.com/) conectado al repositorio `XsosaM/transporte-california-api` (rama `main`, entorno **Docker**).
2. Configurar las variables de entorno de la tabla anterior apuntando a la base **Neon PostgreSQL 16 + PostGIS**.
3. Verificar salud del despliegue:
   ```bash
   curl -H "X-API-Key: <APP_API_KEY>" https://transporte-california-api.onrender.com/api/v1/salud
   # Respuesta esperada: {"estado":"OK","postgis":"3.6.4","rutasActivas":4}
   ```

### 4. Ejecución Local para Desarrollo
```bash
./mvnw spring-boot:run
```

---

## 👥 Equipo de Desarrollo
- **Xander Sosa** ([@XsosaM](https://github.com/XsosaM)) — Scrum Master, Arquitectura Cloud, Seguridad JWT/API Key, Telemetría y Despliegue.
- **Royer Muñoz** ([@REMXX-02](https://github.com/REMXX-02)) — Modelado de datos y estructura base.
