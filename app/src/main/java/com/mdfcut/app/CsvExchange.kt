package com.mdfcut.app

/**
 * Small RFC-4180-style CSV reader/writer for the offline parts and stock tables.
 * It supports quoted commas, doubled quotes and line breaks inside quoted cells.
 */
internal object CsvExchange {
    fun encode(rows: List<List<String>>): String =
        rows.joinToString("\r\n") { row -> row.joinToString(",") { escape(it) } } + "\r\n"

    private fun escape(value: String): String {
        if (value.none { it == ',' || it == '"' || it == '\\n' || it == '\\r' }) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    fun decode(source: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0

        while (i < source.length) {
            val ch = source[i]
            if (quoted) {
                when {
                    ch == '"' && i + 1 < source.length && source[i + 1] == '"' -> {
                        cell.append('"')
                        i++
                    }
                    ch == '"' -> quoted = false
                    else -> cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> {
                        if (cell.isEmpty()) quoted = true else cell.append(ch)
                    }
                    ',' -> {
                        row += cell.toString()
                        cell.setLength(0)
                    }
                    '\\n' -> {
                        row += cell.toString().trimEnd('\\r')
                        cell.setLength(0)
                        if (row.any { it.isNotBlank() }) rows += row.toList()
                        row.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }

        if (quoted) throw IllegalArgumentException("فایل CSV دارای کوتیشن بسته‌نشده است.")
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row += cell.toString().trimEnd('\\r')
            if (row.any { it.isNotBlank() }) rows += row.toList()
        }
        return rows
    }
}
