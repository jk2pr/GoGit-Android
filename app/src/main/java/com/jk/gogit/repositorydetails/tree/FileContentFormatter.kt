package com.jk.gogit.repositorydetails.tree

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.jk.gogit.components.isMarkdownFileName
import dev.snipme.highlights.Highlights
import dev.snipme.highlights.model.BoldHighlight
import dev.snipme.highlights.model.ColorHighlight
import dev.snipme.highlights.model.SyntaxLanguage
import dev.snipme.highlights.model.SyntaxThemes
import java.util.Locale

internal const val MAX_HIGHLIGHT_CHARS = 100_000

internal enum class FileRenderKind {
    MARKDOWN,
    CODE,
    PLAIN_TEXT,
}

internal data class FileClassification(
    val kind: FileRenderKind,
    val syntaxLanguage: SyntaxLanguage?,
    val defaultWrapLines: Boolean,
)

private val PLAIN_TEXT_EXTENSIONS =
    setOf(
        "txt",
        "text",
        "log",
        "rst",
        "nfo",
        "rtf",
        "me",
        "1st",
    )

private val PLAIN_TEXT_EXACT_NAMES =
    setOf(
        "readme",
        "license",
        "licence",
        "copying",
        "notice",
        "authors",
        "contributors",
        "changelog",
        "changes",
        "news",
        "todo",
    )

internal fun classifyFile(fileName: String): FileClassification {
    val trimmed = fileName.trim()
    val baseName = trimmed.substringAfterLast('/').lowercase(Locale.ROOT)
    if (isMarkdownFileName(baseName)) {
        return FileClassification(
            kind = FileRenderKind.MARKDOWN,
            syntaxLanguage = null,
            defaultWrapLines = true,
        )
    }

    val extension = baseName.substringAfterLast('.', missingDelimiterValue = "")
    if (extension in PLAIN_TEXT_EXTENSIONS || (extension.isEmpty() && baseName in PLAIN_TEXT_EXACT_NAMES)) {
        return FileClassification(
            kind = FileRenderKind.PLAIN_TEXT,
            syntaxLanguage = null,
            defaultWrapLines = true,
        )
    }

    val syntaxLanguage = detectSyntaxLanguage(baseName = baseName, extension = extension)
    return FileClassification(
        kind = FileRenderKind.CODE,
        syntaxLanguage = syntaxLanguage,
        defaultWrapLines = false,
    )
}

internal fun detectSyntaxLanguage(
    baseName: String,
    extension: String,
): SyntaxLanguage? =
    when (baseName) {
        "dockerfile", "makefile", "gradlew", ".env" -> SyntaxLanguage.SHELL
        "gemfile", "rakefile", "podfile", "fastfile", "vagrantfile" -> SyntaxLanguage.RUBY
        else ->
            when (extension) {
                "kt", "kts" -> SyntaxLanguage.KOTLIN
                "java" -> SyntaxLanguage.JAVA
                "c", "h" -> SyntaxLanguage.C
                "cpp", "cc", "cxx", "hpp", "hh", "hxx" -> SyntaxLanguage.CPP
                "dart" -> SyntaxLanguage.DART
                "rs" -> SyntaxLanguage.RUST
                "cs" -> SyntaxLanguage.CSHARP
                "coffee" -> SyntaxLanguage.COFFEESCRIPT
                "js", "mjs", "cjs", "jsx" -> SyntaxLanguage.JAVASCRIPT
                "ts", "tsx", "mts", "cts" -> SyntaxLanguage.TYPESCRIPT
                "pl", "pm" -> SyntaxLanguage.PERL
                "py", "pyw", "pyi" -> SyntaxLanguage.PYTHON
                "rb", "gemspec" -> SyntaxLanguage.RUBY
                "sh", "bash", "zsh", "fish", "ksh" -> SyntaxLanguage.SHELL
                "swift" -> SyntaxLanguage.SWIFT
                "go" -> SyntaxLanguage.GO
                "php", "phtml" -> SyntaxLanguage.PHP
                else -> null
            }
    }

internal fun normalizeLineEndings(text: String): String =
    text
        .replace("\r\n", "\n")
        .replace('\r', '\n')

internal fun buildHighlightedFileText(
    normalizedText: String,
    language: SyntaxLanguage?,
    isDarkTheme: Boolean,
    maxHighlightChars: Int = MAX_HIGHLIGHT_CHARS,
): AnnotatedString {
    if (normalizedText.isEmpty() || language == null || normalizedText.length > maxHighlightChars) {
        return AnnotatedString(normalizedText)
    }

    val highlights =
        runCatching {
            Highlights
                .Builder()
                .theme(SyntaxThemes.default(darkMode = isDarkTheme))
                .code(normalizedText)
                .language(language)
                .build()
                .getHighlights()
        }.getOrElse {
            return AnnotatedString(normalizedText)
        }

    return buildAnnotatedString {
        append(normalizedText)
        val length = normalizedText.length
        highlights.forEach { highlight ->
            val start = highlight.location.start.coerceIn(0, length)
            val end = highlight.location.end.coerceIn(0, length)
            if (start < end) {
                val style =
                    when (highlight) {
                        is ColorHighlight -> SpanStyle(color = Color(highlight.rgb).copy(alpha = 1f))
                        is BoldHighlight -> SpanStyle(fontWeight = FontWeight.Bold)
                    }
                addStyle(style = style, start = start, end = end)
            }
        }
    }
}

internal fun splitAnnotatedStringLines(annotated: AnnotatedString): List<AnnotatedString> {
    if (annotated.isEmpty()) return emptyList()
    val raw = annotated.text
    val lines = ArrayList<AnnotatedString>()
    var lineStart = 0
    while (lineStart <= raw.length) {
        val nextNewline = raw.indexOf('\n', startIndex = lineStart)
        if (nextNewline < 0) {
            if (lineStart < raw.length) {
                lines.add(annotated.subSequence(lineStart, raw.length))
            }
            break
        }
        lines.add(annotated.subSequence(lineStart, nextNewline))
        lineStart = nextNewline + 1
        if (lineStart == raw.length) {
            // Match Kotlin String.lines(): do not add a trailing empty line after the final '\n'.
            break
        }
    }
    return lines
}

internal fun formatByteSize(byteSize: Int): String =
    when {
        byteSize < 1024 -> "$byteSize B"
        byteSize < 1024 * 1024 -> "${byteSize / 1024} KB"
        else -> String.format(Locale.US, "%.1f MB", byteSize / (1024f * 1024f))
    }
