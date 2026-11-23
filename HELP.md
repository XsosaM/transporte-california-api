# Transporte API

API REST de gestión y consulta del transporte público de Nuevo California.

## Requisitos

- JDK 21
- Maven Wrapper incluido
- Acceso a la base existente de Neon y sus variables de entorno

La API no crea ni modifica tablas. Hibernate valida el esquema (`ddl-auto: validate`); no se debe cambiar a `update` ni agregar migraciones.

## Configuración local

Configura estas variables en la ejecución de IntelliJ o en el entorno de la terminal. No guardes sus valores en Git:

```text
DB_USER=app_transporte
DB_PASSWORD=<contraseña proporcionada por el administrador de la base>
APP_API_KEY=<clave aleatoria de la aplicación>
JWT_SECRET=<secreto aleatorio de al menos 32 caracteres>
SPRING_PROFILES_ACTIVE=dev
```

El perfil `dev` es el predeterminado. La conexión usa SSL obligatorio (`sslmode=require`). El perfil `prod` deshabilita Swagger.

## Ejecutar y comprobar

En Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

En desarrollo, `GET /api/v1/salud` consulta PostGIS y el total de rutas activas:

```json
{
  "estado": "OK",
  "postgis": "3.6.2",
  "rutasActivas": 4
}
```

Los endpoints de pasajeros requieren el encabezado `X-API-Key` con el mismo valor configurado en `APP_API_KEY`:

- `GET /api/v1/rutas?empresaId=&lineaId=&page=0&size=20`
- `GET /api/v1/rutas/{id}/coordenadas`
- `GET /api/v1/paraderos?rutaId={id}`
- `GET /api/v1/paraderos/cercanos?lat=&lng=&limite=3`
- `POST /api/v1/rutas/buscar` con origen y destino como `{ "lat": ..., "lng": ... }`

La documentación OpenAPI está disponible en desarrollo en `/swagger-ui.html`.

## Modelo de datos y consultas implementados

Las nueve entidades JPA están mapeadas a las tablas existentes, con enums convertidos a los textos de la base y relaciones `ManyToOne` de carga diferida. `ruta_paraderos` se mapea con su propia columna `id`. Hibernate usa `ddl-auto: validate`; la API no crea ni modifica tablas.

El módulo de pasajeros implementa rutas paginadas, trazados GeoJSON, paraderos, búsqueda de rutas con distancias PostGIS y paraderos cercanos. Estos endpoints requieren `X-API-Key`; en Swagger (`/swagger-ui.html`) usa **Authorize** e ingresa el valor local de `APP_API_KEY`. La aplicación también ofrece `GET /api/v1/salud` en desarrollo.

## Acceso administrativo

`POST /api/v1/auth/login` recibe el username y la contraseña administrativa:

```json
{
  "username": "admin",
  "password": "<contraseña del usuario>"
}
```

La respuesta contiene un token JWT Bearer válido durante 8 horas (`expiraEnSegundos`), el usuario y el rol. Las contraseñas se verifican contra los hashes BCrypt almacenados en `usuarios_admin`; los usuarios inactivos no pueden iniciar sesión. Protege las siguientes solicitudes administrativas con `Authorization: Bearer <token>`.

Permisos configurados: administración y reportes solo para `ADMINISTRADOR`; asignaciones y consulta de turnos para `ADMINISTRADOR` o `DESPACHADOR`; iniciar/finalizar vuelta para `DESPACHADOR`; marcar controles para `INSPECTOR`; reportar incidencias para `INSPECTOR` o `DESPACHADOR`. Las rutas de esas operaciones se aplican cuando se implementen sus controladores.

### Unidades y personal

El CRUD está disponible solo para `ADMINISTRADOR`, usando `Authorization: Bearer <JWT>`. Los registros se crean y consultan únicamente dentro de la empresa asociada al usuario autenticado; no se recibe `empresaId` en el cuerpo.

- Unidades: `/api/v1/admin/unidades`
- Personal: `/api/v1/admin/personal`
- Ambos recursos tienen `GET` colección, `GET /{id}`, `POST`, `PUT /{id}` y `DELETE /{id}`.

El `POST` devuelve `201 Created` y el `Location` del recurso; el `DELETE` hace baja lógica (`De baja` para unidades, `Baja` para personal) para conservar los turnos relacionados. Los valores de estado y rol deben usar exactamente el texto de la base de datos. Para unidades se validan los límites de campos y capacidad positiva; una unidad con SOAT o revisión técnica vencidos no puede estar `Activo`. Para conductores, DNI debe tener ocho dígitos, se requieren los tres datos de licencia y una licencia vencida obliga estado `Suspendido`.

Los duplicados (`UNIQUE`) responden `409 Conflict`; referencias o restricciones inválidas (`FK`/`CHECK`) responden `400 Bad Request`. IDs o líneas fuera de la empresa del usuario responden `404 Not Found`.

Los hitos pendientes incluyen asignaciones y operaciones. Las tablas pendientes de SCRUM-75 y los endpoints que dependen de ellas no se crean ni se simulan aquí.

## Contrato de integración para la app Kotlin

Retrofit debe modelar las respuestas de la API, no las columnas de PostgreSQL. La API serializa DTO en `camelCase`; no devuelve las entidades ni las geometrías de la base directamente.

Usa estos endpoints y parámetros:

- `GET /api/v1/rutas?page=0&size=20&empresaId={id}&lineaId={id}`. La respuesta paginada contiene `content` y metadatos `totalPages`, `totalElements`, `number`, `size`. No admite `estado` ni `empresa_id`; solo incluye rutas activas.
- `GET /api/v1/rutas/{id}/coordenadas` devuelve GeoJSON Feature con `properties.rutaId`, `properties.letra`, `properties.sentido` y `geometry.coordinates` como pares `[lng, lat]`.
- `GET /api/v1/paraderos?rutaId={id}`. Sin `rutaId`, devuelve todos los paraderos. Cada objeto contiene `id`, `nombre`, `referencia`, `lat`, `lng`, `orden` y `tipo`.
- `GET /api/v1/paraderos/cercanos?lat={lat}&lng={lng}&limite=3` devuelve `id`, `nombre`, `distanciaM` y `rutas`.
- `POST /api/v1/rutas/buscar` recibe `{ "origen": { "lat": ..., "lng": ... }, "destino": { "lat": ..., "lng": ... } }`. Cada sugerencia contiene `rutaId`, `letra`, `sentido`, `tarifa`, `color`, `paraderoSubida`, `paraderoBajada`, `distanciaAPieM`, `tiempoAPieMin`, `paradas`, `tiempoEnBusMin`, `tiempoTotalMin`, `etaMin` y `enVivo`.

Todos los endpoints de pasajeros requieren `X-API-Key`. `GET /api/v1/rutas/cercanas`, `GET /api/v1/unidades/posicion` y el seguimiento en vivo no están implementados en este backend; no deben depender de ellos para la conexión real. Una clave incluida en el APK puede extraerse: no usar una clave de producción compartida como secreto del cliente. El registro/login local de pasajeros de la app tampoco autentica usuarios con `/api/v1/auth/login`, que es para roles administrativos.
