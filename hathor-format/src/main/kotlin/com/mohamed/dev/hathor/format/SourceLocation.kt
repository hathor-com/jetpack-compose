package com.mohamed.dev.hathor.format

/**
 * A source position. [offset] is the zero-based UTF-8 byte offset of the
 * position. [line] and [column] are one-based; columns count Unicode scalar
 * values, and CRLF is treated as one line break.
 */
data class SourceLocation(
    val sourceName: String,
    val offset: Int,
    val line: Int,
    val column: Int
)
