package com.techsupport.toolkit

import java.util.Locale

private val aliases = mapOf(
    16 to "page count page total pdf pages",
    20 to "reader open pdf document",
    21 to "compress photo shrink jpeg jpg reduce size",
    52 to "video screenshot thumbnail still png",
    71 to "password maker passphrase",
    86 to "text statistics word count",
    101 to "arithmetic math basic गणित",
    102 to "trigonometry math गणित",
    104 to "tax gst कर",
    108 to "loan payment interest ऋण",
    116 to "pretty print beautify json",
    117 to "validate syntax json",
    131 to "distance length mile kilometre kilometer",
    141 to "qrcode qr maker quick response",
    143 to "code 128 barcode maker"
)

internal val Tool.searchKeywords: String get() = aliases[id].orEmpty()

internal fun matchesSearch(tool: Tool, query: String): Boolean {
    val terms=query.lowercase(Locale.ROOT).trim().split(Regex("\\s+")).filter(String::isNotEmpty)
    val haystack="${tool.en} ${tool.hi} ${tool.category.en} ${tool.category.hi} ${tool.searchKeywords}".lowercase(Locale.ROOT)
    return terms.all(haystack::contains)
}
