package app.pfm.finance.presentation.reports.export

internal sealed interface XlsxCell {
    val styleIndex: Int

    data class Text(
        val value: String,
        override val styleIndex: Int = STYLE_DEFAULT,
    ) : XlsxCell

    data class Number(
        val value: String,
        override val styleIndex: Int = STYLE_DEFAULT,
    ) : XlsxCell

    companion object {
        const val STYLE_DEFAULT = 0
        const val STYLE_BOLD = 1
    }
}

internal object XlsxXmlParts {
    private const val MAX_SHEET_NAME_LENGTH = 31
    private val INVALID_SHEET_CHARS = Regex("[\\\\/?*\\[\\]:]")

    fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml"
            ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/styles.xml"
            ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml"
            ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/worksheets/sheet2.xml"
            ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
        </Types>
    """.trimIndent()

    fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1"
            Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument"
            Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    fun workbookXml(summarySheetName: String, movementsSheetName: String): String {
        val sheet1 = sanitizeSheetName(summarySheetName, fallback = "Summary")
        val rawSheet2 = sanitizeSheetName(movementsSheetName, fallback = "Movements")
        val sheet2 = if (rawSheet2.equals(sheet1, ignoreCase = true)) "Movements" else rawSheet2
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
                <sheet name="${escapeXml(sheet1)}" sheetId="1" r:id="rId1"/>
                <sheet name="${escapeXml(sheet2)}" sheetId="2" r:id="rId2"/>
              </sheets>
            </workbook>
        """.trimIndent()
    }

    fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1"
            Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet"
            Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2"
            Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet"
            Target="worksheets/sheet2.xml"/>
          <Relationship Id="rId3"
            Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles"
            Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="2">
            <font><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><name val="Calibri"/></font>
          </fonts>
          <fills count="2">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
          </fills>
          <borders count="1">
            <border><left/><right/><top/><bottom/><diagonal/></border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="2">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
          </cellXfs>
        </styleSheet>
    """.trimIndent()

    fun buildWorksheetXml(rows: List<List<XlsxCell>>): String {
        val builder = StringBuilder()
        builder.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        builder.append('\n')
        builder.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        builder.append("<sheetData>")
        rows.forEachIndexed { rowIndex, cells ->
            val rowNumber = rowIndex + 1
            if (cells.isEmpty()) {
                builder.append("""<row r="$rowNumber"/>""")
            } else {
                builder.append("""<row r="$rowNumber">""")
                cells.forEachIndexed { colIndex, cell ->
                    val ref = "${columnLetter(colIndex)}$rowNumber"
                    appendCellXml(builder, ref, cell)
                }
                builder.append("</row>")
            }
        }
        builder.append("</sheetData></worksheet>")
        return builder.toString()
    }

    private fun appendCellXml(builder: StringBuilder, ref: String, cell: XlsxCell) {
        val styleAttr = if (cell.styleIndex > 0) """ s="${cell.styleIndex}"""" else ""
        when (cell) {
            is XlsxCell.Text -> {
                builder.append("""<c r="$ref"$styleAttr t="inlineStr"><is><t>""")
                builder.append(escapeXml(cell.value))
                builder.append("</t></is></c>")
            }
            is XlsxCell.Number -> {
                builder.append("""<c r="$ref"$styleAttr t="n"><v>""")
                builder.append(cell.value)
                builder.append("</v></c>")
            }
        }
    }

    internal fun escapeXml(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun sanitizeSheetName(raw: String, fallback: String): String {
        val cleaned = raw.replace(INVALID_SHEET_CHARS, " ").trim().take(MAX_SHEET_NAME_LENGTH)
        return cleaned.ifBlank { fallback }
    }

    private fun columnLetter(index: Int): String {
        var current = index
        val chars = StringBuilder()
        while (current >= 0) {
            chars.append(('A'.code + (current % ALPHABET_SIZE)).toChar())
            current = (current / ALPHABET_SIZE) - 1
        }
        return chars.reverse().toString()
    }

    private const val ALPHABET_SIZE = 26
}
