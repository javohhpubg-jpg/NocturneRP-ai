package com.example.data.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * *Yulduzcha* ichidagi harakat matnlarini qiya (italic) va ikkilamchi rangda (#9AA0A6),
 * **qo'sh yulduzcha** ichidagi matnlarni qalin ko'rinishda formatlaydi.
 * Streaming paytida yopilmagan * belgisini ham xatosiz ko'rsatadi.
 */
fun formatRoleplayText(
    text: String,
    baseColor: Color,
    actionColor: Color
): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val n = text.length
        while (i < n) {
            // **bold**
            if (i + 1 < n && text[i] == '*' && text[i + 1] == '*') {
                val close = text.indexOf("**", startIndex = i + 2)
                if (close != -1) {
                    val inner = text.substring(i + 2, close)
                    pushStyle(SpanStyle(color = baseColor, fontWeight = FontWeight.SemiBold))
                    append(inner)
                    pop()
                    i = close + 2
                    continue
                }
            }
            // *action*
            if (text[i] == '*') {
                val close = text.indexOf('*', startIndex = i + 1)
                if (close != -1 && close > i + 1) {
                    val inner = text.substring(i + 1, close)
                    pushStyle(SpanStyle(color = actionColor, fontStyle = FontStyle.Italic))
                    append(inner)
                    pop()
                    i = close + 1
                    continue
                } else if (close == -1 && i + 1 < n) {
                    // Streaming paytida hali yopilmagan harakat matni
                    val inner = text.substring(i + 1)
                    pushStyle(SpanStyle(color = actionColor, fontStyle = FontStyle.Italic))
                    append(inner)
                    pop()
                    break
                }
            }
            pushStyle(SpanStyle(color = baseColor))
            val nextStar = text.indexOf('*', startIndex = i + 1)
            val end = if (nextStar == -1) n else nextStar
            append(text.substring(i, end))
            pop()
            i = end
        }
    }
}
