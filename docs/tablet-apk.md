# Tablet APK - Localización y pruebas

## Ruta del APK debug
El APK de debug generado por `./gradlew assembleDebug` se encuentra en:

```
C:\Users\elalc\AppData\Local\Temp\opencode\bchess-cap\android\app\build\outputs\apk\debug\app-debug.apk
```

**Tamaño:** ~13-14 MB  
**Versión:** según `gradle.properties` (bchessVersion)

## Conexión vía WiFi ADB

La tablet está configurada para conexión inalámbrica en `192.168.1.126:5555`.

### Comandos útiles:
```powershell
# Conectar vía WiFi ADB
adb connect 192.168.1.126:5555

# Verificar conexión
adb devices

# Instalar APK
adb -s 192.168.1.126:5555 install -r path/to/app-debug.apk

# Ver logs en tiempo real
adb -s 192.168.1.126:5555 logcat | findstr BChess
```

## Notas de prueba

- La tablet model: MT-761QU_Pro_Pro
- Conexión: WiFi ADB (192.168.1.126:5555)
- Para probar: instalar app-debug.apk y verificar:
  - Botones grandes en pantalla de práctica
  - Ajuste automático de tamaños (isTablet)
  - Funcionalidad de premove