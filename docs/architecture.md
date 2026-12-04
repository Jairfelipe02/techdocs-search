# Arquitectura: Buscador y visor de documentos técnicos

## 1. Diagrama de arquitectura y flujo

```mermaid
flowchart LR
    subgraph Browser["Frontend (Angular 21)"]
        UP[Pantalla Cargar]
        SE[Pantalla Buscar]
        VI[Visor de documento]
        RT[RealtimeService<br/>EventSource]
    end

    subgraph API["Backend (Spring Boot 3.4 / Java 21)"]
        CT[DocumentController<br/>REST /api/v1]
        EV[EventsController<br/>SSE /api/v1/events]
        DS[DocumentService]
        SS[SearchService]
        PR[DocumentProcessor<br/>@Async - pool acotado]
        EX[TextExtractorRegistry<br/>TXT/MD - PDF]
        HUB[SseHub]
    end

    DB[(MongoDB Atlas<br/>colección documents<br/>índice de texto ponderado)]

    UP -- "POST multipart (archivo + metadata)" --> CT
    CT --> DS
    DS -- "1. guarda PROCESANDO" --> DB
    CT -- "2. 202 + id + PROCESANDO" --> UP
    DS -- "3. encola" --> PR
    PR --> EX
    PR -- "4. guarda texto + INDEXADO/ERROR<br/>(actualiza el índice)" --> DB
    PR -- "5. publica evento" --> HUB
    HUB -- "SSE document-status" --> EV
    EV --> RT
    RT --> UP
    RT --> SE
    RT --> VI
    SE -- "GET /documents/search?q=" --> CT
    CT --> SS
    SS -- "$text + textScore + paginación" --> DB
    VI -- "GET /documents/{id}" --> CT
```

### Secuencia de una carga

```mermaid
sequenceDiagram
    participant U as Usuario (Angular)
    participant A as API Spring Boot
    participant P as DocumentProcessor (@Async)
    participant M as MongoDB
    participant H as SseHub

    U->>H: GET /events (SSE abierto al iniciar la app)
    U->>A: POST /documents (archivo + metadata)
    A->>A: valida formato, tamaño y firma del archivo
    A->>M: insert (status = PROCESANDO)
    A-->>U: 202 Accepted {id, PROCESANDO}
    A->>P: process(id, bytes)
    P->>P: extrae y normaliza el texto
    P->>M: save (content + status = INDEXADO)
    P->>H: publish(DocumentStatusEvent)
    H-->>U: event: document-status {id, INDEXADO}
    U->>U: actualiza estado y avisa al usuario
```

## 2. Justificación de decisiones

| Decisión | Elección | Motivo |
|---|---|---|
| Backend | Spring Boot 3.4, Java 21 | Opción permitida por el enunciado. Soporta `@Async` con pool acotado, `SseEmitter` y Spring Security sin infraestructura adicional. |
| Frontend | Angular 21 (standalone, signals, OnPush, builder `@angular/build` con esbuild/Vite) | Opción permitida por el enunciado. `HttpClient` y RxJS vienen incluidos, sin librerías de estado externas. |
| Base de datos y motor de búsqueda | MongoDB (Atlas) con índice de texto (`$text`) | Una sola pieza de infraestructura para persistir y buscar. La prueba permite explícitamente Mongo Text Index. |
| Parseo de PDF | Apache PDFBox 3 | Librería mantenida, sin servicios externos. |

### Cómo se cumple el requisito de 1 segundo sin `LIKE`

- La búsqueda usa el operador `$text` contra un **índice de texto** con pesos: título 10, etiquetas 5, autor 3, categoría 3, contenido 1. No hay `regex`, `LIKE` ni escaneo de colección.
- El índice se declara en la entidad (`@TextIndexed`) y se crea al arrancar (`auto-index-creation`).
- El orden es por relevancia (`textScore`) y la consulta usa `skip/limit`, de modo que solo se devuelve una página.
- El **resaltado** se calcula en la aplicación sobre los documentos de la página devuelta (máximo 50). No se resalta el resto de la colección.
- El texto se escapa como HTML antes de insertar `<mark>`, de modo que el contenido del documento no puede inyectar marcado.
- Solo se buscan documentos `INDEXADO`. Los que están en `PROCESANDO` o `ERROR` no aparecen.
- La API devuelve `tookMs` (tiempo medido en el servidor) para poder verificar el requisito en la demostración.

**Verificación incluida:** la prueba de integración `searchStaysUnderOneSecondWithLargeCorpus` carga 3000 documentos de unas 250 palabras contra un MongoDB real y exige que la búsqueda completa (HTTP incluido) tarde menos de 1000 ms en el peor de 5 intentos. Es una medición en una máquina de desarrollo con MongoDB local.

**Medición contra MongoDB Atlas (clúster M0 gratuito, red de oficina):** con un documento indexado, `tookMs` en el servidor fue de 169 a 253 ms y la ida y vuelta HTTP completa de 180 a 335 ms, por debajo del techo de 1 s. La mayor parte es latencia de red hacia Atlas. Falta repetir la medición con un volumen grande de documentos en Atlas.

**Sobre el rango 400 ms a 1000 ms:** se interpreta como el techo de 1 s. Una búsqueda más rápida cumple. No se agrega espera artificial para llegar a 400 ms.

### Elecciones de modelado

- **Idioma del índice `none`:** evita el stemming y la eliminación de palabras vacías, así que las frases exactas (`"event sourcing"`) y los términos técnicos se buscan tal cual. Cuesta no encontrar variantes (`servicio` frente a `servicios`).
- **Sintaxis de consulta:** se pasa a `$text` tal cual, por lo que el usuario puede usar `"frase exacta"` y `-excluir`.
- **Entidad inmutable (`record`):** los cambios de estado crean una copia (`indexed`, `failed`).

## 3. Estrategia de tiempo real

Se eligió **Server-Sent Events** en lugar de WebSocket porque el flujo es de una sola dirección (servidor a cliente), funciona sobre HTTP normal y `EventSource` reconecta solo.

1. Al cargar la aplicación, `RealtimeService` abre `GET /api/v1/events`. El backend registra un `SseEmitter` en `SseHub`.
2. Al terminar de procesar, `DocumentProcessor` publica un `DocumentStatusEvent` `{documentId, status, errorMessage}` con el nombre de evento `document-status`.
3. `SseHub` lo envía a todos los suscriptores. Un latido (`ping` cada 25 s) mantiene viva la conexión frente a proxies.
4. En el frontend, tres consumidores reaccionan sin polling:
   - `UploadTrackerService` actualiza la lista de cargas y muestra un aviso de éxito o error.
   - La pantalla de búsqueda refresca el listado de recientes.
   - El visor recarga el documento si es el que se está procesando.
5. **Condición de carrera:** si el evento llega antes de que termine la respuesta HTTP de la carga, `track()` consulta el estado una sola vez. Es una reconciliación puntual, no polling.

## 4. Escalabilidad

| Cuello de botella | Estado actual | Evolución ante crecimiento masivo |
|---|---|---|
| Búsqueda | Índice de texto de MongoDB en un solo clúster | Réplicas de lectura para repartir búsquedas. Si hace falta fuzzy, sinónimos o stemming por idioma, pasar a **Atlas Search** (Lucene) sin cambiar el modelo. |
| Volumen de datos | Un documento por archivo, con el texto completo | **Sharding** por categoría o hash del `_id`. Para textos muy grandes, dividir el contenido en fragmentos (colección `chunks`) y evitar el límite de 16 MB por documento. |
| Procesamiento | Pool de hilos acotado dentro de la API. Con la cola llena responde 503 (contrapresión) | Mover el procesamiento a una cola (SQS, Kafka o RabbitMQ) con workers independientes que escalen aparte de la API. |
| Archivos | Los bytes viajan en memoria hacia el procesador y no se guardan | Subida directa a almacenamiento de objetos (S3 o GCS) con URL prefirmada. El worker lee de ahí. |
| Tiempo real | `SseHub` en memoria: solo notifica a los clientes conectados a la misma instancia | Con varias instancias, propagar los eventos con **Change Streams de MongoDB** (soportados en Atlas) o Redis Pub/Sub, y que cada instancia los reenvíe a sus clientes SSE. |
| API | Sin estado, escala horizontal tras un balanceador | Auto-escalado en Kubernetes. Las conexiones SSE son largas, así que conviene un balanceo que lo tenga en cuenta. |

## 5. Manejo de errores y calidad

- `GlobalExceptionHandler` devuelve `ProblemDetail` (RFC 7807) con un `correlationId`. Los errores inesperados responden un mensaje genérico y el detalle queda solo en el log.
- `CorrelationIdFilter` propaga o genera `X-Correlation-Id`.
- La carga valida extensión, tamaño (10 MB), firma del contenido (`%PDF-` para PDF, sin bytes nulos para texto) y sanea el nombre del archivo.
- Los metadatos se validan con Jakarta Validation. Los errores se devuelven por campo.
- La configuración sale de variables de entorno (`MONGODB_URI`, `CORS_ALLOWED_ORIGINS`, `PORT`) y de un `.env` opcional que no se versiona.
- Estructura: `api` (controladores y DTOs) → `service` (casos de uso) → `repository`, con el dominio y las estrategias de extracción de texto en paquetes propios.

## 6. Seguridad

### Autenticación y sesión

- **Toda la API exige credenciales**, salvo `POST /auth/login` y `GET /actuator/health`. Sin ellas responde 401.
- **API key** configurada en `API_KEYS` (mínimo 24 caracteres, sin valor por defecto: la aplicación no arranca sin ella). El servidor solo guarda el hash SHA-256 y compara en tiempo constante.
- **Dos modos de acceso:**
  - Clientes programáticos: cabecera `X-API-Key` en cada petición, sin sesión.
  - Navegador: `POST /auth/login` con la clave. El servidor crea una sesión, rota su identificador (anti fijación) y la entrega en una cookie `HttpOnly`, `SameSite=Strict` (y `Secure` con `SESSION_COOKIE_SECURE=true`). **La clave no se guarda en el navegador** (ni `localStorage` ni `sessionStorage`).
- **SSE** usa la misma cookie (`EventSource` con `withCredentials`). Si la sesión vence, el servidor responde 401, el frontend lo detecta y lleva al login.

### Defensas

| Riesgo | Control |
|---|---|
| Acceso sin credenciales | Spring Security: `anyRequest().authenticated()`. Prueba de integración sobre todas las rutas. |
| Fuerza bruta del login | Límite de 10 intentos por minuto por IP (429 con `Retry-After`) y mensaje genérico, igual para clave inexistente o incorrecta. |
| Abuso de la API | Límites por minuto y por IP: 300 en general y 30 cargas. |
| CSRF con cookie de sesión | `SameSite=Strict`, CORS limitado al origen configurado y cabecera obligatoria `X-Requested-With` en peticiones que modifican datos. Un sitio externo no puede enviarla sin pasar por CORS. El CSRF de Spring se deshabilitó a propósito porque ya lo cubren estos tres controles. |
| XSS | CSP `default-src 'none'` en la API, CSP en nginx, escape del HTML del documento antes de resaltar y visor que pinta texto, no HTML. |
| Cabeceras | `X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Permissions-Policy` y HSTS (en HTTPS). |
| Agotar conexiones SSE | Máximo de 200 conexiones; la siguiente recibe 503. |
| PDF o texto abusivo | Máximo de 1000 páginas y 5 millones de caracteres por documento, además de 10 MB por archivo. |
| Archivos disfrazados | Validación de la firma real del contenido, no solo de la extensión. |
| Fuga de información | Errores genéricos con `correlationId`; el detalle queda solo en el log. La clave nunca se imprime (`toString` enmascarado). |
| Secretos | Solo por variables de entorno o `.env` fuera del repositorio. |
| Contenedores | El backend corre sin root. |

### Dependencias

- Maven: Spring Boot 3.4.5 gestiona las versiones. Las librerías adicionales (PDFBox, Flapdoodle) tienen versión fija.
- npm: todas las versiones están fijadas (sin `^` ni `~`) con `package-lock.json`.
- **Se subió Angular de 19.2 a 21.2.27** porque la 19 tenía 7 vulnerabilidades (4 altas) en las librerías que se entregan al navegador. Las migraciones automáticas no requirieron cambios de código.
- **Se migró al builder `@angular/build`** (esbuild/Vite). El builder anterior arrastraba webpack-dev-server y sockjs, con hallazgos altos y uno crítico, y eliminarlo quitó 379 paquetes.
- **Resultado de `npm audit`:**

  | Alcance | Hallazgos |
  |---|---|
  | Código que se entrega al navegador (`npm audit --omit=dev`) | **0** |
  | Herramientas de desarrollo | 11 (10 moderados, 1 alto) |

  Los 11 restantes están en dependencias internas del CLI de Angular que se usan para instalar y empaquetar paquetes (`tar`, `glob`, `minimatch`, `pacote`, `sigstore`). No se ejecutan en el navegador ni en el servidor desplegado. El parche solo existe en versiones mayores nuevas de esas librerías que el CLI todavía no soporta, así que forzarlas podría romper la herramienta. Se resuelven cuando Angular publique un CLI que las adopte.

## 7. Limitaciones conocidas

- **La autenticación es una API key compartida.** No hay usuarios individuales, roles ni auditoría por persona, y todos los usuarios ven todos los documentos. Para producción se requiere el IdP de la organización (OIDC/JWT) y que los eventos SSE se filtren por usuario.
- El limitador de peticiones es en memoria: con varias instancias cada una cuenta por separado. Se resuelve con un contador compartido (Redis) o en el API Gateway. Detrás de un proxy hay que configurar `server.forward-headers-strategy` para que la IP sea la del cliente.
- Las sesiones también son en memoria de cada instancia. Con varias instancias se necesita sesión compartida o afinidad.
- Un solo índice de texto por colección. El idioma es único (`none`).
- El conteo total de resultados ejecuta una segunda consulta `$text`. Con colecciones muy grandes conviene limitar o estimar el total.
- Los documentos en `PROCESANDO` se pierden si la aplicación se reinicia a mitad del procesamiento (los bytes solo están en memoria). Una cola persistente lo resuelve.
- El visor muestra los PDF como texto extraído, sin conservar el diseño original.
