package com.example.data.html

object HtmlCssParser {

    private val entityRegex = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]*);")
    private val rgbRegex = Regex("""rgba?\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})(?:\s*,\s*([0-9.]+))?\s*\)""", RegexOption.IGNORE_CASE)
    private val numberUnitRegex = Regex("""([0-9]+(?:\.[0-9]+)?)\s*(px|pt|em|rem|%)?""", RegexOption.IGNORE_CASE)

    private val namedEntities = mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to " ",
        "ensp" to " ",
        "emsp" to " ",
        "thinsp" to " ",
        "ndash" to "–",
        "mdash" to "—",
        "lsquo" to "‘",
        "rsquo" to "’",
        "sbquo" to "‚",
        "ldquo" to "“",
        "rdquo" to "”",
        "bdquo" to "„",
        "hellip" to "…",
        "copy" to "©",
        "reg" to "®",
        "trade" to "™",
        "times" to "×",
        "divide" to "÷",
        "plusmn" to "±",
        "deg" to "°",
        "frac12" to "½",
        "frac14" to "¼",
        "frac34" to "¾",
        "bull" to "•",
        "middot" to "·",
        "larr" to "←",
        "rarr" to "→",
        "uarr" to "↑",
        "darr" to "↓",
        "harr" to "↔",
        "lArr" to "⇐",
        "rArr" to "⇒",
        "sect" to "§",
        "para" to "¶",
        "dagger" to "†",
        "Dagger" to "‡",
        "euro" to "€",
        "pound" to "£",
        "yen" to "¥",
        "cent" to "¢",
        "rupee" to "₹",
        "ne" to "≠",
        "le" to "≤",
        "ge" to "≥",
        "infin" to "∞",
        "sum" to "∑",
        "radic" to "√",
        "check" to "✓",
        "cross" to "✗",
        "zwj" to "\u200D",
        "zwnj" to "\u200C"
    )

    private val namedColors = mapOf(
        "black" to 0xFF000000L,
        "white" to 0xFFFFFFFFL,
        "red" to 0xFFFF0000L,
        "green" to 0xFF008000L,
        "blue" to 0xFF0000FFL,
        "yellow" to 0xFFFFFF00L,
        "cyan" to 0xFF00FFFFL,
        "aqua" to 0xFF00FFFFL,
        "magenta" to 0xFFFF00FFL,
        "fuchsia" to 0xFFFF00FFL,
        "gray" to 0xFF808080L,
        "grey" to 0xFF808080L,
        "darkgray" to 0xFFA9A9A9L,
        "darkgrey" to 0xFFA9A9A9L,
        "lightgray" to 0xFFD3D3D3L,
        "lightgrey" to 0xFFD3D3D3L,
        "silver" to 0xFFC0C0C0L,
        "maroon" to 0xFF800000L,
        "darkred" to 0xFF8B0000L,
        "crimson" to 0xFFDC143CL,
        "firebrick" to 0xFFB22222L,
        "coral" to 0xFFFF7F50L,
        "tomato" to 0xFFFF6347L,
        "orangered" to 0xFFFF4500L,
        "orange" to 0xFFFFA500L,
        "darkorange" to 0xFFFF8C00L,
        "gold" to 0xFFFFD700L,
        "khaki" to 0xFFF0E68CL,
        "lightyellow" to 0xFFFFFFE0L,
        "lemonchiffon" to 0xFFFFFACDL,
        "olive" to 0xFF808000L,
        "lime" to 0xFF00FF00L,
        "limegreen" to 0xFF32CD32L,
        "darkgreen" to 0xFF006400L,
        "forestgreen" to 0xFF228B22L,
        "seagreen" to 0xFF2E8B57L,
        "mediumseagreen" to 0xFF3CB371L,
        "lightgreen" to 0xFF90EE90L,
        "palegreen" to 0xFF98FB98L,
        "teal" to 0xFF008080L,
        "darkcyan" to 0xFF008B8BL,
        "turquoise" to 0xFF40E0D0L,
        "lightcyan" to 0xFFE0FFFFL,
        "skyblue" to 0xFF87CEEBL,
        "lightskyblue" to 0xFF87CEFAL,
        "deepskyblue" to 0xFF00BFFFL,
        "dodgerblue" to 0xFF1E90FFL,
        "cornflowerblue" to 0xFF6495EDL,
        "royalblue" to 0xFF4169E1L,
        "mediumblue" to 0xFF0000CDL,
        "darkblue" to 0xFF00008BL,
        "navy" to 0xFF000080L,
        "midnightblue" to 0xFF191970L,
        "steelblue" to 0xFF4682B4L,
        "lightblue" to 0xFFADD8E6L,
        "aliceblue" to 0xFFF0F8FFL,
        "indigo" to 0xFF4B0082L,
        "purple" to 0xFF800080L,
        "darkmagenta" to 0xFF8B008BL,
        "darkviolet" to 0xFF9400D3L,
        "blueviolet" to 0xFF8A2BE2L,
        "mediumpurple" to 0xFF9370DBL,
        "plum" to 0xFFDDA0DDL,
        "violet" to 0xFFEE82EEL,
        "lavender" to 0xFFE6E6FAL,
        "pink" to 0xFFFFC0CBL,
        "lightpink" to 0xFFFFB6C1L,
        "hotpink" to 0xFFFF69B4L,
        "deeppink" to 0xFFFF1493L,
        "brown" to 0xFFA52A2AL,
        "saddlebrown" to 0xFF8B4513L,
        "sienna" to 0xFFA0522DL,
        "chocolate" to 0xFFD2691EL,
        "peru" to 0xFFCD853FL,
        "tan" to 0xFFD2B48CL,
        "beige" to 0xFFF5F5DCL,
        "wheat" to 0xFFF5DEB3L,
        "whitesmoke" to 0xFFF5F5F5L,
        "gainsboro" to 0xFFDCDCDCL,
        "ivory" to 0xFFFFFFF0L,
        "mistyrose" to 0xFFFFE4E1L,
        "salmon" to 0xFFFA8072L,
        "darksalmon" to 0xFFE9967AL,
        "lightcoral" to 0xFFF08080L,
        "indianred" to 0xFFCD5C5CL,
        "slategray" to 0xFF708090L,
        "slategrey" to 0xFF708090L,
        "darkslategray" to 0xFF2F4F4FL,
        "darkslategrey" to 0xFF2F4F4FL,
        "dimgray" to 0xFF696969L,
        "dimgrey" to 0xFF696969L
    )

    fun decodeEntities(input: String): String {
        if (!input.contains('&')) return input
        return entityRegex.replace(input) { match ->
            val entity = match.groupValues[1]
            when {
                entity.startsWith("#x", ignoreCase = true) -> {
                    val code = entity.substring(2).toIntOrNull(16)
                    if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
                }
                entity.startsWith("#") -> {
                    val code = entity.substring(1).toIntOrNull()
                    if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
                }
                else -> namedEntities[entity] ?: namedEntities[entity.lowercase()] ?: match.value
            }
        }
    }

    fun parseInlineCss(styleAttr: String?): Map<String, String> {
        if (styleAttr.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        val parts = styleAttr.split(';')
        for (part in parts) {
            val colon = part.indexOf(':')
            if (colon <= 0) continue
            val key = part.substring(0, colon).trim().lowercase()
            val value = part.substring(colon + 1)
                .replace("!important", "", ignoreCase = true)
                .trim()
            if (key.isNotEmpty() && value.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    fun parseTextAlign(css: Map<String, String>, alignAttr: String?): HtmlTextAlign? {
        val raw = (css["text-align"] ?: alignAttr)?.trim()?.lowercase() ?: return null
        return when (raw) {
            "left", "start" -> HtmlTextAlign.START
            "center", "middle" -> HtmlTextAlign.CENTER
            "right", "end" -> HtmlTextAlign.END
            "justify" -> HtmlTextAlign.JUSTIFY
            else -> null
        }
    }

    fun parseVerticalAlign(css: Map<String, String>, vAlignAttr: String?): HtmlVerticalAlign? {
        val raw = (css["vertical-align"] ?: vAlignAttr)?.trim()?.lowercase() ?: return null
        return when (raw) {
            "top", "text-top" -> HtmlVerticalAlign.TOP
            "middle", "center" -> HtmlVerticalAlign.MIDDLE
            "bottom", "text-bottom", "baseline" -> HtmlVerticalAlign.BOTTOM
            else -> null
        }
    }

    fun parseColor(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().lowercase()
        if (cleaned == "transparent" || cleaned == "inherit" || cleaned == "initial" || cleaned == "none") {
            return null
        }
        if (cleaned.startsWith("#")) {
            val hex = cleaned.substring(1)
            return when (hex.length) {
                3 -> {
                    val r = hex[0].toString().repeat(2)
                    val g = hex[1].toString().repeat(2)
                    val b = hex[2].toString().repeat(2)
                    "FF$r$g$b".toLongOrNull(16)
                }
                4 -> {
                    val r = hex[0].toString().repeat(2)
                    val g = hex[1].toString().repeat(2)
                    val b = hex[2].toString().repeat(2)
                    val a = hex[3].toString().repeat(2)
                    "$a$r$g$b".toLongOrNull(16)
                }
                6 -> "FF$hex".toLongOrNull(16)
                8 -> {
                    // CSS 8-digit hex is #RRGGBBAA
                    val rrggbb = hex.substring(0, 6)
                    val aa = hex.substring(6, 8)
                    "$aa$rrggbb".toLongOrNull(16)
                }
                else -> null
            }
        }
        val rgbMatch = rgbRegex.matchEntire(cleaned)
        if (rgbMatch != null) {
            val r = rgbMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val g = rgbMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val b = rgbMatch.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val aStr = rgbMatch.groupValues[4]
            val a = if (aStr.isBlank()) {
                255
            } else {
                (aStr.toFloatOrNull()?.coerceIn(0f, 1f)?.times(255f)?.toInt()) ?: 255
            }
            if (a <= 5) return null
            return ((a.toLong() and 0xFFL) shl 24) or
                ((r.toLong() and 0xFFL) shl 16) or
                ((g.toLong() and 0xFFL) shl 8) or
                (b.toLong() and 0xFFL)
        }
        return namedColors[cleaned]
    }

    fun applyCssToInlineStyle(
        base: InlineStyle,
        css: Map<String, String>,
        attrs: Map<String, String> = emptyMap()
    ): InlineStyle {
        var style = base

        css["font-weight"]?.lowercase()?.let { weight ->
            style = when {
                weight == "bold" || weight == "bolder" -> style.copy(isBold = true)
                weight == "normal" || weight == "lighter" -> style.copy(isBold = false)
                weight.toIntOrNull() != null -> style.copy(isBold = weight.toInt() >= 600)
                else -> style
            }
        }

        css["font-style"]?.lowercase()?.let { fontStyle ->
            style = when (fontStyle) {
                "italic", "oblique" -> style.copy(isItalic = true)
                "normal" -> style.copy(isItalic = false)
                else -> style
            }
        }

        val decoration = (css["text-decoration"] ?: css["text-decoration-line"])?.lowercase()
        if (decoration != null) {
            when {
                decoration == "none" -> style = style.copy(isUnderline = false, isStrikethrough = false)
                else -> {
                    if (decoration.contains("underline")) style = style.copy(isUnderline = true)
                    if (decoration.contains("line-through")) style = style.copy(isStrikethrough = true)
                }
            }
        }

        val fontFamily = (css["font-family"] ?: attrs["face"])?.lowercase()
        if (fontFamily != null && (fontFamily.contains("mono") || fontFamily.contains("courier") || fontFamily.contains("consolas"))) {
            style = style.copy(isMonospace = true)
        }

        css["vertical-align"]?.lowercase()?.let { vAlign ->
            when (vAlign) {
                "sub" -> style = style.copy(isSubscript = true, isSuperscript = false)
                "super" -> style = style.copy(isSuperscript = true, isSubscript = false)
            }
        }

        val colorRaw = css["color"] ?: attrs["color"]
        parseColor(colorRaw)?.let { parsed ->
            style = style.copy(colorArgb = parsed)
        }

        val bgRaw = css["background-color"] ?: css["background"]?.takeIf { !it.contains("url(", ignoreCase = true) }
        parseColor(bgRaw)?.let { parsed ->
            // Ignore plain white/transparent background spans so dark theme cards stay clean
            val rgb = parsed and 0x00FFFFFFL
            val isPureWhite = rgb == 0x00FFFFFFL
            if (!isPureWhite) {
                style = style.copy(backgroundColorArgb = parsed)
            }
        }

        val fontSizeScale = parseFontSizeScale(css["font-size"], attrs["size"])
        if (fontSizeScale != null) {
            style = style.copy(fontSizeScale = fontSizeScale)
        }

        return style
    }

    private fun parseFontSizeScale(cssSize: String?, htmlSizeAttr: String?): Float? {
        if (!cssSize.isNullOrBlank()) {
            val lower = cssSize.trim().lowercase()
            when (lower) {
                "xx-small" -> return 0.72f
                "x-small" -> return 0.80f
                "small", "smaller" -> return 0.88f
                "medium" -> return 1.0f
                "large", "larger" -> return 1.15f
                "x-large" -> return 1.32f
                "xx-large" -> return 1.50f
            }
            val match = numberUnitRegex.find(lower)
            if (match != null) {
                val value = match.groupValues[1].toFloatOrNull() ?: return null
                val unit = match.groupValues[2].lowercase()
                val scale = when (unit) {
                    "em", "rem" -> value
                    "%" -> value / 100f
                    "pt" -> value / 12f
                    "px", "" -> value / 16f
                    else -> return null
                }
                return scale.coerceIn(0.70f, 1.85f)
            }
        }
        if (!htmlSizeAttr.isNullOrBlank()) {
            return when (htmlSizeAttr.trim()) {
                "1" -> 0.78f
                "2" -> 0.88f
                "3" -> 1.0f
                "4" -> 1.15f
                "5" -> 1.32f
                "6" -> 1.50f
                "7" -> 1.70f
                else -> null
            }
        }
        return null
    }

    fun relativeLuminance(argb: Long): Float {
        val r = ((argb shr 16) and 0xFFL) / 255f
        val g = ((argb shr 8) and 0xFFL) / 255f
        val b = (argb and 0xFFL) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }
}
