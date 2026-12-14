# Adaptador de Wi-Fi para SmartOLT

Alternativa de servidor basada en los conectores del proyecto Avidtel y en [la API pública del fabricante](https://api.smartolt.com/), secciones 4.118 y 4.119. No usa el PHP de cambios antiguo ni credenciales del repositorio. No abre una ruta, no cambia la app ni realiza operaciones al desplegar el archivo.

Antes de exponer una ruta, resolver el abonado y la ONT desde la sesión autenticada en el servidor. Nunca aceptar la ONT, el dominio o un token de SmartOLT desde Android. Configurar un token nuevo mediante secretos del servidor; habilitar zend.exception_ignore_args y no registrar cuerpos ni respuestas. No reintentar escrituras cuyo resultado sea incierto. Probar primero una ONT de laboratorio con TR-069 integrado. Revisar si SmartOLT tiene activada la opción de SSID combinado, que puede afectar ambas bandas.

El código distingue aceptación, verificación de SSID leído de la ONT y la comprobación externa de la clave por reconexión. No implementa filtrado MAC ni acceso directo al gateway Huawei. Para la ruta local pendiente: comprobar modelo/firmware, esquema HTTP/HTTPS y pantalla WLAN/MAC del equipo antes de usar una plantilla de escritura. Las pruebas del proveedor usan respuestas simuladas, no equipos reales.
