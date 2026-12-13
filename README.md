# APP-ESFOCAR

Aplicación móvil Android con backend propio para apoyar el estudio de asignaturas. Conecta a **estudiantes** y **docentes**: los docentes publican material, quizzes y casos, y los estudiantes los estudian, los resuelven (incluso sin conexión) y llevan sus propios documentos.

> Proyecto semestral desarrollado en equipo (fullstack: app Android + API REST).

## Características

**Estudiante**
- Registro e inicio de sesión, edición de perfil y foto de perfil sincronizada entre dispositivos.
- Selección de asignaturas y sincronización con el servidor.
- Acceso al material publicado por el docente.
- Quizzes: descarga, resolución **sin conexión** y sincronización posterior de los intentos.
- Casos de estudio con alternativas y retroalimentación.
- Documentos personales, también sincronizados entre dispositivos.
- Consulta de resúmenes en Wikipedia para explorar temas.

**Docente**
- Subida y eliminación de material (archivos de hasta 10 MB).
- Creación, edición, publicación y eliminación de quizzes.
- Creación y gestión de casos de estudio.

## Arquitectura

```
APP-ESFOCAR/
├── app/        # App Android (Kotlin + Jetpack Compose)
├── backend/    # API REST (Kotlin + Spring Boot)
└── release/    # APK de release
```

```
┌──────────────────────┐   HTTPS / JSON    ┌──────────────────────┐
│  App Android         │ ────────────────► │  API REST            │
│  Compose + Retrofit  │ ◄──────────────── │  Spring Boot (/api)  │
│  Room (caché local)  │                   │  JDBC + PostgreSQL   │
└──────────────────────┘                   └──────────────────────┘
```

La app guarda los datos en una base local (Room) para funcionar sin conexión y sincroniza con el servidor cuando hay red.

## Tecnologías

| Capa | Tecnologías |
|------|-------------|
| App Android | Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, Retrofit + Gson, Room (KSP), DataStore |
| Backend | Kotlin, Spring Boot (Web MVC), Spring JDBC, PostgreSQL, BCrypt (Spring Security Crypto) |
| Infraestructura | Docker (build multi-etapa), despliegue en Render |
| Pruebas | JUnit, MockK y coroutines-test (app); JUnit 5 y Mockito (backend) |

## API (resumen)

Todos los endpoints cuelgan de `/api`.

| Recurso | Ruta base | Descripción |
|---------|-----------|-------------|
| Autenticación | `/api/auth` | `login`, `registro`, `recuperar` |
| Cuenta | `/api/cuenta` | Perfil del usuario |
| Foto de perfil | `/api/usuarios/{alias}/foto` | Subir y obtener la foto |
| Asignaturas | `/api/asignaturas`, `/api/usuario/asignaturas` | Catálogo y asignaturas del usuario |
| Material | `/api/asignaturas/{id}/material`, `/api/material` | Material del docente |
| Quizzes | `/api/quizzes`, `/api/asignaturas/{id}/quizzes` | CRUD, publicación, descarga e intentos |
| Casos | `/api/casos` | Casos de estudio y respuestas |
| Documentos personales | `/api/documentos-personales` | Documentos del estudiante |
| Salud | `/api/salud`, `/api/salud/db` | Estado del servidor y de la base de datos |

## Cómo ejecutar

### Opción 1: instalar el APK (recomendada)

La forma más simple de probar la app es instalar el APK incluido en [`release/app-release.apk`](release/app-release.apk). Ya está configurado para conectarse al servidor desplegado en Render, así que **no necesitas levantar el backend**.

1. Descarga `release/app-release.apk` en tu teléfono Android (Android 13 o superior).
2. Ábrelo y, si el sistema lo pide, permite la instalación desde este origen.
3. Abre **ESFOCAR**, regístrate o inicia sesión y listo.

> El plan gratuito de Render suspende el servidor por inactividad, por lo que la primera petición puede tardar hasta ~1 minuto en responder.

### Opción 2: ejecutar desde el código (desarrollo)

Solo necesaria si quieres modificar el proyecto o usar tu propio servidor.

**Requisitos:** Android Studio (versión reciente), dispositivo o emulador con Android 13+ (`minSdk 33`), JDK 21 y una base de datos PostgreSQL para el backend.

#### Backend

1. Define las variables de entorno:

   | Variable | Descripción |
   |----------|-------------|
   | `DB_URL` | URL JDBC, por ejemplo `jdbc:postgresql://localhost:5432/esfocar` |
   | `DB_USER` | Usuario de la base de datos |
   | `DB_PASSWORD` | Contraseña de la base de datos |
   | `PORT` | Puerto del servidor (por defecto `8081`) |

2. Inicia la API:

   ```bash
   cd backend
   ./gradlew bootRun
   ```

3. Verifica que funciona en `http://localhost:8081/api/salud`.

**Con Docker:**

```bash
cd backend
docker build -t esfocar-api .
docker run -p 8081:8081 -e DB_URL=... -e DB_USER=... -e DB_PASSWORD=... esfocar-api
```

#### App Android

1. Abre la carpeta raíz del proyecto en Android Studio.
2. Si usas tu propio backend, ajusta `BASE_URL` en `app/src/main/java/caso_semestral/data/remote/ClienteApi.kt` (debe terminar en `/api/`). Por defecto apunta al servidor desplegado en Render.
3. Ejecuta la app en un emulador o dispositivo.

## Pruebas

```bash
# Backend
cd backend && ./gradlew test

# App (pruebas unitarias)
./gradlew :app:testDebugUnitTest
```

## Equipo

| Nombre | Rol |
|--------|-----|
| Antonella Aliaga | Fullstack (Android + backend) |
| Yaritxa Gonzalez | Fullstack (Android + backend) |
