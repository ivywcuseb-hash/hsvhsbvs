package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.os.LocaleList
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.util.Locale

private const val DUPLICATE_CHAR_GUARD_MS = 65L

@Stable
class NativeInputController(initialText: String = "") {
    internal var editText: SirajEditText? = null

    var text by mutableStateOf(initialText)
        internal set

    val isEmpty: Boolean
        get() = text.isEmpty()

    val isNotBlank: Boolean
        get() = text.isNotBlank()

    fun append(chunk: String) {
        val view = editText
        val editable = view?.text
        if (view != null && editable != null) {
            if (!view.hasFocus()) {
                view.requestFocus()
                Selection.setSelection(editable, editable.length)
            }
            val rawStart = Selection.getSelectionStart(editable)
            val rawEnd = Selection.getSelectionEnd(editable)
            val start = if (rawStart < 0) editable.length else rawStart.coerceIn(0, editable.length)
            val end = if (rawEnd < 0) start else rawEnd.coerceIn(0, editable.length)
            val minIdx = minOf(start, end)
            val maxIdx = maxOf(start, end)
            editable.replace(minIdx, maxIdx, chunk)
            val nextCursor = (minIdx + chunk.length).coerceIn(0, editable.length)
            Selection.setSelection(editable, nextCursor)
        } else {
            text += chunk
        }
    }

    fun appendWithSpace(chunk: String) {
        val trimmed = chunk.trim()
        if (trimmed.isEmpty()) return
        val needsSpace = text.isNotEmpty() && !text.endsWith(" ") && !text.endsWith("\n")
        append(if (needsSpace) " $trimmed" else trimmed)
    }

    fun backspace() {
        val view = editText
        val editable = view?.text
        if (view != null && editable != null) {
            if (!view.hasFocus()) {
                view.requestFocus()
                Selection.setSelection(editable, editable.length)
            }
            val rawStart = Selection.getSelectionStart(editable)
            val rawEnd = Selection.getSelectionEnd(editable)
            val start = if (rawStart < 0) editable.length else rawStart.coerceIn(0, editable.length)
            val end = if (rawEnd < 0) start else rawEnd.coerceIn(0, editable.length)
            if (start != end) {
                val minIdx = minOf(start, end)
                editable.delete(minIdx, maxOf(start, end))
                Selection.setSelection(editable, minIdx)
            } else if (start > 0) {
                val prevIdx = Character.offsetByCodePoints(editable, start, -1)
                editable.delete(prevIdx, start)
                Selection.setSelection(editable, prevIdx)
            }
        } else if (text.isNotEmpty()) {
            val prevIdx = Character.offsetByCodePoints(text, text.length, -1)
            text = text.substring(0, prevIdx)
        }
    }

    fun clear() {
        val view = editText
        val editable = view?.text
        if (view != null && editable != null) {
            editable.clear()
        }
        view?.resetDuplicateGuard()
        text = ""
    }

    fun focusAndShowIme() {
        val view = editText ?: return
        view.showSoftInputOnFocus = true
        view.requestFocus()
        val editable = view.text
        if (editable != null && Selection.getSelectionStart(editable) < 0) {
            Selection.setSelection(editable, editable.length)
        }
        view.post {
            val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    fun hideIme() {
        val view = editText ?: return
        view.showSoftInputOnFocus = false
        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    companion object {
        val Saver: Saver<NativeInputController, String> = Saver(
            save = { it.text },
            restore = { NativeInputController(it) }
        )
    }
}

internal class SirajEditText(context: Context) : EditText(context) {
    var sendOnImeAction: Boolean = false

    private var lastSingleChar: String = ""
    private var lastSingleCharTimeMs: Long = 0L
    private var lastComposingText: String = ""

    fun resetDuplicateGuard() {
        lastSingleChar = ""
        lastSingleCharTimeMs = 0L
        lastComposingText = ""
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val unicode = event.unicodeChar
            if (unicode != 0 && !Character.isISOControl(unicode)) {
                val ch = String(Character.toChars(unicode))
                if (ch.isNotBlank()) {
                    val now = SystemClock.uptimeMillis()
                    if (ch == lastSingleChar && (now - lastSingleCharTimeMs) <= DUPLICATE_CHAR_GUARD_MS) {
                        return true
                    }
                    lastSingleChar = ch
                    lastSingleCharTimeMs = now
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val baseIc = super.onCreateInputConnection(outAttrs) ?: return null
        if (sendOnImeAction) {
            outAttrs.imeOptions = outAttrs.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION.inv()
        }
        return object : InputConnectionWrapper(baseIc, true) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val str = text?.toString().orEmpty()
                if (str.length in 1..2 && str.isNotBlank()) {
                    val now = SystemClock.uptimeMillis()
                    val editable = this@SirajEditText.text
                    val composingStart = if (editable != null) {
                        BaseInputConnection.getComposingSpanStart(editable)
                    } else {
                        -1
                    }
                    val cursor = if (editable != null) {
                        Selection.getSelectionStart(editable).coerceIn(0, editable.length)
                    } else {
                        0
                    }
                    val precedingText = if (editable != null && cursor >= str.length) {
                        editable.subSequence(cursor - str.length, cursor).toString()
                    } else {
                        ""
                    }
                    if (composingStart == -1 &&
                        str == lastSingleChar &&
                        precedingText == str &&
                        (now - lastSingleCharTimeMs) <= DUPLICATE_CHAR_GUARD_MS
                    ) {
                        return true
                    }
                    lastSingleChar = str
                    lastSingleCharTimeMs = now
                } else if (str.isEmpty()) {
                    resetDuplicateGuard()
                }
                lastComposingText = ""
                return super.commitText(text, newCursorPosition)
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val str = text?.toString().orEmpty()
                val now = SystemClock.uptimeMillis()
                if (lastComposingText.isNotEmpty() &&
                    str.length == lastComposingText.length + 1 &&
                    str.startsWith(lastComposingText)
                ) {
                    val added = str.last()
                    if (!added.isWhitespace() &&
                        added == lastComposingText.last() &&
                        (now - lastSingleCharTimeMs) <= DUPLICATE_CHAR_GUARD_MS
                    ) {
                        return true
                    }
                }
                if (str.length == lastComposingText.length + 1 && str.startsWith(lastComposingText)) {
                    lastSingleChar = str.last().toString()
                    lastSingleCharTimeMs = now
                } else if (str.length == 1 && str.isNotBlank()) {
                    if (str == lastSingleChar &&
                        lastComposingText.isEmpty() &&
                        (now - lastSingleCharTimeMs) <= DUPLICATE_CHAR_GUARD_MS
                    ) {
                        val editable = this@SirajEditText.text
                        val cursor = if (editable != null) {
                            Selection.getSelectionStart(editable).coerceIn(0, editable.length)
                        } else {
                            0
                        }
                        if (editable != null && cursor >= 1 && editable[cursor - 1].toString() == str) {
                            return true
                        }
                    }
                    lastSingleChar = str
                    lastSingleCharTimeMs = now
                }
                lastComposingText = str
                return super.setComposingText(text, newCursorPosition)
            }

            override fun finishComposingText(): Boolean {
                lastComposingText = ""
                return super.finishComposingText()
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                lastComposingText = ""
                return super.deleteSurroundingText(beforeLength, afterLength)
            }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun NativeTextInput(
    controller: NativeInputController,
    placeholder: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = 4,
    sendOnImeAction: Boolean = false,
    onImeSend: (() -> Unit)? = null,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    placeholderColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    placeholderStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    contentAlignment: Alignment = Alignment.CenterStart
) {
    val latestOnImeSend by rememberUpdatedState(onImeSend)
    val latestReadOnly by rememberUpdatedState(readOnly)
    val textColorArgb = textColor.toArgb()
    val placeholderColorArgb = placeholderColor.toArgb()
    val density = LocalDensity.current
    val resolvedFontSize = if (placeholderStyle.fontSize.isSp) {
        placeholderStyle.fontSize
    } else {
        15.sp
    }
    val textSizePx = with(density) { maxOf(15f, resolvedFontSize.value).sp.toPx() }
    val targetGravity =
        (if (contentAlignment == Alignment.TopStart) Gravity.TOP else Gravity.CENTER_VERTICAL) or Gravity.START

    DisposableEffect(controller) {
        onDispose {
            controller.editText = null
        }
    }

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            SirajEditText(ctx).apply {
                controller.editText = this
                this.sendOnImeAction = sendOnImeAction

                background = null
                setPadding(0, 0, 0, 0)
                includeFontPadding = false
                setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx)
                setTextColor(textColorArgb)
                hint = placeholder
                setHintTextColor(placeholderColorArgb)

                val loadedFont = try {
                    ResourcesCompat.getFont(ctx, R.font.cairo)
                } catch (_: Exception) {
                    null
                }
                typeface = loadedFont ?: Typeface.DEFAULT

                layoutDirection = View.LAYOUT_DIRECTION_RTL
                textDirection = View.TEXT_DIRECTION_FIRST_STRONG_RTL
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                gravity = targetGravity
                imeHintLocales = LocaleList(Locale("ar"))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                }

                isFocusable = true
                isFocusableInTouchMode = true
                setHorizontallyScrolling(false)
                this.minLines = minLines
                this.maxLines = maxLines

                // Use NO_SUGGESTIONS so Gboard/emulator IMEs commit each Arabic/English letter directly
                // without predictive composing buffers that can double characters in AndroidView.
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS

                imeOptions = if (sendOnImeAction) {
                    EditorInfo.IME_ACTION_SEND or
                        EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                        EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                } else {
                    EditorInfo.IME_ACTION_NONE or
                        EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                        EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                }

                if (controller.text.isNotEmpty()) {
                    setText(controller.text)
                    setSelection(controller.text.length)
                }

                showSoftInputOnFocus = !latestReadOnly

                setOnTouchListener { v, event ->
                    if (v.canScrollVertically(1) || v.canScrollVertically(-1)) {
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }

                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        val updated = s?.toString().orEmpty()
                        if (controller.text != updated) {
                            controller.text = updated
                        }
                    }
                })

                setOnEditorActionListener { _, actionId, event ->
                    val isSendAction = actionId == EditorInfo.IME_ACTION_SEND ||
                        actionId == EditorInfo.IME_ACTION_DONE ||
                        actionId == EditorInfo.IME_ACTION_GO ||
                        (actionId == EditorInfo.IME_NULL &&
                            event?.keyCode == KeyEvent.KEYCODE_ENTER &&
                            event.action == KeyEvent.ACTION_DOWN &&
                            !event.isShiftPressed)
                    if (sendOnImeAction && isSendAction) {
                        latestOnImeSend?.invoke()
                        true
                    } else {
                        false
                    }
                }

                setOnKeyListener { _, keyCode, event ->
                    if (sendOnImeAction &&
                        keyCode == KeyEvent.KEYCODE_ENTER &&
                        !event.isShiftPressed
                    ) {
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            latestOnImeSend?.invoke()
                        }
                        true
                    } else {
                        false
                    }
                }
            }
        },
        update = { view ->
            controller.editText = view
            view.sendOnImeAction = sendOnImeAction
            if (view.currentTextColor != textColorArgb) {
                view.setTextColor(textColorArgb)
            }
            if (view.currentHintTextColor != placeholderColorArgb) {
                view.setHintTextColor(placeholderColorArgb)
            }
            if (view.hint?.toString() != placeholder) {
                view.hint = placeholder
            }
            if (kotlin.math.abs(view.textSize - textSizePx) > 0.5f) {
                view.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx)
            }
            if (view.gravity != targetGravity) {
                view.gravity = targetGravity
            }
            if (view.minLines != minLines) {
                view.minLines = minLines
            }
            if (view.maxLines != maxLines) {
                view.maxLines = maxLines
            }
            if (view.showSoftInputOnFocus != !readOnly) {
                view.showSoftInputOnFocus = !readOnly
                if (readOnly) {
                    val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(view.windowToken, 0)
                }
            }
        }
    )
}
