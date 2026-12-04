# Buscador y visor de documentos técnicos

Aplicación web para cargar documentos técnicos (TXT, Markdown y PDF) con metadatos, indexarlos en segundo plano, buscarlos con texto completo y leerlos sin descargarlos. El estado de cada carga se notifica en tiempo real.

| Capa | Tecnología |
|---|---|
| Backend | Java 21, Spring Boot 3.4, Spring Security, Spring Data MongoDB, Apache PDFBox |
| Base de datos y búsqueda | MongoDB Atlas con índice de texto (`$text`) |
| Frontend | Angular 21 (standalone, signals) |
| Tiempo real | Server-Sent Events (SSE) |

Documentación: [`docs/architecture.md`](docs/architecture.md) (arquitectura, decisiones, seguridad y escalabilidad) y [`docs/ia.md`](docs/ia.md) (uso de IA).

```
├── backend/     API Spring Boot
├── frontend/    Aplicación Angular
├── docs/        architecture.md, ia.md
├── samples/     Documentos técnicos de ejemplo (MD, TXT, PDF) para la demostración
├── docker-compose.yml
└── README.md
```

## Ramas

| Rama | Uso |
|---|---|
| `master` | Versión estable, equivale a producción. |
| `stage` | Versión candidata en validación. |
| `develop` | Integración del desarrollo en curso. |

El flujo es `develop` → `stage` → `master`, mediante pull requests.

---

## Guía rápida para el evaluador

### Credenciales de acceso

La aplicación necesita dos secretos, que **no están en el repositorio** para no exponerlos:

| Secreto | Para qué sirve |
|---|---|
| `MONGODB_URI` | Conexión a la base de datos en MongoDB Atlas. |
| `API_KEYS` | Clave de acceso: es la que se escribe en la pantalla de inicio de sesión. |

**El candidato le enviará por un canal privado (correo o chat) el archivo `backend/.env`** ya configurado con ambos valores. Con ese archivo no necesita crear nada en Atlas. Si prefiere usar su propia base de datos, vea [Configuración con su propia base de datos](#configuración-con-su-propia-base-de-datos).

### Requisitos

- **JDK 21.** Verifique con `java -version`. Si tiene otro JDK por defecto, apunte `JAVA_HOME` al 21.
- **Node.js 20.19+, 22.12+ o 24+** (lo exige Angular 21) y npm. Verifique con `node -v`.
- No hace falta instalar Maven: el proyecto trae Maven Wrapper (`mvnw`).

### Pasos (Windows PowerShell)

**1. Clonar el repositorio**

```powershell
git clone https://github.com/Jairfelipe02/techdocs-search.git
cd techdocs-search
```

**2. Copiar el archivo de credenciales**

Guarde el archivo `.env` recibido en la carpeta `backend\`, con el nombre exacto `.env`:

```
techdocs-search\backend\.env
```

**3. Arrancar el backend** (terminal 1)

```powershell
cd backend
$env:JAVA_HOME = "C:\ruta\a\su\jdk-21"   # solo si su JDK por defecto no es el 21
.\mvnw.cmd spring-boot:run
```

En macOS o Linux use `./mvnw spring-boot:run`. El backend debe ejecutarse desde la carpeta `backend`, porque ahí lee el `.env`. Está listo cuando aparece `Started TechDocsApplication`. Para comprobarlo:

```powershell
curl.exe http://localhost:8080/actuator/health
# {"status":"UP"}
```

**4. Arrancar el frontend** (terminal 2)

```powershell
cd frontend
npm install
npm start
```

**5. Ingresar a la aplicación**

1. Abra <http://localhost:4200>.
2. En **Clave de acceso** escriba el valor de `API_KEYS` del archivo `.env` (lo que va después de `API_KEYS=`).
3. Pulse **Ingresar**.

Tras 10 intentos fallidos en un minuto, el inicio de sesión se bloquea durante un minuto.

### Qué probar

1. **Buscar.** La base ya tiene documentos de ejemplo. Arriba a la derecha debe aparecer **En vivo** en verde (conexión en tiempo real). Pruebe estas búsquedas:

   | Búsqueda | Qué demuestra |
   |---|---|
   | `kafka` | Varios resultados ordenados por relevancia, con resaltado |
   | `"circuit breaker"` | Frase exacta |
   | `kafka -pagos` | Exclusión de un término |
   | `latencia` | Búsqueda dentro de un PDF |

   Cada resultado muestra el tiempo de respuesta en milisegundos.
2. **Cargar.** Suba uno o varios archivos de la carpeta `samples/` (o propios: `.txt`, `.md`, `.pdf`, máximo 10 MB) con autor, categoría y versión. La respuesta es inmediata y cada archivo aparece como *Procesando…*.
3. **Tiempo real.** Sin refrescar la página, el estado cambia a *Indexado* (o *Error*) y aparece un aviso. Llega por SSE, sin polling.
4. **Visor.** Abra un resultado para ver los metadatos y el contenido con formato.
5. **Seguridad.** Pulse **Salir** e intente volver a una página: la aplicación lo devuelve al login. Sin credenciales, la API responde 401.

### Problemas comunes

| Síntoma | Causa y solución |
|---|---|
| El backend no arranca: `Defina la variable API_KEYS…` | Falta `backend\.env` o está en otra carpeta. Revise el paso 2 y ejecute el backend desde `backend`. |
| El backend no arranca: `Timed out` o `MongoSocket…` | Su IP no está autorizada en Atlas. Pida al candidato que la agregue o use su propia base de datos. |
| `Unsupported class file major version` o error de compilación | No se está usando el JDK 21. Revise `JAVA_HOME`. |
| `npm install` falla por versión de Node | Instale Node 20.19+, 22.12+ o 24+. |
| El login dice "Credenciales inválidas" | La clave no coincide con `API_KEYS`. Cópiela sin espacios. |
| Arriba aparece "Sin conexión" | El backend no está corriendo o se reinició. Recargue la página. |

---

## Configuración con su propia base de datos

### 1. Crear la base de datos en MongoDB Atlas

1. En <https://cloud.mongodb.com> cree un clúster gratuito (M0).
2. En **Database Access** cree un usuario con contraseña y rol de lectura y escritura. Use una contraseña solo con letras y números; los caracteres `@ : / ? # %` deben codificarse en la URI.
3. En **Network Access** agregue su IP actual. Evite `0.0.0.0/0` (cualquier IP).
4. En **Connect > Drivers** copie la cadena de conexión, reemplace `<db_password>` por la contraseña y agregue el nombre de la base de datos `techdocs`:

   ```
   mongodb+srv://<usuario>:<password>@<cluster>.mongodb.net/techdocs?retryWrites=true&w=majority
   ```

No hace falta crear colecciones ni índices: la aplicación crea la colección `documents` y su índice de texto al arrancar. También sirve un MongoDB local: `mongodb://localhost:27017/techdocs`.

### 2. Crear `backend/.env`

```powershell
cd backend
copy .env.example .env
notepad .env
```

| Variable | Descripción | Valor por defecto |
|---|---|---|
| `MONGODB_URI` | Cadena de conexión de MongoDB | `mongodb://localhost:27017/techdocs` |
| `API_KEYS` | **Obligatoria.** Una o más claves de acceso separadas por coma, mínimo 24 caracteres. La aplicación no arranca sin ella. | ninguno |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos (separados por coma) | `http://localhost:4200` |
| `PORT` | Puerto del backend | `8080` |
| `SESSION_COOKIE_SECURE` | `true` cuando se sirva por HTTPS | `false` |

Genere una clave con PowerShell y péguela en `API_KEYS`:

```powershell
$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

`.env` está en `.gitignore`: nunca suba la cadena de conexión ni la clave al repositorio.

### 3. Ejecutar y cargar datos de ejemplo

Siga los pasos 3 a 5 de la guía rápida. Su base estará vacía: cargue los archivos de `samples/` desde la pantalla **Cargar**.

### Opción con Docker Compose

Requiere Docker. Levanta backend y frontend; la base de datos sigue siendo Atlas.

```powershell
copy .env.example .env      # en la raíz del proyecto: complete MONGODB_URI y API_KEYS
docker compose up --build
```

Frontend en <http://localhost:4200> y backend en <http://localhost:8080>.

---

## Pruebas automáticas

```powershell
# Backend: 66 pruebas. Las de integración usan un MongoDB embebido (no necesitan Atlas ni Docker).
# La primera ejecución descarga el binario de MongoDB.
cd backend
.\mvnw.cmd test

# Frontend: 73 pruebas con cobertura
cd frontend
npx ng test --watch=false --browsers=ChromeHeadless --code-coverage
```

Si Chrome no está en el `PATH`, defina `CHROME_BIN` con la ruta de `chrome.exe`.

## API

Base: `/api/v1`. Los errores siguen RFC 7807 e incluyen `correlationId`.

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/documents` | Carga `multipart/form-data` con las partes `file` y `metadata` (JSON). Responde `202` con `{id, status: "PROCESANDO"}`. |
| `GET` | `/documents/search?q=&page=&size=` | Búsqueda de texto completo con paginación y fragmentos resaltados (`<mark>`). Incluye `tookMs`. |
| `GET` | `/documents?page=&size=` | Listado de documentos, del más reciente al más antiguo. |
| `GET` | `/documents/{id}` | Metadatos y contenido del documento. |
| `GET` | `/events` | Stream SSE. Evento `document-status` con `{documentId, status, errorMessage}`. |
| `POST` | `/auth/login` | Recibe `{"apiKey": "..."}` y abre una sesión con cookie `HttpOnly`. Responde `204`. |
| `POST` | `/auth/logout` | Cierra la sesión. |
| `GET` | `/auth/me` | `204` si la sesión es válida, `401` si no. |
| `GET` | `/actuator/health` | Estado del servicio (público). |

**Autenticación.** Todas las rutas, salvo `/auth/login` y `/actuator/health`, exigen credenciales. Hay dos formas:
- **Navegador:** iniciar sesión en `/auth/login`. La cookie es `HttpOnly`, `SameSite=Strict`, y las peticiones que modifican datos deben llevar `X-Requested-With: XMLHttpRequest` (lo agrega el frontend).
- **Clientes programáticos:** enviar la cabecera `X-API-Key: <clave>` en cada petición, sin cookies.

Los errores 401 (sin credenciales), 403 (cabecera anti-CSRF ausente), 429 (límite de peticiones) y 503 (capacidad agotada) usan el mismo formato RFC 7807.

Límites: formatos `.txt`, `.md`, `.pdf`; máximo 10 MB por archivo.

Ejemplo de carga:

```bash
curl -X POST http://localhost:8080/api/v1/documents \
  -H "X-API-Key: $API_KEY" \
  -F "file=@samples/arquitectura-pagos-eventos.md" \
  -F 'metadata={"title":"Arquitectura de pagos","author":"Ana","category":"Arquitectura","tags":["kafka"],"version":"1.0.0"};type=application/json'
```

Ejemplo de búsqueda (admite `"frase exacta"` y `-excluir`):

```bash
curl -H "X-API-Key: $API_KEY" "http://localhost:8080/api/v1/documents/search?q=kafka&page=0&size=10"
```

## Limitaciones

Están documentadas en [`docs/architecture.md`](docs/architecture.md#7-limitaciones-conocidas). La principal: la autenticación es una API key compartida, sin usuarios ni roles.

## Autor

Jair Felipe Sanchez
