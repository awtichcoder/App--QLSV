package com.deliveryapp.project_qlsv_v2.data

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

object XlsxReader {
    fun read(input: InputStream): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheet = entries.entries.firstOrNull {
            it.key.matches(Regex("xl/worksheets/sheet\\d+\\.xml"))
        }?.value ?: error("Không tìm thấy worksheet trong tệp Excel")
        return parseSheet(sheet, sharedStrings)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val nodes = document(bytes).getElementsByTagName("si")
        return (0 until nodes.length).map { nodes.item(it).textContent.orEmpty() }
    }

    private fun parseSheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rowNodes = document(bytes).getElementsByTagName("row")
        return (0 until rowNodes.length).mapNotNull { rowIndex ->
            val cells = rowNodes.item(rowIndex).childNodes
            val values = mutableMapOf<Int, String>()
            for (cellIndex in 0 until cells.length) {
                val cell = cells.item(cellIndex)
                if (cell.nodeName != "c") continue
                val column = columnIndex(cell.attributes?.getNamedItem("r")?.nodeValue.orEmpty())
                val type = cell.attributes?.getNamedItem("t")?.nodeValue.orEmpty()
                val raw = cell.textContent.orEmpty()
                values[column] = if (type == "s") {
                    sharedStrings.getOrNull(raw.toIntOrNull() ?: -1).orEmpty()
                } else {
                    raw
                }
            }
            val max = values.keys.maxOrNull() ?: return@mapNotNull null
            (0..max).map { values[it].orEmpty() }.takeIf { row -> row.any(String::isNotBlank) }
        }
    }

    private fun document(bytes: ByteArray) = DocumentBuilderFactory.newInstance()
        .newDocumentBuilder()
        .parse(ByteArrayInputStream(bytes))

    private fun columnIndex(reference: String): Int {
        val letters = reference.takeWhile { it.isLetter() }.uppercase()
        if (letters.isBlank()) return 0
        return letters.fold(0) { result, char -> result * 26 + (char - 'A' + 1) } - 1
    }
}
