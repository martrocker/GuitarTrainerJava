# Guitar Scales and Arpeggios Trainer (100% Java Nativo · Estilo Amplificador Marshall)

Aplicación Android escrita completamente en **Java nativo** (sin WebView ni HTML), configurada para **Android 16 (API 36)** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`).

## Funcionalidades clave
- **Pantalla inicial de nivel (`Principiante`, `Intermedio`, `Avanzado`):** personaliza escalas, acordes, estilos, progresiones y tempo inicial para cada etapa.
- **Presentación limpia sin distractores:** la pantalla principal solo muestra el mástil, el nombre de la escala/modo, las notas a evitar y los controles esenciales con **botones grandes y accesibles**.
- **Botón `≡ Menú` desplegable:** agrupa `Afinador`, `Ayuda contextual`, `Cambiar nivel`, `Progreso y racha`, `Zoom`, `Etiquetas (dedos/notas)`, `Nombres (C D E / Do Re Mi)` y `Ajustes del amplificador`.
- **Recorrido de modos diatónicos:** en Escalas (Intermedio/Avanzado), activa `Subir modos (diatónico)` para repetir cada modo **2, 3, 5 u 8 vueltas** y subir automáticamente un grado diatónico.
- **Banner permanente bajo el diapasón:** indica siempre qué escala, modo o arpegio estás tocando.
- **Armonía estricta en Progresiones:** el selector de escala muestra **solo las escalas armónicamente compatibles** con la progresión elegida.
- **Notas a evitar (*avoid notes*):** resaltadas en el mástil con marca `!` roja y explicadas en el banner bajo el diapasón durante la práctica de progresiones.
- **Ayuda contextual (`≡ Menú → Ayuda`):** explica en qué géneros, sensaciones y acordes usar cada escala, acorde o progresión.
- **Motor Marshall:** fondo Tolex negro, rejilla basketweave, placa dorada Plexi, audio Karplus-Strong (`AudioTrack`), afinador y detección YIN (`AudioRecord`).

## Compilar el APK en GitHub Actions
Sube la carpeta `app` actualizada de `GuitarTrainerJava` a tu repositorio en GitHub. La acción **`Build Native Android APK (Java)`** generará el nuevo **`GuitarTrainerJava-APK`**.
