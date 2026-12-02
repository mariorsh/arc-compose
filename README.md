# arc-compose

Port a **Kotlin Multiplatform + Compose Multiplatform** (Android, iOS, desktop) de [Arc](https://github.com/kuratlielia/arc-library),
la librería de componentes React con animaciones de Elia Kuratli (MIT). Objetivo: la misma estética y el mismo movimiento,
verificados frame a frame contra el original.

## Estado (piloto)

| Pieza | Origen web | Estado |
|---|---|---|
| Tokens de color (claro/oscuro, 8 acentos, tonos) | `foundation.css` | ✅ conversión OKLCH/OKLab exacta, `color-mix` incluido |
| Sombras, radios, espaciado, alturas, tipografía (Geist + Inter) | `foundation.css` | ✅ |
| Tokens de movimiento (easings, springs, `linear()`) | `motion-tokens.ts` | ✅ springs convertidos con la fórmula de Motion |
| `ArcButton` (4 variantes, 3 tamaños, press, morph de etiqueta, loading) | `components/button` | ✅ |
| `ArcSwitch` (glide, estiramiento al pulsar, squash) | `components/switch` | ✅ |
| `ArcSegmentedControl` (highlight compartido, scroll con fades, teclado) | `components/segmented-control` | ✅ |
| Resto (118 componentes + 22 bloques) | | pendiente |

## Estructura

```
arc/            librería KMP (commonMain + actuals android/desktop/ios)
gallery/        app de muestra (Android + escritorio) y renderizador headless de capturas
web-reference/  página Vite que monta los componentes ORIGINALES para comparar
tools/          compare.py: hojas lado a lado web vs Compose y puntuación de diferencia
docs/comparison capturas de la última comparación (izquierda web, derecha Compose)
```

## Uso

```kotlin
ArcTheme(dark = false, accent = ArcAccent.Violet) {
    ArcButton("Guardar", onClick = { … }, loading = saving)
    ArcSwitch(checked, onCheckedChange = { checked = it }, label = "Notificaciones")
    ArcSegmentedControl(options, value, onValueChange = { value = it })
}
```

## Comandos

```bash
./gradlew :gallery:run                  # galería de escritorio
./gradlew :gallery:installDebug         # galería Android (requiere Android SDK)
./gradlew :gallery:renderShots          # capturas + tiras de animación en gallery/build/shots
./gradlew :gallery:testDebugUnitTest    # las mismas capturas con el renderizador de Android (Robolectric), en gallery/build/shots-android
```

Comparación con el original:

```bash
cd web-reference && npm install && npx vite --port 5173 &
node web-reference/capture.mjs http://localhost:5173 web-shots
python3 tools/compare.py web-shots gallery/build/shots comparison
```

Sin Android SDK (sin `sdk.dir` en `local.properties` ni `ANDROID_HOME`) los targets Android se omiten y el resto compila igual.

## Decisiones de fidelidad

- **Color**: los tokens se escriben como en el CSS (`oklch(.33f, 0f, 0f)`) y se convierten con las matrices de CSS Color 4.
  Las transiciones de color de Compose interpolan en Oklab, igual que Chrome con colores `oklch()`.
- **Springs**: `visualDuration`/`bounce` de Motion se convierten con su propia fórmula
  (`stiffness = (2π / (1.2·vd))²`, `damping = 2·(1−bounce)·√stiffness`), así la curva es la misma, no una aproximación.
- **`layoutId`**: el highlight del segmented control interpola su caja con el spring `morph`, que es lo que hace Motion.
- **`<button>` y `letter-spacing`**: Chrome resetea el tracking en botones; `ArcFonts.control()` lo replica.
- **Media queries** como `max-width: 380px` se traducen al ancho de ventana.

## Resultado de la comparación (diferencia media de píxeles con el original web)

| Escena | Escritorio (Skia) | Android (hwui, Robolectric) |
|---|---|---|
| Galería completa (claro / oscuro) | 0,88 % / 0,80 % | 0,83 % / 0,74 % |
| Segmented control, por frame | 0,5–0,8 % | 0,6–0,9 % |
| Switch, por frame | ≤ 2 % | ≤ 2 % |
| Botón: morph y loading, por frame | 0,6–1,9 % | 0,7–1,7 % |

Lo que queda es casi todo antialiasing de texto. Capturas en `docs/comparison/` (escritorio) y `docs/comparison/android/`.

## Ajustes específicos de Android

- **Line-height menor que la fuente**: `StaticLayout` nunca hace una línea más baja que las métricas de su fuente, así que
  Geist con line-height 1.1 medía 37dp en vez de 30.8dp. `ArcText` da a la caja la altura CSS y centra el texto
  (half-leading negativo, como el navegador). Test: `TextMetricsTest`.
- **Anchura del texto**: Android redondea los avances de glifo a píxeles enteros (~1 % más estrecho que Chrome).
  Los estilos usan `TextMotion.Animated` (métricas lineales y posicionamiento subpíxel), como el navegador.

## Diferencias conocidas

- Compose arranca una animación en el frame siguiente al cambio de estado: ~1 frame (16 ms) de retraso frente a Motion.
- Antialiasing de texto: Skia y Blink rasterizan distinto (≈1 % de píxeles difieren en reposo).
- Hover y anillo de foco de teclado solo existen en escritorio; el anillo de foco aún no está portado.
- Inter se usa en instancias estáticas (400/500/600, opsz 14); la web usa la fuente variable con `font-optical-sizing: auto`.

## Licencias

Código: MIT (ver `LICENSE`, incluye el aviso del original). Fuentes: Inter y Geist bajo SIL OFL 1.1 (`licenses/`).
Iconos: trazados de Lucide (ISC).
