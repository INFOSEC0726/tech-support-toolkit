package com.techsupport.toolkit

import java.security.SecureRandom

internal val csvViewer = Tool(99,"CSV Viewer","सीएसवी व्यूअर",Category.Text,listOf(Field("CSV text","सीएसवी पाठ"))) {
    parseCsv(it.single()).mapIndexed { index, row ->
        val cells = row.mapIndexed { column, value ->
            "${column+1}. ${value.replace("\r","\\r").replace("\n","\\n")}"
        }.joinToString("   ")
        "Row ${index+1} · $cells"
    }.joinToString("\n")
}

internal fun parseCsv(text: String): List<List<String>> {
    require(text.isNotEmpty()) { "Enter a CSV document." }
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var inside = false
    var closed = false
    var index = 0
    fun endField() {
        row.add(field.toString())
        field.clear()
        closed = false
    }
    fun endRow() {
        endField()
        rows.add(row)
        row = mutableListOf()
    }
    while (index < text.length) {
        val c = text[index++]
        if (inside) {
            if (c != '"') field.append(c)
            else if (text.getOrNull(index) == '"') { field.append('"');index++ }
            else { inside = false;closed = true }
            continue
        }
        when (c) {
            '"' -> { require(field.isEmpty() && !closed) { "Unexpected quote." }; inside = true }
            ',' -> endField()
            '\r','\n' -> {
                if (c == '\r' && text.getOrNull(index) == '\n') index++
                endRow()
            }
            else -> { require(!closed) { "Expected a separator after a quoted value." };field.append(c) }
        }
    }
    require(!inside) { "CSV contains an unclosed quoted value." }
    if (row.isNotEmpty() || field.isNotEmpty() || closed || text.last() == ',') endRow()
    return rows
}

private val pickerRandom = SecureRandom()
internal fun pickName(value:String):String {
    val names = value.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    require(names.isNotEmpty()) { "Enter at least one name." }
    return names[pickerRandom.nextInt(names.size)]
}
