package com.example

import com.example.data.model.Discipline
import com.example.data.model.Eleve
import com.example.data.model.Matiere
import com.example.data.model.MatiereClasse
import com.example.data.model.NoteEntity
import com.example.domain.GradeCalculator
import com.example.domain.SchoolSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class GradeCalculatorTest {
    private val settings = SchoolSettings()

    @Test
    fun halfUpRoundingMatchesSpec() {
        assertEquals("12,35", GradeCalculator.format2(BigDecimal("12.345")))
        assertEquals("10,00", GradeCalculator.format2(BigDecimal("9.999")))
    }

    @Test
    fun absentNoteIsIgnoredAndIncompleteSubjectExcluded() {
        val eleve = Eleve(id = 1, classeId = 1, nom = "KOFFI", prenom = "Jean", sexe = "M")
        val maths = Matiere(id = 1, nom = "Mathématiques", groupe = "B")
        val mcMaths = MatiereClasse(id = 1, classeId = 1, matiereId = 1, coefficient = "3", nombreInterrogations = 3)
        val notes = listOf(
            NoteEntity(eleveId = 1, matiereClasseId = 1, semestre = 1, type = "I1", valeur = "12"),
            NoteEntity(eleveId = 1, matiereClasseId = 1, semestre = 1, type = "I2", valeur = "", absente = true),
            NoteEntity(eleveId = 1, matiereClasseId = 1, semestre = 1, type = "I3", valeur = "16"),
            NoteEntity(eleveId = 1, matiereClasseId = 1, semestre = 1, type = "D1", valeur = "14"),
            NoteEntity(eleveId = 1, matiereClasseId = 1, semestre = 1, type = "D2", valeur = "14")
        )
        val eval = GradeCalculator.evaluateStudentSubject(eleve, mcMaths, maths, 1, notes, settings)
        assertEquals("14,00", GradeCalculator.format2(eval.miExact))
        assertEquals("14,00", GradeCalculator.format2(eval.msExact))
        assertEquals("42,00", GradeCalculator.format2(eval.noteCoefExact))
        assertTrue(eval.complete)

        // Si D2 manque, MS est null (incomplète)
        val incomplete = GradeCalculator.evaluateStudentSubject(eleve, mcMaths, maths, 1, notes.dropLast(1), settings)
        assertNull(incomplete.msExact)
        assertFalse(incomplete.complete)
    }

    @Test
    fun sportExemptionExcludesEps() {
        val eleve = Eleve(id = 1, classeId = 1, nom = "AHO", prenom = "Marie", sexe = "F", inapteSport = true)
        val eps = Matiere(id = 2, nom = "EPS", groupe = "B")
        val mcEps = MatiereClasse(id = 2, classeId = 1, matiereId = 2, coefficient = "1", noteUnique = true)
        val eval = GradeCalculator.evaluateStudentSubject(eleve, mcEps, eps, 1, emptyList(), settings)
        assertTrue(eval.excludedSport)
        assertTrue(eval.complete)
        assertNull(eval.msExact)
    }

    @Test
    fun competitionRankingAndDistinctions() {
        val ranks = GradeCalculator.assignCompetitionRanks(
            listOf("A" to BigDecimal("14.001"), "B" to BigDecimal("14.004"), "C" to BigDecimal("12.00"))
        ) { it.second }.mapKeys { it.key.first }
        assertEquals(1, ranks["A"])
        assertEquals(1, ranks["B"])
        assertEquals(3, ranks["C"])

        val dNoBlame = GradeCalculator.computeDistinctions(BigDecimal("14.5"), blameConduite = false, settings)
        assertTrue(dNoBlame.tableauHonneur)
        assertTrue(dNoBlame.encouragements)
        assertFalse(dNoBlame.felicitations)

        val dBlame = GradeCalculator.computeDistinctions(BigDecimal("14.5"), blameConduite = true, settings)
        assertFalse(dBlame.tableauHonneur)
        assertTrue(dBlame.encouragements)
    }

    @Test
    fun annualAverageWeightedM1Plus2M2Div3() {
        val eleve = Eleve(id = 1, classeId = 1, nom = "TOSSA", prenom = "Luc", sexe = "M")
        val mat = Matiere(id = 1, nom = "Français", groupe = "A")
        val mc = MatiereClasse(id = 1, classeId = 1, matiereId = 1, coefficient = "2", noteUnique = true)
        val s1 = GradeCalculator.computeSemesterResults(
            listOf(eleve), listOf(mc), mapOf(1L to mat),
            listOf(NoteEntity(eleveId = 1, matiereClasseId = 1, semestre = 1, type = "C", valeur = "9")),
            emptyList(), 1, settings
        )
        val s2 = GradeCalculator.computeSemesterResults(
            listOf(eleve), listOf(mc), mapOf(1L to mat),
            listOf(NoteEntity(eleveId = 1, matiereClasseId = 1, semestre = 2, type = "C", valeur = "12")),
            listOf(Discipline(eleveId = 1, semestre = 2)), 2, settings
        )
        val ann = GradeCalculator.computeAnnualResults(s1, s2, settings)
        // (9 + 2*12) / 3 = 33 / 3 = 11.00 -> PASSE
        assertEquals("11,00", GradeCalculator.format2(ann.first().moyenneAnnuelleExact))
        assertEquals("PASSE", ann.first().decision)
    }
}
