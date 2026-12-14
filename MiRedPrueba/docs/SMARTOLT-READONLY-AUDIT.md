# Conector de auditoría SmartOLT (solo lectura)
Usar un token **nuevo de solo lectura** en la variable `SMARTOLT_READ_TOKEN`, suministrado por el gestor de secretos del servidor. No guardarlo en Git ni pasarlo como parámetro. El script consulta una sola ONT mediante TLS, sin redirecciones, con el endpoint oficial de lectura SmartOLT 4.118. No enumera clientes, no guarda información del abonado y no usa la operación de escritura.

```bash
php tools/smartolt-audit.php <subdominio-smartolt> <id-externo-ont>
```

Introducir solo el subdominio anterior a `.smartolt.com`. `read_ok` y las dos banderas indican bandas principales habilitadas en la respuesta. El resultado puede venir de caché: no demuestra conectividad actual, aplicación del cambio ni la clave. `check_integrated_tr069` indica que el proveedor rechazó esta lectura con HTTP 409 y que el perfil integrado debe comprobarse. Se ocultan los datos sin procesar y las credenciales. Validar el acceso mediante un token nuevo; las pruebas de CI no usan una cuenta real.
