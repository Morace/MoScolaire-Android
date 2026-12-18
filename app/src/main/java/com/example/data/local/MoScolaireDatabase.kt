package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AnneeScolaire
import com.example.data.model.Classe
import com.example.data.model.Discipline
import com.example.data.model.Eleve
import com.example.data.model.Matiere
import com.example.data.model.MatiereClasse
import com.example.data.model.NoteEntity
import com.example.data.model.Parametre
import com.example.data.model.SemestreCloture
import com.example.data.model.Utilisateur
import com.example.data.security.PasswordHasher
import com.example.domain.ParamKeys
import com.example.domain.SchoolSettings
import com.example.domain.SeuilsDistinctions

@Database(
    entities = [
        Utilisateur::class,
        Parametre::class,
        AnneeScolaire::class,
        Matiere::class,
        Classe::class,
        Eleve::class,
        MatiereClasse::class,
        NoteEntity::class,
        Discipline::class,
        SemestreCloture::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MoScolaireDatabase : RoomDatabase() {
    abstract fun dao(): MoScolaireDao

    suspend fun ensureDefaultsSeeded() {
        val dao = dao()
        if (dao.getAllAnnees().isEmpty()) {
            dao.insertAnnee(AnneeScolaire(libelle = "2026-2027", active = true))
        }
        if (dao.getAllMatieres().isEmpty()) {
            val defaults = listOf(
                Matiere(nom = "Français", groupe = "A"),
                Matiere(nom = "Communication Écrite", groupe = "A"),
                Matiere(nom = "Lecture", groupe = "A"),
                Matiere(nom = "Anglais", groupe = "A"),
                Matiere(nom = "Histoire-Géographie", groupe = "A"),
                Matiere(nom = "Philosophie", groupe = "A"),
                Matiere(nom = "Espagnol", groupe = "A"),
                Matiere(nom = "Allemand", groupe = "A"),
                Matiere(nom = "Mathématiques", groupe = "B"),
                Matiere(nom = "PCT", groupe = "B"),
                Matiere(nom = "SVT", groupe = "B"),
                Matiere(nom = "Économie", groupe = "B"),
                Matiere(nom = "Informatique", groupe = "B"),
                Matiere(nom = "EPS", groupe = "B"),
                Matiere(nom = "Conduite", groupe = "C")
            )
            dao.insertMatieres(defaults)
        }
        val existingParams = dao.getAllParametres().associateBy { it.cle }
        val toInsert = mutableListOf<Parametre>()
        fun addIfMissing(key: String, value: String) {
            if (!existingParams.containsKey(key)) {
                toInsert.add(Parametre(key, value))
            }
        }
        val d = SchoolSettings()
        addIfMissing(ParamKeys.MINISTERE, d.ministere)
        addIfMissing(ParamKeys.PAYS, d.pays)
        addIfMissing(ParamKeys.DEVISE, d.devise)
        addIfMissing(ParamKeys.ETABLISSEMENT, d.etablissement)
        addIfMissing(ParamKeys.ADRESSE, d.adresse)
        addIfMissing(ParamKeys.TELEPHONE, d.telephone)
        addIfMissing(ParamKeys.DIRECTEUR, d.directeur)
        addIfMissing(ParamKeys.TITRE_SIGNATAIRE, d.titreSignataire)
        addIfMissing(ParamKeys.LIEU_BULLETIN, d.lieuBulletin)
        addIfMissing(ParamKeys.BAREME, d.bareme)
        addIfMissing(ParamKeys.MOYENNE_PASSAGE, d.moyennePassage)
        addIfMissing(ParamKeys.THEME, d.theme)
        addIfMissing(ParamKeys.POLICE, d.police)
        addIfMissing(ParamKeys.TAILLE_POLICE, d.taillePolice)
        addIfMissing(
            ParamKeys.SEUILS_APPRECIATION,
            SchoolSettings.appreciationToJson(SchoolSettings.defaultAppreciations())
        )
        addIfMissing(
            ParamKeys.SEUILS_DISTINCTIONS,
            SchoolSettings.distinctionsToJson(SeuilsDistinctions())
        )
        if (!existingParams.containsKey(ParamKeys.CODE_DEBLOCAGE_HASH)) {
            toInsert.add(
                Parametre(
                    ParamKeys.CODE_DEBLOCAGE_HASH,
                    PasswordHasher.hash(ParamKeys.DEFAULT_UNLOCK_CODE)
                )
            )
        }
        if (toInsert.isNotEmpty()) {
            dao.upsertParametres(toInsert)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: MoScolaireDatabase? = null

        fun getInstance(context: Context): MoScolaireDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MoScolaireDatabase::class.java,
                    "moscolaire.db"
                ).build().also { INSTANCE = it }
            }
    }
}
