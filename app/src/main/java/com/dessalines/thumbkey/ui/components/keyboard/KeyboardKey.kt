package com.dessalines.thumbkey.ui.components.keyboard
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.dessalines.thumbkey.IMEService
import com.dessalines.thumbkey.db.DEFAULT_HOLD_TIME
import com.dessalines.thumbkey.db.DEFAULT_OUTLINE_COLOR
import com.dessalines.thumbkey.db.DEFAULT_OUTLINE_STRENGTH
import com.dessalines.thumbkey.db.DEFAULT_SMOOTHING_WINDOW
import com.dessalines.thumbkey.utils.CharModel
import com.dessalines.thumbkey.utils.GestureReader
import com.dessalines.thumbkey.utils.Slices
import com.dessalines.thumbkey.utils.Tick
import com.dessalines.thumbkey.utils.WordPick
import com.dessalines.thumbkey.utils.outlineColor
import com.dessalines.thumbkey.utils.selectWordAt
import com.dessalines.thumbkey.utils.CircularDirection
import com.dessalines.thumbkey.utils.CircularDragAction
import com.dessalines.thumbkey.utils.Flicklog
import com.dessalines.thumbkey.utils.Flicklog.watch
import com.dessalines.thumbkey.utils.FontSizeVariant
import com.dessalines.thumbkey.utils.KeyAction
import com.dessalines.thumbkey.utils.ColorVariant
import com.dessalines.thumbkey.utils.KeyC
import com.dessalines.thumbkey.utils.KeyDisplay
import com.dessalines.thumbkey.utils.KeyItemC
import com.dessalines.thumbkey.utils.KeyboardDefinitionSettings
import com.dessalines.thumbkey.utils.KeyboardPosition
import com.dessalines.thumbkey.utils.Selection
import com.dessalines.thumbkey.utils.SlideType
import com.dessalines.thumbkey.utils.SwipeDirection
import com.dessalines.thumbkey.utils.SwipeNWay
import com.dessalines.thumbkey.utils.TAG
import com.dessalines.thumbkey.utils.buildTapActions
import com.dessalines.thumbkey.utils.circularDirection
import com.dessalines.thumbkey.utils.colorVariantToColor
import com.dessalines.thumbkey.utils.deleteWordBeforeCursor
import com.dessalines.thumbkey.utils.doneKeyAction
import com.dessalines.thumbkey.utils.LocalFlickScale
import com.dessalines.thumbkey.utils.LocalNeon
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import com.dessalines.thumbkey.utils.LocalNeonMod
import com.dessalines.thumbkey.utils.drawNeonFrame
import com.dessalines.thumbkey.utils.neonTextColor
import androidx.compose.ui.draw.drawBehind
import com.dessalines.thumbkey.utils.fontSizeVariantToFontSize
import com.dessalines.thumbkey.utils.isPasswordField
import com.dessalines.thumbkey.utils.nextWordAfterCursor
import com.dessalines.thumbkey.utils.performKeyAction
import com.dessalines.thumbkey.utils.previousWordBeforeCursor
import com.dessalines.thumbkey.utils.pxToSp
import com.dessalines.thumbkey.utils.startSelection
import com.dessalines.thumbkey.utils.swipeDirection
import com.dessalines.thumbkey.utils.toPx
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// magic number found from trial and error
private const val DRAG_RETURN_THRESHOLD_FACTOR = 0.71f
private val DIAGONALS = setOf(SwipeDirection.TOP_LEFT, SwipeDirection.TOP_RIGHT, SwipeDirection.BOTTOM_LEFT, SwipeDirection.BOTTOM_RIGHT)
private const val TICK_DWELL = 40L // ms the furthest point stays in a slice before it ticks
private const val TICK_GAP = 130L // ms after the press before any slice tick: the click runs ~133 ms on his motor
private const val SLIDE_STEP_DP = 13f // wurstfinger's 14 pt per character, the same 2.2 mm on his phone
private const val SLIDE_GAIN_SLOW = 0.75f // a crawl: ~17 dp per character
private const val SLIDE_GAIN_FAST = 2.2f // a fling: ~6 dp per character
private const val SLIDE_SPEED_SLOW = 0.15f // dp/ms, at or under it the gain is SLIDE_GAIN_SLOW
private const val SLIDE_SPEED_FAST = 0.9f // dp/ms, at or over it the gain is SLIDE_GAIN_FAST

private const val SLIDE_HOLD_SLOW_TICK_THRESHOLD = 4 // number of ticks at the slow rate
private const val SLIDE_HOLD_SLOW_TICK_DELAY_MS = 300L // ms between ticks during slow phase
private const val SLIDE_HOLD_FAST_TICK_DELAY_MS = 100L // ms between ticks during fast phase

// holding backspace still: the first repeat, then characters at an interval easing from START to END over
// EASE, then whole words at a steady pace from WORDS_AFTER (all from touch-down)
private const val BACKSPACE_REPEAT_DELAY_MS = 400L
private const val BACKSPACE_REPEAT_START_MS = 120L
private const val BACKSPACE_REPEAT_END_MS = 25L
private const val BACKSPACE_REPEAT_EASE_MS = 1500L
private const val BACKSPACE_REPEAT_WORDS_AFTER_MS = 2000L
private const val BACKSPACE_REPEAT_WORD_MS = 300L

// swiping left across backspace deletes as the thumb moves (Wurstfinger's delete slide): live past ACTIVATE,
// one character per STEP of travel times a gain that rides the thumb's speed over the last SPEED_WINDOW, 1x at
// SLOW and below, MAX_GAIN at FAST and above, smoothstep between. dragging back right in the same swipe puts
// back what it ate
private const val DELETE_SWIPE_ACTIVATE_DP = 28f
private const val DELETE_SWIPE_STEP_DP = 14f
private const val DELETE_SWIPE_SPEED_WINDOW_MS = 40f
private const val DELETE_SWIPE_SLOW_DP_S = 200f
private const val DELETE_SWIPE_FAST_DP_S = 1500f
private const val DELETE_SWIPE_MAX_GAIN = 4f

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeyboardKey(
    key: KeyItemC,
    // Hidden background key to detect swipes for. When a swipe isn't captured by the key, the ghost
    // key will attempt to capture it instead. This is derived automatically from the keyboard
    // layout, and should not be set directly in the keyboard definition.
    ghostKey: KeyItemC? = null,
    lastAction: MutableState<Pair<KeyAction, TimeMark>?>,
    animationHelperSpeed: Int,
    animationSpeed: Int,
    autoCapitalize: Boolean,
    keyboardSettings: KeyboardDefinitionSettings,
    spacebarMultiTaps: Boolean,
    vibrateOnTap: Boolean,
    vibrateOnSlide: Boolean,
    soundOnTap: Boolean,
    hideLetters: Boolean,
    hideSymbols: Boolean,
    capsLock: Boolean,
    legendHeight: Int,
    legendWidth: Int,
    keyPadding: Int,
    keyHeight: Float,
    keyWidth: Float,
    keyBorderWidth: Float,
    keyRadius: Float,
    minSwipeLength: Int,
    slideSensitivity: Int,
    slideEnabled: Boolean,
    slideCursorMovementMode: Int,
    slideSpacebarDeadzoneEnabled: Boolean,
    slideBackspaceDeadzoneEnabled: Boolean,
    onToggleShiftMode: (enable: Boolean) -> Unit,
    onToggleCtrlMode: (enable: Boolean) -> Unit,
    onToggleAltMode: (enable: Boolean) -> Unit,
    onToggleNumericMode: (enable: Boolean) -> Unit,
    onToggleEmojiMode: (enable: Boolean) -> Unit,
    onToggleClipboardMode: (enable: Boolean) -> Unit,
    onToggleSketchMode: (enable: Boolean) -> Unit,
    onToggleCapsLock: () -> Unit,
    onToggleHideLetters: () -> Unit,
    onAutoCapitalize: (enable: Boolean) -> Unit,
    onSwitchLanguage: () -> Unit,
    onChangePosition: ((old: KeyboardPosition) -> KeyboardPosition) -> Unit,
    onKeyEvent: (action: KeyAction) -> Unit,
    oppositeCaseKey: KeyItemC? = null,
    numericKey: KeyItemC? = null,
    dragReturnEnabled: Boolean,
    circularDragEnabled: Boolean,
    clockwiseDragAction: CircularDragAction,
    counterclockwiseDragAction: CircularDragAction,
    slideHoldEnabled: Boolean,
    holdTime: Int = DEFAULT_HOLD_TIME,
    smoothingWindow: Int = DEFAULT_SMOOTHING_WINDOW,
    outlineColorChoice: Int = DEFAULT_OUTLINE_COLOR,
    outlineStrength: Int = DEFAULT_OUTLINE_STRENGTH,
    onSketchAction: (action: KeyAction.Sketch) -> Unit = {},
) {
    // Necessary for swipe settings to get updated correctly
    val id =
        key.toString() + ghostKey.toString() + animationHelperSpeed + animationSpeed + autoCapitalize +
            vibrateOnTap + vibrateOnSlide + soundOnTap + legendHeight + legendWidth + minSwipeLength +
            slideSensitivity + slideEnabled + slideCursorMovementMode + slideSpacebarDeadzoneEnabled +
            slideBackspaceDeadzoneEnabled + dragReturnEnabled + circularDragEnabled +
            clockwiseDragAction.ordinal + counterclockwiseDragAction.ordinal +
            slideHoldEnabled + holdTime + smoothingWindow

    val ctx = LocalContext.current
    val ime = ctx as IMEService
    val scope = rememberCoroutineScope()

    // Don't show animations for password fields
    val isPasswordField by remember { mutableStateOf(isPasswordField(ime)) }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isDragged = remember { mutableStateOf(false) }
    val releasedKey = remember { mutableStateOf<String?>(null) }

    var tapCount by remember { mutableIntStateOf(0) }
    val tapActions =
        if (spacebarMultiTaps) {
            buildTapActions(key)
        } else {
            listOf(key.center.action)
        }

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var hasSlideMoveCursorTriggered by remember { mutableStateOf(false) }
    var slideResidual by remember { mutableFloatStateOf(0f) }
    var slideSpeed by remember { mutableFloatStateOf(0f) }
    var slideLastMs by remember { mutableLongStateOf(0L) }
    var positions by remember { mutableStateOf(listOf<Offset>()) }
    var maxOffset by remember { mutableStateOf(Offset(0f, 0f)) }
    val trail = remember { Flicklog.Trail() }
    val density = LocalDensity.current.density

    val readerConfig = remember(density, smoothingWindow) { GestureReader.Config.of(density, smoothingWindow) }
    var cursorAtDown by remember { mutableIntStateOf(-1) }

    // the whole path from touch-down, which the flick log watches; Thumb-Key's own drag offsets
    // start only after the touch slop
    fun readTrail(): GestureReader.Reading {
        val pts =
            if (trail.points.size >= 2) {
                trail.points.map { GestureReader.Pt(it[1].toDouble(), it[2].toDouble()) }
            } else {
                listOf(GestureReader.Pt(0.0, 0.0)) + positions.map { GestureReader.Pt(it.x.toDouble(), it.y.toDouble()) }
            }
        return GestureReader.read(pts, readerConfig, minSwipeLength.toDouble())
    }

    // the key's circle cut into directions (utils/Slices.kt); a ghost key makes every key eight-way
    val arcs =
        remember(key, ghostKey) {
            Slices.arcs(if (ghostKey == null) key.swipeType else SwipeNWay.EIGHT_WAY) {
                key.getSwipe(it) != null || ghostKey?.getSwipe(it) != null
            }
        }

    fun resolveSwipe(dir: SwipeDirection?): KeyAction = key.getSwipe(dir)?.action ?: ghostKey?.getSwipe(dir)?.action ?: key.center.action

    fun passwordNow() = com.dessalines.thumbkey.utils.isPasswordField(ime)

    val lastPick = remember { arrayOfNulls<WordPick.Result>(1) }


    val repeatsDelete = key.slideType == SlideType.DELETE
    var deleteLive by remember { mutableStateOf(false) }
    var deleteResidual by remember { mutableFloatStateOf(0f) }
    var deleteLastX by remember { mutableFloatStateOf(0f) }
    val deleteEaten = remember { StringBuilder() }
    var deleteTicks by remember { mutableIntStateOf(0) }
    var deleteRepeating by remember { mutableStateOf(false) }

    // holding a letter types the digit in its slot on the number panel
    val holdAction =
        if (repeatsDelete) null else key.longPress ?: run {
            val c = key.center.action
            val n = numericKey?.center?.action
            if (c is KeyAction.CommitText && c.text.length == 1 && c.text[0].isLetter() && n is KeyAction.CommitText) n else null
        }

    fun logTouch(
        action: KeyAction,
        path: String,
        pick: WordPick.Result? = null,
    ) = Flicklog.write(ctx, trail, key, action, path, density, keyWidth, keyHeight, minSwipeLength, isPasswordField || passwordNow(), pick)

    var selection by remember { mutableStateOf(Selection()) }

    // Slide-hold states
    var slideHoldDirection by remember { mutableStateOf<SwipeDirection?>(null) }
    var slideHoldReturnDetected by remember { mutableStateOf(false) }
    var slideHoldTickCount by remember { mutableIntStateOf(0) }
    var slideHoldRepeatJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // the neon board (utils/Neon.kt): controllers take its violet, except the space bar, which stays a key
    val neon = LocalNeon.current
    val neonMod =
        key.backgroundColor == ColorVariant.SURFACE_VARIANT &&
            (key.center.action as? KeyAction.CommitText)?.text != " "
    val neonHue = if (neonMod) neon.modColor else neon.frameColor
    val lit = isDragged.value || isPressed
    // the strike: the raw finger, not Compose's press (which a quick tap can finish before it ever shows),
    // snapping to 1 on touch and dying out over `after` ms once it lifts
    var touching by remember { mutableStateOf(false) }
    val strike = remember { Animatable(0f) }
    LaunchedEffect(touching, neon.after) {
        if (touching) {
            strike.snapTo(1f)
        } else if (neon.after <= 0f) {
            strike.snapTo(0f)
        } else {
            strike.animateTo(0f, tween(neon.after.toInt(), easing = LinearOutSlowInEasing))
        }
    }

    val backgroundColor =
        if (neon.on) {
            neonHue.copy(alpha = (neon.fill / 100f).coerceIn(0f, 1f))
        } else if (!lit) {
            colorVariantToColor(colorVariant = key.backgroundColor)
        } else {
            MaterialTheme.colorScheme.inversePrimary
        }

    val keyBorderColour =
        outlineColor(
            MaterialTheme.colorScheme.outline,
            MaterialTheme.colorScheme.background.luminance() < 0.5f,
            outlineColorChoice,
            outlineStrength,
        )
    val keySize = (keyHeight + keyWidth) / 2.0
    val view = LocalView.current
    val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    // a tick each time the furthest point of a flick, past the line, settles in another slice that holds something
    // (none for an empty one, none for the straight it arms in; a diagonal ticks even as the first, so every diagonal
    // letter is felt: the click says pressed, the tick says off the straight). settles: it stays there TICK_DWELL ms, or the thumb lifts
    // in it, so a slice only passed through never ticks, and a tick never lands within TICK_GAP of the press, where it
    // would cut the press's click: a diagonal passes the straight beside it right after the press, and a tick there
    // read as a double press (a faint one cut the click and was felt as nothing)
    var tickScanned by remember { mutableIntStateOf(0) }
    var tickFar by remember { mutableFloatStateOf(0f) }
    var tickFarX by remember { mutableFloatStateOf(0f) }
    var tickFarY by remember { mutableFloatStateOf(0f) }
    var tickSlice by remember { mutableStateOf<SwipeDirection?>(null) }
    var tickPending by remember { mutableStateOf<SwipeDirection?>(null) }
    var tickArmed by remember { mutableStateOf(false) }
    var tickJob by remember { mutableStateOf<Job?>(null) }
    val pressAt = remember { longArrayOf(0L) }

    fun sliceTickAt(dwell: Long) {
        tickJob?.cancel()
        val wait = maxOf(dwell, pressAt[0] + TICK_GAP - SystemClock.uptimeMillis(), 0L)
        tickJob =
            scope.launch {
                delay(wait)
                val d = tickPending ?: return@launch
                val was = tickSlice
                tickPending = null
                tickSlice = d
                if (vibrateOnTap) Tick.play(ctx)
                Log.d(TAG, "slice tick: $was -> $d after ${wait}ms, haptic $vibrateOnTap")
            }
    }

    fun sliceTickStep() {
        val pts = trail.points
        while (tickScanned < pts.size) {
            val p = pts[tickScanned++]
            val d = p[1] * p[1] + p[2] * p[2]
            if (d > tickFar) {
                tickFar = d
                tickFarX = p[1]
                tickFarY = p[2]
            }
        }
        if (tickFar <= minSwipeLength.toFloat() * minSwipeLength) return
        val dir = Slices.read(arcs, Slices.angleOf(tickFarX, tickFarY))
        val empty = resolveSwipe(dir) == resolveSwipe(null)
        if (!tickArmed) {
            tickArmed = true
            if (dir in DIAGONALS && !empty) {
                tickPending = dir
                sliceTickAt(TICK_DWELL)
            } else {
                tickSlice = dir
            }
            return
        }
        if (dir == tickSlice || empty) {
            tickJob?.cancel()
            tickPending = null
            return
        }
        if (dir == tickPending) return
        tickPending = dir
        sliceTickAt(TICK_DWELL)
    }

    LaunchedEffect(key1 = isPressed) {
        if (isPressed) {
            pressAt[0] = SystemClock.uptimeMillis()
            if (vibrateOnTap) {
                // This is a workaround for only having LongPress
                // https://stackoverflow.com/questions/68333741/how-to-perform-a-haptic-feedback-in-jetpack-compose
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            if (soundOnTap) {
                audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, .1f)
            }
        }
    }

    // the thumb's horizontal speed in dp/s over the last few ms of the trail
    fun trailSpeed(): Float {
        val pts = trail.points
        if (pts.size < 2) return 0f
        val last = pts.last()
        var i = pts.size - 2
        while (i > 0 && last[0] - pts[i][0] < DELETE_SWIPE_SPEED_WINDOW_MS) i--
        val dt = last[0] - pts[i][0]
        return if (dt > 0) abs(last[1] - pts[i][1]) / density / dt * 1000 else 0f
    }

    fun deleteSwipeStep() {
        val x = trail.points.lastOrNull()?.get(1) ?: return
        if (!deleteLive) {
            if (x / density > -DELETE_SWIPE_ACTIVATE_DP) return
            deleteLive = true
            deleteLastX = x
            return
        }
        val t = ((trailSpeed() - DELETE_SWIPE_SLOW_DP_S) / (DELETE_SWIPE_FAST_DP_S - DELETE_SWIPE_SLOW_DP_S)).coerceIn(0f, 1f)
        val gain = 1 + (DELETE_SWIPE_MAX_GAIN - 1) * t * t * (3 - 2 * t)
        deleteResidual += (x - deleteLastX) / density * gain
        deleteLastX = x
        val ic = ime.currentInputConnection ?: return
        while (deleteResidual <= -DELETE_SWIPE_STEP_DP) {
            deleteResidual += DELETE_SWIPE_STEP_DP
            val before = ic.getTextBeforeCursor(2, 0) ?: ""
            if (before.isEmpty()) {
                deleteResidual = 0f
                break
            }
            val n = if (before.length == 2 && Character.isSurrogatePair(before[0], before[1])) 2 else 1
            deleteEaten.append(before, before.length - n, before.length)
            ic.deleteSurroundingText(n, 0)
            deleteTicks++
            if (vibrateOnSlide) Tick.play(ctx)
        }
        while (deleteResidual >= DELETE_SWIPE_STEP_DP) {
            if (deleteEaten.isEmpty()) {
                deleteResidual = 0f
                break
            }
            deleteResidual -= DELETE_SWIPE_STEP_DP
            val end = deleteEaten.length
            val n = if (end >= 2 && Character.isSurrogatePair(deleteEaten[end - 2], deleteEaten[end - 1])) 2 else 1
            ic.commitText(deleteEaten.substring(end - n), 1)
            deleteEaten.setLength(end - n)
            deleteTicks++
            if (vibrateOnSlide) Tick.play(ctx)
        }
        if (deleteEaten.isEmpty() && deleteResidual > 0) deleteResidual = 0f
    }

    // a drag start cancels the press, and so this wait: a flick or slide before the first repeat stays one.
    // once it repeats it runs in the key's scope, so movement can't stop it; only lifting the thumb does
    LaunchedEffect(isPressed) {
        if (!isPressed || !repeatsDelete) return@LaunchedEffect
        deleteRepeating = false
        val downAt = System.currentTimeMillis()
        delay(BACKSPACE_REPEAT_DELAY_MS)
        if (!trail.open) return@LaunchedEffect
        deleteRepeating = true
        scope.launch {
            var chars = 0
            var words = 0
            val firstAt = System.currentTimeMillis()
            while (trail.open) {
                val now = System.currentTimeMillis()
                val pause =
                    if (now - downAt >= BACKSPACE_REPEAT_WORDS_AFTER_MS) {
                        deleteWordBeforeCursor(ime)
                        words++
                        BACKSPACE_REPEAT_WORD_MS
                    } else {
                        ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                        ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
                        chars++
                        val t = ((now - firstAt).toFloat() / BACKSPACE_REPEAT_EASE_MS).coerceAtMost(1f)
                        (BACKSPACE_REPEAT_START_MS + (BACKSPACE_REPEAT_END_MS - BACKSPACE_REPEAT_START_MS) * t).toLong()
                    }
                if (vibrateOnTap) Tick.play(ctx)
                delay(pause)
            }
            Log.d(TAG, "backspace repeat: $chars chars, $words words")
            logTouch(KeyAction.Noop, "repeat")
        }
    }

    suspend fun repeatCursorMovement(dir: SwipeDirection) {
        var tickCount = 0
        while (currentCoroutineContext().isActive) {
            val delayMs =
                if (tickCount < SLIDE_HOLD_SLOW_TICK_THRESHOLD) {
                    SLIDE_HOLD_SLOW_TICK_DELAY_MS
                } else {
                    SLIDE_HOLD_FAST_TICK_DELAY_MS
                }
            delay(delayMs)
            val keyCode =
                when (dir) {
                    SwipeDirection.LEFT -> {
                        KeyEvent.KEYCODE_DPAD_LEFT
                    }

                    SwipeDirection.RIGHT -> {
                        KeyEvent.KEYCODE_DPAD_RIGHT
                    }

                    else -> {
                        // This should never happen)
                        Log.d(TAG, "ERROR: Invalid swipe direction: $dir")
                    }
                }
            if (slideHoldReturnDetected) {
                if (dir == SwipeDirection.RIGHT) nextWordAfterCursor(ime) else previousWordBeforeCursor(ime)
            } else {
                ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
            tickCount++
            slideHoldTickCount = tickCount
            if (vibrateOnSlide) Tick.play(ctx)
        }
    }

    suspend fun repeatDeleteAction() {
        var tickCount = 0
        while (currentCoroutineContext().isActive) {
            val delayMs =
                if (tickCount < SLIDE_HOLD_SLOW_TICK_THRESHOLD) {
                    SLIDE_HOLD_SLOW_TICK_DELAY_MS
                } else {
                    SLIDE_HOLD_FAST_TICK_DELAY_MS
                }
            delay(delayMs)
            if (slideHoldReturnDetected) {
                deleteWordBeforeCursor(ime)
            } else {
                ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                ime.currentInputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            }
            tickCount++
            slideHoldTickCount = tickCount
            if (vibrateOnSlide) Tick.play(ctx)
        }
    }

    /**
     * Resets all state variables associated with the slide-hold gesture.
     *
     * @return The number of ticks that occurred during the slide-hold before it was reset.
     */
    fun resetSlideHoldVariables(): Int {
        // Always clean up slide-hold at drag end. Capture ticks before clearing
        // so the branch below can decide whether the hold actually fired.
        val slideHoldTicks = slideHoldTickCount
        slideHoldRepeatJob?.cancel()
        slideHoldRepeatJob = null
        slideHoldDirection = null
        slideHoldReturnDetected = false
        slideHoldTickCount = 0
        return slideHoldTicks
    }

    fun handleSlideHold() {
        // Slide-hold: detect swipe direction, then
        // repeat cursor movement (spacebar) or deletion (backspace) while held
        val returnThreshold = minSwipeLength * DRAG_RETURN_THRESHOLD_FACTOR

        if (slideHoldDirection != null) {
            // Direction already detected; check for return gesture.
            if (!slideHoldReturnDetected && maxOffset.getDistance() >= minSwipeLength) {
                // Mirrors the drag-return detection in onDragEnd: the gesture qualifies as "slide-and-return" if either
                // (a) it's close enough to the origin, or
                // (b) it moved into a different cardinal direction from the max-offset direction.
                val currentOffset = positions.lastOrNull() ?: Offset(offsetX, offsetY)
                val closeEnough = currentOffset.getDistance() <= returnThreshold
                val currentSwipeDirection =
                    swipeDirection(
                        currentOffset.x,
                        currentOffset.y,
                        minSwipeLength,
                        SwipeNWay.FOUR_WAY_CROSS,
                    )
                val maxSwipeDirection =
                    swipeDirection(
                        maxOffset.x,
                        maxOffset.y,
                        minSwipeLength,
                        SwipeNWay.FOUR_WAY_CROSS,
                    )
                val oppositeDirection = currentSwipeDirection != maxSwipeDirection
                if (closeEnough || oppositeDirection) {
                    slideHoldReturnDetected = true
                }
            }
        } else {
            // Try to detect cardinal swipe direction
            val dir =
                swipeDirection(
                    offsetX,
                    offsetY,
                    minSwipeLength,
                    SwipeNWay.FOUR_WAY_CROSS,
                )
            if (dir == null) {
                return
            }

            slideHoldDirection = dir
            when (key.slideType) {
                SlideType.MOVE_CURSOR -> {
                    if (dir == SwipeDirection.LEFT || dir == SwipeDirection.RIGHT) {
                        // Launch repeating cursor movement coroutine
                        slideHoldRepeatJob = scope.launch { repeatCursorMovement(dir) }
                    }
                }

                SlideType.DELETE -> {
                    // Backspace: only left-swipe is supported
                    if (dir == SwipeDirection.LEFT) {
                        slideHoldRepeatJob = scope.launch { repeatDeleteAction() }
                    }
                }

                SlideType.NONE -> {}
            }
        }
    }

    val keyboardKeyModifier =
        Modifier
            .height(keyHeight.dp)
            .width(keyWidth.dp * key.widthMultiplier)
            .padding(keyPadding.dp)
            .then(
                if (neon.on) {
                    Modifier
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                touching = true
                                do {
                                    val e = awaitPointerEvent(PointerEventPass.Initial)
                                } while (e.changes.any { it.pressed })
                                touching = false
                            }
                        }.drawBehind { drawNeonFrame(neon, neonHue, strike.value) }
                } else {
                    Modifier
                },
            )
            .clip(RoundedCornerShape(if (neon.on) neon.radius.dp else keyRadius.dp))
            .then(
                if (keyBorderWidth > 0.0 && !neon.on) {
                    Modifier.border(
                        keyBorderWidth.dp,
                        keyBorderColour,
                        shape = RoundedCornerShape(keyRadius.dp),
                    )
                } else {
                    (Modifier)
                },
            ).background(color = backgroundColor)
            .watch(trail)
            // Note: pointerInput has a delay when switching keyboards, so you must use this
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                hapticFeedbackEnabled = false, // We manually trigger haptics instead
                onClick = {
                    if (deleteRepeating) {
                        deleteRepeating = false
                        return@combinedClickable
                    }
                    // Set the last key info, and the tap count
                    val cAction = key.center.action
                    lastAction.value?.let { (lastAction, time) ->
                        if (time.elapsedNow() < 1.seconds && lastAction == cAction && !ime.didCursorMove()) {
                            tapCount += 1
                        } else {
                            tapCount = 0
                        }
                    }
                    lastAction.value = Pair(cAction, TimeSource.Monotonic.markNow())

                    // Set the correct action
                    val action = tapActions[tapCount % tapActions.size]
                    performKeyAction(
                        action = action,
                        ime = ime,
                        autoCapitalize = autoCapitalize,
                        keyboardSettings = keyboardSettings,
                        onToggleShiftMode = onToggleShiftMode,
                        onToggleCtrlMode = onToggleCtrlMode,
                        onToggleAltMode = onToggleAltMode,
                        onToggleNumericMode = onToggleNumericMode,
                        onToggleEmojiMode = onToggleEmojiMode,
                        onToggleClipboardMode = onToggleClipboardMode,
                        onToggleSketchMode = onToggleSketchMode,
                        onToggleCapsLock = onToggleCapsLock,
                        onToggleHideLetters = onToggleHideLetters,
                        onAutoCapitalize = onAutoCapitalize,
                        onSwitchLanguage = onSwitchLanguage,
                        onChangePosition = onChangePosition,
                        onKeyEvent = onKeyEvent,
                        onSketchAction = onSketchAction,
                    )
                    logTouch(action, "tap")
                    doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                },
                onLongClick = {
                    holdAction?.let { action ->
                        performKeyAction(
                            action = action,
                            ime = ime,
                            autoCapitalize = autoCapitalize,
                            keyboardSettings = keyboardSettings,
                            onToggleShiftMode = onToggleShiftMode,
                            onToggleCtrlMode = onToggleCtrlMode,
                            onToggleAltMode = onToggleAltMode,
                            onToggleNumericMode = onToggleNumericMode,
                            onToggleEmojiMode = onToggleEmojiMode,
                            onToggleClipboardMode = onToggleClipboardMode,
                            onToggleSketchMode = onToggleSketchMode,
                            onToggleCapsLock = onToggleCapsLock,
                            onToggleHideLetters = onToggleHideLetters,
                            onAutoCapitalize = onAutoCapitalize,
                            onSwitchLanguage = onSwitchLanguage,
                            onChangePosition = onChangePosition,
                            onKeyEvent = onKeyEvent,
                            onSketchAction = onSketchAction,
                        )
                        logTouch(action, "long")
                        doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                        if (vibrateOnTap) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                        if (soundOnTap) {
                            audioManager.playSoundEffect(AudioManager.FX_KEY_CLICK, .1f)
                        }
                    }
                },
            )
            // The key1 is necessary, otherwise new swipes wont work
            .pointerInput(key1 = id) {
                detectDragGestures(
                    onDragStart = {
                        if (deleteRepeating) return@detectDragGestures
                        deleteLive = false
                        deleteResidual = 0f
                        deleteEaten.setLength(0)
                        deleteTicks = 0
                        isDragged.value = true
                        lastPick[0] = null
                        tickScanned = 0
                        tickFar = 0f
                        tickSlice = null
                        tickPending = null
                        tickArmed = false
                        tickJob?.cancel()
                        if (key.slideType == SlideType.MOVE_CURSOR) {
                            cursorAtDown = startSelection(ime).start
                        }
                        slideResidual = 0f
                        slideSpeed = 0f
                        slideLastMs = 0L
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (deleteRepeating) return@detectDragGestures
                        val (x, y) = dragAmount
                        offsetX += x
                        offsetY += y
                        val offset = Offset(offsetX, offsetY)
                        positions += offset
                        if (offset.getDistanceSquared() > maxOffset.getDistanceSquared()) maxOffset = offset
                        if (key.slideType == SlideType.NONE) sliceTickStep()

                        // wurstfinger's slide: it latches once the drag is past the touch slop and mostly sideways
                        // (an up or down flick on space stays a flick), then moves one character per SLIDE_STEP_DP
                        // of travel, the remainder carried into the next step. on top of it a gain by finger speed:
                        // a crawl is finer than wurstfinger, a fling covers more
                        val slideStep = SLIDE_STEP_DP.dp.toPx()
                        val nowMs = change.uptimeMillis
                        if (slideLastMs > 0L && nowMs > slideLastMs) {
                            val instant = abs(x) / density / (nowMs - slideLastMs)
                            slideSpeed = 0.6f * slideSpeed + 0.4f * instant
                        }
                        slideLastMs = nowMs
                        val speedT = ((slideSpeed - SLIDE_SPEED_SLOW) / (SLIDE_SPEED_FAST - SLIDE_SPEED_SLOW)).coerceIn(0f, 1f)
                        val slideGain = SLIDE_GAIN_SLOW + (SLIDE_GAIN_FAST - SLIDE_GAIN_SLOW) * speedT * speedT * (3 - 2 * speedT)
                        val slideLatch =
                            abs(offsetX) + viewConfiguration.touchSlop >= minSwipeLength &&
                                abs(offsetX) > abs(offsetY) &&
                                (abs(offsetY) < minSwipeLength || abs(offsetX) > 2 * abs(offsetY))

                        if ((key.slideType == SlideType.MOVE_CURSOR || key.slideType == SlideType.DELETE) && slideHoldEnabled) {
                            handleSlideHold()
                        } else if (key.slideType == SlideType.MOVE_CURSOR && slideEnabled) {
                            val slideSelectionOffsetTrigger = (keySize.dp.toPx() * 1.25) + minSwipeLength
                            if (abs(offsetY) > slideSelectionOffsetTrigger) {
                                // If user slides upwards, enable selection
                                hasSlideMoveCursorTriggered = true
                                if (!selection.active) {
                                    selection = startSelection(ime)
                                }

                                slideResidual += x * slideGain
                                val steps = (slideResidual / slideStep).toInt()
                                if (steps != 0) {
                                    if (steps < 0) {
                                        selection.left(abs(steps))
                                    } else {
                                        selection.right(steps)
                                    }
                                    ime.currentInputConnection.setSelection(
                                        selection.start,
                                        selection.end,
                                    )
                                    slideResidual -= steps * slideStep
                                    if (vibrateOnSlide) Tick.play(ctx)
                                }
                            } else if (hasSlideMoveCursorTriggered || slideLatch) {
                                slideResidual += if (hasSlideMoveCursorTriggered) x * slideGain else offsetX
                                hasSlideMoveCursorTriggered = true

                                var lengthOfSelectedText = 0
                                if (selection.active) {
                                    // Move the cursor to the beginning or end of the selection and exit selection.
                                    val location =
                                        if (offsetX < 0) {
                                            min(selection.start, selection.end)
                                        } else {
                                            max(selection.start, selection.end)
                                        }

                                    selection = Selection(location, location, false)
                                    ime.currentInputConnection.setSelection(
                                        selection.start,
                                        selection.end,
                                    )
                                } else {
                                    // Check if any text has been selected, but the selection wasn't done by this keyboard.
                                    val selectedText = ime.currentInputConnection.getSelectedText(0)
                                    if ((!selectedText.isNullOrEmpty()) && selectedText.isNotEmpty()) {
                                        lengthOfSelectedText = selectedText.length
                                    }
                                }

                                val steps = (slideResidual / slideStep).toInt()
                                if (steps != 0) {
                                    // commitText's cursor position: 2 is one character right, -1 one left
                                    var cursorMovement = if (steps > 0) steps + 1 else steps
                                    if (lengthOfSelectedText > 0) {
                                        // Deselect text that has been selected, but the selection wasn't done by this keyboard.
                                        selection = startSelection(ime)
                                        ime.currentInputConnection.setSelection(
                                            selection.start,
                                            selection.end,
                                        )
                                        selection = Selection()

                                        // Move the cursor to the end of the selection if we swipe right.
                                        if (steps > 0) {
                                            cursorMovement += lengthOfSelectedText
                                        }
                                    }
                                    ime.currentInputConnection.commitText("", cursorMovement)
                                    slideResidual -= steps * slideStep
                                    if (vibrateOnSlide) Tick.play(ctx)
                                }
                            }
                        } else if (key.slideType == SlideType.DELETE && slideEnabled) {
                            deleteSwipeStep()
                        }
                    },
                    onDragEnd = {
                        if (tickPending != null) sliceTickAt(0L)
                        if (deleteRepeating) {
                            deleteRepeating = false
                            return@detectDragGestures
                        }
                        lateinit var action: KeyAction

                        val slideHoldTicks = resetSlideHoldVariables()
                        val circledSpace =
                            key.slideType == SlideType.MOVE_CURSOR && cursorAtDown >= 0 && !selection.active &&
                                slideHoldTicks == 0 && readTrail().isCircular

                        if (deleteLive) {
                            Log.d(TAG, "backspace swipe: $deleteTicks ticks, ${deleteEaten.length} eaten")
                            deleteLive = false
                            deleteEaten.setLength(0)
                            action = KeyAction.Noop
                            logTouch(action, "live")
                            doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                        } else if (circledSpace) {
                            // a circle on the space bar selects the word the cursor was in at touch-down;
                            // the slide may have walked the cursor while the circle was drawn
                            hasSlideMoveCursorTriggered = false
                            selectWordAt(ime, cursorAtDown)
                            action = KeyAction.Noop
                            logTouch(action, "circle")
                            doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                        } else if ((key.slideType == SlideType.MOVE_CURSOR || key.slideType == SlideType.DELETE) &&
                            slideHoldEnabled && slideHoldTicks > 0
                        ) {
                            // The repeat coroutine already handled all movement/deletion; nothing more to do.
                            action = KeyAction.Noop
                            logTouch(action, "hold")
                            doneKeyAction(scope, action, isDragged, releasedKey, animationHelperSpeed)
                        } else if (key.slideType == SlideType.NONE ||
                            !slideEnabled ||
                            ((key.slideType == SlideType.DELETE) && !selection.active) ||
                            ((key.slideType == SlideType.MOVE_CURSOR) && !hasSlideMoveCursorTriggered)
                        ) {
                            hasSlideMoveCursorTriggered = false

                            // offset where we recognize if the swipe is back to the initial key
                            // this offset needs to take the minSwipeLength into consideration. Otherwise
                            // just a little (1px) swipe back would trigger the DragReturn action
                            val finalOffsetThreshold = minSwipeLength * DRAG_RETURN_THRESHOLD_FACTOR

                            // offset needed, at which the swipe qualifies for DragReturn or Circular
                            // depending on minSwipeLength setting to have consistent swipe lengths or circle sizes
                            val maxOffsetThreshold = minSwipeLength

                            val finalOffset = positions.last()
                            // we also consider the final offset small enough if it's kinda big, but
                            // in a different direction than the max offset. This ensures better
                            // swipe-and-return recognition
                            val finalOffsetSmallEnough =
                                finalOffset.getDistance() <= finalOffsetThreshold ||
                                    (
                                        swipeDirection(finalOffset.x, finalOffset.y, minSwipeLength, key.swipeType)?.equals(
                                            swipeDirection(maxOffset.x, maxOffset.y, minSwipeLength, key.swipeType),
                                        ) != true
                                    )

                            val maxOffsetDistance = maxOffset.getDistance().toDouble()
                            val maxOffsetBigEnough = maxOffsetDistance >= maxOffsetThreshold
                            action =
                                (
                                    (
                                        if (maxOffsetBigEnough && finalOffsetSmallEnough) {
                                        (
                                            if (circularDragEnabled) {
                                                val circularDragActions =
                                                    mapOf(
                                                        CircularDragAction.OppositeCase to oppositeCaseKey?.center?.action,
                                                        CircularDragAction.Numeric to numericKey?.center?.action,
                                                    )
                                                circularDirection(positions, finalOffsetThreshold, minSwipeLength)?.let {
                                                    when (it) {
                                                        CircularDirection.Clockwise -> {
                                                            circularDragActions[clockwiseDragAction]
                                                        }

                                                        CircularDirection.Counterclockwise -> {
                                                            circularDragActions[counterclockwiseDragAction]
                                                        }
                                                    }
                                                }
                                            } else {
                                                null
                                            }
                                        ) ?: (
                                            if (dragReturnEnabled) {
                                                val swipeDirection =
                                                    swipeDirection(
                                                        maxOffset.x,
                                                        maxOffset.y,
                                                        minSwipeLength,
                                                        if (ghostKey == null) key.swipeType else SwipeNWay.EIGHT_WAY,
                                                    )
                                                key.getSwipe(swipeDirection)?.swipeReturnAction
                                                    ?: oppositeCaseKey?.getSwipe(swipeDirection)?.action
                                                    ?: ghostKey?.getSwipe(swipeDirection)?.swipeReturnAction
                                            } else {
                                                null
                                            }
                                        )
                                        } else {
                                            null
                                        }
                                    )
                                    // upstream fell to the tap letter here whenever the curl-back test passed
                                    // and neither drag-return nor circles claimed it
                                    ?: run {
                                        // the reader's furthest point, cut by the key's slices; near a line
                                        // between two letters the word so far decides (utils/WordPick.kt)
                                        val reading = readTrail()
                                        val pick =
                                            WordPick.decide(
                                                travel = reading.maxDisplacement,
                                                angle = Slices.angleOf(reading.dx, reading.dy),
                                                minSwipe = minSwipeLength.toDouble(),
                                                density = density,
                                                arcs = arcs,
                                                resolve = ::resolveSwipe,
                                                model = { CharModel.get(ctx) },
                                                context = {
                                                    if (passwordNow()) {
                                                        null
                                                    } else {
                                                        ime.currentInputConnection
                                                            ?.getTextBeforeCursor(8, 0)
                                                            ?.let { CharModel.contextOf(it) }
                                                    }
                                                },
                                            )
                                        if (pick.steps.isNotEmpty()) {
                                            Log.d(
                                                TAG,
                                                "word pick: geo ${WordPick.letterOf(pick.geo)} -> ${WordPick.letterOf(pick.action)}, " +
                                                    pick.steps.joinToString { st ->
                                                        "${st.kind} ${WordPick.letterOf(st.geo)}|${WordPick.letterOf(st.alt)} " +
                                                            "w=${"%.2f".format(st.w)} p=${"%.4f".format(st.pGeo)}/${"%.4f".format(st.pAlt)}"
                                                    },
                                            )
                                        }
                                        lastPick[0] = pick
                                        pick.action
                                    }
                                ) ?: key.center.action

                            performKeyAction(
                                action = action,
                                ime = ime,
                                autoCapitalize = autoCapitalize,
                                keyboardSettings = keyboardSettings,
                                onToggleShiftMode = onToggleShiftMode,
                                onToggleCtrlMode = onToggleCtrlMode,
                                onToggleAltMode = onToggleAltMode,
                                onToggleNumericMode = onToggleNumericMode,
                                onToggleEmojiMode = onToggleEmojiMode,
                                onToggleClipboardMode = onToggleClipboardMode,
                                onToggleSketchMode = onToggleSketchMode,
                                onToggleCapsLock = onToggleCapsLock,
                                onToggleHideLetters = onToggleHideLetters,
                                onAutoCapitalize = onAutoCapitalize,
                                onSwitchLanguage = onSwitchLanguage,
                                onChangePosition = onChangePosition,
                                onKeyEvent = onKeyEvent,
                                onSketchAction = onSketchAction,
                            )
                            logTouch(action, "drag", lastPick[0])
                            doneKeyAction(
                                scope,
                                action,
                                isDragged,
                                releasedKey,
                                animationHelperSpeed,
                            )
                        } else if (key.slideType == SlideType.DELETE) {
                            action =
                                KeyAction.SendEvent(
                                    KeyEvent(
                                        KeyEvent.ACTION_DOWN,
                                        KeyEvent
                                            .KEYCODE_DEL,
                                    ),
                                )
                            // only delete if valid selection
                            val sel = ime.currentInputConnection.getSelectedText(0)
                            sel?.let {
                                if (it.isNotEmpty()) {
                                    performKeyAction(
                                        action = action,
                                        ime = ime,
                                        autoCapitalize = autoCapitalize,
                                        keyboardSettings = keyboardSettings,
                                        onToggleShiftMode = onToggleShiftMode,
                                        onToggleCtrlMode = onToggleCtrlMode,
                                        onToggleAltMode = onToggleAltMode,
                                        onToggleNumericMode = onToggleNumericMode,
                                        onToggleEmojiMode = onToggleEmojiMode,
                                        onToggleClipboardMode = onToggleClipboardMode,
                                        onToggleSketchMode = onToggleSketchMode,
                                        onToggleCapsLock = onToggleCapsLock,
                                        onToggleHideLetters = onToggleHideLetters,
                                        onAutoCapitalize = onAutoCapitalize,
                                        onSwitchLanguage = onSwitchLanguage,
                                        onChangePosition = onChangePosition,
                                        onKeyEvent = onKeyEvent,
                                        onSketchAction = onSketchAction,
                                    )
                                }
                                // Play an extra haptic effect on supported devices when slide deleting text
                                if (vibrateOnSlide && Build.VERSION.SDK_INT >= 30) {
                                    view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                                }
                            }
                            logTouch(action, "delete")
                            doneKeyAction(
                                scope,
                                action,
                                isDragged,
                                releasedKey,
                                animationHelperSpeed,
                            )
                        } else {
                            hasSlideMoveCursorTriggered = false
                            action =
                                KeyAction.SendEvent(
                                    KeyEvent(
                                        KeyEvent.ACTION_UP,
                                        KeyEvent.KEYCODE_DPAD_RIGHT,
                                    ),
                                )
                            logTouch(action, "slide")
                            doneKeyAction(
                                scope,
                                action,
                                isDragged,
                                releasedKey,
                                animationHelperSpeed,
                            )
                        }

                        // Set tapCount and lastAction to avoid issues with multitap after slide
                        tapCount = 0
                        lastAction.value = Pair(action, TimeSource.Monotonic.markNow())

                        // Reset the drags
                        offsetX = 0f
                        offsetY = 0f
                        maxOffset = Offset(0f, 0f)
                        positions = listOf()

                        // Reset selection
                        selection = Selection()
                        cursorAtDown = -1
                    },
                )
            }

    // a 3x3 grid
    // Use box so they can overlap
    // Some magic padding numbers so that large radii don't obscure the legends
    val radiusPercent = keyRadius / 100F
    val keyRadiusAdd = 20.dp
    val xPadding = (2 + keyBorderWidth).dp
    val yPadding = (0 + keyBorderWidth).dp

    val diagonalXPadding =
        lerp(
            xPadding,
            xPadding +
                keyRadiusAdd,
            radiusPercent,
        )
    val diagonalYPadding =
        lerp(
            yPadding,
            yPadding + keyRadiusAdd,
            radiusPercent,
        )

    val baseViewConfiguration = LocalViewConfiguration.current
    val holdViewConfiguration =
        remember(baseViewConfiguration, holdTime) {
            object : ViewConfiguration by baseViewConfiguration {
                override val longPressTimeoutMillis get() = holdTime.toLong()
            }
        }

    val neonPick = if (neon.on && neon.pick && touching) tickSlice else null
    CompositionLocalProvider(LocalViewConfiguration provides holdViewConfiguration, LocalNeonMod provides neonMod) {
    Box(
        modifier = keyboardKeyModifier,
    ) {
        Box(
            contentAlignment = Alignment.TopStart,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = diagonalXPadding,
                        vertical = diagonalYPadding,
                    ),
        ) {
            key.getSwipe(SwipeDirection.TOP_LEFT)?.let {
                KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, picked = neonPick == SwipeDirection.TOP_LEFT)
            }
        }
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(vertical = yPadding),
        ) {
            key.getSwipe(SwipeDirection.TOP)?.let {
                KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, picked = neonPick == SwipeDirection.TOP)
            }
        }
        Box(
            contentAlignment = Alignment.TopEnd,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = diagonalXPadding,
                        vertical = diagonalYPadding,
                    ),
        ) {
            key.getSwipe(SwipeDirection.TOP_RIGHT)?.let {
                KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, picked = neonPick == SwipeDirection.TOP_RIGHT)
            }
        }
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = xPadding),
        ) {
            key.getSwipe(SwipeDirection.LEFT)?.let {
                KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, picked = neonPick == SwipeDirection.LEFT)
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxSize(),
        ) {
            KeyText(key.center, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock)
        }

        Box(
            contentAlignment = Alignment.CenterEnd,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = xPadding),
        ) {
            key.getSwipe(SwipeDirection.RIGHT)?.let {
                KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, picked = neonPick == SwipeDirection.RIGHT)
            }
        }
        Box(
            contentAlignment = Alignment.BottomStart,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = diagonalXPadding,
                        vertical = diagonalYPadding,
                    ),
        ) {
            key.getSwipe(SwipeDirection.BOTTOM_LEFT)?.let {
                KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, picked = neonPick == SwipeDirection.BOTTOM_LEFT)
            }
        }
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(vertical = yPadding),
        ) {
            key.getSwipe(SwipeDirection.BOTTOM)?.let {
                KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, picked = neonPick == SwipeDirection.BOTTOM)
            }
        }
        Box(
            contentAlignment = Alignment.BottomEnd,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = diagonalXPadding,
                        vertical = diagonalYPadding,
                    ),
        ) {
            key.getSwipe(SwipeDirection.BOTTOM_RIGHT)?.let {
                KeyText(it, (keySize - keyBorderWidth).dp, hideLetters, hideSymbols, capsLock, picked = neonPick == SwipeDirection.BOTTOM_RIGHT)
            }
        }

        // thevoid: no press animation. upstream flashed the key and dropped the typed letter down it;
        // here things appear and vanish, they don't move.
    }
    }
}

@Composable
fun KeyText(
    key: KeyC,
    keySize: Dp,
    hideLetters: Boolean,
    hideSymbols: Boolean,
    capsLock: Boolean,
    picked: Boolean = false,
) {
    val neon = LocalNeon.current
    val color =
        if (neon.on && picked) {
            (if (LocalNeonMod.current) neon.modColor else neon.inkColor)
        } else if (neon.on) {
            neonTextColor(neon, LocalNeonMod.current, key.color)
        } else {
            colorVariantToColor(colorVariant = key.color)
        }
    val isUpperCase =
        when (key.display) {
            is KeyDisplay.TextDisplay -> {
                key.display.text
                    .firstOrNull()
                    ?.isUpperCase() == true
            }

            else -> {
                false
            }
        }
    val fontSize =
        fontSizeVariantToFontSize(
            fontSizeVariant = key.size,
            keySize = keySize,
            isUpperCase = isUpperCase,
            flickScale = LocalFlickScale.current,
        )

    val display =
        if (capsLock) {
            key.capsModeDisplay ?: key.display
        } else {
            key.display
        }

    when (display) {
        is KeyDisplay.IconDisplay -> {
            Icon(
                imageVector = display.icon,
                contentDescription = display.icon.name,
                tint = color,
                modifier = Modifier.size(fontSize),
            )
        }

        is KeyDisplay.TextDisplay -> {
            // Only  hide the letters for text, not symbols
            val containsLetters = display.text.any { it.isLetter() }
            val containsNumbers = display.text.any { it.isDigit() }

            // If its a letter key, use the hide letter setting
            val hideKey =
                if (containsLetters) {
                    hideLetters
                } else {
                    if (containsNumbers) {
                        false
                    } else {
                        hideSymbols
                    }
                }
            if (!hideKey) {
                val spSize = fontSize.toPx.pxToSp
                Text(
                    text = display.text,
                    fontWeight = if (key.size == FontSizeVariant.LARGE) FontWeight.Medium else FontWeight.Normal,
                    fontFamily = display.fontFamily,
                    fontSize = spSize,
                    lineHeight = spSize,
                    color = color,
                    style = if (picked) TextStyle(shadow = Shadow(color, blurRadius = 18f)) else TextStyle.Default,
                )
            }
        }

        null -> {}
    }
}
