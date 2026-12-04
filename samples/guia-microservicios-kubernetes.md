# Guía de despliegue de microservicios en Kubernetes

## Objetivo

Esta guía define el estándar para desplegar microservicios en el clúster de Kubernetes de producción. Aplica a todos los servicios de la plataforma de pagos y de la banca digital.

## Estructura de un despliegue

Cada microservicio se publica como un `Deployment` con al menos tres réplicas distribuidas en zonas de disponibilidad distintas. El tráfico entra por un `Ingress` con TLS terminado en el balanceador.

- Imagen de contenedor firmada y escaneada antes de publicarse
- Límites de CPU y memoria obligatorios (`requests` y `limits`)
- Probes de `liveness` y `readiness` cada 10 segundos
- Variables sensibles inyectadas desde el gestor de secretos, nunca en el manifiesto

## Escalado automático

El `HorizontalPodAutoscaler` escala entre 3 y 20 réplicas cuando el uso de CPU supera el 70 %. Para cargas por eventos se usa KEDA, que escala según el retraso de la cola de Kafka.

## Estrategia de despliegue

Se usa despliegue progresivo (canary): primero el 10 % del tráfico durante 15 minutos. Si la tasa de errores supera el 1 % o la latencia p95 pasa de 500 ms, el rollback es automático.

```yaml
strategy:
  type: RollingUpdate
  rollingUpdate:
    maxSurge: 1
    maxUnavailable: 0
```

## Resiliencia

Todas las llamadas entre microservicios usan circuit breaker, reintentos con espera exponencial y un timeout máximo de 3 segundos. Un servicio caído no debe arrastrar a los demás.
