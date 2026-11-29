package com.kboard.shahid.app.ime

enum class KeyType {
    CHARACTER,
    SHIFT,
    BACKSPACE,
    SYMBOLS_TOGGLE,
    SYMBOLS_MORE,
    ALPHA_TOGGLE,
    EMOJI,
    SPACE,
    ENTER,
    COMMA,
    PERIOD
}

data class KeySpec(
    val label: String,
    val output: String = label,
    val type: KeyType = KeyType.CHARACTER,
    val weight: Float = 1f,
    val hint: String? = null,
    val alternates: List<String> = emptyList()
)

object KeyboardLayoutData {

    private val longPressMap: Map<String, List<String>> = mapOf(
        "a" to listOf("à", "á", "â", "ä", "æ", "ã", "å", "ā", "@"),
        "e" to listOf("è", "é", "ê", "ë", "ē", "€", "3"),
        "i" to listOf("ì", "í", "î", "ï", "ī", "8"),
        "o" to listOf("ò", "ó", "ô", "ö", "œ", "ø", "ō", "9"),
        "u" to listOf("ù", "ú", "û", "ü", "ū", "7"),
        "n" to listOf("ñ", "ń"),
        "s" to listOf("ß", "ś", "š", "$"),
        "c" to listOf("ç", "ć", "č"),
        "y" to listOf("ÿ", "¥", "6"),
        "z" to listOf("ž", "ź", "ż"),
        "r" to listOf("₹", "4"),
        "t" to listOf("5", "™"),
        "q" to listOf("1"),
        "w" to listOf("2"),
        "p" to listOf("0"),
        "." to listOf(",", "?", "!", "'", "\"", "-", ":", ";", "@", "/", "(", ")"),
        "," to listOf(";", ":", "'", "\"", "?", "!"),
        "-" to listOf("_", "—", "–", "•"),
        "?" to listOf("¿", "!"),
        "!" to listOf("¡", "?")
    )

    val numberRow: List<KeySpec> = (1..9).map { it.toString() }.plus("0").map {
        KeySpec(label = it, output = it, weight = 1f)
    }

    private fun charKey(ch: String, hint: String? = null): KeySpec =
        KeySpec(
            label = ch,
            output = ch,
            type = KeyType.CHARACTER,
            weight = 1f,
            hint = hint,
            alternates = longPressMap[ch.lowercase()].orEmpty()
        )

    fun qwertyRows(showNumberRow: Boolean, enterLabel: String): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()
        if (showNumberRow) rows.add(numberRow)
        rows.add(
            listOf(
                charKey("q", if (showNumberRow) null else "1"),
                charKey("w", if (showNumberRow) null else "2"),
                charKey("e", if (showNumberRow) null else "3"),
                charKey("r", if (showNumberRow) null else "4"),
                charKey("t", if (showNumberRow) null else "5"),
                charKey("y", if (showNumberRow) null else "6"),
                charKey("u", if (showNumberRow) null else "7"),
                charKey("i", if (showNumberRow) null else "8"),
                charKey("o", if (showNumberRow) null else "9"),
                charKey("p", if (showNumberRow) null else "0")
            )
        )
        rows.add(
            listOf(
                charKey("a"), charKey("s"), charKey("d"), charKey("f"), charKey("g"),
                charKey("h"), charKey("j"), charKey("k"), charKey("l")
            )
        )
        rows.add(
            listOf(
                KeySpec("⇧", "", KeyType.SHIFT, 1.45f),
                charKey("z"), charKey("x"), charKey("c"), charKey("v"),
                charKey("b"), charKey("n"), charKey("m"),
                KeySpec("⌫", "", KeyType.BACKSPACE, 1.45f)
            )
        )
        rows.add(
            listOf(
                KeySpec("?123", "", KeyType.SYMBOLS_TOGGLE, 1.35f),
                KeySpec(",", ",", KeyType.COMMA, 0.9f, alternates = longPressMap[","].orEmpty()),
                KeySpec("☺", "", KeyType.EMOJI, 0.95f),
                KeySpec("space", " ", KeyType.SPACE, 4.1f),
                KeySpec(".", ".", KeyType.PERIOD, 0.9f, alternates = longPressMap["."].orEmpty()),
                KeySpec(enterLabel, "\n", KeyType.ENTER, 1.6f)
            )
        )
        return rows
    }

    fun symbolsPage1Rows(enterLabel: String): List<List<KeySpec>> = listOf(
        numberRow,
        listOf("@", "#", "₹", "_", "&", "-", "+", "(", ")", "/").map { charKey(it) },
        listOf(
            KeySpec("=\\<", "", KeyType.SYMBOLS_MORE, 1.45f),
            charKey("*"), charKey("\""), charKey("'"), charKey(":"),
            charKey(";"), charKey("!"), charKey("?"),
            KeySpec("⌫", "", KeyType.BACKSPACE, 1.45f)
        ),
        listOf(
            KeySpec("ABC", "", KeyType.ALPHA_TOGGLE, 1.35f),
            charKey(","),
            KeySpec("☺", "", KeyType.EMOJI, 0.95f),
            KeySpec("space", " ", KeyType.SPACE, 4.1f),
            charKey("."),
            KeySpec(enterLabel, "\n", KeyType.ENTER, 1.6f)
        )
    )

    fun symbolsPage2Rows(enterLabel: String): List<List<KeySpec>> = listOf(
        listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "Δ").map { charKey(it) },
        listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map { charKey(it) },
        listOf(
            KeySpec("?123", "", KeyType.SYMBOLS_TOGGLE, 1.45f),
            charKey("%"), charKey("©"), charKey("®"), charKey("™"),
            charKey("✓"), charKey("["), charKey("]"),
            KeySpec("⌫", "", KeyType.BACKSPACE, 1.45f)
        ),
        listOf(
            KeySpec("ABC", "", KeyType.ALPHA_TOGGLE, 1.35f),
            charKey("<"),
            KeySpec("☺", "", KeyType.EMOJI, 0.95f),
            KeySpec("space", " ", KeyType.SPACE, 4.1f),
            charKey(">"),
            KeySpec(enterLabel, "\n", KeyType.ENTER, 1.6f)
        )
    )

    fun numericRows(enterLabel: String): List<List<KeySpec>> = listOf(
        listOf(charKey("1"), charKey("2"), charKey("3"), charKey("-")),
        listOf(charKey("4"), charKey("5"), charKey("6"), KeySpec("␣", " ", KeyType.SPACE, 1f)),
        listOf(charKey("7"), charKey("8"), charKey("9"), KeySpec("⌫", "", KeyType.BACKSPACE, 1f)),
        listOf(charKey("*"), charKey("0", "+"), charKey("#"), KeySpec(enterLabel, "\n", KeyType.ENTER, 1f))
    )
}
