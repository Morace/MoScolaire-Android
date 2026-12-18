package com.example.domain

import com.example.data.model.Discipline
import com.example.data.model.Eleve
import com.example.data.model.Matiere
import com.example.data.model.MatiereClasse
import com.example.data.model.NoteEntity
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.Normalizer
import kotlin.math.sqrt

data class SubjectEvaluation(
    val matiereClasse: MatiereClasse,
    val matiere: Matiere,
    val miExact: BigDecimal?,
    val d1Exact: BigDecimal?,
    val d2Exact: BigDecimal?,
    val cExact: BigDecimal?,
    val msExact: BigDecimal?,
    val noteCoefExact: BigDecimal?,
    val coefExact: BigDecimal,
    val excludedSport: Boolean,
    val complete: Boolean,
    val appreciation: String,
    val rang: Int? = null
) {
    val msDisplay: BigDecimal? get() = msExact?.let { GradeCalculator.round2(it) }
    val miDisplay: BigDecimal? get() = miExact?.let { GradeCalculator.round2(it) }
    val d1Display: BigDecimal? get() = d1Exact?.let { GradeCalculator.round2(it) }
    val d2Display: BigDecimal? get() = d2Exact?.let { GradeCalculator.round2(it) }
    val noteCoefDisplay: BigDecimal? get() = noteCoefExact?.let { GradeCalculator.round2(it) }
}

data class DistinctionsResult(
    val tableauHonneur: Boolean = false,
    val encouragements: Boolean = false,
    val felicitations: Boolean = false,
    val avertissementTravail: Boolean = false,
    val blameTravail: Boolean = false
) {
    fun badges(): List<String> = buildList {
        if (felicitations) add("Félicitations")
        if (encouragements) add("Encouragements")
        if (tableauHonneur) add("Tableau d'honneur")
        if (avertissementTravail) add("Avert. travail")
        if (blameTravail) add("Blâme travail")
    }

    fun shortSummary(): String = buildList {
        if (felicitations) add("F")
        if (encouragements) add("E")
        if (tableauHonneur) add("TH")
        if (avertissementTravail) add("AT")
        if (blameTravail) add("BT")
    }.joinToString(", ")
}

data class BlockSummary(
    val groupe: String, // A, B, C
    val titre: String,
    val items: List<SubjectEvaluation>,
    val totalCoefExact: BigDecimal,
    val totalNoteCoefExact: BigDecimal,
    val moyenneBlocExact: BigDecimal?
)

data class StudentSemesterResult(
    val eleve: Eleve,
    val semestre: Int,
    val subjects: List<SubjectEvaluation>,
    val totalCoefExact: BigDecimal,
    val totalNoteCoefExact: BigDecimal,
    val moyenneExact: BigDecimal?,
    val complete: Boolean,
    val rang: Int? = null,
    val appreciation: String = "",
    val distinctions: DistinctionsResult = DistinctionsResult(),
    val discipline: Discipline? = null,
    val matieresEffort: List<String> = emptyList()
) {
    val moyenneDisplay: BigDecimal? get() = moyenneExact?.let { GradeCalculator.round2(it) }

    fun blocks(): List<BlockSummary> {
        val grouped = subjects.groupBy { it.matiere.groupe.uppercase() }
        val defs = listOf(
            "A" to "MATIÈRES LITTÉRAIRES",
            "B" to "MATIÈRES SCIENTIFIQUES",
            "C" to "CONDUITE"
        )
        return defs.mapNotNull { (code, title) ->
            val list = grouped[code].orEmpty()
            if (list.isEmpty()) null else {
                var sumCoef = BigDecimal.ZERO
                var sumNoteCoef = BigDecimal.ZERO
                list.forEach { s ->
                    if (!s.excludedSport && s.msExact != null && s.noteCoefExact != null) {
                        sumCoef = sumCoef.add(s.coefExact)
                        sumNoteCoef = sumNoteCoef.add(s.noteCoefExact)
                    }
                }
                val moy = if (sumCoef.compareTo(BigDecimal.ZERO) > 0) {
                    sumNoteCoef.divide(sumCoef, GradeCalculator.CALC_CTX)
                } else null
                BlockSummary(code, title, list, sumCoef, sumNoteCoef, moy)
            }
        }
    }
}

data class StudentAnnualResult(
    val eleve: Eleve,
    val s1: StudentSemesterResult,
    val s2: StudentSemesterResult,
    val moyenneAnnuelleExact: BigDecimal?,
    val rangAnnuel: Int? = null,
    val decision: String = "", // "PASSE" ou "REDOUBLE"
    val appreciation: String = "",
    val distinctions: DistinctionsResult = DistinctionsResult()
) {
    val moyenneDisplay: BigDecimal? get() = moyenneAnnuelleExact?.let { GradeCalculator.round2(it) }
}

data class ClassStats(
    val effectifTotal: Int,
    val effectifEvalue: Int,
    val moyenneClasse: BigDecimal?,
    val minMoyenne: BigDecimal?,
    val maxMoyenne: BigDecimal?,
    val tauxReussiteGlobal: BigDecimal?,
    val tauxReussiteGarcons: BigDecimal?,
    val tauxReussiteFilles: BigDecimal?,
    val ecartType: BigDecimal?,
    val meilleurGarcon: Pair<Eleve, BigDecimal>?,
    val meilleureFille: Pair<Eleve, BigDecimal>?,
    val dernierGarcon: Pair<Eleve, BigDecimal>?,
    val derniereFille: Pair<Eleve, BigDecimal>?
)

object GradeCalculator {
    val CALC_CTX = MathContext(16, RoundingMode.HALF_UP)
    private val THREE = BigDecimal("3")
    private val TWO = BigDecimal("2")
    private val HUNDRED = BigDecimal("100")

    fun normalizeDecimalText(raw: String): String? {
        val cleaned = raw.trim().replace(',', '.').replace(" ", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd.signum() < 0) null else bd.stripTrailingZeros().toPlainString()
        } catch (_: Exception) {
            null
        }
    }

    fun parseDecimal(raw: String?): BigDecimal? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace(',', '.').replace(" ", "")
        return try {
            BigDecimal(cleaned)
        } catch (_: Exception) {
            null
        }
    }

    fun validateGradeInput(raw: String, bareme: BigDecimal = BigDecimal("20")): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val bd = parseDecimal(trimmed) ?: return "Nombre invalide"
        if (bd.signum() < 0) return "Doit être ≥ 0"
        if (bd.compareTo(bareme) > 0) return "Max ${formatClean(bareme)}"
        return null
    }

    fun round2(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

    fun format2(value: BigDecimal?): String =
        if (value == null) "—" else round2(value).toPlainString().replace('.', ',')

    fun format2Dot(value: BigDecimal?): String =
        if (value == null) "" else round2(value).toPlainString()

    fun formatClean(value: BigDecimal?): String {
        if (value == null) return "—"
        val stripped = value.stripTrailingZeros()
        return stripped.toPlainString().replace('.', ',')
    }

    fun formatRank(rank: Int?): String {
        if (rank == null) return "—"
        return if (rank == 1) "1er" else "${rank}e"
    }

    fun isSportSubject(name: String): Boolean {
        val n = normalizeText(name)
        return n == "eps" || n.contains("sport") || n.contains("education physique")
    }

    fun normalizeText(input: String): String {
        val normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
    }

    fun computeAppreciation(avgExact: BigDecimal?, settings: SchoolSettings): String {
        if (avgExact == null) return ""
        val rounded = round2(avgExact)
        val sorted = settings.seuilsAppreciation
            .mapNotNull { s -> parseDecimal(s.minInclusive)?.let { it to s.label } }
            .sortedByDescending { it.first }
        for ((minVal, label) in sorted) {
            if (rounded.compareTo(minVal) >= 0) return label
        }
        return sorted.lastOrNull()?.second ?: ""
    }

    fun computeDistinctions(
        avgExact: BigDecimal?,
        blameConduite: Boolean,
        settings: SchoolSettings
    ): DistinctionsResult {
        if (avgExact == null) return DistinctionsResult()
        val r = round2(avgExact)
        val d = settings.seuilsDistinctions
        val thMin = parseDecimal(d.tableauHonneurMin) ?: BigDecimal("12")
        val encMin = parseDecimal(d.encouragementsMin) ?: BigDecimal("14")
        val felMin = parseDecimal(d.felicitationsMin) ?: BigDecimal("16")
        val avMin = parseDecimal(d.avertissementTravailMin) ?: BigDecimal("7")
        val avMax = parseDecimal(d.avertissementTravailMaxExclu) ?: BigDecimal("9")
        val blMax = parseDecimal(d.blameTravailMaxExclu) ?: BigDecimal("7")

        return DistinctionsResult(
            tableauHonneur = r.compareTo(thMin) >= 0 && !blameConduite,
            encouragements = r.compareTo(encMin) >= 0,
            felicitations = r.compareTo(felMin) >= 0,
            avertissementTravail = r.compareTo(avMin) >= 0 && r.compareTo(avMax) < 0,
            blameTravail = r.compareTo(blMax) < 0
        )
    }

    fun evaluateStudentSubject(
        eleve: Eleve,
        mc: MatiereClasse,
        matiere: Matiere,
        semestre: Int,
        notesForStudentSubject: List<NoteEntity>,
        settings: SchoolSettings
    ): SubjectEvaluation {
        val byType = notesForStudentSubject.associateBy { it.type }
        val excludedSport = eleve.inapteSport && isSportSubject(matiere.nom)
        val coef = if (mc.noteUnique) BigDecimal.ONE else (parseDecimal(mc.coefficient) ?: BigDecimal.ONE)

        if (mc.noteUnique) {
            val cNote = byType["C"]
            val cVal = if (cNote != null && !cNote.absente) parseDecimal(cNote.valeur) else null
            val ms = if (excludedSport) null else cVal
            val noteCoef = ms?.multiply(coef, CALC_CTX)
            return SubjectEvaluation(
                matiereClasse = mc,
                matiere = matiere,
                miExact = null,
                d1Exact = null,
                d2Exact = null,
                cExact = cVal,
                msExact = ms,
                noteCoefExact = noteCoef,
                coefExact = coef,
                excludedSport = excludedSport,
                complete = excludedSport || cVal != null,
                appreciation = computeAppreciation(ms, settings)
            )
        }

        val miExact: BigDecimal? = if (mc.modeInterrogations == MatiereClasse.MODE_MI) {
            val miNote = byType["MI"]
            if (miNote != null && !miNote.absente) parseDecimal(miNote.valeur) else null
        } else {
            val vals = (1..mc.nombreInterrogations.coerceIn(2, 4)).mapNotNull { i ->
                val n = byType["I$i"]
                if (n != null && !n.absente) parseDecimal(n.valeur) else null
            }
            if (vals.isEmpty()) null else {
                val sum = vals.fold(BigDecimal.ZERO) { acc, v -> acc.add(v) }
                sum.divide(BigDecimal(vals.size), CALC_CTX)
            }
        }

        val d1Note = byType["D1"]
        val d2Note = byType["D2"]
        val d1Val = if (d1Note != null && !d1Note.absente) parseDecimal(d1Note.valeur) else null
        val d2Val = if (d2Note != null && !d2Note.absente) parseDecimal(d2Note.valeur) else null

        val isComplete = excludedSport || (miExact != null && d1Val != null && d2Val != null)
        val msExact: BigDecimal? = if (!excludedSport && miExact != null && d1Val != null && d2Val != null) {
            miExact.add(d1Val).add(d2Val).divide(THREE, CALC_CTX)
        } else null
        val noteCoefExact = msExact?.multiply(coef, CALC_CTX)

        return SubjectEvaluation(
            matiereClasse = mc,
            matiere = matiere,
            miExact = miExact,
            d1Exact = d1Val,
            d2Exact = d2Val,
            cExact = null,
            msExact = msExact,
            noteCoefExact = noteCoefExact,
            coefExact = coef,
            excludedSport = excludedSport,
            complete = isComplete,
            appreciation = computeAppreciation(msExact, settings)
        )
    }

    /**
     * Attribue les rangs (1er, 1er, 3e) sur la moyenne arrondie à 2 décimales.
     */
    fun <T> assignCompetitionRanks(
        items: List<T>,
        valueSelector: (T) -> BigDecimal?
    ): Map<T, Int> {
        val ranked = items.mapNotNull { item ->
            val v = valueSelector(item)?.let { round2(it) }
            if (v != null) item to v else null
        }.sortedByDescending { it.second }

        val map = mutableMapOf<T, Int>()
        var currentRank = 0
        var lastVal: BigDecimal? = null
        ranked.forEachIndexed { index, (item, value) ->
            if (lastVal == null || value.compareTo(lastVal) != 0) {
                currentRank = index + 1
                lastVal = value
            }
            map[item] = currentRank
        }
        return map
    }

    fun computeSemesterResults(
        eleves: List<Eleve>,
        matieresClasse: List<MatiereClasse>,
        matieresById: Map<Long, Matiere>,
        allNotes: List<NoteEntity>,
        disciplines: List<Discipline>,
        semestre: Int,
        settings: SchoolSettings
    ): List<StudentSemesterResult> {
        val orderedMc = matieresClasse
            .mapNotNull { mc -> matieresById[mc.matiereId]?.let { mc to it } }
            .sortedWith(compareBy({ it.second.groupe }, { it.second.nom }))

        val notesMap = allNotes
            .filter { it.semestre == semestre }
            .groupBy { it.eleveId to it.matiereClasseId }

        val discMap = disciplines
            .filter { it.semestre == semestre }
            .associateBy { it.eleveId }

        val passage = parseDecimal(settings.moyennePassage) ?: BigDecimal("10")

        // 1) Évaluation par élève / matière
        val rawByStudent = eleves.associate { eleve ->
            eleve.id to orderedMc.map { (mc, mat) ->
                evaluateStudentSubject(
                    eleve = eleve,
                    mc = mc,
                    matiere = mat,
                    semestre = semestre,
                    notesForStudentSubject = notesMap[eleve.id to mc.id].orEmpty(),
                    settings = settings
                )
            }
        }

        // 2) Rangs par matière
        val subjectRanksByMcId = orderedMc.associate { (mc, _) ->
            val pairs = eleves.mapNotNull { el ->
                val eval = rawByStudent[el.id]?.firstOrNull { it.matiereClasse.id == mc.id }
                if (eval != null && !eval.excludedSport && eval.msExact != null) el.id to eval.msExact else null
            }
            val rankMap = assignCompetitionRanks(pairs) { it.second }
                .mapKeys { it.key.first }
            mc.id to rankMap
        }

        // 3) Construction des résultats semestriels
        val resultsWithoutOverallRank = eleves.map { eleve ->
            val evals = rawByStudent[eleve.id].orEmpty().map { eval ->
                eval.copy(rang = subjectRanksByMcId[eval.matiereClasse.id]?.get(eleve.id))
            }
            var sumCoef = BigDecimal.ZERO
            var sumNoteCoef = BigDecimal.ZERO
            evals.forEach { ev ->
                if (!ev.excludedSport && ev.msExact != null && ev.noteCoefExact != null) {
                    sumCoef = sumCoef.add(ev.coefExact)
                    sumNoteCoef = sumNoteCoef.add(ev.noteCoefExact)
                }
            }
            val avg = if (sumCoef.compareTo(BigDecimal.ZERO) > 0) {
                sumNoteCoef.divide(sumCoef, CALC_CTX)
            } else null
            val complete = eleve.eleveSpecial || evals.all { it.complete }
            val disc = discMap[eleve.id]
            val effortSubjects = evals
                .filter { !it.excludedSport && it.msExact != null && round2(it.msExact).compareTo(passage) < 0 }
                .map { it.matiere.nom }

            StudentSemesterResult(
                eleve = eleve,
                semestre = semestre,
                subjects = evals,
                totalCoefExact = sumCoef,
                totalNoteCoefExact = sumNoteCoef,
                moyenneExact = avg,
                complete = complete,
                appreciation = computeAppreciation(avg, settings),
                distinctions = computeDistinctions(avg, disc?.blameConduite == true, settings),
                discipline = disc,
                matieresEffort = effortSubjects
            )
        }

        val overallRanks = assignCompetitionRanks(resultsWithoutOverallRank) { it.moyenneExact }
            .mapKeys { it.key.eleve.id }

        return resultsWithoutOverallRank.map { res ->
            res.copy(rang = overallRanks[res.eleve.id])
        }
    }

    fun computeAnnualResults(
        s1Results: List<StudentSemesterResult>,
        s2Results: List<StudentSemesterResult>,
        settings: SchoolSettings
    ): List<StudentAnnualResult> {
        val s1Map = s1Results.associateBy { it.eleve.id }
        val passage = parseDecimal(settings.moyennePassage) ?: BigDecimal("10")

        val list = s2Results.mapNotNull { s2 ->
            val s1 = s1Map[s2.eleve.id] ?: return@mapNotNull null
            val avgAnnual: BigDecimal? = if (s1.moyenneExact != null && s2.moyenneExact != null) {
                s1.moyenneExact.add(s2.moyenneExact.multiply(TWO)).divide(THREE, CALC_CTX)
            } else null
            val decision = if (avgAnnual != null) {
                if (round2(avgAnnual).compareTo(passage) >= 0) "PASSE" else "REDOUBLE"
            } else ""
            val hasBlame = s1.discipline?.blameConduite == true || s2.discipline?.blameConduite == true
            StudentAnnualResult(
                eleve = s2.eleve,
                s1 = s1,
                s2 = s2,
                moyenneAnnuelleExact = avgAnnual,
                decision = decision,
                appreciation = computeAppreciation(avgAnnual, settings),
                distinctions = computeDistinctions(avgAnnual, hasBlame, settings)
            )
        }
        val annualRanks = assignCompetitionRanks(list) { it.moyenneAnnuelleExact }
            .mapKeys { it.key.eleve.id }
        return list.map { it.copy(rangAnnuel = annualRanks[it.eleve.id]) }
    }

    fun computeStats(
        pairs: List<Pair<Eleve, BigDecimal?>>,
        settings: SchoolSettings
    ): ClassStats {
        val passage = parseDecimal(settings.moyennePassage) ?: BigDecimal("10")
        val evaluated = pairs.mapNotNull { (el, avg) -> avg?.let { el to it } }
        val roundedValues = evaluated.map { round2(it.second) }

        val moyClasse = if (evaluated.isNotEmpty()) {
            evaluated.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.second) }
                .divide(BigDecimal(evaluated.size), CALC_CTX)
        } else null

        val minVal = roundedValues.minOrNull()
        val maxVal = roundedValues.maxOrNull()

        val tauxGlobal = percentagePassing(evaluated.map { it.second }, passage)
        val boys = evaluated.filter { it.first.sexe.equals("M", ignoreCase = true) }
        val girls = evaluated.filter { it.first.sexe.equals("F", ignoreCase = true) }

        val tauxBoys = percentagePassing(boys.map { it.second }, passage)
        val tauxGirls = percentagePassing(girls.map { it.second }, passage)

        val stdDev = if (evaluated.isNotEmpty() && moyClasse != null) {
            val meanDouble = moyClasse.toDouble()
            val variance = evaluated.map {
                val diff = it.second.toDouble() - meanDouble
                diff * diff
            }.average()
            BigDecimal.valueOf(sqrt(variance))
        } else null

        val bestBoy = boys.maxByOrNull { round2(it.second) }
        val lastBoy = boys.minByOrNull { round2(it.second) }
        val bestGirl = girls.maxByOrNull { round2(it.second) }
        val lastGirl = girls.minByOrNull { round2(it.second) }

        return ClassStats(
            effectifTotal = pairs.size,
            effectifEvalue = evaluated.size,
            moyenneClasse = moyClasse,
            minMoyenne = minVal,
            maxMoyenne = maxVal,
            tauxReussiteGlobal = tauxGlobal,
            tauxReussiteGarcons = tauxBoys,
            tauxReussiteFilles = tauxGirls,
            ecartType = stdDev,
            meilleurGarcon = bestBoy,
            meilleureFille = bestGirl,
            dernierGarcon = lastBoy,
            derniereFille = lastGirl
        )
    }

    private fun percentagePassing(values: List<BigDecimal>, passage: BigDecimal): BigDecimal? {
        if (values.isEmpty()) return null
        val passed = values.count { round2(it).compareTo(passage) >= 0 }
        return BigDecimal(passed).multiply(HUNDRED).divide(BigDecimal(values.size), CALC_CTX)
    }
}
