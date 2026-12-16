# arc-compose

Port a **Kotlin Multiplatform + Compose Multiplatform** (Android, iOS, desktop) de [Arc](https://github.com/kuratlielia/arc-library),
la librería de componentes React con animaciones de Elia Kuratli (MIT). Objetivo: la misma estética y el mismo movimiento,
verificados frame a frame contra el original.

## Estado

Componentes portados (de 121), cada uno comparado frame a frame con el original en escritorio y Android:

| Lote | Componentes |
|---|---|
| Piloto | Button, Switch, SegmentedControl |
| 1 · Formulario y display | Input, Textarea, SearchField, PasswordField, Checkbox, RadioGroup, Progress, Skeleton, Badge, Avatar, AvatarGroup, Breadcrumb, Pagination, Alert, EmptyState |
| 3 · Overlays | Popover, Tooltip, Dialog, DropdownMenu, Select, HoverCard, ContextMenu, Toast, ToastStack, Drawer, BottomSheet, CommandPalette, SplitButton, NotificationCenter, CookieConsent |
| 2 · Texto animado | TextReveal, TextMorph, InViewTitle (5 variantes), AnimatedCounter, MetricCard, TextShimmer, SlotText, ExpandableText, Countdown |
| 4 · Controles (en curso) | Tabs, ToggleGroup (single / multiple), BillingToggle + BillingPrice, CopyButton, Stepper, Slider (simple y rango), Rating, ChipGroup, NumberField, ThemeSwitch, OtpInput, HoldToConfirm, ActionButton, ActionSwap, IconMorph, ButtonGroup, ConfirmMorph, MorphSelect, ExpandingSearch, ExpandingButtonGroup, FloatingButtonGroup, ElasticSlider, RulerSlider, RangeHistogramSlider, Calendar, DatePicker, DateRangePicker, TimePicker, TagInput, MultiSelect, Combobox, MoneyInput, PhoneInput, ScrubInput, MentionInput, ColorPicker, ShortcutRecorder, InlineEdit, PasswordStrength, RadioCards |

Base compartida: tokens de color (OKLCH/OKLab exactos), sombras, radios, tipografía (Geist + Inter), tokens de movimiento
(springs con la fórmula de Motion), 128 iconos Lucide generados desde `lucide-react`, y helpers de presencia
(`presence`, `PopSwap`, `textSwap`, `iconSwap`, `delayed`, `springWidth`, `rememberPressScale`).

## Estructura

```
arc/            librería KMP (commonMain + actuals android/desktop/ios)
gallery/        app de muestra (Android + escritorio) y renderizador headless de capturas
web-reference/  página Vite que monta los componentes ORIGINALES para comparar
tools/          compare.py: hojas lado a lado web vs Compose y puntuación de diferencia
docs/comparison capturas de la última comparación (izquierda web, derecha Compose)
```

## Instalación

La librería se publica como artefacto Maven `io.github.mariorsh:arc:0.1.0` (Gradle Module Metadata; Android resuelve
`arc-android`, escritorio `arc-desktop`). Por ahora se instala en el repositorio Maven local:

```bash
./gradlew :arc:publishToMavenLocal      # necesita Android SDK para incluir arc-android
```

```kotlin
// settings.gradle.kts
dependencyResolutionManagement { repositories { mavenLocal(); google(); mavenCentral() } }

// build.gradle.kts del módulo
dependencies { implementation("io.github.mariorsh:arc:0.1.0") }
```

Las publicaciones de iOS solo se generan en macOS; en Linux y Windows `kotlin.native.ignoreDisabledTargets=true` las omite.

## Uso

```kotlin
ArcTheme(dark = false, accent = ArcAccent.Violet) {
    ArcButton("Guardar", onClick = { … }, loading = saving)
    ArcSwitch(checked, onCheckedChange = { checked = it }, label = "Notificaciones")
    ArcSegmentedControl(options, value, onValueChange = { value = it })
}
```

Menú desplegable desde un disparador propio (un botón de icono, por ejemplo): pon `anchor.modifier` en el disparador y
alterna `open` desde él. El panel se coloca con volteo y se cierra al pulsar fuera o al elegir un ítem.

```kotlin
var open by remember { mutableStateOf(false) }
val anchor = rememberAnchor()
Box(anchor.modifier.size(44.dp).clickable { open = !open }, contentAlignment = Alignment.Center) {
    ArcIconView(ArcIcon.EllipsisVertical, size = 20.dp)
}
ArcDropdownMenu(open, { open = it }, anchor, listOf(
    ArcMenuItem("Cambiar título", icon = ArcIcon.Pencil),
    ArcMenuItem("Eliminar chat", icon = ArcIcon.Trash2, destructive = true, separatorBefore = true),
), align = ArcAlign.End, minWidth = 232.dp)
```

Iconos añadidos en 0.1.0: `Mic`, `Keyboard`, `Volume2`, `Pin`, `PinOff`, `AudioLines`, `WifiOff`, `Cpu`, `ListChecks`,
`Reply`, `Lock`, `EllipsisVertical`, `SquarePen`. `ArcIcons.kt` se genera con
`node tools/gen-icons.mjs web-reference/arc-src arc/src/commonMain/kotlin/arc/compose/theme/ArcIcons.kt`; para añadir
un icono, súmalo a la lista de extras del script.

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

## Overlays

Los overlays se pintan en un *host* propio dentro de la misma ventana (como un portal de Radix), que `ArcTheme` instala:
así el `backdrop-filter: blur(7px)` del diálogo se reproduce exactamente desenfocando la página, aparecen en las capturas
de todas las plataformas, y se posicionan con las reglas de Radix (lado, alineación, offset, padding de colisión y
volteo). Los triggers se abren en *pointerdown* con ratón y en *click* con el dedo, como Radix.

## Tipografía

Inter es la fuente **variable** con `font-optical-sizing: auto`, como en la web: cada tamaño usa su eje `opsz` (14–32) y su
`wght` exacto. Con instancias estáticas a opsz 14, los dígitos a 28px salían ~3% más anchos. Requiere Android 8.0 (API 26).

## Ajustes específicos de Android

- **Line-height menor que la fuente**: `StaticLayout` nunca hace una línea más baja que las métricas de su fuente, así que
  Geist con line-height 1.1 medía 37dp en vez de 30.8dp. `ArcText` da a la caja la altura CSS y centra el texto
  (half-leading negativo, como el navegador). Test: `TextMetricsTest`.
- **Anchura del texto**: Android redondea los avances de glifo a píxeles enteros (~1 % más estrecho que Chrome).
  Los estilos usan `TextMotion.Animated` (métricas lineales y posicionamiento subpíxel), como el navegador.

## Diferencias conocidas

- Compose arranca una animación en el frame siguiente al cambio de estado: ~1 frame (16 ms) de retraso frente a Motion.
- Antialiasing de texto: Skia y Blink rasterizan distinto (≈1 % de píxeles difieren en reposo).
- ActionButton: en la captura web (tiempo virtual) el cambio a «Saving» llega ~200 ms tarde; grabada en tiempo real, la web hace el fundido en cuanto se suelta el clic, igual que el port.
- Hover y anillo de foco de teclado solo existen en escritorio; el anillo de foco aún no está portado.
- Slider: en Chrome el thumb muestra el anillo `:focus-visible` al arrastrar con ratón (el original marca `data-quiet` pero ningún CSS lo usa); el port sigue la intención documentada y no lo dibuja.
- CopyButton: en la captura web el texto saliente se queda en el grid y desplaza «Copied» a la derecha; el port lo centra.
- SlotText queda ~5dp más alto que en la web, donde el `inline-flex` se alinea a la línea base del texto que lo rodea.

## Licencias

Código: MIT (ver `LICENSE`, incluye el aviso del original). Fuentes: Inter y Geist bajo SIL OFL 1.1 (`licenses/`).
Iconos: trazados de Lucide (ISC).
