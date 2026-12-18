package com.mdfcut.app

/**
 * RFC-4180-style CSV reader/writer for offline parts and stock tables.
 * Supports quoted commas, doubled quotes, CRLF and line breaks inside quoted cells.
 */
internal object CsvExchange {
    fun encode(rows: List<List<String>>): String =
        rows.joinToString("\r\n") { row -> row.joinToString(",") { escape(it) } } + "\r\n"

    private fun escape(value: String): String {
        if (value.none { it == ',' || it == '"' || it == '\n' || it == '\r' }) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    fun decode(source: String): List<List<String>> {
        val input = source.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var afterQuote = false
        var i = 0

        fun finishCell() {
            row += cell.toString()
            cell.setLength(0)
            afterQuote = false
        }

        fun finishRow() {
            finishCell()
            if (row.any { it.isNotBlank() }) rows += row.toList()
            row.clear()
        }

        while (i < input.length) {
            val ch = input[i]
            if (quoted) {
                when {
                    ch == '"' && i + 1 < input.length && input[i + 1] == '"' -> {
                        cell.append('"')
                        i++
                    }
                    ch == '"' -> {
                        quoted = false
                        afterQuote = true
                    }
                    else -> cell.append(ch)
                }
            } else if (afterQuote) {
                when (ch) {
                    ',' -> finishCell()
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') i++
                        finishRow()
                    }
                    '\n' -> finishRow()
                    ' ', '\t' -> Unit
                    else -> throw IllegalArgumentException("پس از کوتیشن بسته‌شده، نویسه نامعتبر در فایل CSV پیدا شد.")
                }
            } else {
                when (ch) {
                    '"' -> {
                        if (cell.isEmpty()) quoted = true
                        else throw IllegalArgumentException("کوتیشن در وسط مقدار بدون کوتیشن در فایل CSV مجاز نیست.")
                    }
                    ',' -> finishCell()
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') i++
                        finishRow()
                    }
                    '\n' -> finishRow()
                    else -> cell.append(ch)
                }
            }
            i++
        }

        if (quoted) throw IllegalArgumentException("فایل CSV دارای کوتیشن بسته‌نشده است.")
        if (cell.isNotEmpty() || row.isNotEmpty() || afterQuote) finishRow()
        return rows
    }
}
