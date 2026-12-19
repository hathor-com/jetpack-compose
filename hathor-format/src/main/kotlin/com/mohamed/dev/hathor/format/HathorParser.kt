package com.mohamed.dev.hathor.format

import java.math.BigDecimal

data class HathorSourceFile(
    val logicalPath: String,
    val content: String
) {
    init {
        require(logicalPath.isNotBlank()) { "A Hathor source path cannot be blank." }
    }
}

data class HathorParseResult(
    val value: HathorAstValue?,
    val diagnostics: List<HathorDiagnostic>
)

class HathorParser {
    fun parse(source: HathorSourceFile): HathorParseResult {
        val cursor = Cursor(source.logicalPath, source.content)
        val diagnostics = mutableListOf<HathorDiagnostic>()
        val value = parseValue(cursor, diagnostics, "$")
        cursor.skipWhitespace()
        if (!cursor.isAtEnd()) {
            diagnostic(
                diagnostics,
                HathorDiagnosticCode.SyntaxError,
                "Unexpected trailing input.",
                cursor.location()
            )
        }
        if (value != null) validateDocumentShape(value, diagnostics)
        return HathorParseResult(value, diagnostics.toList())
    }

    private fun parseValue(
        cursor: Cursor,
        diagnostics: MutableList<HathorDiagnostic>,
        path: String
    ): HathorAstValue? {
        cursor.skipWhitespace()
        val location = cursor.location()
        return when (cursor.peek()) {
            '{'.code -> parseObject(cursor, diagnostics, path)
            '['.code -> parseArray(cursor, diagnostics, path)
            '"'.code -> parseString(cursor, diagnostics)
            't'.code -> parseLiteral(cursor, diagnostics, "true", true, path)
            'f'.code -> parseLiteral(cursor, diagnostics, "false", false, path)
            'n'.code -> parseLiteral(cursor, diagnostics, "null", null, path)
            '-'.code -> parseNumber(cursor, diagnostics)
            in '0'.code..'9'.code -> parseNumber(cursor, diagnostics)
            null -> {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Expected a value.", location, path)
                null
            }
            else -> {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Unexpected character.", location, path)
                cursor.advance()
                null
            }
        }
    }

    private fun parseObject(
        cursor: Cursor,
        diagnostics: MutableList<HathorDiagnostic>,
        path: String
    ): HathorAstValue.ObjectValue {
        val location = cursor.location()
        cursor.advance()
        cursor.skipWhitespace()
        val fields = mutableListOf<HathorAstValue.Field>()
        val names = mutableSetOf<String>()
        if (cursor.consume('}'.code)) return HathorAstValue.ObjectValue(fields, location)

        while (!cursor.isAtEnd()) {
            cursor.skipWhitespace()
            val fieldLocation = cursor.location()
            val nameNode = parseString(cursor, diagnostics)
            if (nameNode == null) {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Object keys must be strings.", fieldLocation, path)
                recoverObject(cursor)
                break
            }
            val name = nameNode.value
            if (!names.add(name)) {
                diagnostic(
                    diagnostics,
                    HathorDiagnosticCode.DuplicateField,
                    "Object field '$name' is declared more than once.",
                    fieldLocation,
                    appendPath(path, name)
                )
            }
            cursor.skipWhitespace()
            if (!cursor.consume(':'.code)) {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Expected ':'.", cursor.location(), path)
                recoverObject(cursor)
                break
            }
            val value = parseValue(cursor, diagnostics, appendPath(path, name))
                ?: HathorAstValue.NullValue(cursor.location())
            fields += HathorAstValue.Field(name, value, fieldLocation)
            cursor.skipWhitespace()
            when {
                cursor.consume('}'.code) -> break
                cursor.consume(','.code) -> {
                    cursor.skipWhitespace()
                    if (cursor.peek() == '}'.code) {
                        diagnostic(
                            diagnostics,
                            HathorDiagnosticCode.SyntaxError,
                            "Trailing commas are not allowed.",
                            cursor.location(),
                            path
                        )
                        cursor.advance()
                        break
                    }
                }
                else -> {
                    diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Expected ',' or '}'.", cursor.location(), path)
                    recoverObject(cursor)
                    break
                }
            }
        }
        if (cursor.isAtEnd() && !cursor.previousWas('}'.code)) {
            diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Unterminated object.", location, path)
        }
        return HathorAstValue.ObjectValue(fields, location)
    }

    private fun parseArray(
        cursor: Cursor,
        diagnostics: MutableList<HathorDiagnostic>,
        path: String
    ): HathorAstValue.ArrayValue {
        val location = cursor.location()
        cursor.advance()
        cursor.skipWhitespace()
        val values = mutableListOf<HathorAstValue>()
        if (cursor.consume(']'.code)) return HathorAstValue.ArrayValue(values, location)

        while (!cursor.isAtEnd()) {
            val value = parseValue(cursor, diagnostics, "$path[${values.size}]")
            if (value != null) values += value
            cursor.skipWhitespace()
            when {
                cursor.consume(']'.code) -> break
                cursor.consume(','.code) -> {
                    cursor.skipWhitespace()
                    if (cursor.peek() == ']'.code) {
                        diagnostic(
                            diagnostics,
                            HathorDiagnosticCode.SyntaxError,
                            "Trailing commas are not allowed.",
                            cursor.location(),
                            path
                        )
                        cursor.advance()
                        break
                    }
                }
                else -> {
                    diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Expected ',' or ']'.", cursor.location(), path)
                    recoverArray(cursor)
                    break
                }
            }
        }
        if (cursor.isAtEnd() && !cursor.previousWas(']'.code)) {
            diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Unterminated array.", location, path)
        }
        return HathorAstValue.ArrayValue(values, location)
    }

    private fun parseString(cursor: Cursor, diagnostics: MutableList<HathorDiagnostic>): HathorAstValue.StringValue? {
        if (cursor.peek() != '"'.code) return null
        val location = cursor.location()
        cursor.advance()
        val value = StringBuilder()
        while (!cursor.isAtEnd()) {
            val codePoint = cursor.peek()!!
            when {
                codePoint == '"'.code -> {
                    cursor.advance()
                    return HathorAstValue.StringValue(value.toString(), location)
                }
                codePoint == '\\'.code -> {
                    cursor.advance()
                    val escaped = cursor.peek()
                    if (escaped == null) break
                    when (escaped) {
                        '"'.code, '\\'.code, '/'.code -> value.appendCodePoint(escaped)
                        'b'.code -> value.append('\b')
                        'f'.code -> value.append('\u000C')
                        'n'.code -> value.append('\n')
                        'r'.code -> value.append('\r')
                        't'.code -> value.append('\t')
                        'u'.code -> value.append(parseUnicodeEscape(cursor, diagnostics))
                        else -> {
                            diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Invalid string escape.", cursor.location())
                            cursor.advance()
                        }
                    }
                    if (escaped != 'u'.code) cursor.advance()
                }
                codePoint < 0x20 -> {
                    diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Control characters are not allowed in strings.", cursor.location())
                    cursor.advance()
                }
                else -> {
                    value.appendCodePoint(codePoint)
                    cursor.advance()
                }
            }
        }
        diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Unterminated string.", location)
        return HathorAstValue.StringValue(value.toString(), location)
    }

    private fun parseUnicodeEscape(cursor: Cursor, diagnostics: MutableList<HathorDiagnostic>): Char {
        cursor.advance()
        var value = 0
        repeat(4) {
            val codePoint = cursor.peek()
            val digit = codePoint?.let { Character.digit(it, 16) } ?: -1
            if (digit < 0) {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Unicode escape requires four hexadecimal digits.", cursor.location())
                return@repeat
            }
            value = (value shl 4) or digit
            cursor.advance()
        }
        return value.toChar()
    }

    private fun parseNumber(cursor: Cursor, diagnostics: MutableList<HathorDiagnostic>): HathorAstValue.NumberValue {
        val location = cursor.location()
        val start = cursor.index
        if (cursor.peek() == '-'.code) cursor.advance()
        if (cursor.peek() == '0'.code) {
            cursor.advance()
            if (cursor.peek()?.let { it in '0'.code..'9'.code } == true) {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Numbers cannot contain leading zeroes.", location)
            }
        } else if (cursor.peek()?.let { it in '1'.code..'9'.code } == true) {
            while (cursor.peek()?.let { it in '0'.code..'9'.code } == true) cursor.advance()
        } else {
            diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Expected a number.", location)
        }
        if (cursor.consume('.'.code)) {
            if (cursor.peek()?.let { it in '0'.code..'9'.code } != true) {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "A decimal point requires digits.", cursor.location())
            }
            while (cursor.peek()?.let { it in '0'.code..'9'.code } == true) cursor.advance()
        }
        if (cursor.peek() == 'e'.code || cursor.peek() == 'E'.code) {
            cursor.advance()
            if (cursor.peek() == '+'.code || cursor.peek() == '-'.code) cursor.advance()
            if (cursor.peek()?.let { it in '0'.code..'9'.code } != true) {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "An exponent requires digits.", cursor.location())
            }
            while (cursor.peek()?.let { it in '0'.code..'9'.code } == true) cursor.advance()
        }
        val lexeme = cursor.text.substring(start, cursor.index)
        val number = runCatching { BigDecimal(lexeme) }.getOrElse {
            diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Invalid number.", location)
            BigDecimal.ZERO
        }
        return HathorAstValue.NumberValue(number, lexeme, location)
    }

    private fun parseLiteral(
        cursor: Cursor,
        diagnostics: MutableList<HathorDiagnostic>,
        literal: String,
        value: Any?,
        path: String
    ): HathorAstValue {
        val location = cursor.location()
        literal.forEach { expected ->
            if (cursor.peek() == expected.code) cursor.advance()
            else diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Invalid literal.", cursor.location(), path)
        }
        return when (value) {
            is Boolean -> HathorAstValue.BooleanValue(value, location)
            null -> HathorAstValue.NullValue(location)
            else -> error("Unsupported literal value")
        }
    }

    private fun validateDocumentShape(value: HathorAstValue, diagnostics: MutableList<HathorDiagnostic>) {
        val root = value as? HathorAstValue.ObjectValue
        if (root == null) {
            diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "The document root must be an object.", value.location)
            return
        }
        validateKnownFields(root, setOf("themes"), diagnostics, "$")
        val themes = root.field("themes")?.value
        if (themes !is HathorAstValue.ArrayValue) {
            diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "The 'themes' field must be an array.", root.location, "$.themes")
            return
        }
        themes.values.forEachIndexed { index, theme ->
            val themeObject = theme as? HathorAstValue.ObjectValue
            if (themeObject == null) {
                diagnostic(diagnostics, HathorDiagnosticCode.SyntaxError, "Each theme must be an object.", theme.location, "$.themes[$index]")
            } else {
                validateKnownFields(
                    themeObject,
                    setOf("id", "name", "parent", "layers", "overrides"),
                    diagnostics,
                    "$.themes[$index]"
                )
            }
        }
    }

    private fun validateKnownFields(
        objectValue: HathorAstValue.ObjectValue,
        allowed: Set<String>,
        diagnostics: MutableList<HathorDiagnostic>,
        path: String
    ) {
        objectValue.fields.filterNot { it.name in allowed }.forEach { field ->
            diagnostic(
                diagnostics,
                HathorDiagnosticCode.UnknownField,
                "Unknown field '${field.name}'.",
                field.location,
                appendPath(path, field.name)
            )
        }
    }

    private fun recoverObject(cursor: Cursor) {
        while (!cursor.isAtEnd() && cursor.peek() != '}'.code && cursor.peek() != ','.code) cursor.advance()
        if (cursor.peek() == ','.code) cursor.advance()
    }

    private fun recoverArray(cursor: Cursor) {
        while (!cursor.isAtEnd() && cursor.peek() != ']'.code && cursor.peek() != ','.code) cursor.advance()
        if (cursor.peek() == ','.code) cursor.advance()
    }

    private fun appendPath(path: String, name: String): String =
        if (name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) "$path.$name" else "$path['$name']"

    private fun diagnostic(
        diagnostics: MutableList<HathorDiagnostic>,
        code: HathorDiagnosticCode,
        message: String,
        location: SourceLocation,
        fieldPath: String? = null
    ) {
        diagnostics += HathorDiagnostic(code, message, location = location, fieldPath = fieldPath)
    }

    private class Cursor(
        val sourceName: String,
        val text: String
    ) {
        var index: Int = 0
            private set
        private var offset: Int = 0
        private var line: Int = 1
        private var column: Int = 1
        private var afterCarriageReturn: Boolean = false
        private var lastCodePoint: Int? = null

        fun peek(): Int? = if (index < text.length) text.codePointAt(index) else null

        fun advance(): Int? {
            val codePoint = peek() ?: return null
            val charCount = Character.charCount(codePoint)
            index += charCount
            offset += String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8).size
            when (codePoint) {
                '\r'.code -> {
                    line += 1
                    column = 1
                    afterCarriageReturn = true
                }
                '\n'.code -> {
                    if (!afterCarriageReturn) line += 1
                    column = 1
                    afterCarriageReturn = false
                }
                else -> {
                    column += 1
                    afterCarriageReturn = false
                }
            }
            lastCodePoint = codePoint
            return codePoint
        }

        fun skipWhitespace() {
            while (peek() == ' '.code || peek() == '\t'.code || peek() == '\r'.code || peek() == '\n'.code) advance()
        }

        fun consume(expected: Int): Boolean = if (peek() == expected) {
            advance()
            true
        } else {
            false
        }

        fun isAtEnd(): Boolean = peek() == null

        fun previousWas(codePoint: Int): Boolean = lastCodePoint == codePoint

        fun location(): SourceLocation = SourceLocation(sourceName, offset, line, column)
    }
}
