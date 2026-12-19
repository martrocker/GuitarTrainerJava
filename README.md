# Guitar Scales and Arpeggios Trainer (100% Java Nativo · Estilo Amplificador Marshall)

Aplicación Android escrita completamente en **Java nativo** (sin WebView ni HTML), configurada para **Android 16 (API 36)** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`).

## Funcionalidades principales
- **Diseño estilo amplificador Marshall:** fondo con textura procedural de **Tolex negro**, cabina del mástil con **rejilla basketweave** y ribete dorado, **placa frontal dorada cepillada tipo Plexi** para el BPM, perillas negras/doradas y **luz piloto roja** de pulso.
- **Pensado para principiantes y contra la procrastinación:**
  - **Botón `▶ Retomar (2 min)`:** empieza en 1 toque donde lo dejaste la última vez (`SharedPreferences`).
  - **Selector `Nivel: Fácil / Pro`:** en modo Fácil muestra solo escalas esenciales, arranca con **Octava a octava (3 cuerdas)** a 60 BPM y oculta opciones avanzadas.
  - **Modo `Espera mi nota` (sin metrónomo):** avanza nota por nota cuando tocas el tono correcto (con tolerancia de octava, botón `Saltar` y opción de tocar la nota en pantalla).
  - **Mástil con `Zoom` y nombres de cuerdas (`6E–1e`):** notas y dedos mucho más grandes en vertical, y **suena cada nota al tocar el mástil**.
  - **Diálogo inteligente al pulsar `Practicar`:** evita el bloqueo silencioso entre sonido guía y audífonos permitiéndote elegir en 1 toque (*Llevo audífonos*, *Altavoz solo guía* o *Sin guía*).
  - **Afinador integrado de 1 toque:** precisión de sub-semitono (interpolación parabólica en YIN, lectura en Hz y cents) + cuerdas de referencia reproducibles.
  - **Récords de BPM limpio y sugerencia suave (+3 BPM):** tras 2 rondas limpias (≥ 85%) sugiere subir +3 BPM sin forzarlo.
  - **Meta diaria de 2 niveles:** `2 min` salvan la racha (badge dorado) y `5 / 10 / 15 min` (ajustable) completan la meta ideal (badge verde).
- **Sonido de escala/arpegio en todas las secciones** (`Sonar escala` / `Sonar arpegio`).
- **Práctica de octava a octava (3 cuerdas)** con recuadro ajustado a las 3 cuerdas activas.
- **Modos separados en progresiones:** `Modos: misma figura` vs `Modos: varias posiciones (tónica)` con vista previa al tocar cada acorde.

## Compilar el APK en GitHub Actions
Sube la carpeta `app` actualizada de `GuitarTrainerJava` a tu repositorio en GitHub. La acción **`Build Native Android APK (Java)`** compilará automáticamente el nuevo **`GuitarTrainerJava-APK`**.
