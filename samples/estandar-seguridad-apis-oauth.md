# Estándar de seguridad para APIs: OAuth 2.0 y JWT

## Alcance

Toda API expuesta a canales digitales (app móvil, portal web y aliados) debe cumplir este estándar antes de pasar a producción.

## Autenticación

La autenticación se delega al proveedor de identidad corporativo mediante OAuth 2.0 con el flujo Authorization Code y PKCE. Los clientes nunca manejan contraseñas directamente.

- Access token JWT firmado con RS256, vigencia máxima de 15 minutos
- Refresh token con rotación en cada uso y vigencia de 8 horas
- Validación obligatoria de `iss`, `aud`, `exp` y firma en cada petición
- MFA obligatorio para transferencias y cambios de datos personales

## Autorización

Los permisos se modelan con scopes (`cuentas:leer`, `transferencias:crear`). El backend valida en cada petición que el recurso pertenezca al cliente autenticado, para evitar accesos indebidos (IDOR).

## Protección de la API

- Rate limiting por cliente: 100 peticiones por minuto, respuesta 429 con `Retry-After`
- TLS 1.2 como mínimo, recomendado TLS 1.3
- Cabeceras de seguridad: HSTS, CSP y `X-Content-Type-Options`
- Validación estricta de entrada y rechazo de campos no esperados

## Auditoría

Cada operación sensible genera un evento de auditoría con usuario, IP, fecha y Correlation-ID. Los tokens, contraseñas y datos personales nunca se registran en los logs.
