package com.example.data.pdf

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.R
import com.example.data.model.Classe
import com.example.data.model.Matiere
import com.example.data.model.MatiereClasse
import com.example.domain.GradeCalculator
import com.example.domain.SchoolSettings
import com.example.domain.StudentAnnualResult
import com.example.domain.StudentSemesterResult
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Générateur de PDF natif (Android PdfDocument, 100% hors ligne) :
 * - Tableau de classe (A4 paysage)
 * - Bulletins individuels officiels béninois (1 page A4 portrait par élève)
 */
object PdfExporter {
    private const val A4_W = 595
    private const val A4_H = 842
    private const val MARGIN = 28f

    private val NAVY = Color.rgb(22, 58, 95)
    private val LIGHT_BG = Color.rgb(236, 242, 249)
    private val BORDER = Color.rgb(120, 134, 150)
    private val TEXT = Color.rgb(18, 25, 36)
    private val MUTED = Color.rgb(75, 85, 99)
    private val GREEN = Color.rgb(19, 122, 72)
    private val RED = Color.rgb(192, 50, 33)

    fun exportClassTablePdf(
        outputFile: File,
        classe: Classe,
        anneeLabel: String,
        periodLabel: String,
        settings: SchoolSettings,
        subjects: List<Pair<MatiereClasse, Matiere>>,
        results: List<StudentSemesterResult>
    ) {
        val doc = PdfDocument()
        val pageW = A4_H // Paysage 842 x 595
        val pageH = A4_W
        val margin = 24f
        val contentW = pageW - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY; textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED; textSize = 8.5f
        }
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 6.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT; textSize = 6.8f
        }
        val boldCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT; textSize = 6.8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val fillHdr = Paint().apply { color = NAVY }
        val fillStripe = Paint().apply { color = Color.rgb(245, 248, 252) }
        val linePaint = Paint().apply { color = BORDER; strokeWidth = 0.5f; style = Paint.Style.STROKE }

        val fixedW = 28f + 128f + 24f // Rang + Nom + Sexe
        val tailW = 46f + 62f // Moy + Appr
        val subjCount = maxOf(1, subjects.size)
        val subjW = ((contentW - fixedW - tailW) / subjCount).coerceIn(28f, 52f)

        val sorted = results.sortedWith(compareBy({ it.rang ?: Int.MAX_VALUE }, { it.eleve.nom }))
        val rowsPerPage = 26
        val chunks = if (sorted.isEmpty()) listOf(emptyList()) else sorted.chunked(rowsPerPage)

        chunks.forEachIndexed { pageIndex, chunk ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            c.drawText("${settings.etablissement} — Tableau récapitulatif : ${classe.nom}", margin, margin + 12f, titlePaint)
            c.drawText("Année scolaire : $anneeLabel  |  $periodLabel  |  Effectif : ${results.size}  |  Page ${pageIndex + 1}/${chunks.size}", margin, margin + 25f, subPaint)

            var y = margin + 38f
            val hdrH = 26f
            c.drawRect(margin, y, margin + contentW, y + hdrH, fillHdr)
            var x = margin
            drawCellText(c, "Rg", x, y, 28f, hdrH, hdrPaint, center = true); x += 28f
            drawCellText(c, "Nom et Prénoms", x, y, 128f, hdrH, hdrPaint); x += 128f
            drawCellText(c, "S", x, y, 24f, hdrH, hdrPaint, center = true); x += 24f
            subjects.forEach { (_, m) ->
                val shortName = if (m.nom.length > 7) m.nom.take(6) + "." else m.nom
                drawCellText(c, shortName, x, y, subjW, hdrH, hdrPaint, center = true)
                x += subjW
            }
            drawCellText(c, "Moy/20", x, y, 46f, hdrH, hdrPaint, center = true); x += 46f
            drawCellText(c, "Appréc.", x, y, 62f, hdrH, hdrPaint, center = true)
            y += hdrH

            val rowH = 17.5f
            chunk.forEachIndexed { idx, res ->
                if (idx % 2 == 1) c.drawRect(margin, y, margin + contentW, y + rowH, fillStripe)
                val mapSub = res.subjects.associateBy { it.matiereClasse.id }
                var cx = margin
                drawCellText(c, GradeCalculator.formatRank(res.rang), cx, y, 28f, rowH, cellPaint, center = true); cx += 28f
                drawCellText(c, res.eleve.nomComplet.take(28), cx, y, 128f, rowH, boldCell); cx += 128f
                drawCellText(c, res.eleve.sexe, cx, y, 24f, rowH, cellPaint, center = true); cx += 24f
                subjects.forEach { (mc, _) ->
                    val ev = mapSub[mc.id]
                    val txt = when {
                        ev == null -> ""
                        ev.excludedSport -> "In."
                        ev.msExact == null -> "—"
                        else -> GradeCalculator.format2(ev.msExact)
                    }
                    drawCellText(c, txt, cx, y, subjW, rowH, cellPaint, center = true)
                    cx += subjW
                }
                drawCellText(c, GradeCalculator.format2(res.moyenneExact), cx, y, 46f, rowH, boldCell, center = true); cx += 46f
                drawCellText(c, res.appreciation.take(14), cx, y, 62f, rowH, cellPaint, center = true)
                c.drawRect(margin, y, margin + contentW, y + rowH, linePaint)
                y += rowH
            }
            doc.finishPage(page)
        }

        FileOutputStream(outputFile).use { doc.writeTo(it) }
        doc.close()
    }

    fun exportBulletinsPdf(
        context: Context,
        outputFile: File,
        classe: Classe,
        anneeLabel: String,
        semestre: Int,
        settings: SchoolSettings,
        s1Results: List<StudentSemesterResult>,
        s2Results: List<StudentSemesterResult>,
        annualResults: List<StudentAnnualResult>
    ) {
        val doc = PdfDocument()
        val crestBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_crest_1797620539111)
        }.getOrNull()

        val currentResults = (if (semestre == 1) s1Results else s2Results)
            .sortedBy { it.eleve.ordre }
        val s1ById = s1Results.associateBy { it.eleve.id }
        val s2ById = s2Results.associateBy { it.eleve.id }
        val annById = annualResults.associateBy { it.eleve.id }
        val stats = GradeCalculator.computeStats(
            currentResults.map { it.eleve to it.moyenneExact },
            settings
        )
        val today = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date())

        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT; textSize = 6.8f }
        val smallBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT; textSize = 6.8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val schoolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY; textSize = 10.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bannerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fillNavy = Paint().apply { color = NAVY }
        val fillLight = Paint().apply { color = LIGHT_BG }
        val stroke = Paint().apply { color = BORDER; strokeWidth = 0.6f; style = Paint.Style.STROKE }

        currentResults.forEachIndexed { idx, res ->
            val pageInfo = PdfDocument.PageInfo.Builder(A4_W, A4_H, idx + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas
            val contentW = A4_W - MARGIN * 2
            var y = MARGIN

            // 1) En-tête officiel (Ministère | Logo + Établissement | Pays/Devise/Année)
            val leftW = 175f
            val rightW = 155f
            drawWrappedText(c, settings.ministere, MARGIN, y + 8f, leftW, 8.5f, smallBold)
            if (crestBitmap != null) {
                val logoSize = 36
                val lx = (A4_W / 2) - (logoSize / 2)
                c.drawBitmap(crestBitmap, null, Rect(lx, y.toInt(), lx + logoSize, y.toInt() + logoSize), null)
            }
            c.drawText(settings.etablissement, A4_W / 2f, y + 48f, schoolPaint)

            val rightAlign = Paint(smallBold).apply { textAlign = Paint.Align.RIGHT }
            val rightSub = Paint(smallPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText(settings.pays, A4_W - MARGIN, y + 9f, rightAlign)
            c.drawText(settings.devise, A4_W - MARGIN, y + 19f, rightSub)
            c.drawText("Année scolaire : $anneeLabel", A4_W - MARGIN, y + 30f, rightAlign)

            val contact = listOfNotNull(
                settings.adresse.takeIf { it.isNotBlank() },
                settings.telephone.takeIf { it.isNotBlank() }?.let { "Tél : $it" }
            ).joinToString("  |  ")
            if (contact.isNotBlank()) {
                val centerMuted = Paint(smallPaint).apply { color = MUTED; textAlign = Paint.Align.CENTER }
                c.drawText(contact, A4_W / 2f, y + 60f, centerMuted)
            }
            y += 68f

            // 2) Bandeau titre bleu
            c.drawRect(MARGIN, y, MARGIN + contentW, y + 22f, fillNavy)
            c.drawText("BULLETIN DU SEMESTRE $semestre", A4_W / 2f, y + 15f, bannerText)
            y += 28f

            // 3) Identité élève
            c.drawRect(MARGIN, y, MARGIN + contentW, y + 48f, fillLight)
            c.drawRect(MARGIN, y, MARGIN + contentW, y + 48f, stroke)
            val dob = listOfNotNull(
                res.eleve.dateNaissance?.takeIf { it.isNotBlank() },
                res.eleve.lieuNaissance?.takeIf { it.isNotBlank() }?.let { "à $it" }
            ).joinToString(" ")
            c.drawText("Nom et Prénoms : ${res.eleve.nomComplet}", MARGIN + 8f, y + 13f, smallBold)
            c.drawText("N° d'ordre : ${res.eleve.ordre}", A4_W - MARGIN - 110f, y + 13f, smallBold)
            c.drawText("Né(e) le : ${dob.ifBlank { "—" }}", MARGIN + 8f, y + 26f, smallPaint)
            c.drawText("Classe : ${classe.nom}", MARGIN + 220f, y + 26f, smallBold)
            c.drawText("Effectif : ${currentResults.size}", A4_W - MARGIN - 110f, y + 26f, smallPaint)
            c.drawText("Redoublant : ${if (res.eleve.redoublant) "OUI" else "NON"}", MARGIN + 8f, y + 39f, smallPaint)
            c.drawText("Adresse des parents : ________________________________", MARGIN + 150f, y + 39f, smallPaint)
            y += 56f

            // 4) Table des matières par blocs A, B, C
            // Largeurs cumulées = 539pt (A4_W=595 - 56)
            val cols = floatArrayOf(132f, 34f, 34f, 34f, 40f, 30f, 42f, 32f, 96f, 65f)
            val headers = arrayOf("Matières", "MI", "D1", "D2", "Moy/20", "Coef", "Note coef", "Rang", "Appréciation", "Visa")

            val hdrH = 18f
            c.drawRect(MARGIN, y, MARGIN + contentW, y + hdrH, fillNavy)
            val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 6.7f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            var hx = MARGIN
            headers.forEachIndexed { i, title ->
                drawCellText(c, title, hx, y, cols[i], hdrH, hdrPaint, center = i > 0)
                hx += cols[i]
            }
            y += hdrH

            res.blocks().forEach { block ->
                // En-tête de bloc
                c.drawRect(MARGIN, y, MARGIN + contentW, y + 14f, fillLight)
                c.drawRect(MARGIN, y, MARGIN + contentW, y + 14f, stroke)
                c.drawText("${block.groupe} — ${block.titre}", MARGIN + 6f, y + 10f, smallBold)
                y += 14f

                block.items.forEach { ev ->
                    val rH = 21f
                    var rx = MARGIN
                    // Nom matière + enseignant en petit
                    c.drawText(ev.matiere.nom.take(26), rx + 4f, y + 9f, smallBold)
                    if (ev.matiereClasse.enseignant.isNotBlank()) {
                        val profPaint = Paint(smallPaint).apply { textSize = 5.6f; color = MUTED }
                        c.drawText(ev.matiereClasse.enseignant.take(26), rx + 4f, y + 17f, profPaint)
                    }
                    c.drawRect(rx, y, rx + cols[0], y + rH, stroke); rx += cols[0]

                    val vals = if (ev.excludedSport) {
                        arrayOf("—", "—", "—", "Inapte", "—", "—", "—", "Dispensé", "")
                    } else if (ev.matiereClasse.noteUnique) {
                        arrayOf(
                            "—", "—", "—",
                            GradeCalculator.format2(ev.msExact),
                            GradeCalculator.formatClean(ev.coefExact),
                            GradeCalculator.format2(ev.noteCoefExact),
                            GradeCalculator.formatRank(ev.rang),
                            ev.appreciation.take(18), ""
                        )
                    } else {
                        arrayOf(
                            GradeCalculator.format2(ev.miExact),
                            GradeCalculator.format2(ev.d1Exact),
                            GradeCalculator.format2(ev.d2Exact),
                            GradeCalculator.format2(ev.msExact),
                            GradeCalculator.formatClean(ev.coefExact),
                            GradeCalculator.format2(ev.noteCoefExact),
                            GradeCalculator.formatRank(ev.rang),
                            ev.appreciation.take(18), ""
                        )
                    }
                    vals.forEachIndexed { vi, txt ->
                        val ci = vi + 1
                        val p = if (ci == 4 || ci == 6) smallBold else smallPaint
                        drawCellText(c, txt, rx, y, cols[ci], rH, p, center = true)
                        c.drawRect(rx, y, rx + cols[ci], y + rH, stroke)
                        rx += cols[ci]
                    }
                    y += rH
                }

                // Ligne TOTAL du bloc
                val totH = 15f
                c.drawRect(MARGIN, y, MARGIN + contentW, y + totH, fillLight)
                c.drawRect(MARGIN, y, MARGIN + contentW, y + totH, stroke)
                c.drawText("TOTAL ${block.groupe}", MARGIN + 6f, y + 10.5f, smallBold)
                val xCoef = MARGIN + cols[0] + cols[1] + cols[2] + cols[3] + cols[4]
                drawCellText(c, GradeCalculator.formatClean(block.totalCoefExact), xCoef, y, cols[5], totH, smallBold, center = true)
                drawCellText(c, GradeCalculator.format2(block.totalNoteCoefExact), xCoef + cols[5], y, cols[6], totH, smallBold, center = true)
                drawCellText(
                    c,
                    "Moy : ${GradeCalculator.format2(block.moyenneBlocExact)}",
                    xCoef + cols[5] + cols[6] + cols[7],
                    y,
                    cols[8] + cols[9],
                    totH,
                    smallBold,
                    center = true
                )
                y += totH + 3f
            }

            y += 6f

            // 5) Pied de page structuré (2 colonnes : Discipline / Travail)
            val colGap = 10f
            val boxW = (contentW - colGap) / 2f
            val boxH = 74f

            // Surveillance - Discipline
            c.drawRect(MARGIN, y, MARGIN + boxW, y + boxH, stroke)
            c.drawRect(MARGIN, y, MARGIN + boxW, y + 14f, fillLight)
            c.drawText("SURVEILLANCE — DISCIPLINE", MARGIN + 6f, y + 10f, smallBold)
            val d = res.discipline
            c.drawText("Absences justifiées : ${d?.absencesJustifiees ?: 0} h", MARGIN + 8f, y + 27f, smallPaint)
            c.drawText("Absences non justifiées : ${d?.absencesNonJustifiees ?: 0} h", MARGIN + 8f, y + 38f, smallPaint)
            c.drawText("Consignes : ${d?.consignes ?: 0}", MARGIN + 8f, y + 49f, smallPaint)
            c.drawText(
                "${checkbox(d?.avertissementConduite == true)} Avert. conduite   ${checkbox(d?.blameConduite == true)} Blâme conduite",
                MARGIN + 8f, y + 60f, smallPaint
            )
            c.drawText("Exclusion : ${d?.exclusionJours ?: 0} jour(s)", MARGIN + 8f, y + 70f, smallPaint)

            // Travail
            val bx2 = MARGIN + boxW + colGap
            c.drawRect(bx2, y, bx2 + boxW, y + boxH, stroke)
            c.drawRect(bx2, y, bx2 + boxW, y + 14f, fillLight)
            c.drawText("TRAVAIL — RÉSULTATS DU SEMESTRE $semestre", bx2 + 6f, y + 10f, smallBold)
            c.drawText("Total des points (A+B+C) : ${GradeCalculator.format2(res.totalNoteCoefExact)}", bx2 + 8f, y + 27f, smallPaint)
            c.drawText("Total des coefficients : ${GradeCalculator.formatClean(res.totalCoefExact)}", bx2 + 8f, y + 38f, smallPaint)
            c.drawText("Moyenne semestrielle : ${GradeCalculator.format2(res.moyenneExact)} / 20", bx2 + 8f, y + 49f, smallBold)
            c.drawText("Rang : ${GradeCalculator.formatRank(res.rang)} / ${stats.effectifEvalue}", bx2 + 8f, y + 60f, smallBold)
            c.drawText(
                "Classe : ${GradeCalculator.format2(stats.moyenneClasse)}  |  1er : ${GradeCalculator.format2(stats.maxMoyenne)}  |  Dern. : ${GradeCalculator.format2(stats.minMoyenne)}",
                bx2 + 8f, y + 70f, smallPaint
            )
            y += boxH + 6f

            // 6) Distinctions + Tableau des moyennes (S1, S2, Annuelle sur S2 uniquement)
            val distH = 62f
            c.drawRect(MARGIN, y, MARGIN + boxW, y + distH, stroke)
            c.drawRect(MARGIN, y, MARGIN + boxW, y + 14f, fillLight)
            c.drawText("DISTINCTIONS", MARGIN + 6f, y + 10f, smallBold)
            val dist = res.distinctions
            c.drawText("${checkbox(dist.felicitations)} Félicitations", MARGIN + 8f, y + 27f, smallPaint)
            c.drawText("${checkbox(dist.encouragements)} Encouragements", MARGIN + 125f, y + 27f, smallPaint)
            c.drawText("${checkbox(dist.tableauHonneur)} Tableau d'honneur", MARGIN + 8f, y + 40f, smallPaint)
            c.drawText("${checkbox(dist.avertissementTravail)} Avertissement travail", MARGIN + 8f, y + 53f, smallPaint)
            c.drawText("${checkbox(dist.blameTravail)} Blâme travail", MARGIN + 125f, y + 53f, smallPaint)

            // Tableau moyennes
            c.drawRect(bx2, y, bx2 + boxW, y + distH, stroke)
            c.drawRect(bx2, y, bx2 + boxW, y + 14f, fillLight)
            c.drawText("RÉCAPITULATIF DES MOYENNES", bx2 + 6f, y + 10f, smallBold)
            val s1r = s1ById[res.eleve.id]
            val s2r = s2ById[res.eleve.id]
            val annr = annById[res.eleve.id]
            c.drawText("Semestre 1 :  ${GradeCalculator.format2(s1r?.moyenneExact)} / 20   (Rang : ${GradeCalculator.formatRank(s1r?.rang)})", bx2 + 8f, y + 28f, smallPaint)
            if (semestre == 2) {
                c.drawText("Semestre 2 :  ${GradeCalculator.format2(s2r?.moyenneExact)} / 20   (Rang : ${GradeCalculator.formatRank(s2r?.rang)})", bx2 + 8f, y + 41f, smallPaint)
                c.drawText("Annuelle    :  ${GradeCalculator.format2(annr?.moyenneAnnuelleExact)} / 20   (Rang : ${GradeCalculator.formatRank(annr?.rangAnnuel)})", bx2 + 8f, y + 54f, smallBold)
            } else {
                c.drawText("Semestre 2 :  —", bx2 + 8f, y + 41f, smallPaint)
            }
            y += distH + 6f

            // 7) Observations + Effort s'impose + Décision annuelle (S2)
            c.drawRect(MARGIN, y, MARGIN + contentW, y + 46f, stroke)
            val effortTxt = if (res.matieresEffort.isEmpty()) "Aucune matière inférieure à la moyenne de passage."
            else res.matieresEffort.joinToString(", ")
            c.drawText("Observations :  [ ] Travail satisfaisant   [ ] Peut mieux faire   [ ] Travail insuffisant", MARGIN + 8f, y + 13f, smallPaint)
            drawWrappedText(c, "Un effort s'impose en : $effortTxt", MARGIN + 8f, y + 26f, contentW - 16f, 9f, smallBold)
            c.drawText("Absences annuelles non justifiées : ${res.eleve.absencesAnnuellesNonJustifiees ?: 0} h", MARGIN + 8f, y + 40f, smallPaint)
            y += 52f

            // Ligne Décision sur bulletin S2 uniquement
            if (semestre == 2) {
                val dec = annr?.decision ?: ""
                val decColor = if (dec == "PASSE") GREEN else if (dec == "REDOUBLE") RED else TEXT
                val decPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = decColor; textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.drawRect(MARGIN, y, MARGIN + contentW, y + 24f, fillLight)
                c.drawRect(MARGIN, y, MARGIN + contentW, y + 24f, stroke)
                c.drawText("DÉCISION DU CONSEIL DE CLASSE :  ", MARGIN + 10f, y + 16f, smallBold)
                c.drawText(dec.ifBlank { "En attente des deux semestres" }, MARGIN + 170f, y + 16f, decPaint)
                y += 32f
            } else {
                y += 8f
            }

            // 8) Signature
            val sigX = A4_W - MARGIN - 180f
            c.drawText("${settings.lieuBulletin}, le $today", sigX, y + 10f, smallPaint)
            c.drawText(settings.titreSignataire, sigX, y + 22f, smallBold)
            if (settings.directeur.isNotBlank()) {
                c.drawText(settings.directeur, sigX, y + 58f, smallBold)
            } else {
                c.drawText("___________________________", sigX, y + 58f, smallPaint)
            }

            doc.finishPage(page)
        }

        FileOutputStream(outputFile).use { doc.writeTo(it) }
        doc.close()
    }

    private fun checkbox(checked: Boolean): String = if (checked) "☑" else "☐"

    private fun drawCellText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        paint: Paint,
        center: Boolean = false
    ) {
        val prevAlign = paint.textAlign
        val fm = paint.fontMetrics
        val baseline = y + (h / 2f) - (fm.ascent + fm.descent) / 2f
        if (center) {
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(text, x + w / 2f, baseline, paint)
        } else {
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(text, x + 4f, baseline, paint)
        }
        paint.textAlign = prevAlign
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ) {
        val words = text.split(" ")
        var line = ""
        var y = startY
        words.forEach { w ->
            val candidate = if (line.isEmpty()) w else "$line $w"
            if (paint.measureText(candidate) <= maxWidth) {
                line = candidate
            } else {
                canvas.drawText(line, x, y, paint)
                line = w
                y += lineHeight
            }
        }
        if (line.isNotEmpty()) canvas.drawText(line, x, y, paint)
    }
}
