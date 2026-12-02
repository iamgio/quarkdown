package com.quarkdown.core.lexer.scan

import com.quarkdown.core.source.SourceInput

// Helpers that read plain test strings the way the lexers read them before inputs existed.

/**
 * @param text text whose trailing newline, if any, stands for the end-of-input newline the lexers read
 * @return the lines a block lexer sees for [text]
 */
fun testLines(text: String): List<Line> = Lines.of(SourceInput.of(text.removeSuffix("\n")))

/**
 * @param text text to scan
 * @param index position to start at
 * @param limit position just past the last readable character, the end of [text] by default
 * @return a scanner over [text] alone, which does not read past it
 */
fun testScanner(
    text: String,
    index: Int = 0,
    limit: Int = text.length,
): Scanner = Scanner(SourceInput.of(text), index = index, limit = limit)
