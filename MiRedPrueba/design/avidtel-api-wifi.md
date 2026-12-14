# Avidtel: contrato de administración Wi‑Fi (propuesto)

La vista previa sigue siendo **sin red**. Esta rama agrega el cliente HTTPS para una integración futura; no presupone que la aplicación o servidor existente usen estas rutas. No contiene URL real, cuenta, token ni credenciales de la ONT.

| Operación | Ruta y resultado |
| --- | --- |
| Leer configuración y capacidades | `GET /api/v1/me/wifi`. Devuelve nombre de la red, operaciones admitidas y lista de bloqueo. No devuelve ninguna clave. |
| Solicitar un cambio | `POST /api/v1/me/wifi/operations`. JSON: `action` = `rename`, `change_passphrase`, `block` o `unblock` y solo el dato necesario. Se envía `Idempotency-Key` por operación. |
| Resultado | `200` + `state: "verified"` y `requestId` coincidente solo tras confirmación del equipo; `202` con ID para un cambio pendiente; `409` para conflicto; `501` si la ONT no admite la función. Nunca repetir un cambio automáticamente tras una desconexión. |

El servidor debe identificar desde la sesión a su titular y su ONT, sin aceptar IP, identificador de equipo ni credenciales de administrador del cliente móvil. Mantener las credenciales de gestión en el servidor y procesar únicamente estas cuatro operaciones mediante una integración soportada. No registrar claves, guardar las claves en la base de datos, ejecutar comandos de shell construidos con datos del usuario ni enviar claves por HTTP.

Para la primera integración faltan el contrato del servidor real o un controlador soportado y una ONT de prueba. Probar primero el bloqueo y desbloqueo de una MAC de repuesto; no tocar el equipo de gestión. Probar después nombre y clave, confirmar reconexión desde un segundo dispositivo y comprobar que el servidor distingue cambios pendientes de cambios verificados.
