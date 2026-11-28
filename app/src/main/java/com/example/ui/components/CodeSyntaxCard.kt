package com.example.ui.components

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

sealed interface MessageSegment {
    data class TextBlock(val text: String) : MessageSegment
    data class CodeBlock(val language: String, val code: String) : MessageSegment
}

fun splitMarkdownWithCodeBlocks(raw: String): List<MessageSegment> {
    if (!raw.contains("```")) {
        return listOf(MessageSegment.TextBlock(raw))
    }
    val segments = mutableListOf<MessageSegment>()
    var cursor = 0
    while (cursor < raw.length) {
        val openIdx = raw.indexOf("```", cursor)
        if (openIdx == -1) {
            val tail = raw.substring(cursor).trim()
            if (tail.isNotEmpty()) segments.add(MessageSegment.TextBlock(tail))
            break
        }
        if (openIdx > cursor) {
            val before = raw.substring(cursor, openIdx).trim()
            if (before.isNotEmpty()) segments.add(MessageSegment.TextBlock(before))
        }
        val firstNewLine = raw.indexOf('\n', openIdx + 3)
        if (firstNewLine == -1) {
            val rest = raw.substring(openIdx).trim()
            if (rest.isNotEmpty()) segments.add(MessageSegment.TextBlock(rest))
            break
        }
        val lang = raw.substring(openIdx + 3, firstNewLine).trim().ifBlank { "code" }
        val closeIdx = raw.indexOf("```", firstNewLine + 1)
        if (closeIdx == -1) {
            val partialCode = raw.substring(firstNewLine + 1).trimEnd()
            if (partialCode.isNotEmpty()) {
                segments.add(MessageSegment.CodeBlock(lang, partialCode))
            }
            break
        } else {
            val code = raw.substring(firstNewLine + 1, closeIdx).trimEnd()
            if (code.isNotEmpty()) {
                segments.add(MessageSegment.CodeBlock(lang, code))
            }
            cursor = closeIdx + 3
        }
    }
    return if (segments.isEmpty()) listOf(MessageSegment.TextBlock(raw)) else segments
}

@Composable
fun RichMarkdownMessageBody(
    text: String,
    textColor: Color,
    onExplainCode: ((language: String, code: String) -> Unit)? = null,
    onDebugCode: ((language: String, code: String) -> Unit)? = null
) {
    val segments = remember(text) { splitMarkdownWithCodeBlocks(text) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { segment ->
            when (segment) {
                is MessageSegment.TextBlock -> {
                    val formatted = remember(segment.text) { formatMarkdownText(segment.text) }
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }
                is MessageSegment.CodeBlock -> {
                    CodeSyntaxCard(
                        language = segment.language,
                        code = segment.code,
                        onExplainCode = onExplainCode,
                        onDebugCode = onDebugCode
                    )
                }
            }
        }
    }
}

@Composable
fun CodeSyntaxCard(
    language: String,
    code: String,
    onExplainCode: ((language: String, code: String) -> Unit)? = null,
    onDebugCode: ((language: String, code: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val highlighted = remember(code, language) { highlightCodeSyntax(code, language) }
    val defaultFileName = remember(language) { suggestCodeFilename(language) }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(code.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(
                    context,
                    context.getString(R.string.code_saved_toast),
                    Toast.LENGTH_SHORT
                ).show()
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    context.getString(R.string.code_save_error_toast),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0E131D),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("code_syntax_card")
    ) {
        Column {
            // Top bar with language pill + Copy + Download
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161D2C))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = Color(0xFF7DD3FC),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = language.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color(0xFF7DD3FC)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { copyTextToClipboard(context, code) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("code_copy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.code_copy_desc),
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = { saveLauncher.launch(defaultFileName) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("code_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.code_download_desc),
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // LTR Monospace syntax-highlighted code with line numbers
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    val lines = remember(code) { code.lines() }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(horizontalAlignment = Alignment.End) {
                            lines.forEachIndexed { idx, _ ->
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        lineHeight = 19.sp
                                    ),
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                        Text(
                            text = highlighted,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp
                            ),
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
            }

            if (onExplainCode != null || onDebugCode != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF131926))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onExplainCode != null) {
                        Surface(
                            onClick = { onExplainCode(language, code) },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1E293B),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("code_explain_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Psychology,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.code_explain_steps),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                    if (onDebugCode != null) {
                        Surface(
                            onClick = { onDebugCode(language, code) },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1E293B),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("code_debug_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BugReport,
                                    contentDescription = null,
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.code_find_bugs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun suggestCodeFilename(language: String): String {
    val ext = when (language.lowercase().trim()) {
        "kotlin", "kt" -> "kt"
        "python", "py" -> "py"
        "javascript", "js" -> "js"
        "typescript", "ts" -> "ts"
        "dart", "flutter" -> "dart"
        "html", "htm" -> "html"
        "css" -> "css"
        "java" -> "java"
        "cpp", "c++", "cc" -> "cpp"
        "c" -> "c"
        "sql" -> "sql"
        "json" -> "json"
        "xml" -> "xml"
        else -> "txt"
    }
    return "siraj_code_${System.currentTimeMillis() % 10000}.$ext"
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "enum", "sealed", "data", "return",
    "if", "else", "when", "for", "while", "import", "package", "private", "public", "suspend",
    "override", "true", "false", "null", "def", "async", "await", "function", "const", "let",
    "try", "catch", "finally", "throw", "new", "void", "int", "double", "boolean", "String",
    "SELECT", "FROM", "WHERE", "INSERT", "INTO", "UPDATE", "DELETE", "CREATE", "TABLE",
    "select", "from", "where", "Widget", "build", "final", "static", "extends", "implements",
    "in", "is", "as", "from", "export", "default"
)

private val TOKEN_REGEX = Regex(
    """(//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\b\d+(?:\.\d+)?\b|\b[A-Za-z_][A-Za-z0-9_]*\b|</?[A-Za-z][A-Za-z0-9\-]*|>)"""
)

private fun highlightCodeSyntax(code: String, language: String): AnnotatedString {
    val commentColor = Color(0xFF64748B)
    val stringColor = Color(0xFF86EFAC)
    val numberColor = Color(0xFFFCA5A5)
    val keywordColor = Color(0xFFC084FC)
    val typeOrTagColor = Color(0xFF38BDF8)
    val defaultColor = Color(0xFFE2E8F0)

    return buildAnnotatedString {
        var idx = 0
        for (match in TOKEN_REGEX.findAll(code)) {
            if (match.range.first > idx) {
                withStyle(SpanStyle(color = defaultColor)) {
                    append(code.substring(idx, match.range.first))
                }
            }
            val token = match.value
            val style = when {
                token.startsWith("//") || token.startsWith("/*") ||
                    (token.startsWith("#") && !language.equals("css", true)) ->
                    SpanStyle(color = commentColor)
                token.startsWith("\"") || token.startsWith("'") ->
                    SpanStyle(color = stringColor)
                token.first().isDigit() ->
                    SpanStyle(color = numberColor)
                token.startsWith("<") || token == ">" ->
                    SpanStyle(color = typeOrTagColor, fontWeight = FontWeight.SemiBold)
                token in CODE_KEYWORDS ->
                    SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
                token.first().isUpperCase() ->
                    SpanStyle(color = typeOrTagColor)
                else ->
                    SpanStyle(color = defaultColor)
            }
            withStyle(style) { append(token) }
            idx = match.range.last + 1
        }
        if (idx < code.length) {
            withStyle(SpanStyle(color = defaultColor)) {
                append(code.substring(idx))
            }
        }
    }
}
