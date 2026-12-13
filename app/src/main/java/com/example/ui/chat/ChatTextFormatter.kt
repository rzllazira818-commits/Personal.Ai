package com.example.ui.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle

object ChatTextFormatter {
    private val actionPattern = Regex("\\*([^*]+)\\*")

    fun formatActionDialogue(
        rawText: String,
        actionColor: Color = Color(0xFF94A3B8),
        dialogueColor: Color = Color(0xFFF8FAFC)
    ): AnnotatedString {
        return buildAnnotatedString {
            var lastIndex = 0
            for (match in actionPattern.findAll(rawText)) {
                if (match.range.first > lastIndex) {
                    val normalPart = rawText.substring(lastIndex, match.range.first)
                    withStyle(SpanStyle(color = dialogueColor)) {
                        append(normalPart)
                    }
                }
                val actionContent = match.groupValues[1].trim()
                if (actionContent.isNotEmpty()) {
                    withStyle(
                        SpanStyle(
                            color = actionColor,
                            fontStyle = FontStyle.Italic
                        )
                    ) {
                        append(actionContent)
                    }
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < rawText.length) {
                withStyle(SpanStyle(color = dialogueColor)) {
                    append(rawText.substring(lastIndex))
                }
            }
        }
    }

    private val emojiAndSymbolPattern = Regex(
        "[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{FE00}-\\x{FE0F}\\x{200D}\\x{20E3}]+"
    )

    fun extractDialogueOnlyForVoice(rawText: String): String {
        val withoutActions = actionPattern.replace(rawText, " ")
        val withoutEmojis = emojiAndSymbolPattern.replace(withoutActions, " ")
        val cleanedBuilder = StringBuilder(withoutEmojis.length)
        var i = 0
        while (i < withoutEmojis.length) {
            val codePoint = withoutEmojis.codePointAt(i)
            val charCount = Character.charCount(codePoint)
            val type = Character.getType(codePoint)
            val isSymbolEmoji = type == Character.OTHER_SYMBOL.toInt() ||
                type == Character.SURROGATE.toInt() ||
                type == Character.NON_SPACING_MARK.toInt() ||
                codePoint == 0xFE0F ||
                codePoint == 0x200D
            if (!isSymbolEmoji) {
                cleanedBuilder.appendCodePoint(codePoint)
            } else {
                cleanedBuilder.append(' ')
            }
            i += charCount
        }
        return cleanedBuilder.toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
