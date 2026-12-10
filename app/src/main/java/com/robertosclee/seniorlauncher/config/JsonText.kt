package com.robertosclee.seniorlauncher.config

/**
 * Text pasted on a phone often is not plain JSON any more: keyboards and chat apps turn " into
 * “ ”, and copying from web pages or messages brings non-breaking or zero-width spaces. Those
 * make a correct-looking JSON invalid. This turns them back into plain characters.
 */
fun cleanJsonText(text: String): String = buildString(text.length) {
    for (c in text) {
        when (c) {
            '“', '”', '„', '‟', '″', '«', '»', '＂' -> append('"')
            '‘', '’', '‚', '‛', '′' -> append('\'')
            ' ', ' ', ' ', ' ', ' ', '　' -> append(' ')
            '​', '‌', '‍', '⁠', '﻿' -> Unit // invisible: drop
            '：' -> append(':') // full-width colon (Chinese keyboard)
            '，' -> append(',') // full-width comma
            '｛' -> append('{')
            '｝' -> append('}')
            else -> append(c)
        }
    }
}.trim()

/** First readable line of a parser error, e.g. "Unexpected JSON token at offset 12: ...". */
fun jsonErrorText(e: Throwable): String =
    e.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.take(200) ?: e.javaClass.simpleName
