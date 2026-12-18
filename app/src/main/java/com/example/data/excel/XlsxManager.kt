package com.example.data.excel

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.data.model.Eleve
import com.example.data.model.Matiere
import com.example.data.model.MatiereClasse
import com.example.domain.GradeCalculator
import com.example.domain.StudentSemesterResult
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class XlsxSheet(
    val name: String,
    val rows: List<Map<Int, String>> // index de colonne (0-based) -> texte
)

data class StudentImportRow(
    val rowNumber: Int,
    val nom: String,
    val prenom: String,
    val sexe: String,
    val dateNaissance: String,
    val lieuNaissance: String,
    val error: String? = null
)

data class GradeSheetImportPreview(
    val sheetName: String,
    val matchedMc: MatiereClasse?,
    val matchedMatiere: Matiere?,
    val switchesToMiMode: Boolean,
    val blockedReason: String?,
    val parsedRows: List<GradeImportRow>
)

data class GradeImportRow(
    val rowNumber: Int,
    val eleveId: Long?,
    val nom: String,
    val prenom: String,
    val iNotes: Map<String, String>, // I1..I4
    val mi: String,
    val d1: String,
    val d2: String,
    val c: String,
    val warning: String? = null
)

/**
 * Lecteur et générateur OOXML (.xlsx) pur Kotlin sans dépendance lourde (Apache POI).
 * 100% hors ligne, compatible API 24+.
 */
object XlsxManager {

    fun readWorkbook(context: Context, uri: Uri): List<XlsxSheet> {
        val entries = mutableMapOf<String, ByteArray>()
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val bos = ByteArrayOutputStream()
                        zis.copyTo(bos)
                        entries[entry.name.trimStart('/')] = bos.toByteArray()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: error("Impossible d'ouvrir le fichier Excel.")

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) }.orEmpty()
        val sheetPaths = parseWorkbookSheets(
            entries["xl/workbook.xml"],
            entries["xl/_rels/workbook.xml.rels"]
        )

        return sheetPaths.mapNotNull { (name, path) ->
            val xml = entries[path] ?: entries["xl/$path"] ?: return@mapNotNull null
            XlsxSheet(name = name, rows = parseSheetRows(xml, sharedStrings))
        }
    }

    fun parseStudentsFromSheet(
        sheet: XlsxSheet,
        existingEleves: List<Eleve>
    ): List<StudentImportRow> {
        val rows = sheet.rows
        if (rows.isEmpty()) return emptyList()

        // Détection des colonnes dans les 20 premières lignes
        var headerRowIdx = -1
        var colNom = -1
        var colPrenom = -1
        var colSexe = -1
        var colDate = -1
        var colLieu = -1

        val searchLimit = minOf(20, rows.size)
        for (i in 0 until searchLimit) {
            val row = rows[i]
            var foundNom = -1
            var foundPrenom = -1
            var foundSexe = -1
            var foundDate = -1
            var foundLieu = -1
            row.forEach { (col, text) ->
                val norm = GradeCalculator.normalizeText(text)
                when {
                    foundNom == -1 && (norm == "nom" || norm == "noms" || norm == "nom de famille") -> foundNom = col
                    foundPrenom == -1 && (norm.startsWith("prenom") || norm == "prenoms") -> foundPrenom = col
                    foundSexe == -1 && (norm == "sexe" || norm == "genre" || norm == "m/f") -> foundSexe = col
                    foundDate == -1 && norm.contains("date") && norm.contains("naiss") -> foundDate = col
                    foundLieu == -1 && norm.contains("lieu") && norm.contains("naiss") -> foundLieu = col
                }
            }
            if (foundNom != -1 && (foundPrenom != -1 || foundSexe != -1)) {
                headerRowIdx = i
                colNom = foundNom
                colPrenom = foundPrenom
                colSexe = foundSexe
                colDate = foundDate
                colLieu = foundLieu
                break
            }
        }

        // Fallback colonnes B (1), C (2), D (3) si pas d'en-tête explicite
        if (headerRowIdx == -1) {
            colNom = 1
            colPrenom = 2
            colSexe = 3
            headerRowIdx = 0
        }

        val existingKeys = existingEleves.map {
            "${GradeCalculator.normalizeText(it.nom)}|${GradeCalculator.normalizeText(it.prenom)}"
        }.toSet()

        val result = mutableListOf<StudentImportRow>()
        for (i in (headerRowIdx + 1) until rows.size) {
            val r = rows[i]
            val nom = r[colNom]?.trim().orEmpty()
            val prenom = if (colPrenom >= 0) r[colPrenom]?.trim().orEmpty() else ""
            val sexeRaw = if (colSexe >= 0) r[colSexe]?.trim().orEmpty().uppercase() else ""
            val dateN = if (colDate >= 0) r[colDate]?.trim().orEmpty() else ""
            val lieuN = if (colLieu >= 0) r[colLieu]?.trim().orEmpty() else ""
            if (nom.isBlank() && prenom.isBlank() && sexeRaw.isBlank()) continue

            val sexeNorm = when (sexeRaw) {
                "M", "MASCULIN", "G", "GARCON", "GARÇON", "H" -> "M"
                "F", "FEMININ", "FÉMININ", "FILLE" -> "F"
                else -> sexeRaw
            }
            result.add(
                StudentImportRow(
                    rowNumber = i + 1,
                    nom = nom,
                    prenom = prenom,
                    sexe = sexeNorm,
                    dateNaissance = dateN,
                    lieuNaissance = lieuN
                )
            )
        }
        return validateStudentImportRows(result, existingKeys)
    }

    fun validateStudentImportRows(
        rows: List<StudentImportRow>,
        existingKeys: Set<String>
    ): List<StudentImportRow> {
        val seen = mutableMapOf<String, Int>()
        rows.forEach { r ->
            val key = "${GradeCalculator.normalizeText(r.nom)}|${GradeCalculator.normalizeText(r.prenom)}"
            if (r.nom.isNotBlank() && r.prenom.isNotBlank()) {
                seen[key] = (seen[key] ?: 0) + 1
            }
        }
        return rows.map { r ->
            val key = "${GradeCalculator.normalizeText(r.nom)}|${GradeCalculator.normalizeText(r.prenom)}"
            val err = when {
                r.nom.isBlank() -> "Nom manquant"
                r.prenom.isBlank() -> "Prénom manquant"
                r.sexe != "M" && r.sexe != "F" -> "Sexe invalide (M/F attendu)"
                key in existingKeys -> "Déjà présent dans la classe"
                (seen[key] ?: 0) > 1 -> "Doublon dans le fichier"
                else -> null
            }
            r.copy(error = err)
        }
    }

    fun parseGradeWorkbook(
        sheets: List<XlsxSheet>,
        matieresClasses: List<MatiereClasse>,
        matieresById: Map<Long, Matiere>,
        eleves: List<Eleve>,
        existingI1CountsByMcId: Map<Long, Int>
    ): List<GradeSheetImportPreview> {
        val eleveByKey = eleves.associateBy {
            "${GradeCalculator.normalizeText(it.nom)}|${GradeCalculator.normalizeText(it.prenom)}"
        }
        return sheets.map { sheet ->
            val normSheet = GradeCalculator.normalizeText(sheet.name)
            val matched = matieresClasses.firstOrNull { mc ->
                val mat = matieresById[mc.matiereId] ?: return@firstOrNull false
                val nm = GradeCalculator.normalizeText(mat.nom)
                nm == normSheet || nm.startsWith(normSheet) || normSheet.startsWith(nm)
            }
            val matchedMat = matched?.let { matieresById[it.matiereId] }

            if (matched == null || matchedMat == null) {
                return@map GradeSheetImportPreview(
                    sheetName = sheet.name,
                    matchedMc = null,
                    matchedMatiere = null,
                    switchesToMiMode = false,
                    blockedReason = "Aucune matière correspondante trouvée",
                    parsedRows = emptyList()
                )
            }

            // Recherche d'en-têtes dans les 15 premières lignes
            var headerIdx = -1
            var colNom = -1
            var colPrenom = -1
            var colMi = -1
            var colD1 = -1
            var colD2 = -1
            var colC = -1
            val iCols = mutableMapOf<String, Int>()

            val limit = minOf(15, sheet.rows.size)
            for (rIdx in 0 until limit) {
                val r = sheet.rows[rIdx]
                var fn = -1; var fp = -1; var fmi = -1; var fd1 = -1; var fd2 = -1; var fc = -1
                val fi = mutableMapOf<String, Int>()
                r.forEach { (col, text) ->
                    val n = GradeCalculator.normalizeText(text)
                    when {
                        n == "nom" || n == "noms" -> fn = col
                        n.startsWith("prenom") -> fp = col
                        n == "mi" || n.contains("moy. interro") || n.contains("moy interro") -> fmi = col
                        n == "d1" || n == "devoir 1" || n == "dev 1" -> fd1 = col
                        n == "d2" || n == "devoir 2" || n == "dev 2" -> fd2 = col
                        n == "c" || n == "moy." || n == "moy" || n == "note" || n == "conduite" -> fc = col
                        n == "i1" || n == "interro 1" -> fi["I1"] = col
                        n == "i2" || n == "interro 2" -> fi["I2"] = col
                        n == "i3" || n == "interro 3" -> fi["I3"] = col
                        n == "i4" || n == "interro 4" -> fi["I4"] = col
                    }
                }
                if (fn != -1 && (fmi != -1 || fd1 != -1 || fd2 != -1 || fc != -1 || fi.isNotEmpty())) {
                    headerIdx = rIdx
                    colNom = fn; colPrenom = fp; colMi = fmi; colD1 = fd1; colD2 = fd2; colC = fc
                    iCols.putAll(fi)
                    break
                }
            }

            if (headerIdx == -1) {
                return@map GradeSheetImportPreview(
                    sheetName = sheet.name,
                    matchedMc = matched,
                    matchedMatiere = matchedMat,
                    switchesToMiMode = false,
                    blockedReason = "En-têtes non reconnus (Nom, MI/I1..I4, D1, D2)",
                    parsedRows = emptyList()
                )
            }

            val switchToMi = !matched.noteUnique && colMi != -1 && iCols.isEmpty()
            val blocked = if (switchToMi && (existingI1CountsByMcId[matched.id] ?: 0) > 0) {
                "Bascule en mode MI refusée : des notes I1..In existent déjà pour ${matchedMat.nom}."
            } else null

            val parsedRows = mutableListOf<GradeImportRow>()
            for (rIdx in (headerIdx + 1) until sheet.rows.size) {
                val r = sheet.rows[rIdx]
                val nom = r[colNom]?.trim().orEmpty()
                val prenom = if (colPrenom >= 0) r[colPrenom]?.trim().orEmpty() else ""
                if (nom.isBlank() && prenom.isBlank()) continue
                val key = "${GradeCalculator.normalizeText(nom)}|${GradeCalculator.normalizeText(prenom)}"
                val eleve = eleveByKey[key]
                val iNotes = iCols.mapValues { (_, cIdx) -> r[cIdx]?.trim().orEmpty() }
                val mi = if (colMi >= 0) r[colMi]?.trim().orEmpty() else ""
                val d1 = if (colD1 >= 0) r[colD1]?.trim().orEmpty() else ""
                val d2 = if (colD2 >= 0) r[colD2]?.trim().orEmpty() else ""
                val c = if (colC >= 0) r[colC]?.trim().orEmpty() else ""
                val warn = if (eleve == null) "Élève introuvable dans la classe" else null
                parsedRows.add(
                    GradeImportRow(rIdx + 1, eleve?.id, nom, prenom, iNotes, mi, d1, d2, c, warn)
                )
            }

            GradeSheetImportPreview(
                sheetName = sheet.name,
                matchedMc = matched,
                matchedMatiere = matchedMat,
                switchesToMiMode = switchToMi,
                blockedReason = blocked,
                parsedRows = parsedRows
            )
        }
    }

    /**
     * Génère un vrai fichier Excel .xlsx (tableau de classe) avec toutes les matières et moyennes.
     */
    fun exportClassSheetXlsx(
        outputFile: File,
        className: String,
        periodLabel: String,
        results: List<StudentSemesterResult>,
        subjects: List<Pair<MatiereClasse, Matiere>>
    ) {
        val header = mutableListOf("Rang", "N°", "Nom et Prénoms", "Sexe")
        subjects.forEach { (_, m) -> header.add(m.nom) }
        header.addAll(listOf("Total Coef", "Total Points", "Moyenne", "Appréciation", "Distinctions"))

        val rows = mutableListOf<List<String>>()
        rows.add(listOf("MoScolaire — $className ($periodLabel)"))
        rows.add(header)

        results.sortedWith(compareBy({ it.rang ?: Int.MAX_VALUE }, { it.eleve.nom })).forEach { res ->
            val mapSub = res.subjects.associateBy { it.matiereClasse.id }
            val line = mutableListOf(
                GradeCalculator.formatRank(res.rang),
                res.eleve.ordre.toString(),
                res.eleve.nomComplet,
                res.eleve.sexe
            )
            subjects.forEach { (mc, _) ->
                val ev = mapSub[mc.id]
                line.add(
                    when {
                        ev == null -> ""
                        ev.excludedSport -> "Inapte"
                        ev.msExact == null -> ""
                        else -> GradeCalculator.format2Dot(ev.msExact)
                    }
                )
            }
            line.add(GradeCalculator.formatClean(res.totalCoefExact))
            line.add(GradeCalculator.format2Dot(res.totalNoteCoefExact))
            line.add(GradeCalculator.format2Dot(res.moyenneExact))
            line.add(res.appreciation)
            line.add(res.distinctions.shortSummary())
            rows.add(line)
        }

        writeSimpleXlsx(outputFile, className.take(28), rows)
    }

    private fun writeSimpleXlsx(file: File, sheetName: String, rows: List<List<String>>) {
        val safeName = sheetName.replace(Regex("[\\\\/*?:\\[\\]]"), " ").ifBlank { "Classe" }
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, cols ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                cols.forEachIndexed { cIdx, value ->
                    val ref = "${colLetter(cIdx)}$rowNum"
                    val escaped = escapeXml(value)
                    append("""<c r="$ref" t="inlineStr"><is><t>$escaped</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${escapeXml(safeName)}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            fun put(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rels)
            put("xl/workbook.xml", workbook)
            put("xl/_rels/workbook.xml.rels", wbRels)
            put("xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        var inT = false
        var sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> { inSi = true; sb = StringBuilder() }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT) sb.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inT = false
                    "si" -> { inSi = false; list.add(sb.toString()) }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorkbookSheets(
        wbBytes: ByteArray?,
        relsBytes: ByteArray?
    ): List<Pair<String, String>> {
        if (wbBytes == null) return emptyList()
        val relMap = mutableMapOf<String, String>()
        if (relsBytes != null) {
            val rp = Xml.newPullParser()
            rp.setInput(ByteArrayInputStream(relsBytes), "UTF-8")
            var ev = rp.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && rp.name == "Relationship") {
                    val id = rp.getAttributeValue(null, "Id")
                    val target = rp.getAttributeValue(null, "Target")?.trimStart('/')
                    if (id != null && target != null) relMap[id] = target
                }
                ev = rp.next()
            }
        }
        val out = mutableListOf<Pair<String, String>>()
        val wp = Xml.newPullParser()
        wp.setInput(ByteArrayInputStream(wbBytes), "UTF-8")
        var ev = wp.eventType
        var idx = 1
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && wp.name == "sheet") {
                val name = wp.getAttributeValue(null, "name") ?: "Feuille $idx"
                val rId = wp.getAttributeValue(null, "r:id")
                    ?: wp.getAttributeValue(
                        "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
                        "id"
                    )
                val target = relMap[rId] ?: "xl/worksheets/sheet$idx.xml"
                val normalized = if (target.startsWith("xl/")) target else "xl/$target"
                out.add(name to normalized)
                idx++
            }
            ev = wp.next()
        }
        return out
    }

    private fun parseSheetRows(
        sheetBytes: ByteArray,
        sharedStrings: List<String>
    ): List<Map<Int, String>> {
        val rows = mutableListOf<Map<Int, String>>()
        val p = Xml.newPullParser()
        p.setInput(ByteArrayInputStream(sheetBytes), "UTF-8")
        var currentRow: MutableMap<Int, String>? = null
        var currentCol = 0
        var currentType: String? = null
        var inV = false
        var inT = false
        var textBuf = StringBuilder()

        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> currentRow = mutableMapOf()
                    "c" -> {
                        val ref = p.getAttributeValue(null, "r")
                        currentCol = if (ref != null) parseColIndex(ref) else (currentRow?.size ?: 0)
                        currentType = p.getAttributeValue(null, "t")
                        textBuf = StringBuilder()
                    }
                    "v" -> inV = true
                    "t" -> inT = true
                }
                XmlPullParser.TEXT -> if (inV || inT) textBuf.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v" -> inV = false
                    "t" -> inT = false
                    "c" -> {
                        val raw = textBuf.toString()
                        val value = if (currentType == "s") {
                            raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                        } else raw
                        if (value.isNotEmpty()) currentRow?.put(currentCol, value)
                    }
                    "row" -> {
                        rows.add(currentRow ?: emptyMap())
                        currentRow = null
                    }
                }
            }
            ev = p.next()
        }
        return rows
    }

    private fun parseColIndex(cellRef: String): Int {
        var idx = 0
        for (ch in cellRef) {
            if (ch.isLetter()) {
                idx = idx * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else break
        }
        return maxOf(0, idx - 1)
    }

    private fun colLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A' + rem))
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
