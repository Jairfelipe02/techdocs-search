# Changelog

Todos los cambios notables de este proyecto se documentan en este archivo.

El formato está basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/)
y este proyecto adhiere a [Versionamiento Semántico](https://semver.org/lang/es/).

## [No publicado]

### Seguridad
- Se agregó autenticación por API key (cabecera `X-API-Key`) y sesión por cookie HttpOnly SameSite=Strict con rotación de sesión; toda la API exige credenciales salvo el login y el health check.
- Se agregó la pantalla de inicio de sesión, el guard de rutas y el interceptor del frontend; la clave no se almacena en el navegador.
- Se agregaron cabeceras de seguridad (CSP, HSTS, X-Frame-Options, Referrer-Policy, Permissions-Policy), defensa CSRF por cabecera y CORS restringido con credenciales.
- Se agregó limitación de peticiones por IP (con tope estricto en login y cargas), tope de conexiones SSE y límites de páginas y texto en PDF.
- Se actualizó Angular de 19.2 a 21.2.27 para corregir 7 vulnerabilidades (4 altas) en las librerías entregadas al navegador, y se migró al builder `@angular/build`, eliminando webpack-dev-server y sockjs; `npm audit --omit=dev` reporta 0 vulnerabilidades.
- Se fijaron las versiones exactas de las dependencias npm y se documentaron los hallazgos restantes de `npm audit` en herramientas de desarrollo.

### Agregado
- Se creó el backend Spring Boot 3.4 (Java 21) con carga asíncrona de documentos TXT, MD y PDF, extracción de texto con PDFBox y respuesta inmediata 202 con estado PROCESANDO.
- Se agregó la búsqueda de texto completo sobre un índice de texto de MongoDB con pesos, paginación y resaltado de fragmentos, sin uso de LIKE ni expresiones regulares en la consulta.
- Se agregó el stream SSE `/api/v1/events` que notifica los cambios de estado INDEXADO y ERROR de cada documento.
- Se agregó el manejo global de errores con ProblemDetail (RFC 7807), Correlation-ID y validación de formato, tamaño y firma de archivos.
- Se creó el frontend Angular con pantallas de carga, búsqueda y visor de documentos, y actualización reactiva por SSE.
- Se agregaron pruebas unitarias y de integración del backend (MongoDB embebido) y pruebas del frontend.
- Se agregaron Dockerfiles de backend y frontend y un `docker-compose.yml` para levantar el entorno unificado contra MongoDB Atlas.
- Se agregaron cinco documentos técnicos de ejemplo en `samples/` (Markdown, TXT y PDF) para la demostración de carga y búsqueda.
- Se agregó la documentación `docs/architecture.md`, `docs/ia.md` y el `README.md`.
