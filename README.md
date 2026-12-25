# Guitar Scales and Arpeggios Trainer (Android APK)

Proyecto Android listo para compilar un APK compatible con **Android 16 (API 36)** (y desde Android 8.0 / API 26 en adelante).

## Qué incluye
- **WebView con contexto HTTPS seguro (`WebViewAssetLoader`)**: sirve `app/src/main/assets/index.html` desde `https://appassets.androidplatform.net/assets/index.html` para que funcionen sin errores el **micrófono (`getUserMedia`)**, **Web Audio API** y **`localStorage`** (historial de práctica).
- **Permiso de micrófono integrado**: solicita automáticamente `RECORD_AUDIO` al pulsar **Practicar** y concede el acceso al WebView.
- **Edge-to-Edge para Android 15/16**: respeta la barra de estado, barra de navegación y recorte de cámara tanto en vertical como en horizontal.
- **Pantalla siempre encendida** (`FLAG_KEEP_SCREEN_ON`) y **rotación sin cortes** (`configChanges`), para que el metrónomo no se reinicie al girar el celular.

## Opción 1: Compilar sin instalar nada (GitHub Actions)
1. Crea un repositorio nuevo en GitHub (puede ser privado).
2. Sube todo el contenido de la carpeta `GuitarTrainerAPK`.
3. Ve a la pestaña **Actions** en GitHub → entra a la ejecución de **Build Android APK**.
4. Cuando termine (~2 minutos), descarga el archivo **`GuitarTrainer-APK`** (contiene `app-debug.apk`).
5. Pasa `app-debug.apk` a tu celular Android y ábrelo para instalarlo (activa *Instalar aplicaciones desconocidas* si Android lo solicita).

## Opción 2: Compilar localmente en Android Studio
1. Abre la carpeta `GuitarTrainerAPK` en **Android Studio**.
2. Espera a que Gradle sincronice y descargue el SDK de Android 16 (API 36).
3. En el menú superior selecciona **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. El APK se generará en `app/build/outputs/apk/debug/app-debug.apk`.
