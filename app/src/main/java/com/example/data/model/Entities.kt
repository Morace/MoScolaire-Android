package com.example.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "utilisateur")
data class Utilisateur(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "nom_utilisateur") val nomUtilisateur: String,
    @ColumnInfo(name = "hash_mot_de_passe") val hashMotDePasse: String,
    @ColumnInfo(name = "hash_code_recuperation") val hashCodeRecuperation: String,
    @ColumnInfo(name = "date_creation") val dateCreation: Long = System.currentTimeMillis()
)

@Entity(tableName = "parametre")
data class Parametre(
    @PrimaryKey val cle: String,
    val valeur: String
)

@Entity(tableName = "annee_scolaire")
data class AnneeScolaire(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val libelle: String,
    val active: Boolean = false
)

@Entity(
    tableName = "matiere",
    indices = [Index(value = ["nom"], unique = true)]
)
data class Matiere(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val groupe: String // "A" = littéraires, "B" = scientifiques, "C" = conduite
)

@Entity(
    tableName = "classe",
    foreignKeys = [
        ForeignKey(
            entity = AnneeScolaire::class,
            parentColumns = ["id"],
            childColumns = ["annee_scolaire_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("annee_scolaire_id")]
)
data class Classe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val niveau: String,
    @ColumnInfo(name = "annee_scolaire_id") val anneeScolaireId: Long,
    val mode: String = MODE_PROFESSEUR_PRINCIPAL, // PROFESSEUR_PRINCIPAL | MA_MATIERE
    @ColumnInfo(name = "matiere_unique_id") val matiereUniqueId: Long? = null
) {
    companion object {
        const val MODE_PROFESSEUR_PRINCIPAL = "PROFESSEUR_PRINCIPAL"
        const val MODE_MA_MATIERE = "MA_MATIERE"
    }
}

@Entity(
    tableName = "eleve",
    foreignKeys = [
        ForeignKey(
            entity = Classe::class,
            parentColumns = ["id"],
            childColumns = ["classe_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("classe_id")]
)
data class Eleve(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "classe_id") val classeId: Long,
    val nom: String,
    val prenom: String,
    val sexe: String, // "M" ou "F"
    @ColumnInfo(name = "date_naissance") val dateNaissance: String? = null,
    @ColumnInfo(name = "lieu_naissance") val lieuNaissance: String? = null,
    val redoublant: Boolean = false,
    @ColumnInfo(name = "inapte_sport") val inapteSport: Boolean = false,
    @ColumnInfo(name = "eleve_special") val eleveSpecial: Boolean = false,
    @ColumnInfo(name = "absences_annuelles_non_justifiees") val absencesAnnuellesNonJustifiees: Int? = null,
    val ordre: Int = 1
) {
    val nomComplet: String get() = "${nom.uppercase()} $prenom".trim()
}

@Entity(
    tableName = "matiere_classe",
    foreignKeys = [
        ForeignKey(
            entity = Classe::class,
            parentColumns = ["id"],
            childColumns = ["classe_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Matiere::class,
            parentColumns = ["id"],
            childColumns = ["matiere_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["classe_id", "matiere_id"], unique = true),
        Index("matiere_id")
    ]
)
data class MatiereClasse(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "classe_id") val classeId: Long,
    @ColumnInfo(name = "matiere_id") val matiereId: Long,
    val coefficient: String = "1", // Stocké en texte décimal exact
    @ColumnInfo(name = "nombre_interrogations") val nombreInterrogations: Int = 3, // 2 à 4
    val enseignant: String = "",
    @ColumnInfo(name = "note_unique") val noteUnique: Boolean = false,
    @ColumnInfo(name = "mode_interrogations") val modeInterrogations: String = MODE_I1_IN // I1_IN | MI
) {
    companion object {
        const val MODE_I1_IN = "I1_IN"
        const val MODE_MI = "MI"
    }
}

@Entity(
    tableName = "note",
    foreignKeys = [
        ForeignKey(
            entity = Eleve::class,
            parentColumns = ["id"],
            childColumns = ["eleve_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MatiereClasse::class,
            parentColumns = ["id"],
            childColumns = ["matiere_classe_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["eleve_id", "matiere_classe_id", "semestre", "type"], unique = true),
        Index("matiere_classe_id")
    ]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "eleve_id") val eleveId: Long,
    @ColumnInfo(name = "matiere_classe_id") val matiereClasseId: Long,
    val semestre: Int, // 1 ou 2
    val type: String, // "I1".."I4", "MI", "D1", "D2", "C"
    val valeur: String = "", // Texte décimal exact, vide si absente
    val absente: Boolean = false
)

@Entity(
    tableName = "discipline",
    foreignKeys = [
        ForeignKey(
            entity = Eleve::class,
            parentColumns = ["id"],
            childColumns = ["eleve_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["eleve_id", "semestre"], unique = true)]
)
data class Discipline(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "eleve_id") val eleveId: Long,
    val semestre: Int, // 1 ou 2
    @ColumnInfo(name = "absences_justifiees") val absencesJustifiees: Int = 0,
    @ColumnInfo(name = "absences_non_justifiees") val absencesNonJustifiees: Int = 0,
    val consignes: Int = 0,
    @ColumnInfo(name = "avertissement_conduite") val avertissementConduite: Boolean = false,
    @ColumnInfo(name = "blame_conduite") val blameConduite: Boolean = false,
    @ColumnInfo(name = "exclusion_jours") val exclusionJours: Int = 0
)

@Entity(
    tableName = "semestre_cloture",
    foreignKeys = [
        ForeignKey(
            entity = Classe::class,
            parentColumns = ["id"],
            childColumns = ["classe_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["classe_id", "semestre"], unique = true)]
)
data class SemestreCloture(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "classe_id") val classeId: Long,
    val semestre: Int, // 1 ou 2
    val cloture: Boolean = false,
    @ColumnInfo(name = "date_cloture") val dateCloture: String? = null
)

data class MatiereClasseDetail(
    val matiereClasse: MatiereClasse,
    val matiere: Matiere
)
