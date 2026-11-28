package com.gemini.voicetype.engine

import java.util.Locale

/**
 * Deterministic post-decode gate for Vosk tokens.
 *
 * [OnDeviceFormatMode.PROSE] — Gboard-style spoken punctuation, sentence case.
 * [OnDeviceFormatMode.PASSWORD] — spoken case / digit / symbol commands, no
 * sentence-case and no trailing period. Default number-words become digits;
 * say "word" or "text" before a number-word to keep it spelled.
 */
enum class OnDeviceFormatMode {
    PROSE,
    PASSWORD
}

object OnDeviceFormatGate {

    fun format(rawInput: String, mode: OnDeviceFormatMode): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        val tokens = trimmed.lowercase(Locale.ROOT)
            .split(if (mode == OnDeviceFormatMode.PASSWORD) {
                Regex("[\\s,.;:!?()\\[\\]{}\"]+")
            } else {
                Regex("\\s+")
            })
            .map { it.trim('\'', '`') }
            .filter { it.isNotEmpty() }
        return when (mode) {
            OnDeviceFormatMode.PASSWORD -> formatPassword(tokens)
            OnDeviceFormatMode.PROSE -> formatProse(tokens, trimmed)
        }
    }

    private enum class CaseMode { AS_IS, NEXT_CAP, ALL_CAPS, ALL_LOWER }

    private enum class NumMode { DEFAULT, FORCE_DIGIT, FORCE_WORD }

    private data class Phrase(val words: List<String>, val emit: String? = null, val op: Op? = null)

    private enum class Op {
        CAP_NEXT, ALL_CAPS, ALL_LOWER, AS_IS, SPACE, FORCE_DIGIT, FORCE_WORD,
        DOUBLE, TRIPLE, IGNORE, DELETE_CHAR, DELETE_WORD
    }

    private val PHRASES: List<Phrase> = listOf(
        Phrase(listOf("new", "paragraph"), emit = "\n\n"),
        Phrase(listOf("new", "line"), emit = "\n"),
        Phrase(listOf("next", "line"), emit = "\n"),
        Phrase(listOf("bullet", "point"), emit = "\n• "),
        Phrase(listOf("full", "stop"), emit = "."),
        Phrase(listOf("question", "mark"), emit = "?"),
        Phrase(listOf("exclamation", "point"), emit = "!"),
        Phrase(listOf("exclamation", "mark"), emit = "!"),
        Phrase(listOf("at", "sign"), emit = "@"),
        Phrase(listOf("dollar", "sign"), emit = "$"),
        Phrase(listOf("percent", "sign"), emit = "%"),
        Phrase(listOf("plus", "sign"), emit = "+"),
        Phrase(listOf("equal", "sign"), emit = "="),
        Phrase(listOf("equals", "sign"), emit = "="),
        Phrase(listOf("number", "sign"), emit = "#"),
        Phrase(listOf("under", "score"), emit = "_"),
        Phrase(listOf("forward", "slash"), emit = "/"),
        Phrase(listOf("back", "slash"), emit = "\\"),
        Phrase(listOf("open", "parenthesis"), emit = "("),
        Phrase(listOf("close", "parenthesis"), emit = ")"),
        Phrase(listOf("left", "parenthesis"), emit = "("),
        Phrase(listOf("right", "parenthesis"), emit = ")"),
        Phrase(listOf("left", "paren"), emit = "("),
        Phrase(listOf("right", "paren"), emit = ")"),
        Phrase(listOf("open", "bracket"), emit = "["),
        Phrase(listOf("close", "bracket"), emit = "]"),
        Phrase(listOf("left", "bracket"), emit = "["),
        Phrase(listOf("right", "bracket"), emit = "]"),
        Phrase(listOf("open", "brace"), emit = "{"),
        Phrase(listOf("close", "brace"), emit = "}"),
        Phrase(listOf("left", "brace"), emit = "{"),
        Phrase(listOf("right", "brace"), emit = "}"),
        Phrase(listOf("double", "quote"), emit = "\""),
        Phrase(listOf("single", "quote"), emit = "'"),
        Phrase(listOf("open", "quote"), emit = "\""),
        Phrase(listOf("close", "quote"), emit = "\""),
        Phrase(listOf("greater", "than"), emit = ">"),
        Phrase(listOf("less", "than"), emit = "<"),
        Phrase(listOf("vertical", "bar"), emit = "|"),
        Phrase(listOf("hash", "tag"), emit = "#"),
        Phrase(listOf("at", "symbol"), emit = "@"),
        Phrase(listOf("minus", "sign"), emit = "-"),
        Phrase(listOf("pound", "sign"), emit = "#"),
        Phrase(listOf("open", "paren"), emit = "("),
        Phrase(listOf("close", "paren"), emit = ")"),
        Phrase(listOf("open", "curly", "brace"), emit = "{"),
        Phrase(listOf("close", "curly", "brace"), emit = "}"),
        Phrase(listOf("left", "angle", "bracket"), emit = "<"),
        Phrase(listOf("right", "angle", "bracket"), emit = ">"),
        Phrase(listOf("quotation", "mark"), emit = "\""),
        Phrase(listOf("space", "bar"), op = Op.SPACE),
        Phrase(listOf("no", "space"), op = Op.IGNORE),
        Phrase(listOf("capital", "letter"), op = Op.CAP_NEXT),
        Phrase(listOf("all", "uppercase"), op = Op.ALL_CAPS),
        Phrase(listOf("all", "capital"), op = Op.ALL_CAPS),
        Phrase(listOf("all", "capitals"), op = Op.ALL_CAPS),
        Phrase(listOf("all", "caps", "on"), op = Op.ALL_CAPS),
        Phrase(listOf("all", "caps", "off"), op = Op.AS_IS),
        Phrase(listOf("caps", "on"), op = Op.ALL_CAPS),
        Phrase(listOf("caps", "off"), op = Op.AS_IS),
        Phrase(listOf("no", "caps", "on"), op = Op.ALL_LOWER),
        Phrase(listOf("no", "caps", "off"), op = Op.AS_IS),
        Phrase(listOf("delete", "last", "character"), op = Op.DELETE_CHAR),
        Phrase(listOf("delete", "last", "letter"), op = Op.DELETE_CHAR),
        Phrase(listOf("delete", "last", "word"), op = Op.DELETE_WORD),
        Phrase(listOf("scratch", "that"), op = Op.DELETE_WORD),
        Phrase(listOf("double", "u"), emit = "w"),
        Phrase(listOf("dot", "dot", "dot"), emit = "..."),
        Phrase(listOf("upper", "case"), op = Op.ALL_CAPS),
        Phrase(listOf("all", "caps"), op = Op.ALL_CAPS),
        Phrase(listOf("caps", "lock"), op = Op.ALL_CAPS),
        Phrase(listOf("lower", "case"), op = Op.ALL_LOWER),
        Phrase(listOf("no", "caps"), op = Op.ALL_LOWER),
        Phrase(listOf("small", "case"), op = Op.ALL_LOWER),
        Phrase(listOf("small", "casing"), op = Op.ALL_LOWER),
        Phrase(listOf("small", "letters"), op = Op.ALL_LOWER),
        Phrase(listOf("in", "small"), op = Op.ALL_LOWER)
    ).sortedByDescending { it.words.size }

    private val SYMBOLS = mapOf(
        "comma" to ",",
        "period" to ".",
        "dot" to ".",
        "point" to ".",
        "colon" to ":",
        "semicolon" to ";",
        "slash" to "/",
        "backslash" to "\\",
        "underscore" to "_",
        "dash" to "-",
        "hyphen" to "-",
        "minus" to "-",
        "at" to "@",
        "hash" to "#",
        "hashtag" to "#",
        "pound" to "#",
        "dollar" to "$",
        "percent" to "%",
        "star" to "*",
        "asterisk" to "*",
        "ampersand" to "&",
        "plus" to "+",
        "equals" to "=",
        "equal" to "=",
        "tilde" to "~",
        "caret" to "^",
        "hat" to "^",
        "pipe" to "|",
        "bang" to "!",
        "apostrophe" to "'",
        "quote" to "\"",
        "space" to " ",
        "spacebar" to " ",
        "backtick" to "`",
        "grave" to "`",
        "underline" to "_",
        "fullstop" to ".",
        "questionmark" to "?",
        "exclamationmark" to "!",
        "ellipsis" to "..."
    )

    private val ONES = mapOf(
        "zero" to 0, "oh" to 0, "nought" to 0, "naught" to 0, "nil" to 0,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
        "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
        "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19
    )

    private val TENS = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
    )

    private val LETTER_NAMES = mapOf(
        "ay" to "a",
        "bee" to "b", "be" to "b",
        "see" to "c", "sea" to "c",
        "dee" to "d",
        "ee" to "e",
        "ef" to "f",
        "gee" to "g",
        "aitch" to "h",
        "eye" to "i", "aye" to "i",
        "jay" to "j",
        "kay" to "k",
        "el" to "l",
        "em" to "m",
        "en" to "n",
        "oh" to "o",
        "pee" to "p",
        "cue" to "q", "queue" to "q",
        "are" to "r",
        "ess" to "s",
        "tee" to "t",
        "you" to "u",
        "vee" to "v",
        "ex" to "x",
        "why" to "y",
        "zee" to "z", "zed" to "z"
    )

    private fun formatPassword(tokens: List<String>): String {
        val out = StringBuilder()
        var i = 0
        var caseMode = CaseMode.AS_IS
        var numMode = NumMode.DEFAULT
        var repeat = 1
        while (i < tokens.size) {
            val phraseHit = matchPhrase(tokens, i)
            if (phraseHit != null) {
                val (phrase, len) = phraseHit
                when {
                    phrase.emit != null -> {
                        if ('\n' in phrase.emit || '\t' in phrase.emit) {
                            // Password ban: no line breaks / bullets.
                        } else {
                            repeatWrite(out, applyCaseToChunk(phrase.emit, caseMode), repeat)
                            if (caseMode == CaseMode.NEXT_CAP) caseMode = CaseMode.AS_IS
                            repeat = 1
                        }
                    }
                    phrase.op != null -> when (phrase.op) {
                        Op.CAP_NEXT -> caseMode = CaseMode.NEXT_CAP
                        Op.ALL_CAPS -> caseMode = CaseMode.ALL_CAPS
                        Op.ALL_LOWER -> caseMode = CaseMode.ALL_LOWER
                        Op.AS_IS -> caseMode = CaseMode.AS_IS
                        Op.SPACE -> {
                            repeatWrite(out, " ", repeat)
                            repeat = 1
                        }
                        Op.FORCE_DIGIT -> numMode = NumMode.FORCE_DIGIT
                        Op.FORCE_WORD -> numMode = NumMode.FORCE_WORD
                        Op.DOUBLE -> repeat = 2
                        Op.TRIPLE -> repeat = 3
                        Op.IGNORE -> { }
                        Op.DELETE_CHAR -> deleteLastChar(out)
                        Op.DELETE_WORD -> deleteLastWord(out)
                    }
                }
                i += len
                continue
            }
            when (tokens[i]) {
                "capital", "cap", "caps", "capitalize", "shift" -> {
                    caseMode = CaseMode.NEXT_CAP
                    i++
                    continue
                }
                "uppercase", "lowercase", "smallcasing", "small", "lower" -> {
                    caseMode = if (tokens[i] == "uppercase") CaseMode.ALL_CAPS else CaseMode.ALL_LOWER
                    i++
                    continue
                }
                "number", "numeral", "digit", "digits" -> {
                    numMode = NumMode.FORCE_DIGIT
                    i++
                    continue
                }
                "word", "text", "letters", "letter" -> {
                    numMode = NumMode.FORCE_WORD
                    i++
                    continue
                }
                "double" -> {
                    repeat = 2
                    i++
                    continue
                }
                "triple" -> {
                    repeat = 3
                    i++
                    continue
                }
                "space", "spacebar" -> {
                    repeatWrite(out, " ", repeat)
                    repeat = 1
                    i++
                    continue
                }
                "delete", "backspace", "undo" -> {
                    deleteLastChar(out)
                    i++
                    continue
                }
                "bullet", "enter", "return", "tab", "newline" -> {
                    i++
                    continue
                }
            }
            val letterActive = caseMode != CaseMode.AS_IS || numMode == NumMode.FORCE_WORD
            if (letterActive) {
                val glyph = letterGlyph(tokens[i])
                if (glyph != null) {
                    repeatWrite(out, applyCaseToChunk(glyph, caseMode), repeat)
                    if (caseMode == CaseMode.NEXT_CAP) caseMode = CaseMode.AS_IS
                    numMode = NumMode.DEFAULT
                    repeat = 1
                    i++
                    continue
                }
            }
            val sym = SYMBOLS[tokens[i]]
            if (sym != null) {
                repeatWrite(out, applyCaseToChunk(sym, caseMode), repeat)
                if (caseMode == CaseMode.NEXT_CAP) caseMode = CaseMode.AS_IS
                repeat = 1
                i++
                continue
            }
            val numeric = consumeNumber(tokens, i, allowOh = true)
            val asDigits = numMode == NumMode.FORCE_DIGIT ||
                (numMode == NumMode.DEFAULT && numeric != null)
            if (asDigits && numeric != null && numMode != NumMode.FORCE_WORD) {
                repeatWrite(out, numeric.first, repeat)
                repeat = 1
                numMode = NumMode.DEFAULT
                i = numeric.second
                continue
            }
            val word = applyCaseToChunk(tokens[i], caseMode)
            repeatWrite(out, word, repeat)
            if (caseMode == CaseMode.NEXT_CAP) caseMode = CaseMode.AS_IS
            numMode = NumMode.DEFAULT
            repeat = 1
            i++
        }
        return out.toString()
    }

    private fun formatProse(tokens: List<String>, originalTrimmed: String): String {
        // Spoken layout + punctuation + optional "numeral" digits, then prose polish.
        val rebuilt = StringBuilder()
        var i = 0
        var forceDigit = false
        while (i < tokens.size) {
            val phraseHit = matchPhrase(tokens, i)
            if (phraseHit != null && phraseHit.first.emit != null) {
                if (rebuilt.isNotEmpty() && phraseHit.first.emit!!.first().isLetterOrDigit()) {
                    rebuilt.append(' ')
                }
                rebuilt.append(phraseHit.first.emit)
                i += phraseHit.second
                continue
            }
            when (tokens[i]) {
                "number", "numeral", "digit", "digits" -> {
                    forceDigit = true
                    i++
                    continue
                }
                "bullet" -> {
                    rebuilt.append("\n• ")
                    i++
                    continue
                }
            }
            val sym = SYMBOLS[tokens[i]]
            if (sym != null && tokens[i] != "at") { // "at" in prose is the word
                rebuilt.append(sym)
                i++
                continue
            }
            if (forceDigit) {
                val numeric = consumeNumber(tokens, i, allowOh = true)
                if (numeric != null) {
                    if (rebuilt.isNotEmpty() && rebuilt.last().isLetterOrDigit()) rebuilt.append(' ')
                    rebuilt.append(numeric.first)
                    forceDigit = false
                    i = numeric.second
                    continue
                }
                forceDigit = false
            }
            if (rebuilt.isNotEmpty() && rebuilt.last() != '\n' && rebuilt.last() != ' ') {
                rebuilt.append(' ')
            }
            rebuilt.append(tokens[i])
            i++
        }
        val joined = rebuilt.toString().ifBlank { originalTrimmed }
        return polishProse(joined)
    }

    private fun polishProse(raw: String): String {
        var text = raw
        text = text.replace(Regex("\\s+([,.:;?!])"), "$1")
        text = text.replace(Regex("([,.:;?!])(?=[^\\s\\n])"), "$1 ")
        val words = text.split(Regex("(?<=\\s)|(?=\\s)|(?<=\\n)|(?=\\n)")).toMutableList()
        for (i in words.indices) {
            when (words[i].lowercase(Locale.ROOT)) {
                "i" -> words[i] = "I"
                "i'm" -> words[i] = "I'm"
                "i'll" -> words[i] = "I'll"
                "i'd" -> words[i] = "I'd"
                "i've" -> words[i] = "I've"
            }
        }
        text = words.joinToString("")
        val sb = StringBuilder()
        var capitalizeNext = true
        for (c in text) {
            when {
                capitalizeNext && c.isLetter() -> {
                    sb.append(c.uppercaseChar())
                    capitalizeNext = false
                }
                c == '.' || c == '?' || c == '!' || c == '\n' -> {
                    sb.append(c)
                    capitalizeNext = true
                }
                else -> sb.append(c)
            }
        }
        var result = sb.toString().trim()
        if (result.isNotEmpty() && !result.endsWith('.') && !result.endsWith('?') && !result.endsWith('!')) {
            val firstWord = result.split("\\s+".toRegex()).firstOrNull()?.lowercase(Locale.ROOT)
            val openers = setOf(
                "who", "what", "when", "where", "why", "how",
                "can", "could", "would", "should", "will", "is",
                "are", "am", "was", "were", "do", "does", "did", "have", "has", "had"
            )
            result += if (firstWord != null && firstWord in openers) "?" else "."
        }
        return result
    }

    private fun matchPhrase(tokens: List<String>, i: Int): Pair<Phrase, Int>? {
        for (p in PHRASES) {
            if (i + p.words.size <= tokens.size &&
                tokens.subList(i, i + p.words.size) == p.words
            ) {
                return p to p.words.size
            }
        }
        return null
    }

    private fun consumeNumber(tokens: List<String>, start: Int, allowOh: Boolean): Pair<String, Int>? {
        if (start >= tokens.size) return null
        var i = start
        val run = ArrayList<String>()
        while (i < tokens.size) {
            val t = tokens[i]
            val isNum = (ONES.containsKey(t) && (t != "oh" || allowOh)) ||
                TENS.containsKey(t) || t == "hundred" || t == "thousand"
            if (!isNum) break
            if (t == "hundred" || t == "thousand") {
                if (run.isEmpty()) break
            }
            run.add(t)
            i++
        }
        if (run.isEmpty()) return null
        val usesMagnitude = run.any { it == "hundred" || it == "thousand" || TENS.containsKey(it) }
        val value = if (usesMagnitude) magnitudeValue(run) else digitRun(run)
        return value to i
    }

    private fun digitRun(run: List<String>): String {
        val sb = StringBuilder()
        for (t in run) {
            val v = ONES[t] ?: continue
            if (v <= 9) sb.append(v) else sb.append(v)
        }
        return sb.toString()
    }

    private fun magnitudeValue(run: List<String>): String {
        var total = 0
        var current = 0
        var idx = 0
        while (idx < run.size) {
            val t = run[idx]
            when {
                t == "thousand" -> {
                    if (current == 0) current = 1
                    total += current * 1000
                    current = 0
                    idx++
                }
                t == "hundred" -> {
                    if (current == 0) current = 1
                    current *= 100
                    idx++
                }
                TENS.containsKey(t) -> {
                    current += TENS.getValue(t)
                    idx++
                    if (idx < run.size) {
                        val ones = ONES[run[idx]]
                        if (ones != null && ones in 1..9) {
                            current += ones
                            idx++
                        }
                    }
                }
                ONES.containsKey(t) -> {
                    current += ONES.getValue(t)
                    idx++
                }
                else -> idx++
            }
        }
        total += current
        return total.toString()
    }

    private fun applyCaseToChunk(chunk: String, mode: CaseMode): String {
        if (chunk.isEmpty() || !chunk.any { it.isLetter() }) return chunk
        return when (mode) {
            CaseMode.AS_IS -> chunk
            CaseMode.NEXT_CAP -> chunk.replaceFirstChar { it.uppercaseChar() }
            CaseMode.ALL_CAPS -> chunk.uppercase(Locale.ROOT)
            CaseMode.ALL_LOWER -> chunk.lowercase(Locale.ROOT)
        }
    }

    private fun repeatWrite(out: StringBuilder, chunk: String, times: Int) {
        repeat(times.coerceAtLeast(1)) { out.append(chunk) }
    }

    private fun letterGlyph(token: String): String? {
        if (token.length == 1 && token[0] in 'a'..'z') return token
        return LETTER_NAMES[token]
    }

    private fun deleteLastChar(out: StringBuilder) {
        if (out.isNotEmpty()) out.deleteCharAt(out.lastIndex)
    }

    private fun deleteLastWord(out: StringBuilder) {
        if (out.isEmpty()) return
        var end = out.lastIndex
        while (end >= 0 && out[end] == ' ') end--
        while (end >= 0 && out[end] != ' ') end--
        out.delete(end + 1, out.length)
    }
}
