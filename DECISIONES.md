# Registro de decisiones — DS-BE-20261119-wm4i

Registro parcial: faltan las decisiones de las otras fases y las horas verificables de inicio, fin de Parte 1 y fin de la entrega. No se inventan esos hitos.

## D-01 Dominio independiente de persistencia

- **Tema:** arquitectura, diseño, persistencia.
- **Contexto:** las reglas de imputación deben permanecer libres de JPA, Hibernate y Spring. Inicialmente las clases de dominio también eran entidades JPA; se separan por solicitud del usuario.
- **Alternativas consideradas:** mantener anotaciones JPA en el dominio reduce clases, pero lo acopla al ORM; separar entidades y modelos requiere mapeo, pero mantiene las reglas independientes.
- **Decisión:** `Credit`, `Payment` y `PaymentApplication` son modelos de dominio. Las entidades `*JpaEntity`, repositorios Spring Data y adaptadores residen en `adapters.out.persistence`. Los puertos de aplicación siguen intercambiando objetos de dominio.
- **Por qué:** cambiar la persistencia no debe modificar las reglas del crédito ni exigir un contexto Spring para probarlas.
- **Consecuencias y trade-offs:** hay tres entidades adicionales y dos adaptadores. El mapeo explícito vive en las entidades de persistencia mediante `fromDomain` y `toDomain`, sin una biblioteca de mapeo ni otra capa de clases. Una consulta reconstruye objetos de dominio completos dentro de la transacción, nunca expone proxies o colecciones lazy.
- **Dónde se ve:** `domain.model`, `adapters.out.persistence`, `PersistenceMappingTest`, `PersistenceAdapterIntegrationTest`.

El bloqueo pesimista sigue vigente hasta terminar la transacción del caso de uso. Los cambios al dominio se guardan explícitamente: ya no dependen del dirty checking de Hibernate. El adaptador de pagos hace `saveAndFlush`, que sincroniza las escrituras sin confirmar la transacción. Esto también prepara la integración pendiente del outbox JDBC para satisfacer su clave foránea al pago; la prueba de rollback conjunto pertenece a esa integración, no a este commit.

La reconstrucción con `Payment.restore` recupera el estado histórico del crédito y la aplicación ordenada del pago; no vuelve a aplicar el pago ni recalcula su respuesta con saldos actuales.
