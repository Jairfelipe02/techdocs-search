# Uso de Inteligencia Artificial

Este documento describe con transparencia cómo se usó IA durante la resolución de la prueba, qué decidió el candidato y cómo se validó lo generado.

## 1. Herramientas utilizadas

| Herramienta | Uso |
|---|---|
| **Kiro** (asistente de IA integrado en el IDE, modelo seleccionado automáticamente por la herramienta) | Propuesta de arquitectura, generación de código backend y frontend, pruebas, diagnóstico de errores, auditoría de seguridad y redacción de la documentación. |

No se usaron otras herramientas de IA.

## 2. Casos de uso de IA

| Etapa | Qué hizo la IA | Qué decidió el candidato |
|---|---|---|
| Análisis del enunciado | Resumió las historias de usuario y propuso un stack con alternativas. | Eligió Spring Boot, Angular y MongoDB en lugar de la primera propuesta (FastAPI y PostgreSQL). |
| Entorno de trabajo | Detectó JDK 17 y 21 instalados, Maven ausente y Docker apagado. Propuso Maven Wrapper y MongoDB embebido para las pruebas. | Pidió trabajar sin Docker, con Java 21 y MongoDB Atlas. |
| Boilerplate | Proyecto Maven, configuración de Spring, scaffolding de Angular, DTOs y servicios HTTP. | — |
| Lógica de negocio | Validación de cargas, extracción de texto, procesamiento asíncrono, índice de texto, resaltado y hub SSE. | — |
| Pruebas | Pruebas unitarias y de integración del backend (MongoDB embebido real, incluida la medición con 3000 documentos) y pruebas del frontend. | — |
| Seguridad | Auditó la aplicación y listó lo que tenía y lo que faltaba. | Pidió autenticación con API key y un login en el frontend, por tratarse de una prueba para el sector financiero. Aprobó subir Angular a la versión 21 para corregir vulnerabilidades. |
| Docker | Generó Dockerfiles multi-etapa y `docker-compose.yml`. | Lo pidió al confirmar que el enunciado lo lista como deseable. |
| Datos de prueba | Redactó cinco documentos técnicos de ejemplo (MD, TXT y PDF) en `samples/`. | Los pidió para probar la búsqueda. |
| Resolución de errores | Diagnosticó y corrigió los fallos de la sección 4. | — |
| Documentación | Redactó `architecture.md`, `README.md` y este archivo. | Pidió completar la guía de ejecución para que el evaluador pueda acceder sin problemas. |

## 3. Prompts clave y cómo se refinaron

1. **Prompt inicial:** el PDF completo de la prueba con la petición *"necesito hacer esta prueba técnica, ayúdeme con eso"*.
   - Resultado: la IA no empezó a programar; propuso un stack (FastAPI, PostgreSQL FTS y Angular) y preguntó por el stack, la ruta y el autor.
2. **Cambio de stack:** *"No, vamos a hacer con Spring Boot, Angular y Mongo"*.
   - Refinamiento: el motor de búsqueda pasó a ser un índice de texto de MongoDB (`$text`), permitido por la HU-02. Como `$text` no ofrece resaltado, se implementó en la aplicación.
3. **Restricciones de entorno:** *"no usemos Docker, use Java 21 y lo instalamos o lo ejecutamos con IDEA, y vamos a usar Mongo cloud"*.
   - Refinamiento: se usó el JDK 21 que ya estaba instalado y Maven Wrapper. Para que las pruebas no dependan de Atlas ni de Docker, se agregó un MongoDB embebido (Flapdoodle).
4. **Docker como entregable:** *"¿en el documento dicen de Docker? Si es así, hágalo"*.
   - Refinamiento: se agregó `docker-compose.yml` solo con backend y frontend, porque la base de datos es Atlas.
5. **Seguridad:** *"¿en temas de seguridad sí está la app?"* y luego *"sí, con API key y en el front un login, ya que esta prueba es de Davivienda"*.
   - Refinamiento: la IA primero listó lo que había y lo que faltaba, sin cambiar nada. Después implementó la API key con sesión por cookie `HttpOnly` (la clave no queda guardada en el navegador), defensa CSRF, límite de intentos de login, cabeceras de seguridad y topes de recursos.
6. **Vulnerabilidades de dependencias:** *"sí"* (subir Angular a la 21).
   - Refinamiento: se subió por pasos (19 → 20 → 21), con compilación y pruebas completas después de cada uno.
7. **Credenciales en la documentación:** se pidió documentar cómo correr la app *"incluyendo la credencial de acceso"*.
   - Refinamiento: la IA advirtió que publicar la contraseña de Atlas en el repositorio es un riesgo. Se acordó documentar el procedimiento completo en el README y entregar las credenciales por un canal privado.

## 4. Validación humana

### Validado ejecutando, no solo leyendo

- **Backend:** 66 pruebas en verde, entre ellas 12 de seguridad contra la aplicación real (sin credenciales, clave inválida, cookie de sesión, CSRF, CORS, límite de intentos y cabeceras).
- **Frontend:** compilación de producción y 73 pruebas en Chrome headless, con 98 % de cobertura de statements.
- **Flujo real contra MongoDB Atlas:** carga, indexación asíncrona, evento en tiempo real y búsqueda. La búsqueda respondió entre 169 y 253 ms en el servidor.
- **Prueba manual en el navegador:** el candidato creó el clúster de Atlas, ejecutó la aplicación y probó login, carga, búsqueda y visor con los documentos de `samples/`.

### Errores de la IA y cómo se detectaron

| Problema | Cómo se detectó | Corrección |
|---|---|---|
| Archivos Java escritos con BOM UTF-8 por el shell de Windows y con las líneas en blanco eliminadas | `javac` falló con `illegal character '\ufeff'` | Se reescribieron y se eliminó el BOM con un script. |
| Un comando antiguo del shell volvió a ejecutarse y sobrescribió archivos ya corregidos | Los mismos errores reaparecieron con marcas de tiempo anteriores | Se reescribieron y se verificó que no quedara ningún BOM antes de compilar. |
| Las pruebas del controlador (`@WebMvcTest`) no registraban `AppProperties` | 10 pruebas en error | Se reemplazó `@ConfigurationPropertiesScan` por `@EnableConfigurationProperties(AppProperties.class)`. |
| Al agregar seguridad, el slice cargaba `AuthController` sin su `ApiKeyService` | 10 pruebas en error | Se agregó el mock del servicio. |
| Una aserción de `X-Correlation-Id` dejó de cumplirse al desactivar los filtros en el slice | 1 prueba en rojo | Se movió a la prueba de integración, donde los filtros sí se ejecutan. |
| Una plantilla de la pantalla de búsqueda quedó a medias | Revisión del propio código generado | Se reescribió completa. |
| El mock de `Router` no era compatible con `RouterLink` | 6 pruebas fallaron | Se usó el router real con `navigate` espiado. |
| La actualización de Angular falló varias veces: cortes de red, un `package-lock.json` que seguía apuntando a la 19, un `ng update` que intentó bajar un CLI 22 incompatible con el Node instalado y un archivo bloqueado | Errores `ECONNRESET`, `ERESOLVE`, `EBUSY` y de versión de Node | Se respaldaron los archivos antes de cada paso, se regeneró el lock y se usó el CLI fijo de cada versión. |
| El comando documentado para generar la API key no existía en Windows PowerShell 5.1 | Falló al generar la clave real | Se corrigió en el README y en los `.env.example`. |
| `npm audit fix` no corrigió los hallazgos de las herramientas de desarrollo | El conteo casi no bajó | El parche solo existe en versiones mayores que el CLI no soporta. Se decidió no forzarlas y se documentó. |

### Decisiones revisadas críticamente

- **Seguridad del resaltado:** el HTML del documento se escapa antes de insertar `<mark>`, y una prueba lo comprueba.
- **Secretos:** la cadena de Atlas y la API key solo existen en `backend/.env`, que no se versiona. Antes del primer commit se verificó que ningún archivo del repositorio contuviera credenciales.
- **Dependencias:** versiones fijas en Maven y npm. Con Angular 21 hay 0 vulnerabilidades en el código que llega al navegador.
- **Rango 400 ms a 1 s:** se interpretó como techo, sin agregar esperas artificiales. Está explicado en `architecture.md`.
- **Límites conocidos:** la autenticación es una clave compartida, sin usuarios ni roles, y la búsqueda distingue acentos. Ambos están documentados, con la mejora propuesta, en `architecture.md`.
