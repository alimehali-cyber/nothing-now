package app.yal.fit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.yal.fit.ui.theme.Palette

/**
 * A number the person can type. Tapping it opens the number keyboard, so
 * height and weight can be entered directly instead of counted up with
 * the +/- buttons.
 *
 * - Accepts Latin and Persian digits, and "." or "٫" / "," as the decimal mark.
 * - A value is committed as soon as it is inside [min]..[max] and has
 *   at most [decimals] decimal places; anything else waits.
 * - When the field loses focus (or Done is pressed) an out-of-range or
 *   unreadable entry snaps back to the nearest valid value, so the stored
 *   number can never be out of range.
 * - When [value] changes from elsewhere (the +/- buttons), the text follows.
 */
@Composable
fun NumericField(
    value: Float,
    min: Float,
    max: Float,
    decimals: Int,
    format: (Float) -> String,
    modifier: Modifier = Modifier,
    onValue: (Float) -> Unit,
) {
    var text by remember { mutableStateOf(format(value)) }
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    // External changes (steppers) update the text; our own typing does not
    // get overwritten while it is being entered.
    LaunchedEffect(value) {
        if (NumberInput.parse(text)?.let { NumberInput.roundTo(it, decimals) } != value) {
            text = format(value)
        }
    }

    fun commitOrRevert() {
        val parsed = NumberInput.parse(text)
        val clamped = if (parsed == null) value else NumberInput.roundTo(parsed, decimals).coerceIn(min, max)
        text = format(clamped)
        if (clamped != value) onValue(clamped)
    }

    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val cleaned = NumberInput.clean(raw)
            if (cleaned.length <= 6) {
                text = cleaned
                val parsed = NumberInput.parse(cleaned)
                if (parsed != null && NumberInput.decimalsOk(cleaned, decimals)) {
                    val rounded = NumberInput.roundTo(parsed, decimals)
                    if (rounded in min..max) onValue(rounded)
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimals > 0) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = {
            commitOrRevert()
            focusManager.clearFocus()
        }),
        textStyle = MaterialTheme.typography.titleLarge.copy(
            color = Palette.text,
            textAlign = TextAlign.Center,
        ),
        cursorBrush = SolidColor(Palette.mint),
        modifier = modifier
            .width(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.fillSoft)
            .border(1.dp, if (focused) Palette.mint.copy(alpha = 0.55f) else Palette.strokeSoft, RoundedCornerShape(12.dp))
            .onFocusChanged { state ->
                if (focused && !state.isFocused) commitOrRevert()
                focused = state.isFocused
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** Pure text rules behind [NumericField]; kept public so they can be unit-tested. */
object NumberInput {
    /** Persian-Indic and Arabic-Indic digits to ASCII; Persian/Arabic decimal marks to ".". */
    fun normalizeDigit(ch: Char): Char = when (ch) {
        in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
        in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
        '\u066B' -> '.'
        '\u066C' -> ','
        else -> ch
    }

    /** Keeps only digits and one run of decimal marks, after normalizing digits. */
    fun clean(raw: String): String =
        raw.map { normalizeDigit(it) }.joinToString("").filter { it.isDigit() || it == '.' || it == ',' }

    /** Parses a cleaned entry; "," counts as a decimal mark. Null when not a number yet. */
    fun parse(text: String): Float? {
        val cleaned = text.replace(',', '.').trim()
        if (cleaned.isEmpty() || cleaned == ".") return null
        return cleaned.toFloatOrNull()
    }

    /** Whether the typed text has no more decimal places than allowed. */
    fun decimalsOk(text: String, decimals: Int): Boolean {
        val sep = text.indexOfFirst { it == '.' || it == ',' }
        if (sep < 0) return true
        return text.length - sep - 1 <= decimals
    }

    fun roundTo(value: Float, decimals: Int): Float {
        val factor = when (decimals) { 0 -> 1f; 1 -> 10f; else -> 100f }
        return kotlin.math.round(value * factor) / factor
    }
}
