package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.KeyboardCapslock
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ArabicKeyLayer {
    LETTERS,
    EXTRA_FORMS,
    SYMBOLS,
    ENGLISH
}

private val Row1Letters = listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "د")
private val Row2Letters = listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط")
private val Row3Letters = listOf("ذ", "ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ")

private val Row1Extra = listOf("أ", "إ", "آ", "ٱ", "لأ", "لإ", "لآ", "ة", "ى", "ء", "ـ")
private val Row2Extra = listOf("َ", "ً", "ُ", "ٌ", "ِ", "ٍ", "ْ", "ّ", "ٰ", "؛", ":")
private val Row3Extra = listOf("«", "»", "(", ")", "-", "_", "/", "\\", "\"", "'")

private val Row1Numbers = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val Row2ArabicDigits = listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠")
private val Row3Symbols = listOf("@", "#", "$", "%", "&", "*", "+", "=", "-", "_")

private val Row1English = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
private val Row2English = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
private val Row3English = listOf("z", "x", "c", "v", "b", "n", "m")

@Composable
fun ArabicKeyboard(
    onKeyPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    submitIsSend: Boolean = true,
    modifier: Modifier = Modifier
) {
    var layer by remember { mutableStateOf(ArabicKeyLayer.LETTERS) }
    var englishUpper by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val latestOnKeyPress by rememberUpdatedState(onKeyPress)
    val latestOnBackspace by rememberUpdatedState(onBackspace)

    var lastTappedKey by remember { mutableStateOf("") }
    var lastTappedAtMs by remember { mutableStateOf(0L) }

    val triggerKey: (String) -> Unit = { ch ->
        val now = SystemClock.uptimeMillis()
        if (ch.isBlank() || ch != lastTappedKey || (now - lastTappedAtMs) > 65L) {
            lastTappedKey = ch
            lastTappedAtMs = now
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnKeyPress(ch)
        }
    }

    // Force LTR inside keyboard grid so key positions match standard Arabic/English visual layouts
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("builtin_arabic_keyboard"),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header strip: hide button + EN/AR toggle + title
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                layer = if (layer == ArabicKeyLayer.ENGLISH) {
                                    ArabicKeyLayer.LETTERS
                                } else {
                                    ArabicKeyLayer.ENGLISH
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.testTag("arabic_keyboard_lang_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (layer == ArabicKeyLayer.ENGLISH) {
                                        stringResource(R.string.keyboard_arabic_label)
                                    } else {
                                        stringResource(R.string.keyboard_english_label)
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                layer = if (layer == ArabicKeyLayer.EXTRA_FORMS) {
                                    ArabicKeyLayer.LETTERS
                                } else {
                                    ArabicKeyLayer.EXTRA_FORMS
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (layer == ArabicKeyLayer.EXTRA_FORMS) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            modifier = Modifier.testTag("arabic_keyboard_tashkeel_toggle")
                        ) {
                            Text(
                                text = stringResource(R.string.keyboard_extra_label),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (layer == ArabicKeyLayer.EXTRA_FORMS) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.arabic_keyboard_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("close_arabic_keyboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardHide,
                                contentDescription = stringResource(R.string.toggle_arabic_keyboard_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                when (layer) {
                    ArabicKeyLayer.LETTERS -> {
                        KeyRow(keys = Row1Letters, onKeyPress = triggerKey, isArabic = true)
                        KeyRow(keys = Row2Letters, onKeyPress = triggerKey, isArabic = true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SpecialKeyButton(
                                weight = 1.25f,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = { layer = ArabicKeyLayer.EXTRA_FORMS },
                                testTag = "arabic_key_extra"
                            ) {
                                Text(
                                    text = "أ إ",
                                    fontFamily = CairoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row3Letters.forEach { ch ->
                                CharacterKeyButton(
                                    label = ch,
                                    isArabic = true,
                                    onClick = { triggerKey(ch) }
                                )
                            }
                            RepeatableBackspaceButton(
                                weight = 1.35f,
                                onBackspace = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnBackspace()
                                },
                                testTag = "arabic_key_backspace"
                            )
                        }
                    }

                    ArabicKeyLayer.EXTRA_FORMS -> {
                        KeyRow(keys = Row1Extra, onKeyPress = triggerKey, isArabic = true)
                        KeyRow(keys = Row2Extra, onKeyPress = triggerKey, isArabic = true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SpecialKeyButton(
                                weight = 1.4f,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = { layer = ArabicKeyLayer.LETTERS },
                                testTag = "arabic_key_letters_back"
                            ) {
                                Text(
                                    text = stringResource(R.string.keyboard_letters_label),
                                    fontFamily = CairoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row3Extra.forEach { ch ->
                                CharacterKeyButton(
                                    label = ch,
                                    isArabic = false,
                                    onClick = { triggerKey(ch) }
                                )
                            }
                            RepeatableBackspaceButton(
                                weight = 1.4f,
                                onBackspace = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnBackspace()
                                },
                                testTag = "arabic_key_backspace_extra"
                            )
                        }
                    }

                    ArabicKeyLayer.SYMBOLS -> {
                        KeyRow(keys = Row1Numbers, onKeyPress = triggerKey, isArabic = false)
                        KeyRow(keys = Row2ArabicDigits, onKeyPress = triggerKey, isArabic = true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SpecialKeyButton(
                                weight = 1.4f,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = { layer = ArabicKeyLayer.LETTERS },
                                testTag = "arabic_key_letters"
                            ) {
                                Text(
                                    text = stringResource(R.string.keyboard_letters_label),
                                    fontFamily = CairoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row3Symbols.forEach { ch ->
                                CharacterKeyButton(
                                    label = ch,
                                    isArabic = false,
                                    onClick = { triggerKey(ch) }
                                )
                            }
                            RepeatableBackspaceButton(
                                weight = 1.4f,
                                onBackspace = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnBackspace()
                                },
                                testTag = "arabic_key_backspace_sym"
                            )
                        }
                    }

                    ArabicKeyLayer.ENGLISH -> {
                        val r1 = if (englishUpper) Row1English.map { it.uppercase() } else Row1English
                        val r2 = if (englishUpper) Row2English.map { it.uppercase() } else Row2English
                        val r3 = if (englishUpper) Row3English.map { it.uppercase() } else Row3English
                        KeyRow(keys = r1, onKeyPress = triggerKey, isArabic = false)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            r2.forEach { ch ->
                                CharacterKeyButton(
                                    label = ch,
                                    isArabic = false,
                                    onClick = { triggerKey(ch) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SpecialKeyButton(
                                weight = 1.5f,
                                containerColor = if (englishUpper) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (englishUpper) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                onClick = { englishUpper = !englishUpper },
                                testTag = "arabic_key_shift_en"
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardCapslock,
                                    contentDescription = stringResource(R.string.keyboard_shift_desc),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            r3.forEach { ch ->
                                CharacterKeyButton(
                                    label = ch,
                                    isArabic = false,
                                    onClick = { triggerKey(ch) }
                                )
                            }
                            RepeatableBackspaceButton(
                                weight = 1.5f,
                                onBackspace = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnBackspace()
                                },
                                testTag = "arabic_key_backspace_en"
                            )
                        }
                    }
                }

                // Bottom utility row: ١٢٣ | ، | Space | . | ؟ | Send/Enter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpecialKeyButton(
                        weight = 1.4f,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            layer = if (layer == ArabicKeyLayer.SYMBOLS) {
                                ArabicKeyLayer.LETTERS
                            } else {
                                ArabicKeyLayer.SYMBOLS
                            }
                        },
                        testTag = "arabic_key_toggle_symbols"
                    ) {
                        Text(
                            text = if (layer == ArabicKeyLayer.SYMBOLS) {
                                stringResource(R.string.keyboard_letters_label)
                            } else {
                                stringResource(R.string.keyboard_symbols_label)
                            },
                            fontFamily = CairoFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    CharacterKeyButton(
                        label = if (layer == ArabicKeyLayer.ENGLISH) "," else "،",
                        weight = 0.9f,
                        isArabic = layer != ArabicKeyLayer.ENGLISH,
                        onClick = { triggerKey(if (layer == ArabicKeyLayer.ENGLISH) "," else "،") }
                    )

                    SpecialKeyButton(
                        weight = 3.8f,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { triggerKey(" ") },
                        testTag = "arabic_key_space"
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SpaceBar,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.keyboard_space_label),
                                fontFamily = CairoFontFamily,
                                fontSize = 12.sp
                            )
                        }
                    }

                    CharacterKeyButton(
                        label = ".",
                        weight = 0.9f,
                        isArabic = false,
                        onClick = { triggerKey(".") }
                    )

                    CharacterKeyButton(
                        label = if (layer == ArabicKeyLayer.ENGLISH) "?" else "؟",
                        weight = 0.9f,
                        isArabic = layer != ArabicKeyLayer.ENGLISH,
                        onClick = { triggerKey(if (layer == ArabicKeyLayer.ENGLISH) "?" else "؟") }
                    )

                    SpecialKeyButton(
                        weight = 1.6f,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = onSubmit,
                        testTag = "arabic_key_submit"
                    ) {
                        Icon(
                            imageVector = if (submitIsSend) {
                                Icons.AutoMirrored.Rounded.Send
                            } else {
                                Icons.AutoMirrored.Rounded.KeyboardReturn
                            },
                            contentDescription = stringResource(R.string.chat_send_desc),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyRow(
    keys: List<String>,
    isArabic: Boolean,
    onKeyPress: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        keys.forEach { key ->
            CharacterKeyButton(
                label = key,
                isArabic = isArabic,
                onClick = { onKeyPress(key) }
            )
        }
    }
}

@Composable
private fun RowScope.CharacterKeyButton(
    label: String,
    weight: Float = 1f,
    isArabic: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .weight(weight)
            .height(45.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontFamily = if (isArabic) CairoFontFamily else PlusJakartaFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RowScope.RepeatableBackspaceButton(
    weight: Float,
    onBackspace: () -> Unit,
    testTag: String
) {
    val latestOnBackspace by rememberUpdatedState(onBackspace)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(weight)
            .height(45.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(Unit) {
                coroutineScope {
                    detectTapGestures(
                        onPress = {
                            latestOnBackspace()
                            val repeatJob = launch {
                                delay(380L)
                                while (true) {
                                    latestOnBackspace()
                                    delay(65L)
                                }
                            }
                            tryAwaitRelease()
                            repeatJob.cancel()
                        }
                    )
                }
            }
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.Backspace,
            contentDescription = stringResource(R.string.keyboard_backspace_desc),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun RowScope.SpecialKeyButton(
    weight: Float,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .weight(weight)
            .height(45.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                content()
            }
        }
    }
}
