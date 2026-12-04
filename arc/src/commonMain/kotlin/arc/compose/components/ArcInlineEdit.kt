package arc.compose.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import arc.compose.color.animateCssColorAsState
import arc.compose.color.mixOklab
import arc.compose.motion.ArcMotion
import arc.compose.motion.ArcSpring
import arc.compose.motion.MotionFrame
import arc.compose.motion.MotionSpecs
import arc.compose.motion.PopSwap
import arc.compose.motion.SpringValue
import arc.compose.motion.bleed
import arc.compose.motion.presence
import arc.compose.theme.ArcIcon
import arc.compose.theme.ArcIconView
import arc.compose.theme.ArcText
import arc.compose.theme.ArcTextSize
import arc.compose.theme.ArcTheme
import arc.compose.theme.CssLineHeight
import arc.compose.motion.frameDelay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** `Title` for names and headings, `Body` for descriptions. */
enum class ArcInlineEditVariant(internal val size: Float, internal val leading: Float, internal val padY: Dp, internal val weight: FontWeight) {
    Title(22f, 28f, 3.dp, FontWeight.Medium),
    Body(14f, 21f, 5.dp, FontWeight.Normal),
}

/** Drives an inline edit from code, as a person would: open it, type, save or cancel. */
@Stable
class ArcInlineEditController {
    internal var onStart: (() -> Unit)? = null
    internal var onSetDraft: ((String) -> Unit)? = null
    internal var onType: ((String) -> Unit)? = null
    internal var onSubmit: (() -> Unit)? = null
    internal var onCancel: (() -> Unit)? = null
    /** Opens the editor with the caret at the end. */
    fun startEditing() { onStart?.invoke() }
    /** Replaces the draft, caret at the end. */
    fun setDraft(text: String) { onSetDraft?.invoke(text) }
    /** Types at the caret. */
    fun type(text: String) { onType?.invoke(text) }
    fun save() { onSubmit?.invoke() }
    fun cancel() { onCancel?.invoke() }
}

private enum class IePhase { Idle, Saving, Saved, Failed }
private data class IeLayer(val key: Int, val direction: Int)
private data class IeMessage(val key: String, val failed: Boolean, val text: String, val link: String? = null)

private val PAD_X = 8.dp
private val MIO = ArcMotion.Ease.motionEaseInOut
/** Typing retargets many times a second, so the frame follows on a quicker spring without overshoot. */
private val TypingSpring = ArcSpring.visual(ArcMotion.Duration.fast / 1000f)

/**
 * Click-to-edit text for names and short fields that are read far more often than they change. The text turns into a field in
 * place with the same metrics, so nothing around it moves, and the frame grows with what you type. Enter saves optimistically and a
 * check draws once the save lands; Escape rolls the text back. A failed save ([onSave] throws) restores the last saved value and says why.
 */
@Composable
fun ArcInlineEdit(
    value: String,
    onSave: suspend (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    validate: ((String) -> String?)? = null,
    placeholder: String = "",
    multiline: Boolean = false,
    variant: ArcInlineEditVariant = ArcInlineEditVariant.Title,
    controller: ArcInlineEditController? = null,
) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val reduced = ArcTheme.reducedMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var committed by remember { mutableStateOf(value) }
    var shown by remember { mutableStateOf(value) }
    var seen by remember { mutableStateOf(value) }
    var layer by remember { mutableStateOf(IeLayer(0, 1)) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(TextFieldValue(value)) }
    var phase by remember { mutableStateOf(IePhase.Idle) }
    var error by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var flash by remember { mutableStateOf<String?>(null) }
    val saveRun = remember { intArrayOf(0) }
    val fieldFocus = remember { FocusRequester() }
    val displayFocus = remember { FocusRequester() }
    var displayFocused by remember { mutableStateOf(false) }
    var pointerFocus by remember { mutableStateOf(false) }
    val latestSave by rememberUpdatedState(onSave)
    val noun = label.lowercase()

    // A new value from outside replaces the text, unless the person is typing or a save is still in flight.
    if (value != seen) {
        seen = value
        if (value != committed) {
            committed = value
            if (!editing && phase != IePhase.Saving && value != shown) { shown = value; layer = IeLayer(layer.key + 1, 1) }
        }
    }
    val saving = phase == IePhase.Saving
    val layerText = if (editing) draft.text else shown

    fun clean(t: String) = if (multiline) t.trim() else t.replace(Regex("\\s+"), " ").trim()
    fun startEdit(at: Int?, text: String = shown) {
        if (editing || saving) return
        draft = TextFieldValue(text, if (at == null) TextRange(0, text.length) else TextRange(min(at, text.length)))
        editing = true; error = null; failed = null; flash = null
        if (phase != IePhase.Idle) phase = IePhase.Idle
    }
    fun submit(source: String) {
        val next = clean(draft.text)
        val problem = validate?.invoke(next)
        if (problem != null) { error = problem; if (source != "blur") runCatching { fieldFocus.requestFocus() }; return }
        editing = false; error = null
        // Trimmed spaces would shift the text in one frame, so a cleaned value arrives with the text motion instead.
        if (next != draft.text) layer = IeLayer(layer.key + 1, 1)
        if (next == shown) return
        val previous = committed
        val run = ++saveRun[0]
        shown = next
        phase = IePhase.Saving
        scope.launch {
            val ok = runCatching { latestSave(next) }.isSuccess
            if (run != saveRun[0]) return@launch
            if (ok) {
                committed = next; phase = IePhase.Saved
                launch { frameDelay(1800); if (phase == IePhase.Saved) phase = IePhase.Idle }
            } else {
                shown = previous; layer = IeLayer(layer.key + 1, -1)
                phase = IePhase.Failed; failed = next; flash = "on"
                launch { frameDelay(1400); if (flash == "on") flash = "off"; frameDelay(600); if (flash == "off") flash = null }
            }
        }
    }
    fun cancel() {
        editing = false; error = null
        if (draft.text != shown) layer = IeLayer(layer.key + 1, -1)
    }
    fun setDraft(t: TextFieldValue) {
        draft = t
        if (error != null) error = validate?.invoke(clean(t.text))
    }

    controller?.let { ctl ->
        ctl.onStart = { startEdit(shown.length) }
        ctl.onSetDraft = { t -> setDraft(TextFieldValue(t, TextRange(t.length))) }
        ctl.onType = { t ->
            val d = draft
            val s = min(d.selection.start, d.selection.end); val e = max(d.selection.start, d.selection.end)
            val text = d.text.substring(0, s) + t + d.text.substring(e)
            setDraft(TextFieldValue(text, TextRange(s + t.length)))
        }
        ctl.onSubmit = { submit("button") }
        ctl.onCancel = { cancel() }
    }

    // Focus follows the mode: into the field when editing starts, back to the text after Enter or Escape.
    val wasEditingFocus = remember { booleanArrayOf(editing) }
    SideEffect {
        if (editing && !wasEditingFocus[0]) runCatching { fieldFocus.requestFocus() }
        wasEditingFocus[0] = editing
    }

    val textStyle = remember(variant, fonts) {
        TextStyle(
            fontFamily = fonts.bodyFamily(variant.size.sp), fontSize = variant.size.sp, fontWeight = variant.weight,
            letterSpacing = fonts.body(variant.size.sp).letterSpacing, lineHeight = variant.leading.sp, lineHeightStyle = CssLineHeight,
            textMotion = fonts.body().textMotion,
        )
    }
    val ink = if (variant == ArcInlineEditVariant.Title) c.foreground else c.textSecondary
    val padY = variant.padY
    val displaySrc = remember { MutableInteractionSource() }
    val displayHovered by displaySrc.collectIsHoveredAsState()
    val invalid = error != null

    // Frame look: a hover tint at rest, a bordered field while editing, a soft danger wash when a save fails.
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val frameSpec: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(if (flash == "off") ArcMotion.Duration.considered else ArcMotion.Duration.fast)
    val hoverBg = displayHovered && !saving && !editing
    val frameBg by animateCssColorAsState(
        when {
            hoverBg -> c.surfaceMuted
            flash == "on" -> mixOklab(c.danger, Color.Transparent, .09f)
            editing -> c.surface
            else -> c.surface.copy(alpha = 0f)
        }, frameSpec,
    )
    val frameBorder by animateCssColorAsState(
        when {
            flash == "on" -> mixOklab(c.danger, Color.Transparent, .3f)
            invalid -> c.danger
            editing -> c.foreground
            else -> c.foreground.copy(alpha = 0f)
        }, frameSpec,
    )
    val haloColor by animateCssColorAsState(if (invalid && flash != "on") mixOklab(c.danger, Color.Transparent, .24f) else c.danger.copy(alpha = 0f), if (reduced) snap() else ArcMotion.tween(if (flash == "off") ArcMotion.Duration.considered else ArcMotion.Duration.standard))
    val layerAlpha by animateFloatAsState(if (saving) .5f else 1f, if (reduced) snap() else ArcMotion.tween(if (saving) ArcMotion.Duration.fast else ArcMotion.Duration.standard), label = "layer")

    // The frame's width (single line) or the box's height (multiline) springs after the content; the layout box changes at once.
    val frameSize = remember { SpringValue(-1f) }
    val lastNatural = remember { floatArrayOf(0f) }
    val wasEditing = remember { booleanArrayOf(editing) }
    val contentKey = remember { arrayOf<Any?>(null) }
    val changeKey = listOf(layerText, editing, multiline, reduced)
    fun onNatural(next: Float) {
        val previous = lastNatural[0]
        if (contentKey[0] != changeKey) {
            // Changes the person caused (typing, switching modes, a rollback) spring from the size on screen.
            val typing = editing && wasEditing[0]
            contentKey[0] = changeKey
            wasEditing[0] = editing
            lastNatural[0] = next
            if (next <= 0f) return
            if (previous <= 0f || reduced || frameSize.value < 0f) { frameSize.jump(next); return }
            if (abs(next - previous) < .1f) return
            val spec = if (multiline) ArcMotion.Spring.smooth else if (typing) TypingSpring else ArcMotion.Spring.morph
            frameSize.animateTo(scope, next, spec.spec(.01f))
        } else if (abs(next - previous) >= .1f) {
            // A late font or a resized container follows at once.
            lastNatural[0] = next; frameSize.jump(next)
        }
    }

    var displayLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val selection = TextSelectionColors(c.accent, c.accent.copy(alpha = .25f))
    val extraEnd = if (editing && !multiline) 16.dp else 0.dp
    val minWidth = if (editing && !multiline) (variant.size * 5).dp else 0.dp

    val message = when {
        error != null -> IeMessage("error:$error", false, error!!)
        failed != null && !editing -> IeMessage("failed:$failed", true, "Couldn’t save “$failed”, so the last saved $noun is back. ", "Try again")
        else -> null
    }
    val slot = if (editing) "edit" else phase.name.lowercase()

    Column(modifier.bleed(start = PAD_X + 1.dp).semantics { contentDescription = label }) {
        Box(Modifier.fillMaxWidth().padding(end = if (multiline) 38.dp else 66.dp)) {
            Layout(
                content = {
                    // The frame, behind everything.
                    Box(Modifier.layoutId("frame").drawBehind {
                        val r = 18.dp.toPx(); val bw = 1.dp.toPx(); val halo = 3.dp.toPx()
                        if (haloColor.alpha > 0f) drawRoundRect(haloColor, Offset(-halo, -halo), Size(size.width + 2 * halo, size.height + 2 * halo), CornerRadius(r + halo))
                        drawRoundRect(frameBg, cornerRadius = CornerRadius(r))
                        if (frameBorder.alpha > 0f) drawRoundRect(frameBorder, Offset(bw / 2, bw / 2), Size(size.width - bw, size.height - bw), CornerRadius(r - bw / 2), style = Stroke(bw))
                    })
                    // The text stays in flow while editing, hidden and mirroring the draft, so it sizes the box and can roll back with motion.
                    Box(
                        Modifier.layoutId("display")
                            .graphicsLayer { alpha = if (editing) 0f else 1f }
                            .hoverable(displaySrc, enabled = !editing)
                            .focusRequester(displayFocus)
                            .onFocusChanged { displayFocused = it.isFocused; if (!it.isFocused) pointerFocus = false }
                            .pointerInput(editing, saving, shown) {
                                if (editing) return@pointerInput
                                detectTapGestures(onTap = { pos ->
                                    if (saving) return@detectTapGestures
                                    // The caret lands on the character that was clicked.
                                    val l = displayLayout
                                    val at = if (l == null || shown.isEmpty()) shown.length
                                    else min(l.getOffsetForPosition(Offset(pos.x - (1.dp + PAD_X).toPx(), pos.y - (1.dp + padY).toPx())), shown.length)
                                    pointerFocus = true
                                    startEdit(at)
                                })
                            }
                            .padding(start = PAD_X + 1.dp, end = PAD_X + 1.dp + extraEnd, top = padY + 1.dp, bottom = padY + 1.dp)
                            .graphicsLayer { alpha = layerAlpha },
                    ) {
                        val dir = layer.direction
                        PopSwap(layer, contentKey = { it.key }) { _ ->
                            val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, MIO)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, MIO)))
                            else presence(
                                MotionFrame(alpha = 0f, y = (variant.size * .3f * dir).dp, blur = ArcMotion.Blur.soft.dp),
                                MotionFrame(alpha = 0f, y = (variant.size * -.3f * dir).dp, blur = ArcMotion.Blur.subtle.dp),
                                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)),
                            )
                            val empty = layerText.isEmpty()
                            // The web adds a zero-width space so a trailing line break keeps its line; Compose already lays one out
                            // (and would break before a trailing zero-width space), so the text goes in as it is.
                            val text = if (empty) placeholder else layerText
                            BasicText(
                                AnnotatedString(text), m, style = textStyle, color = { if (empty) c.textMuted else ink },
                                onTextLayout = { displayLayout = it },
                                overflow = if (multiline) TextOverflow.Clip else TextOverflow.Ellipsis, softWrap = multiline, maxLines = if (multiline) Int.MAX_VALUE else 1,
                            )
                        }
                    }
                    if (editing) CompositionLocalProvider(LocalTextSelectionColors provides selection) {
                        val fieldHadFocus = remember { booleanArrayOf(false) }
                        BasicTextField(
                            draft, { setDraft(it) },
                            Modifier.layoutId("control").focusRequester(fieldFocus)
                                // Leaving the field saves, the way a rename does.
                                .onFocusChanged { if (it.isFocused) fieldHadFocus[0] = true else if (fieldHadFocus[0] && editing) { fieldHadFocus[0] = false; submit("blur") } }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when {
                                        e.key == Key.Escape -> { cancel(); pointerFocus = false; runCatching { displayFocus.requestFocus() }; true }
                                        (e.key == Key.Enter || e.key == Key.NumPadEnter) && !(multiline && e.isShiftPressed) -> {
                                            submit("key"); if (!editing) { pointerFocus = false; runCatching { displayFocus.requestFocus() } }; true
                                        }
                                        else -> false
                                    }
                                }
                                .padding(horizontal = PAD_X + 1.dp, vertical = padY + 1.dp),
                            textStyle = textStyle.copy(color = ink), singleLine = !multiline, cursorBrush = SolidColor(c.foreground),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (draft.text.isEmpty() && placeholder.isNotEmpty()) BasicText(placeholder, style = textStyle, color = { c.textMuted }, maxLines = 1)
                                    inner()
                                }
                            },
                        )
                    }
                    // The slot rides on the frame's edge, so it follows the width morph.
                    Box(Modifier.layoutId("slot")) {
                        SlotItems(slot, multiline, reduced, displayHovered || (displayFocused && !pointerFocus),
                            onSave = { submit("button"); pointerFocus = true; if (!editing) runCatching { displayFocus.requestFocus() } },
                            onCancel = { cancel(); pointerFocus = true; runCatching { displayFocus.requestFocus() } },
                            onPencil = { pointerFocus = true; startEdit(shown.length) })
                    }
                },
            ) { ms, cs ->
                val byId = ms.associateBy { it.layoutId as String }
                val maxW = cs.maxWidth
                val minW = minWidth.roundToPx()
                val display = byId.getValue("display").let { m ->
                    if (multiline) m.measure(Constraints.fixedWidth(maxW))
                    else {
                        val natural = m.maxIntrinsicWidth(Constraints.Infinity)
                        m.measure(Constraints.fixedWidth(natural.coerceIn(minW, max(minW, maxW)).coerceAtMost(maxW)))
                    }
                }
                val boxW = display.width
                val naturalH = display.height
                onNatural(if (multiline) naturalH.toFloat() else boxW.toFloat())
                val shownSize = if (frameSize.value < 0f) (if (multiline) naturalH else boxW).toFloat() else frameSize.value
                val boxH = if (multiline) shownSize.roundToInt() else naturalH
                val frameW = if (multiline) boxW else shownSize.roundToInt()
                val frame = byId.getValue("frame").measure(Constraints.fixed(frameW, boxH))
                val control = byId["control"]?.measure(Constraints.fixed(boxW, if (multiline) naturalH else boxH))
                val slotP = byId.getValue("slot").measure(Constraints())
                layout(boxW, boxH) {
                    frame.place(0, 0)
                    display.place(0, 0)
                    control?.place(0, 0, 1f)
                    val sx = frameW + (if (multiline) 8.dp else 6.dp).roundToPx()
                    val sy = if (multiline) ((padY + (variant.leading / 2).dp - 13.dp).toPx()).roundToInt() else (boxH / 2f - 14.dp.toPx()).roundToInt()
                    slotP.place(sx, sy, 2f)
                }
            }
        }
        Reveal(message, reduced) { f -> pointerFocus = true; startEdit(f.length, f) }
    }
}

/** The icon slot: actions while editing, then a spinner, a drawn check, or an alert; a pencil at rest. Items share one cell and cross-fade. */
@Composable
private fun SlotItems(slot: String, multiline: Boolean, reduced: Boolean, pencilShown: Boolean, onSave: () -> Unit, onCancel: () -> Unit, onPencil: () -> Unit) {
    val rendered = remember { mutableStateListOf(slot) }
    if (slot !in rendered) rendered.add(slot)
    Box(Modifier.heightIn(min = 28.dp), contentAlignment = Alignment.CenterStart) {
        for (k in rendered.toList()) key(k) {
            val present = k == slot
            val state = remember { MutableTransitionState(present && rendered.size == 1) }
            state.targetState = present
            if (!present && state.isIdle && !state.currentState) LaunchedEffect(Unit) { rendered.remove(k) }
            AnimatedVisibility(state, enter = EnterTransition.None, exit = ExitTransition.None) {
                val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, MIO)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, MIO)))
                else presence(
                    MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp),
                    MotionFrame(alpha = 0f, scale = .6f, blur = ArcMotion.Blur.subtle.dp),
                    MotionSpecs(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter), ArcMotion.Spring.snappy.spec(), ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.enter)),
                    MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)),
                )
                Box(m, contentAlignment = Alignment.CenterStart) {
                    when (k) {
                        "edit" -> if (multiline) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { SaveButton(onSave); CancelButton(onCancel) }
                            else Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { SaveButton(onSave); CancelButton(onCancel) }
                        "saving" -> Spinner(reduced)
                        "saved" -> DrawnCheck(reduced)
                        "failed" -> Box(Modifier.padding(start = 1.dp)) { ArcIconView(ArcIcon.CircleAlert, size = 16.dp, color = ArcTheme.colors.danger, strokeWidth = 1.75f) }
                        else -> Pencil(pencilShown, reduced, onPencil)
                    }
                }
            }
        }
    }
}

@Composable
private fun Pencil(shown: Boolean, reduced: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val alpha by animateFloatAsState(if (shown || hovered) 1f else 0f, if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast), label = "pencil")
    Box(Modifier.padding(start = 2.dp).hoverable(src).alpha(alpha).pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) }) {
        ArcIconView(ArcIcon.Pencil, size = 14.dp, color = ArcTheme.colors.textMuted, strokeWidth = 1.75f)
    }
}

@Composable
private fun SaveButton(onClick: () -> Unit) = RoundAction(true, ArcIcon.Check, onClick)
@Composable
private fun CancelButton(onClick: () -> Unit) = RoundAction(false, ArcIcon.X, onClick)

@Composable
private fun RoundAction(primary: Boolean, icon: ArcIcon, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val reduced = ArcTheme.reducedMotion
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    var pressed by remember { mutableStateOf(false) }
    val fast: AnimationSpec<Float> = if (reduced) snap() else ArcMotion.tween(ArcMotion.Duration.fast)
    val bg by animateCssColorAsState(
        if (primary) (if (hovered) mixOklab(c.foreground, c.background, .86f) else c.foreground) else (if (hovered) c.surfaceMuted else c.surface), fast,
    )
    val border by animateCssColorAsState(if (primary) c.foreground.copy(alpha = 0f) else if (hovered) c.borderStrong else c.border, fast)
    val fg by animateCssColorAsState(if (primary) c.background else if (hovered) c.foreground else c.textSecondary, fast)
    val scale by animateFloatAsState(if (pressed && !reduced) .96f else 1f, ArcMotion.tween(ArcMotion.Duration.instant), label = "press")
    Box(
        Modifier.size(28.dp).graphicsLayer { scaleX = scale; scaleY = scale }.hoverable(src)
            .drawBehind {
                val bw = 1.dp.toPx()
                drawCircle(bg)
                if (border.alpha > 0f) drawCircle(border, size.minDimension / 2 - bw / 2, style = Stroke(bw))
            }
            // Pressing an action never takes focus from the field.
            .pointerInput(Unit) { detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = { onClick() }) },
        contentAlignment = Alignment.Center,
    ) { ArcIconView(icon, size = 15.dp, color = fg, strokeWidth = 2f) }
}

@Composable
private fun Spinner(reduced: Boolean) {
    val c = ArcTheme.colors
    val turn = rememberInfiniteTransition(label = "spin")
    val angle by turn.animateFloat(0f, 360f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart), label = "angle")
    Canvas(Modifier.padding(start = 2.dp).size(14.dp)) {
        val w = 1.5.dp.toPx()
        rotate(if (reduced) 0f else angle) {
            // A border with its right side transparent: three quarters of the ring, cut on the diagonals.
            drawArc(c.textMuted, if (reduced) 135f else 135f, 270f, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w))
        }
    }
}

/** The tick draws itself from its short stroke, the way a hand would write it. */
@Composable
private fun DrawnCheck(reduced: Boolean) {
    val c = ArcTheme.colors
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    val alpha = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduced) return@LaunchedEffect
        launch { alpha.animateTo(1f, tween(50, 60, MIO)) }
        progress.animateTo(1f, tween(320, 60, ArcMotion.Ease.enter))
    }
    Canvas(Modifier.padding(start = 1.dp).size(16.dp).graphicsLayer { this.alpha = alpha.value }) {
        val s = size.width / 24f
        val path = Path().apply { moveTo(4f * s, 12.5f * s); lineTo(9f * s, 17.5f * s); lineTo(20f * s, 6.5f * s) }
        val measure = PathMeasure().apply { setPath(path, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * progress.value, part, true)
        drawPath(part, c.success, style = Stroke(2.25f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A message row that opens and closes its height on a spring while the words rise in. */
@Composable
private fun Reveal(message: IeMessage?, reduced: Boolean, onRetry: (String) -> Unit) {
    val c = ArcTheme.colors
    val fonts = ArcTheme.fonts
    val scope = rememberCoroutineScope()
    val height = remember { SpringValue(-1f) }
    val goal = remember { floatArrayOf(-1f) }
    Box(
        Modifier.fillMaxWidth().clipToBounds().layout { m, cs ->
            val p = m.measure(cs.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            val target = p.height.toFloat()
            if (height.value < 0f || reduced) { if (height.value != target) height.jump(target); goal[0] = target }
            else if (abs(goal[0] - target) >= .5f) { goal[0] = target; height.animateTo(scope, target, ArcMotion.Spring.smooth.spec(.5f)) }
            layout(p.width, height.value.coerceAtLeast(0f).roundToInt()) { p.place(0, 0) }
        },
    ) {
        PopSwap(message, Modifier.fillMaxWidth(), contentKey = { it?.key }) { msg ->
            if (msg == null) return@PopSwap
            val em = 12.dp
            val m = if (reduced) presence(MotionFrame(alpha = 0f), MotionFrame(alpha = 0f), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, MIO)), MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.instant, MIO)))
            else presence(
                MotionFrame(alpha = 0f, y = em * .3f, blur = ArcMotion.Blur.soft.dp),
                MotionFrame(alpha = 0f, y = em * -.3f, blur = ArcMotion.Blur.subtle.dp),
                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.standard, ArcMotion.Ease.enter)),
                MotionSpecs.all(ArcMotion.tween(ArcMotion.Duration.fast, ArcMotion.Ease.standard)),
            )
            Row(m.fillMaxWidth().padding(start = PAD_X + 1.dp, top = 6.dp, end = PAD_X, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.padding(top = 2.dp)) { ArcIconView(ArcIcon.CircleAlert, size = 14.dp, color = c.danger, strokeWidth = 2f) }
                val style = fonts.body(ArcTextSize.xs)
                if (msg.link == null) ArcText(msg.text, style = style, color = if (msg.failed) c.textSecondary else c.danger)
                else LinkedText(msg.text, msg.link, style, c.textSecondary) { onRetry(msg.key.removePrefix("failed:")) }
            }
        }
    }
}

/** Copy that ends in an underlined button, wrapping like inline text. */
@Composable
private fun LinkedText(text: String, link: String, style: TextStyle, color: Color, onClick: () -> Unit) {
    val c = ArcTheme.colors
    val full = text + link
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val annotated = androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        pushStyle(androidx.compose.ui.text.SpanStyle(color = c.foreground, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)); append(link); pop()
    }
    BasicText(
        annotated,
        Modifier.drawBehind {
            val l = layout ?: return@drawBehind
            // The link's underline: 3px below the baseline, in the strong border colour, on every line it spans.
            val start = text.length; val end = full.length
            for (line in l.getLineForOffset(start)..l.getLineForOffset(end - 1)) {
                val a = max(start, l.getLineStart(line)); val b = min(end, l.getLineEnd(line))
                val x0 = l.getHorizontalPosition(a, true); val x1 = l.getHorizontalPosition(b, true)
                val y = l.getLineBaseline(line) + 3.dp.toPx()
                drawRect(c.borderStrong, Offset(min(x0, x1), y), Size(abs(x1 - x0), 140f / 2048f * 12.dp.toPx()))
            }
        }.pointerInput(Unit) {
            detectTapGestures(onTap = { pos ->
                val l = layout ?: return@detectTapGestures
                if (l.getOffsetForPosition(pos) >= text.length) onClick()
            })
        },
        style = style, color = { color }, onTextLayout = { layout = it },
    )
}
