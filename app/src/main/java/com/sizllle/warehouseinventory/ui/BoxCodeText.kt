package com.sizllle.warehouseinventory.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle

private val BOX_CODE_535_10_REGEX = Regex("^535(\\d{4})10$")

fun buildHighlightedBoxCodeString(
    boxCode: String,
    middleWeight: FontWeight = FontWeight.Bold
): AnnotatedString {
    val clean = boxCode.trim()
    val match = BOX_CODE_535_10_REGEX.matchEntire(clean) ?: return AnnotatedString(boxCode)

    val middleDigits = match.groupValues[1]
    val prefix = clean.substring(0, 3) // "535"
    val suffix = clean.substring(clean.length - 2) // "10"

    return buildAnnotatedString {
        append(prefix)
        withStyle(SpanStyle(fontWeight = middleWeight)) {
            append(middleDigits)
        }
        append(suffix)
    }
}

/**
 * Отображает «Код коробки». Если он вида 535XXXX10 (например, 535011210),
 * средние 4 цифры выделяются жирным начертанием.
 */
@Composable
fun BoxCodeText(
    boxCode: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    Text(
        text = buildHighlightedBoxCodeString(boxCode),
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = overflow
    )
}

/**
 * Удобный помощник для строк вроде «Коробка: 535011210» или «Шаблон: 535011210»,
 * где префикс идёт обычным текстом, а код коробки внутри форматируется по правилу 535XXXX10.
 */
@Composable
fun LabeledBoxCodeText(
    labelPrefix: String,
    boxCode: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    fontWeight: FontWeight
) {
    val highlightedCode = buildHighlightedBoxCodeString(boxCode)
    val fullText = buildAnnotatedString {
        append(labelPrefix)
        append(highlightedCode)
    }
    Text(
        text = fullText,
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = overflow
    )
}