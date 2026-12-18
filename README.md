# Guitar Scales and Arpeggios Trainer (100% Java Nativo · Estilo Amplificador Marshall)

Aplicación Android escrita completamente en **Java nativo** (sin WebView ni HTML), configurada para **Android 16 (API 36)** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`).

## Novedades y funcionalidades
- **Diseño estilo amplificador Marshall:** fondo con textura procedural de **Tolex negro**, cabina del mástil con **rejilla basketweave** y ribete dorado, **placa frontal dorada cepillada tipo Plexi** para el BPM, perillas negras/doradas y **luz piloto roja** de pulso.
- **Sonido de escala/arpegio en todas las secciones:** botón siempre visible (`Sonar escala: sí/no` / `Sonar arpegio: sí/no`), activo por defecto al pulsar **Practicar** en Escalas, Arpegios y Progresiones.
- **Práctica de octava a octava (3 cuerdas):** selector **Rango de escala** para alternar entre `6 cuerdas (completo)` y `Octava a octava (3 cuerdas)` (6ª–4ª, 5ª–3ª, 4ª–2ª, 3ª–1ª) con recuadro visual ajustado a las 3 cuerdas activas.
- **Modos separados en progresiones:**
  - `Modos: misma figura`: mantiene el mismo bloque del mástil para todos los acordes mientras cambia la tónica resaltada y el nombre del modo.
  - `Modos: varias posiciones (tónica)`: mueve la figura en el mástil para cada acorde empezando en su tónica.
  - Además puedes tocar cualquier acorde de la tira superior antes de practicar para previsualizar su figura.
- **Motor de audio Karplus-Strong (`AudioTrack`) + Detección de tono YIN (`AudioRecord`) + Historial diario (`SharedPreferences`).**

## Compilar el APK en GitHub Actions
Sube los archivos actualizados de `GuitarTrainerJava` a tu repositorio en GitHub (incluyendo `MarshallTheme.java` y los cambios en `MusicTheory.java`, `FretboardView.java`, `MainActivity.java` y `res/`). GitHub Actions generará el nuevo **`GuitarTrainerJava-APK`** automáticamente.
