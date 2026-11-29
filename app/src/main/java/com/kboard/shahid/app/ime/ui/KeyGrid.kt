package com.kboard.shahid.app.ime.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.KeyboardCapslock
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.kboard.shahid.app.data.preferences.KeyShape
import com.kboard.shahid.app.data.preferences.KeyboardHeight
import com.kboard.shahid.app.data.preferences.ThemeSettings
import com.kboard.shahid.app.ime.KeySpec
import com.kboard.shahid.app.ime.KeyType
import com.kboard.shahid.app.ime.KeyboardLayoutData
import com.kboard.shahid.app.ime.KeyboardPage
import com.kboard.shahid.app.ime.ShiftState
import com.kboard.shahid.app.ui.theme.KeyboardPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun KeyGrid(
    page: KeyboardPage,
    shiftState: ShiftState,
    showNumberRow: Boolean,
    enterLabel: String,
    keyboardHeight: KeyboardHeight,
    longPressDelayMs: Int,
    showKeyPreview: Boolean,
    themeSettings: ThemeSettings,
    palette: KeyboardPalette,
    reduceAnimations: Boolean,
    onKeyPress: (KeySpec) -> Unit,
    onAlternateSelected: (String) -> Unit,
    onBackspaceRepeat: () -> Unit,
    onCursorSlide: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(page, showNumberRow, enterLabel) {
        when (page) {
            KeyboardPage.QWERTY -> KeyboardLayoutData.qwertyRows(showNumberRow, enterLabel)
            KeyboardPage.SYMBOLS_1 -> KeyboardLayoutData.symbolsPage1Rows(enterLabel)
            KeyboardPage.SYMBOLS_2 -> KeyboardLayoutData.symbolsPage2Rows(enterLabel)
            KeyboardPage.NUMERIC -> KeyboardLayoutData.numericRows(enterLabel)
        }
    }

    val keyHeight = keyboardHeight.keyHeightDp.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        rows.forEachIndexed { rowIdx, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (page == KeyboardPage.QWERTY && row.size == 9) 14.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEachIndexed { colIdx, keySpec ->
                    val stableKey = "${page.name}_${rowIdx}_${colIdx}_${keySpec.label}"
                    androidx.compose.runtime.key(stableKey) {
                        KeyCap(
                            spec = keySpec,
                            shiftState = shiftState,
                            isQwerty = page == KeyboardPage.QWERTY,
                            height = keyHeight,
                            longPressDelayMs = longPressDelayMs,
                            showKeyPreview = showKeyPreview,
                            themeSettings = themeSettings,
                            palette = palette,
                            reduceAnimations = reduceAnimations,
                            onPress = { onKeyPress(keySpec) },
                            onAlternateSelected = onAlternateSelected,
                            onBackspaceRepeat = onBackspaceRepeat,
                            onCursorSlide = onCursorSlide,
                            modifier = Modifier.weight(keySpec.weight)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyCap(
    spec: KeySpec,
    shiftState: ShiftState,
    isQwerty: Boolean,
    height: androidx.compose.ui.unit.Dp,
    longPressDelayMs: Int,
    showKeyPreview: Boolean,
    themeSettings: ThemeSettings,
    palette: KeyboardPalette,
    reduceAnimations: Boolean,
    onPress: () -> Unit,
    onAlternateSelected: (String) -> Unit,
    onBackspaceRepeat: () -> Unit,
    onCursorSlide: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }
    var showAlternates by remember { mutableStateOf(false) }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && themeSettings.keyBounceEnabled && !reduceAnimations) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "keyScale"
    )

    val displayLabel = remember(spec, shiftState, isQwerty) {
        if (isQwerty && spec.type == KeyType.CHARACTER && spec.label.length == 1 && spec.label[0].isLetter()) {
            if (shiftState != ShiftState.OFF) spec.label.uppercase() else spec.label.lowercase()
        } else {
            spec.label
        }
    }

    val isSpecial = spec.type != KeyType.CHARACTER && spec.type != KeyType.SPACE &&
        spec.type != KeyType.COMMA && spec.type != KeyType.PERIOD
    val isEnter = spec.type == KeyType.ENTER
    val isShiftActive = spec.type == KeyType.SHIFT && shiftState != ShiftState.OFF

    val alpha = if (themeSettings.customPhotoUri != null) themeSettings.keyTransparency.coerceIn(0.25f, 1f) else 1f
    val rawBg = when {
        isEnter || isShiftActive -> palette.accentBackground
        isSpecial -> palette.specialKeyBackground
        else -> palette.keyBackground
    }
    val keyBg = when {
        themeSettings.keyShape == KeyShape.BORDERLESS && !isEnter && !isShiftActive -> Color.Transparent
        isPressed && themeSettings.keyGlowEnabled -> rawBg.copy(alpha = (alpha + 0.12f).coerceAtMost(1f))
        else -> rawBg.copy(alpha = alpha)
    }
    val fgColor = if (isEnter || isShiftActive) palette.accentText else palette.keyText
    val shape = RoundedCornerShape(themeSettings.keyShape.cornerDp.dp)

    val borderStroke = when {
        isPressed && themeSettings.keyGlowEnabled -> BorderStroke(1.5.dp, palette.glowColor)
        themeSettings.showKeyBorder -> BorderStroke(1.dp, palette.keyBorder)
        else -> null
    }

    Box(
        modifier = modifier
            .height(height)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        val gestureModifier = when (spec.type) {
            KeyType.SPACE -> Modifier
                .pointerInput(spec) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isPressed = true
                            dragAccumulator = 0f
                        },
                        onDragEnd = { isPressed = false },
                        onDragCancel = { isPressed = false },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                            val stepPx = 28f
                            while (dragAccumulator >= stepPx) {
                                onCursorSlide(1)
                                dragAccumulator -= stepPx
                            }
                            while (dragAccumulator <= -stepPx) {
                                onCursorSlide(-1)
                                dragAccumulator += stepPx
                            }
                        }
                    )
                }
                .pointerInput(spec) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        val up = waitForUpOrCancellation()
                        isPressed = false
                        if (up != null && kotlin.math.abs(dragAccumulator) < 16f) {
                            onPress()
                        }
                    }
                }

            KeyType.BACKSPACE -> Modifier.pointerInput(spec, longPressDelayMs) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    var repeated = false
                    val repeatJob = scope.launch {
                        delay(longPressDelayMs.toLong())
                        var interval = 105L
                        while (true) {
                            repeated = true
                            onBackspaceRepeat()
                            delay(interval)
                            interval = (interval - 8L).coerceAtLeast(32L)
                        }
                    }
                    waitForUpOrCancellation()
                    repeatJob.cancel()
                    isPressed = false
                    if (!repeated) onPress()
                }
            }

            else -> Modifier.pointerInput(spec, longPressDelayMs) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    var longTriggered = false
                    val lpJob = if (spec.alternates.isNotEmpty()) {
                        scope.launch {
                            delay(longPressDelayMs.toLong())
                            longTriggered = true
                            showAlternates = true
                        }
                    } else null
                    val up = waitForUpOrCancellation()
                    lpJob?.cancel()
                    isPressed = false
                    if (up != null && !longTriggered) {
                        onPress()
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(keyBg)
                .then(if (borderStroke != null) Modifier.border(borderStroke, shape) else Modifier)
                .then(gestureModifier),
            contentAlignment = Alignment.Center
        ) {
            if (!spec.hint.isNullOrEmpty()) {
                Text(
                    text = spec.hint,
                    color = palette.subText.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 4.dp)
                )
            }

            when (spec.type) {
                KeyType.BACKSPACE -> Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Backspace",
                    tint = fgColor,
                    modifier = Modifier.height(20.dp)
                )
                KeyType.SHIFT -> Icon(
                    imageVector = Icons.Rounded.KeyboardCapslock,
                    contentDescription = if (shiftState == ShiftState.CAPS_LOCK) "Caps Lock" else "Shift",
                    tint = fgColor,
                    modifier = Modifier.height(22.dp)
                )
                KeyType.EMOJI -> Icon(
                    imageVector = Icons.Rounded.EmojiEmotions,
                    contentDescription = "Emoji",
                    tint = fgColor,
                    modifier = Modifier.height(20.dp)
                )
                KeyType.SPACE -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SpaceBar,
                        contentDescription = "Space",
                        tint = palette.subText.copy(alpha = 0.7f),
                        modifier = Modifier.height(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "KBoard",
                        color = palette.subText.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                KeyType.ENTER -> {
                    if (spec.label == "↵") {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
                            contentDescription = "Enter",
                            tint = fgColor,
                            modifier = Modifier.height(20.dp)
                        )
                    } else {
                        Text(
                            text = spec.label,
                            color = fgColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                else -> Text(
                    text = displayLabel,
                    color = fgColor,
                    fontSize = if (spec.type == KeyType.CHARACTER && spec.label.length == 1) 19.sp else 13.sp,
                    fontWeight = if (isSpecial) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }

            if (spec.type == KeyType.SHIFT && shiftState == ShiftState.CAPS_LOCK) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .width(14.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(fgColor)
                )
            }
        }

        // Key preview popup on press
        if (isPressed && showKeyPreview && spec.type == KeyType.CHARACTER && !showAlternates) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -135),
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.accentBackground,
                    shadowElevation = 6.dp
                ) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayLabel,
                            color = palette.accentText,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Long-press alternates popup
        if (showAlternates && spec.alternates.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -125),
                onDismissRequest = { showAlternates = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.stripBackground,
                    border = BorderStroke(1.dp, palette.keyBorder),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        spec.alternates.take(8).forEach { alt ->
                            val outAlt = if (isQwerty && shiftState != ShiftState.OFF && alt.length == 1 && alt[0].isLetter()) {
                                alt.uppercase()
                            } else alt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.keyBackground)
                                    .clickable {
                                        showAlternates = false
                                        onAlternateSelected(outAlt)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = outAlt, color = palette.keyText, fontSize = 17.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
