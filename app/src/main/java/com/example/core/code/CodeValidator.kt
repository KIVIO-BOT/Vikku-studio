package com.example.core.code

import com.example.core.model.BuildReport
import com.example.core.model.CodeLanguage
import com.example.core.model.DiagnosticMessage
import com.example.core.model.DiagnosticSeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader

/**
 * Genuine offline static analyzer and syntax validator for Code Studio projects.
 * Clearly distinguishes static validation & source packaging from native Android SDK compilation.
 */
object CodeValidator {

    suspend fun validateProject(
        projectName: String,
        projectDir: File
    ): BuildReport = withContext(Dispatchers.IO) {
        val diagnostics = mutableListOf<DiagnosticMessage>()
        val logs = mutableListOf<String>()
        val files = projectDir.walkTopDown()
            .filter { it.isFile && !it.name.startsWith(".") }
            .sortedBy { it.relativeTo(projectDir).path }
            .toList()

        logs.add("VIKKU Studio Local Analyzer started for '$projectName'")
        logs.add("Scanning ${files.size} source/resource file(s)...")

        var totalLines = 0
        var hasKotlinOrJava = false
        var hasSmali = false

        for (file in files) {
            val relPath = file.relativeTo(projectDir).path
            val lang = CodeLanguage.fromFileName(file.name)
            val content = runCatching { file.readText() }.getOrElse {
                diagnostics.add(
                    DiagnosticMessage(
                        file = relPath,
                        severity = DiagnosticSeverity.ERROR,
                        message = "Cannot read file: ${it.message}"
                    )
                )
                continue
            }
            totalLines += content.lines().size

            when (lang) {
                CodeLanguage.JSON -> validateJson(relPath, content, diagnostics)
                CodeLanguage.XML -> validateXml(relPath, content, diagnostics)
                CodeLanguage.HTML -> validateHtml(relPath, content, diagnostics)
                CodeLanguage.KOTLIN, CodeLanguage.JAVA -> {
                    hasKotlinOrJava = true
                    validateBracedCode(relPath, content, diagnostics)
                }
                CodeLanguage.JAVASCRIPT, CodeLanguage.CSS -> validateBracedCode(relPath, content, diagnostics)
                CodeLanguage.SMALI -> {
                    hasSmali = true
                    validateSmali(relPath, content, diagnostics)
                }
                CodeLanguage.MARKDOWN, CodeLanguage.PLAIN -> Unit
            }
        }

        val errorCount = diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
        val warnCount = diagnostics.count { it.severity == DiagnosticSeverity.WARNING }

        logs.add("Scanned $totalLines lines across ${files.size} files -> $errorCount error(s), $warnCount warning(s)")

        if (hasKotlinOrJava) {
            logs.add(
                "Toolchain Note: On-device static syntax & delimiter checks ran locally. " +
                    "Full kotlinc/javac + D8 + AAPT2 APK compilation requires a desktop Gradle SDK or Termux toolchain; " +
                    "use 'Export ZIP' to build in Android Studio, or use APK Studio to rebuild & sign existing APKs directly on-device."
            )
        }
        if (hasSmali) {
            logs.add(
                "Smali Note: Directive & method block validation completed locally. " +
                    "DEX bytecode re-assembly requires baksmali/smali jars not bundled in Play-compliant APKs."
            )
        }

        val succeeded = errorCount == 0
        val summary = if (succeeded) {
            "Validation passed (${files.size} files, $totalLines lines, $warnCount warning(s)). Ready to export source ZIP."
        } else {
            "Validation failed with $errorCount syntax error(s) and $warnCount warning(s)."
        }

        BuildReport(
            projectName = projectName,
            succeeded = succeeded,
            canProduceApk = false,
            summary = summary,
            diagnostics = diagnostics,
            logs = logs
        )
    }

    private fun validateJson(
        relPath: String,
        content: String,
        out: MutableList<DiagnosticMessage>
    ) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            out.add(DiagnosticMessage(relPath, 1, 1, DiagnosticSeverity.ERROR, "Empty JSON document"))
            return
        }
        runCatching {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        }.onFailure { err ->
            out.add(
                DiagnosticMessage(
                    file = relPath,
                    severity = DiagnosticSeverity.ERROR,
                    message = err.message ?: "Invalid JSON syntax"
                )
            )
        }
    }

    private fun validateXml(
        relPath: String,
        content: String,
        out: MutableList<DiagnosticMessage>
    ) {
        runCatching {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(content))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                event = parser.next()
            }
        }.onFailure { err ->
            val msg = err.message ?: "Malformed XML"
            out.add(
                DiagnosticMessage(
                    file = relPath,
                    severity = DiagnosticSeverity.ERROR,
                    message = msg.substringBefore('\n')
                )
            )
        }
    }

    private fun validateHtml(
        relPath: String,
        content: String,
        out: MutableList<DiagnosticMessage>
    ) {
        if (!content.contains("<html", ignoreCase = true) && !content.contains("<body", ignoreCase = true)) {
            out.add(
                DiagnosticMessage(
                    file = relPath,
                    line = 1,
                    severity = DiagnosticSeverity.WARNING,
                    message = "Missing <html> or <body> root tag"
                )
            )
        }
        // Check unclosed angle brackets
        var inTag = false
        var line = 1
        content.forEach { ch ->
            if (ch == '\n') line++
            if (ch == '<') inTag = true
            else if (ch == '>') inTag = false
        }
        if (inTag) {
            out.add(
                DiagnosticMessage(
                    file = relPath,
                    line = line,
                    severity = DiagnosticSeverity.ERROR,
                    message = "Unclosed '<' tag before end of file"
                )
            )
        }
    }

    private fun validateBracedCode(
        relPath: String,
        content: String,
        out: MutableList<DiagnosticMessage>
    ) {
        data class Bracket(val ch: Char, val line: Int, val col: Int)
        val stack = ArrayDeque<Bracket>()
        var i = 0
        var line = 1
        var col = 1

        while (i < content.length) {
            val c = content[i]
            val next = content.getOrNull(i + 1)

            // Line comment
            if (c == '/' && next == '/') {
                while (i < content.length && content[i] != '\n') i++
                continue
            }
            // Block comment
            if (c == '/' && next == '*') {
                val startLine = line
                i += 2
                col += 2
                var closed = false
                while (i < content.length) {
                    if (content[i] == '\n') {
                        line++; col = 1
                    } else if (content[i] == '*' && content.getOrNull(i + 1) == '/') {
                        i += 2; col += 2; closed = true; break
                    } else {
                        col++
                    }
                    i++
                }
                if (!closed) {
                    out.add(
                        DiagnosticMessage(
                            file = relPath,
                            line = startLine,
                            severity = DiagnosticSeverity.ERROR,
                            message = "Unclosed block comment /* ... */"
                        )
                    )
                    return
                }
                continue
            }
            // String literals
            if (c == '"' || c == '\'') {
                val quote = c
                val startLine = line
                val startCol = col
                i++
                col++
                var escaped = false
                var closed = false
                while (i < content.length) {
                    val sc = content[i]
                    if (sc == '\n') {
                        break
                    }
                    if (!escaped && sc == quote) {
                        closed = true
                        i++; col++
                        break
                    }
                    escaped = (!escaped && sc == '\\')
                    i++; col++
                }
                if (!closed) {
                    out.add(
                        DiagnosticMessage(
                            file = relPath,
                            line = startLine,
                            column = startCol,
                            severity = DiagnosticSeverity.ERROR,
                            message = "Unterminated string literal"
                        )
                    )
                }
                continue
            }

            when (c) {
                '{', '(', '[' -> stack.addLast(Bracket(c, line, col))
                '}', ')', ']' -> {
                    val expected = when (c) {
                        '}' -> '{'
                        ')' -> '('
                        else -> '['
                    }
                    val top = stack.lastOrNull()
                    if (top == null || top.ch != expected) {
                        out.add(
                            DiagnosticMessage(
                                file = relPath,
                                line = line,
                                column = col,
                                severity = DiagnosticSeverity.ERROR,
                                message = "Unexpected closing '$c'"
                            )
                        )
                    } else {
                        stack.removeLast()
                    }
                }
            }

            if (c == '\n') {
                line++; col = 1
            } else {
                col++
            }
            i++
        }

        if (stack.isNotEmpty()) {
            val unclosed = stack.last()
            out.add(
                DiagnosticMessage(
                    file = relPath,
                    line = unclosed.line,
                    column = unclosed.col,
                    severity = DiagnosticSeverity.ERROR,
                    message = "Unclosed '${unclosed.ch}' opened at line ${unclosed.line}"
                )
            )
        }
    }

    private fun validateSmali(
        relPath: String,
        content: String,
        out: MutableList<DiagnosticMessage>
    ) {
        val lines = content.lines()
        var hasClass = false
        var openMethodLine: Int? = null

        lines.forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            val lineNum = idx + 1
            if (trimmed.startsWith(".class ")) hasClass = true
            if (trimmed.startsWith(".method ")) {
                if (openMethodLine != null) {
                    out.add(
                        DiagnosticMessage(
                            file = relPath,
                            line = lineNum,
                            severity = DiagnosticSeverity.ERROR,
                            message = "Nested .method before closing method at line $openMethodLine"
                        )
                    )
                }
                openMethodLine = lineNum
            } else if (trimmed == ".end method") {
                if (openMethodLine == null) {
                    out.add(
                        DiagnosticMessage(
                            file = relPath,
                            line = lineNum,
                            severity = DiagnosticSeverity.ERROR,
                            message = ".end method without matching .method"
                        )
                    )
                }
                openMethodLine = null
            }
        }

        if (!hasClass) {
            out.add(
                DiagnosticMessage(
                    file = relPath,
                    line = 1,
                    severity = DiagnosticSeverity.WARNING,
                    message = "Missing .class directive"
                )
            )
        }
        if (openMethodLine != null) {
            out.add(
                DiagnosticMessage(
                    file = relPath,
                    line = openMethodLine,
                    severity = DiagnosticSeverity.ERROR,
                    message = "Unclosed .method block (missing .end method)"
                )
            )
        }
    }
}
