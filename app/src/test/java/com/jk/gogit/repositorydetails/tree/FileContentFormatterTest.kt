package com.jk.gogit.repositorydetails.tree

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import dev.snipme.highlights.model.SyntaxLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileContentFormatterTest {
    @Test
    fun `classifyFile classifies kotlin, java, txt, markdown, and other files properly`() {
        val kt = classifyFile("MainActivity.kt")
        assertEquals(FileRenderKind.CODE, kt.kind)
        assertEquals(SyntaxLanguage.KOTLIN, kt.syntaxLanguage)
        assertFalse(kt.defaultWrapLines)

        val kts = classifyFile("app/build.gradle.kts")
        assertEquals(FileRenderKind.CODE, kts.kind)
        assertEquals(SyntaxLanguage.KOTLIN, kts.syntaxLanguage)
        assertFalse(kts.defaultWrapLines)

        val java = classifyFile("Helper.java")
        assertEquals(FileRenderKind.CODE, java.kind)
        assertEquals(SyntaxLanguage.JAVA, java.syntaxLanguage)
        assertFalse(java.defaultWrapLines)

        val txt = classifyFile("notes.txt")
        assertEquals(FileRenderKind.PLAIN_TEXT, txt.kind)
        assertNull(txt.syntaxLanguage)
        assertTrue(txt.defaultWrapLines)

        val license = classifyFile("LICENSE")
        assertEquals(FileRenderKind.PLAIN_TEXT, license.kind)
        assertNull(license.syntaxLanguage)
        assertTrue(license.defaultWrapLines)

        val md = classifyFile("README.md")
        assertEquals(FileRenderKind.MARKDOWN, md.kind)
        assertNull(md.syntaxLanguage)
        assertTrue(md.defaultWrapLines)

        val json = classifyFile("google-services.json")
        assertEquals(FileRenderKind.CODE, json.kind)
        assertNull(json.syntaxLanguage)
        assertFalse(json.defaultWrapLines)

        val dockerfile = classifyFile("Dockerfile")
        assertEquals(FileRenderKind.CODE, dockerfile.kind)
        assertEquals(SyntaxLanguage.SHELL, dockerfile.syntaxLanguage)
        assertFalse(dockerfile.defaultWrapLines)
    }

    @Test
    fun `normalizeLineEndings converts CRLF and CR to LF`() {
        assertEquals("a\nb\nc\n", normalizeLineEndings("a\r\nb\rc\r\n"))
    }

    @Test
    fun `buildHighlightedFileText adds spans for kotlin and java without throwing`() {
        val kotlinCode = "package com.example\nclass Foo {\n    val x = \"hi\"\n}\n"
        val kotlinHighlighted =
            buildHighlightedFileText(
                normalizedText = kotlinCode,
                language = SyntaxLanguage.KOTLIN,
                isDarkTheme = false,
            )
        assertEquals(kotlinCode, kotlinHighlighted.text)
        assertTrue(kotlinHighlighted.spanStyles.isNotEmpty())

        val javaCode = "public class Bar {\n    public static void main(String[] args) {}\n}\n"
        val javaHighlighted =
            buildHighlightedFileText(
                normalizedText = javaCode,
                language = SyntaxLanguage.JAVA,
                isDarkTheme = true,
            )
        assertEquals(javaCode, javaHighlighted.text)
        assertTrue(javaHighlighted.spanStyles.isNotEmpty())
    }

    @Test
    fun `buildHighlightedFileText skips highlighting when text exceeds threshold or language is null`() {
        val code = "val a = 1"
        val plain =
            buildHighlightedFileText(
                normalizedText = code,
                language = null,
                isDarkTheme = false,
            )
        assertTrue(plain.spanStyles.isEmpty())

        val oversized =
            buildHighlightedFileText(
                normalizedText = code,
                language = SyntaxLanguage.KOTLIN,
                isDarkTheme = false,
                maxHighlightChars = 3,
            )
        assertTrue(oversized.spanStyles.isEmpty())
    }

    @Test
    fun `splitAnnotatedStringLines preserves blank lines, spans, and drops trailing newline`() {
        val annotated =
            buildAnnotatedString {
                append("fun a()\n\nreturn")
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), 0, 3)
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), 9, 15)
            }

        val lines = splitAnnotatedStringLines(annotated)

        assertEquals(3, lines.size)
        assertEquals("fun a()", lines[0].text)
        assertEquals(1, lines[0].spanStyles.size)
        assertEquals(0, lines[0].spanStyles[0].start)
        assertEquals(3, lines[0].spanStyles[0].end)

        assertEquals("", lines[1].text)

        assertEquals("return", lines[2].text)
        assertEquals(1, lines[2].spanStyles.size)
        assertEquals(0, lines[2].spanStyles[0].start)
        assertEquals(6, lines[2].spanStyles[0].end)

        val withTrailingNewline = splitAnnotatedStringLines(AnnotatedString("one\ntwo\n"))
        assertEquals(listOf("one", "two"), withTrailingNewline.map { it.text })
    }

    @Test
    fun `formatByteSize formats bytes, kilobytes, and megabytes`() {
        assertEquals("512 B", formatByteSize(512))
        assertEquals("2 KB", formatByteSize(2048))
        assertEquals("1.5 MB", formatByteSize(1_572_864))
    }
}
