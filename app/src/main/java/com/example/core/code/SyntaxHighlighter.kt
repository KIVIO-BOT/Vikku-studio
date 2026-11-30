package com.example.core.code

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.core.model.CodeLanguage

data class SyntaxPalette(
    val keyword: Color,
    val typeOrTag: Color,
    val string: Color,
    val number: Color,
    val comment: Color,
    val attributeOrKey: Color,
    val directive: Color,
    val defaultText: Color,
    val searchHighlightBg: Color
) {
    companion object {
        fun forTheme(isDark: Boolean): SyntaxPalette = if (isDark) {
            SyntaxPalette(
                keyword = Color(0xFFC084FC),      // Electric Violet
                typeOrTag = Color(0xFF60A5FA),    // Cobalt Blue
                string = Color(0xFF34D399),       // Emerald
                number = Color(0xFFFBBF24),       // Amber
                comment = Color(0xFF64748B),      // Muted Slate
                attributeOrKey = Color(0xFF22D3EE), // Cyan
                directive = Color(0xFFF472B6),    // Rose Pink
                defaultText = Color(0xFFE2E8F0),
                searchHighlightBg = Color(0x66F59E0B)
            )
        } else {
            SyntaxPalette(
                keyword = Color(0xFF7C3AED),
                typeOrTag = Color(0xFF2563EB),
                string = Color(0xFF059669),
                number = Color(0xFFD97706),
                comment = Color(0xFF64748B),
                attributeOrKey = Color(0xFF0891B2),
                directive = Color(0xFFDB2777),
                defaultText = Color(0xFF0F172A),
                searchHighlightBg = Color(0x55F59E0B)
            )
        }
    }
}

object SyntaxHighlighter {

    private val kotlinKeywords = setOf(
        "package", "import", "class", "interface", "object", "fun", "val", "var",
        "return", "if", "else", "when", "for", "while", "do", "in", "is", "as",
        "try", "catch", "finally", "throw", "private", "public", "internal", "protected",
        "override", "open", "abstract", "sealed", "data", "enum", "suspend", "inline",
        "companion", "true", "false", "null", "this", "super", "by", "init"
    )

    private val javaKeywords = setOf(
        "package", "import", "class", "interface", "enum", "extends", "implements",
        "public", "private", "protected", "static", "final", "abstract", "void",
        "int", "long", "double", "float", "boolean", "char", "byte", "short",
        "return", "if", "else", "switch", "case", "default", "for", "while", "do",
        "try", "catch", "finally", "throw", "throws", "new", "true", "false", "null",
        "this", "super", "synchronized", "volatile"
    )

    private val jsKeywords = setOf(
        "const", "let", "var", "function", "return", "if", "else", "switch", "case",
        "for", "while", "do", "break", "continue", "try", "catch", "finally", "throw",
        "class", "extends", "import", "export", "default", "from", "async", "await",
        "new", "typeof", "true", "false", "null", "undefined", "this"
    )

    private val smaliDirectives = setOf(
        ".class", ".super", ".source", ".implements", ".field", ".method", ".end",
        ".locals", ".registers", ".param", ".line", ".prologue", ".annotation", ".subannotation"
    )

    private val smaliOpcodes = Regex(
        "\\b(const(?:/\\d+|/high16|-string|-class)?|invoke-(?:virtual|direct|static|super|interface)|" +
            "return(?:-void|-object)?|move(?:-result(?:-object)?|-object)?|iget(?:-object)?|" +
            "iput(?:-object)?|sget(?:-object)?|sput(?:-object)?|if-(?:eq|ne|eqz|nez|lt|ge|gt|le)|goto(?:/\\d+)?|new-instance|check-cast)\\b"
    )

    fun highlight(
        code: String,
        language: CodeLanguage,
        palette: SyntaxPalette,
        searchQuery: String = ""
    ): AnnotatedString {
        // Guard against huge text lagging the main thread on low-end phones
        if (code.length > 60_000) {
            return buildAnnotatedString {
                append(code)
                addStyle(SpanStyle(color = palette.defaultText), 0, code.length)
                applySearchHighlights(code, searchQuery, palette)
            }
        }

        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = palette.defaultText), 0, code.length)

            when (language) {
                CodeLanguage.KOTLIN -> highlightCLike(code, kotlinKeywords, palette)
                CodeLanguage.JAVA -> highlightCLike(code, javaKeywords, palette)
                CodeLanguage.JAVASCRIPT -> highlightCLike(code, jsKeywords, palette)
                CodeLanguage.XML, CodeLanguage.HTML -> highlightMarkup(code, palette)
                CodeLanguage.CSS -> highlightCss(code, palette)
                CodeLanguage.JSON -> highlightJson(code, palette)
                CodeLanguage.MARKDOWN -> highlightMarkdown(code, palette)
                CodeLanguage.SMALI -> highlightSmali(code, palette)
                CodeLanguage.PLAIN -> Unit
            }

            applySearchHighlights(code, searchQuery, palette)
        }
    }

    private fun AnnotatedString.Builder.applySearchHighlights(
        code: String,
        query: String,
        palette: SyntaxPalette
    ) {
        if (query.isBlank()) return
        var idx = code.indexOf(query, ignoreCase = true)
        var count = 0
        while (idx >= 0 && count < 300) {
            addStyle(
                SpanStyle(background = palette.searchHighlightBg, fontWeight = FontWeight.Bold),
                idx,
                idx + query.length
            )
            idx = code.indexOf(query, idx + query.length.coerceAtLeast(1), ignoreCase = true)
            count++
        }
    }

    private fun AnnotatedString.Builder.highlightCLike(
        code: String,
        keywords: Set<String>,
        palette: SyntaxPalette
    ) {
        // Annotations
        Regex("@[A-Za-z_][A-Za-z0-9_]*").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.directive), it.range.first, it.range.last + 1)
        }
        // Numbers
        Regex("\\b\\d+(?:\\.\\d+)?[fFlL]?\\b|\\b0x[0-9a-fA-F]+\\b").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.number), it.range.first, it.range.last + 1)
        }
        // Identifiers & Keywords
        Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b").findAll(code).forEach { m ->
            val word = m.value
            when {
                word in keywords -> addStyle(
                    SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold),
                    m.range.first,
                    m.range.last + 1
                )
                word.first().isUpperCase() -> addStyle(
                    SpanStyle(color = palette.typeOrTag),
                    m.range.first,
                    m.range.last + 1
                )
            }
        }
        // Strings
        Regex("\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.string), it.range.first, it.range.last + 1)
        }
        // Comments last so they override inner tokens
        Regex("//[^\\n]*|/\\*[\\s\\S]*?\\*/").findAll(code).forEach {
            addStyle(
                SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic),
                it.range.first,
                it.range.last + 1
            )
        }
    }

    private fun AnnotatedString.Builder.highlightMarkup(code: String, palette: SyntaxPalette) {
        // Tags
        Regex("</?[A-Za-z0-9_.:-]+|/?>").findAll(code).forEach {
            addStyle(
                SpanStyle(color = palette.typeOrTag, fontWeight = FontWeight.SemiBold),
                it.range.first,
                it.range.last + 1
            )
        }
        // Attributes
        Regex("\\s([A-Za-z0-9_.:-]+)=").findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = palette.attributeOrKey), g.range.first, g.range.last + 1)
        }
        // Attribute values
        Regex("\"[^\"]*\"|'[^']*'").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.string), it.range.first, it.range.last + 1)
        }
        // XML Comments
        Regex("<!--[\\s\\S]*?-->").findAll(code).forEach {
            addStyle(
                SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic),
                it.range.first,
                it.range.last + 1
            )
        }
    }

    private fun AnnotatedString.Builder.highlightCss(code: String, palette: SyntaxPalette) {
        Regex("[.#]?[A-Za-z_-][A-Za-z0-9_-]*(?=\\s*\\{)").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.typeOrTag, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
        }
        Regex("([a-z-]+)(?=\\s*:)").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.attributeOrKey), it.range.first, it.range.last + 1)
        }
        Regex("#[0-9a-fA-F]{3,8}|\\b\\d+(?:\\.\\d+)?(?:px|rem|em|vh|vw|%|s|ms)?\\b").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.number), it.range.first, it.range.last + 1)
        }
        Regex("\"[^\"]*\"|'[^']*'").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.string), it.range.first, it.range.last + 1)
        }
        Regex("/\\*[\\s\\S]*?\\*/").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic), it.range.first, it.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightJson(code: String, palette: SyntaxPalette) {
        Regex("\\b(?:true|false|null)\\b").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
        }
        Regex("-?\\b\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?\\b").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.number), it.range.first, it.range.last + 1)
        }
        Regex("\"(?:\\\\.|[^\"\\\\])*\"").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.string), it.range.first, it.range.last + 1)
        }
        Regex("(\"(?:\\\\.|[^\"\\\\])*\")(?=\\s*:)").findAll(code).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            addStyle(SpanStyle(color = palette.attributeOrKey, fontWeight = FontWeight.SemiBold), g.range.first, g.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightMarkdown(code: String, palette: SyntaxPalette) {
        Regex("(?m)^#{1,6}\\s.*$").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.typeOrTag, fontWeight = FontWeight.Bold), it.range.first, it.range.last + 1)
        }
        Regex("`[^`\\n]+`").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.string), it.range.first, it.range.last + 1)
        }
        Regex("\\*\\*[^*\\n]+\\*\\*").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.keyword, fontWeight = FontWeight.Bold), it.range.first, it.range.last + 1)
        }
    }

    private fun AnnotatedString.Builder.highlightSmali(code: String, palette: SyntaxPalette) {
        Regex("\\.[a-z]+").findAll(code).forEach { m ->
            if (m.value in smaliDirectives) {
                addStyle(SpanStyle(color = palette.directive, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
            }
        }
        smaliOpcodes.findAll(code).forEach {
            addStyle(SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
        }
        Regex("\\b[vp]\\d+\\b").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.attributeOrKey), it.range.first, it.range.last + 1)
        }
        Regex("L[A-Za-z0-9_/$]+;").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.typeOrTag), it.range.first, it.range.last + 1)
        }
        Regex("\\b0x[0-9a-fA-F]+\\b|\\b\\d+\\b").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.number), it.range.first, it.range.last + 1)
        }
        Regex("\"(?:\\\\.|[^\"\\\\])*\"").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.string), it.range.first, it.range.last + 1)
        }
        Regex("#[^\\n]*").findAll(code).forEach {
            addStyle(SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic), it.range.first, it.range.last + 1)
        }
    }
}
