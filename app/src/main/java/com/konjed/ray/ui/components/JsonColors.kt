package com.konjed.ray.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle

data class JsonPalette(val key: Color, val string: Color, val number: Color, val literal: Color, val punct: Color) {
    companion object {
        fun light(punct: Color) = JsonPalette(Color(0xFF2F5DA8), Color(0xFF1E7A45), Color(0xFFC2410C), Color(0xFF7C3AED), punct)
        fun dark(punct: Color) = JsonPalette(Color(0xFF8AB4F8), Color(0xFF7DD3A0), Color(0xFFF2A65A), Color(0xFFC4A7FF), punct)
    }
}

/** Colors JSON as you type: keys, strings, numbers, true/false/null and punctuation each get their own color. */
class JsonHighlight(private val c: JsonPalette) : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(color(text.text, c), OffsetMapping.Identity)
}

fun color(src: String, c: JsonPalette): AnnotatedString = buildAnnotatedString {
    var i = 0
    val n = src.length
    while (i < n) {
        val ch = src[i]
        when {
            ch == '"' -> {
                var j = i + 1
                while (j < n && src[j] != '"' && src[j] != '\n') { if (src[j] == '\\') j++; j++ }
                val end = minOf(n, j + 1)
                var k = end
                while (k < n && (src[k] == ' ' || src[k] == '\t')) k++
                val isKey = k < n && src[k] == ':'
                withStyle(SpanStyle(color = if (isKey) c.key else c.string)) { append(src, i, end) }
                i = end
            }
            ch == '-' || ch.isDigit() -> {
                var j = i + 1
                while (j < n && (src[j].isDigit() || src[j] in ".eE+-")) j++
                withStyle(SpanStyle(color = c.number)) { append(src, i, j) }
                i = j
            }
            src.startsWith("true", i) || src.startsWith("null", i) -> { withStyle(SpanStyle(color = c.literal)) { append(src, i, i + 4) }; i += 4 }
            src.startsWith("false", i) -> { withStyle(SpanStyle(color = c.literal)) { append(src, i, i + 5) }; i += 5 }
            ch in "{}[],:" -> { withStyle(SpanStyle(color = c.punct)) { append(ch) }; i++ }
            else -> { append(ch); i++ }
        }
    }
}
