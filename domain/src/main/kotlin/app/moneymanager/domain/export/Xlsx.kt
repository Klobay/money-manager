package app.moneymanager.domain.export

import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class XStyle(val font: Int, val fill: Int, val numFmt: Int, val align: String?, val bandable: Boolean) {
    TEXT(0, 0, 0, null, true),
    DATE(0, 0, 164, "left", true),
    TIME(0, 0, 166, "left", true),
    MONEY(0, 0, 165, "right", true),
    INT(0, 0, 1, "right", true),
    HEADER(1, 2, 0, "center", false),
    TITLE(2, 0, 0, null, false),
    SUBTITLE(4, 0, 0, null, false),
    LABEL(3, 0, 0, null, false),
    MONEY_BOLD(3, 0, 165, "right", false)
}

class XCell(val value: Any?, val style: XStyle = XStyle.TEXT, val banded: Boolean = false)

class XSheet(name: String) {
    val name: String = name.replace(Regex("[\\[\\]:*?/\\\\]"), " ").take(31).trim().ifEmpty { "Sheet" }
    internal val rows = ArrayList<List<XCell?>>()
    var columnWidths: List<Double> = emptyList()
    var freezeRows = 0
    var filterHeaderRow: Int? = null

    fun add(vararg cells: XCell?): Int {
        rows += cells.toList()
        return rows.size
    }

    fun blank() {
        rows += emptyList<XCell?>()
    }
}

class XlsxWorkbook {
    val sheets = ArrayList<XSheet>()

    fun sheet(name: String): XSheet {
        val base = XSheet(name)
        var candidate = base.name
        var n = 2
        while (sheets.any { it.name.equals(candidate, ignoreCase = true) }) {
            candidate = base.name.take(28) + " " + n++
        }
        return XSheet(candidate).also { sheets += it }
    }

    fun write(out: OutputStream) {
        require(sheets.isNotEmpty()) { "Workbook needs at least one sheet" }
        ZipOutputStream(out).use { zip ->
            fun put(path: String, body: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(body.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put("[Content_Types].xml", contentTypes())
            put("_rels/.rels", rootRels())
            put("xl/workbook.xml", workbookXml())
            put("xl/_rels/workbook.xml.rels", workbookRels())
            put("xl/styles.xml", stylesXml())
            sheets.forEachIndexed { i, s -> put("xl/worksheets/sheet${i + 1}.xml", sheetXml(s)) }
        }
    }

    private fun contentTypes(): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        sheets.indices.forEach {
            append("""<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun rootRels() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    private fun workbookXml(): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        sheets.forEachIndexed { i, s -> append("""<sheet name="${esc(s.name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""") }
        append("</sheets></workbook>")
    }

    private fun workbookRels(): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        sheets.indices.forEach {
            append("""<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""")
        }
        append("""<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun stylesXml(): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<numFmts count="3"><numFmt numFmtId="164" formatCode="yyyy\-mm\-dd"/><numFmt numFmtId="165" formatCode="#,##0.00"/><numFmt numFmtId="166" formatCode="hh:mm"/></numFmts>""")
        append("""<fonts count="5">""")
        append("""<font><sz val="11"/><name val="Calibri"/></font>""")
        append("""<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""")
        append("""<font><b/><sz val="16"/><name val="Calibri"/></font>""")
        append("""<font><b/><sz val="11"/><name val="Calibri"/></font>""")
        append("""<font><i/><sz val="10"/><color rgb="FF64748B"/><name val="Calibri"/></font>""")
        append("</fonts>")
        append("""<fills count="4"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""")
        append("""<fill><patternFill patternType="solid"><fgColor rgb="FF0F766E"/><bgColor indexed="64"/></patternFill></fill>""")
        append("""<fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/><bgColor indexed="64"/></patternFill></fill></fills>""")
        append("""<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""")
        append("""<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""")
        append("""<cellXfs count="${XStyle.entries.size * 2}">""")
        for (s in XStyle.entries) for (banded in listOf(false, true)) {
            val fill = if (banded && s.bandable) 3 else s.fill
            append("""<xf numFmtId="${s.numFmt}" fontId="${s.font}" fillId="$fill" borderId="0" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyAlignment="1"><alignment""")
            if (s.align != null) append(""" horizontal="${s.align}"""")
            append(""" vertical="center"/></xf>""")
        }
        append("""</cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>""")
    }

    private fun sheetXml(s: XSheet): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (s.freezeRows > 0) {
            append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="${s.freezeRows}" topLeftCell="A${s.freezeRows + 1}" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        }
        if (s.columnWidths.isNotEmpty()) {
            append("<cols>")
            s.columnWidths.forEachIndexed { i, w -> append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""") }
            append("</cols>")
        }
        append("<sheetData>")
        s.rows.forEachIndexed { r, cells ->
            append("""<row r="${r + 1}">""")
            cells.forEachIndexed { c, cell -> if (cell != null) append(cellXml(colName(c) + (r + 1), cell)) }
            append("</row>")
        }
        append("</sheetData>")
        val h = s.filterHeaderRow
        if (h != null && s.rows.size > h) {
            val cols = s.rows[h - 1].size
            append("""<autoFilter ref="A$h:${colName(cols - 1)}${s.rows.size}"/>""")
        }
        append("</worksheet>")
    }

    private fun cellXml(ref: String, cell: XCell): String {
        val style = cell.style.ordinal * 2 + if (cell.banded) 1 else 0
        return when (val v = cell.value) {
            null -> ""
            is String -> """<c r="$ref" s="$style" t="inlineStr"><is><t xml:space="preserve">${esc(v)}</t></is></c>"""
            is BigDecimal -> """<c r="$ref" s="$style"><v>${v.toPlainString()}</v></c>"""
            is Int -> """<c r="$ref" s="$style"><v>$v</v></c>"""
            is Long -> """<c r="$ref" s="$style"><v>$v</v></c>"""
            is LocalDate -> """<c r="$ref" s="$style"><v>${ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), v)}</v></c>"""
            is LocalTime -> {
                val frac = BigDecimal(v.toSecondOfDay()).divide(BigDecimal(86400), 10, RoundingMode.HALF_UP)
                """<c r="$ref" s="$style"><v>${frac.toPlainString()}</v></c>"""
            }
            else -> """<c r="$ref" s="$style" t="inlineStr"><is><t>${esc(v.toString())}</t></is></c>"""
        }
    }

    private fun colName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        do {
            sb.insert(0, ('A' + n % 26))
            n = n / 26 - 1
        } while (n >= 0)
        return sb.toString()
    }

    private fun esc(s: String): String = buildString {
        for (ch in s) when {
            ch == '&' -> append("&amp;")
            ch == '<' -> append("&lt;")
            ch == '>' -> append("&gt;")
            ch == '"' -> append("&quot;")
            ch.code < 32 && ch != '\n' && ch != '\t' && ch != '\r' -> Unit
            else -> append(ch)
        }
    }
}
