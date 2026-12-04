# Arquitectura de la plataforma de pagos orientada a eventos

## Contexto

La plataforma de pagos procesa transferencias, pagos de servicios y recaudos. Debe soportar picos de 5.000 transacciones por segundo en fechas de quincena sin perder ninguna operación.

## Decisión: event sourcing con Kafka

Cada cambio de estado de un pago se registra como un evento inmutable en Kafka: `PagoCreado`, `PagoAutorizado`, `PagoLiquidado` y `PagoRechazado`. El estado actual se reconstruye a partir de los eventos, lo que da trazabilidad completa para auditoría.

- Los tópicos se particionan por número de cuenta para conservar el orden de cada cliente
- Retención de eventos de 7 días en Kafka y archivo permanente en almacenamiento de objetos
- Las proyecciones de lectura se guardan en PostgreSQL para consultas rápidas (CQRS)

## Idempotencia

Cada pago lleva una clave de idempotencia generada por el canal. Si el cliente reintenta por un timeout, el servicio detecta la clave repetida y devuelve el resultado original sin cobrar dos veces.

## Patrón saga

Un pago entre bancos involucra varios servicios: débito, compensación y notificación. Se coordina con una saga: si un paso falla, se ejecutan transacciones compensatorias que revierten los pasos anteriores.

## Resiliencia y conciliación

Los consumidores de Kafka confirman el mensaje solo después de procesarlo. Los mensajes que fallan tres veces van a una cola de errores (dead letter queue) para revisión manual. Cada noche un proceso de conciliación compara los pagos registrados con los reportes del sistema de compensación.
