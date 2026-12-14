# Piloto remoto Avidtel (2.4 y 5 GHz)

Este APK no se conecta al gateway local. Gestiona una sola ONT de laboratorio, fijada en el servidor y con TR-069 integrado en SmartOLT. No usa datos de ejemplo ni reutiliza las rutas PHP antiguas. No es una versión distribuible de producción: las pruebas de CI no sustituyen una verificación sobre el equipo real. No incluye filtrado MAC.

1. En un entorno de pruebas Laravel 10 (HTTPS, APP_DEBUG=false, PHP con curl y zend.exception_ignore_args=1), ejecutar migraciones y desplegar esta rama. No habilitar las rutas antiguas en el piloto ni registrar cuerpos o respuestas.
2. Generar un código aleatorio de 32 bytes representados como 64 dígitos hexadecimales. Entregar el código al operador fuera de GitHub; configurar únicamente su SHA-256 como AVIDTEL_WIFI_CLIENT_TOKEN_SHA256. Configurar AVIDTEL_WIFI_SMARTOLT_TENANT, AVIDTEL_WIFI_SMARTOLT_TOKEN (un token nuevo) y AVIDTEL_WIFI_TEST_ONU (una ONT de laboratorio comprobada).
3. Confirmar manualmente en SmartOLT que la opción de usar el mismo SSID en ambas bandas está desactivada. Configurar AVIDTEL_WIFI_SEPARATE_RADIOS=true, AVIDTEL_WIFI_EXPIRES_AT en UTC con caducidad corta y AVIDTEL_WIFI_PILOT=true. Por defecto los endpoints no operan. Volver a deshabilitar al cerrar la prueba.
4. Instalar el APK y entrar con el origen HTTPS del piloto y el código temporal. El código permanece en memoria durante esa actividad de Android. SmartOLT no entrega las claves reales; la app jamás visualiza ni vuelve a leer una clave.
5. Probar por separado nombre y clave en 2.4 GHz, y luego en 5 GHz. Con un cliente en cada banda, confirmar nombre visible, reconexión con clave nueva y que la otra banda no se afectó. Tener gestión por cable y una forma de restaurar. Un HTTP 202 solo indica aceptación del proveedor, nunca resultado verificado.

Revisión antes de un lanzamiento: aislar rutas y secretos, auditar solo ID de operación sin contraseñas, homologar ONT/firmware, reemplazar la capacidad de laboratorio por autorización por abonado y usar firma de producción. No combinar esta ruta remota con un flujo local sin homologar el panel del fabricante.
