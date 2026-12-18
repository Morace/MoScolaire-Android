package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.MoScolaireDatabase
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
import com.example.domain.GradeCalculator
import com.example.domain.ParamKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MoScolaireRepository(private val db: MoScolaireDatabase) {
    private val dao = db.dao()

    val utilisateur: Flow<Utilisateur?> = dao.observeUtilisateur()
    val parametres: Flow<Map<String, String>> =
        dao.observeParametres().map { list -> list.associate { it.cle to it.valeur } }
    val annees: Flow<List<AnneeScolaire>> = dao.observeAnnees()
    val activeAnnee: Flow<AnneeScolaire?> = dao.observeActiveAnnee()
    val matieres: Flow<List<Matiere>> = dao.observeMatieres()
    val classes: Flow<List<Classe>> = dao.observeAllClasses()
    val eleves: Flow<List<Eleve>> = dao.observeAllEleves()
    val matieresClasses: Flow<List<MatiereClasse>> = dao.observeAllMatieresClasses()
    val notes: Flow<List<NoteEntity>> = dao.observeAllNotes()
    val disciplines: Flow<List<Discipline>> = dao.observeAllDisciplines()
    val clotures: Flow<List<SemestreCloture>> = dao.observeAllClotures()

    suspend fun initDefaults() = withContext(Dispatchers.IO) {
        db.ensureDefaultsSeeded()
    }

    // --- Compte & Sécurité ---
    suspend fun getUtilisateur(): Utilisateur? = withContext(Dispatchers.IO) { dao.getUtilisateur() }

    suspend fun createUtilisateur(username: String, passwordHash: String, recoveryHash: String) =
        withContext(Dispatchers.IO) {
            dao.clearUtilisateurs()
            dao.insertUtilisateur(
                Utilisateur(
                    nomUtilisateur = username.trim(),
                    hashMotDePasse = passwordHash,
                    hashCodeRecuperation = recoveryHash,
                    dateCreation = System.currentTimeMillis()
                )
            )
        }

    suspend fun updatePasswordHash(newHash: String) = withContext(Dispatchers.IO) {
        val current = dao.getUtilisateur() ?: return@withContext
        dao.updateUtilisateur(current.copy(hashMotDePasse = newHash))
    }

    suspend fun getUnlockCodeHash(): String? = withContext(Dispatchers.IO) {
        dao.getParametreValue(ParamKeys.CODE_DEBLOCAGE_HASH)
    }

    suspend fun setParametre(key: String, value: String) = withContext(Dispatchers.IO) {
        dao.upsertParametre(Parametre(key, value))
    }

    suspend fun setParametres(entries: Map<String, String>) = withContext(Dispatchers.IO) {
        dao.upsertParametres(entries.map { Parametre(it.key, it.value) })
    }

    // --- Années scolaires ---
    suspend fun addAnnee(libelle: String, makeActive: Boolean = false): Long =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                if (makeActive) dao.deactivateAllAnnees()
                dao.insertAnnee(AnneeScolaire(libelle = libelle.trim(), active = makeActive))
            }
        }

    suspend fun setActiveAnnee(id: Long) = withContext(Dispatchers.IO) {
        db.withTransaction {
            dao.deactivateAllAnnees()
            dao.activateAnnee(id)
        }
    }

    suspend fun deleteAnnee(annee: AnneeScolaire) = withContext(Dispatchers.IO) {
        dao.deleteAnnee(annee)
    }

    // --- Matières globales ---
    suspend fun addMatiere(nom: String, groupe: String): Long = withContext(Dispatchers.IO) {
        dao.insertMatiere(Matiere(nom = nom.trim(), groupe = groupe))
    }

    suspend fun updateMatiere(matiere: Matiere) = withContext(Dispatchers.IO) {
        dao.updateMatiere(matiere)
    }

    suspend fun deleteMatiere(matiere: Matiere) = withContext(Dispatchers.IO) {
        dao.deleteMatiere(matiere)
    }

    // --- Classes ---
    suspend fun saveClasse(classe: Classe): Long = withContext(Dispatchers.IO) {
        if (classe.id == 0L) {
            val id = dao.insertClasse(classe)
            // Si mode MA_MATIERE, associe automatiquement la matière sélectionnée
            if (classe.mode == Classe.MODE_MA_MATIERE && classe.matiereUniqueId != null) {
                dao.insertMatiereClasse(
                    MatiereClasse(
                        classeId = id,
                        matiereId = classe.matiereUniqueId,
                        coefficient = "1",
                        nombreInterrogations = 3
                    )
                )
            }
            id
        } else {
            dao.updateClasse(classe)
            classe.id
        }
    }

    suspend fun deleteClasse(classe: Classe) = withContext(Dispatchers.IO) {
        dao.deleteClasse(classe)
    }

    // --- Matières de classe ---
    suspend fun saveMatiereClasse(mc: MatiereClasse): Long = withContext(Dispatchers.IO) {
        val normalized = if (mc.noteUnique) {
            mc.copy(coefficient = "1", modeInterrogations = MatiereClasse.MODE_I1_IN)
        } else {
            val cleanCoef = GradeCalculator.normalizeDecimalText(mc.coefficient) ?: "1"
            mc.copy(
                coefficient = cleanCoef,
                nombreInterrogations = mc.nombreInterrogations.coerceIn(2, 4)
            )
        }
        if (normalized.id == 0L) dao.insertMatiereClasse(normalized)
        else {
            dao.updateMatiereClasse(normalized)
            normalized.id
        }
    }

    suspend fun deleteMatiereClasse(mc: MatiereClasse) = withContext(Dispatchers.IO) {
        dao.deleteMatiereClasse(mc)
    }

    suspend fun countExistingI1ToInNotes(matiereClasseId: Long): Int = withContext(Dispatchers.IO) {
        dao.countExistingI1ToInNotes(matiereClasseId)
    }

    // --- Élèves ---
    suspend fun saveEleve(eleve: Eleve): Long = withContext(Dispatchers.IO) {
        if (eleve.id == 0L) {
            val nextOrdre = dao.getMaxOrdre(eleve.classeId) + 1
            dao.insertEleve(eleve.copy(ordre = nextOrdre))
        } else {
            dao.updateEleve(eleve)
            eleve.id
        }
    }

    suspend fun insertElevesBatch(classeId: Long, elevesToAdd: List<Eleve>) =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                var nextOrdre = dao.getMaxOrdre(classeId) + 1
                val prepared = elevesToAdd.map {
                    it.copy(classeId = classeId, ordre = nextOrdre++)
                }
                dao.insertEleves(prepared)
            }
        }

    suspend fun deleteEleve(eleve: Eleve) = withContext(Dispatchers.IO) {
        db.withTransaction {
            dao.deleteEleve(eleve)
            val remaining = dao.getElevesForClasse(eleve.classeId)
            val reindexed = remaining.mapIndexed { idx, e -> e.copy(ordre = idx + 1) }
            dao.updateEleves(reindexed)
        }
    }

    suspend fun moveEleve(classeId: Long, eleveId: Long, delta: Int) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val list = dao.getElevesForClasse(classeId).toMutableList()
            val index = list.indexOfFirst { it.id == eleveId }
            val target = index + delta
            if (index < 0 || target !in list.indices) return@withTransaction
            val item = list.removeAt(index)
            list.add(target, item)
            val reindexed = list.mapIndexed { idx, e -> e.copy(ordre = idx + 1) }
            dao.updateEleves(reindexed)
        }
    }

    // --- Notes (protégées par clôture de semestre) ---
    suspend fun isSemestreCloture(classeId: Long, semestre: Int): Boolean =
        withContext(Dispatchers.IO) {
            dao.getCloture(classeId, semestre)?.cloture == true
        }

    suspend fun saveNote(
        classeId: Long,
        eleveId: Long,
        matiereClasseId: Long,
        semestre: Int,
        type: String,
        rawValue: String,
        absente: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (dao.getCloture(classeId, semestre)?.cloture == true) {
            return@withContext Result.failure(
                IllegalStateException("Le semestre $semestre est clôturé. Déverrouillez-le pour modifier les notes.")
            )
        }
        val trimmed = rawValue.trim()
        if (!absente && trimmed.isEmpty()) {
            dao.deleteNoteKey(eleveId, matiereClasseId, semestre, type)
            return@withContext Result.success(Unit)
        }
        val normalizedValue = if (absente) "" else {
            GradeCalculator.normalizeDecimalText(trimmed)
                ?: return@withContext Result.failure(IllegalArgumentException("Note invalide : « $rawValue »"))
        }
        val existing = dao.getNote(eleveId, matiereClasseId, semestre, type)
        dao.upsertNote(
            NoteEntity(
                id = existing?.id ?: 0L,
                eleveId = eleveId,
                matiereClasseId = matiereClasseId,
                semestre = semestre,
                type = type,
                valeur = normalizedValue,
                absente = absente
            )
        )
        Result.success(Unit)
    }

    suspend fun saveNotesBatch(
        classeId: Long,
        semestre: Int,
        notes: List<NoteEntity>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (dao.getCloture(classeId, semestre)?.cloture == true) {
            return@withContext Result.failure(
                IllegalStateException("Le semestre $semestre est clôturé. Déverrouillez-le pour importer des notes.")
            )
        }
        db.withTransaction {
            notes.forEach { n ->
                val existing = dao.getNote(n.eleveId, n.matiereClasseId, n.semestre, n.type)
                if (!n.absente && n.valeur.isBlank()) {
                    dao.deleteNoteKey(n.eleveId, n.matiereClasseId, n.semestre, n.type)
                } else {
                    dao.upsertNote(n.copy(id = existing?.id ?: 0L))
                }
            }
        }
        Result.success(Unit)
    }

    // --- Discipline ---
    suspend fun saveDiscipline(discipline: Discipline) = withContext(Dispatchers.IO) {
        val existing = dao.getDiscipline(discipline.eleveId, discipline.semestre)
        dao.upsertDiscipline(discipline.copy(id = existing?.id ?: 0L))
    }

    // --- Clôture / Déverrouillage ---
    suspend fun setSemestreCloture(classeId: Long, semestre: Int, cloture: Boolean) =
        withContext(Dispatchers.IO) {
            val existing = dao.getCloture(classeId, semestre)
            val dateStr = if (cloture) {
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date())
            } else null
            dao.upsertCloture(
                SemestreCloture(
                    id = existing?.id ?: 0L,
                    classeId = classeId,
                    semestre = semestre,
                    cloture = cloture,
                    dateCloture = dateStr
                )
            )
        }

    // --- Accès complet pour sauvegarde/restauration ---
    suspend fun snapshotDatabase(): DatabaseSnapshot = withContext(Dispatchers.IO) {
        DatabaseSnapshot(
            utilisateurs = listOfNotNull(dao.getUtilisateur()),
            parametres = dao.getAllParametres(),
            annees = dao.getAllAnnees(),
            matieres = dao.getAllMatieres(),
            classes = dao.getAllClasses(),
            eleves = dao.getAllEleves(),
            matieresClasses = dao.getAllMatieresClasses(),
            notes = dao.getAllNotes(),
            disciplines = dao.getAllDisciplines(),
            clotures = dao.getAllClotures()
        )
    }

    suspend fun restoreDatabase(snapshot: DatabaseSnapshot) = withContext(Dispatchers.IO) {
        db.withTransaction {
            dao.clearNotes()
            dao.clearDisciplines()
            dao.clearClotures()
            dao.clearMatieresClasses()
            dao.clearEleves()
            dao.clearClasses()
            dao.clearMatieres()
            dao.clearAnnees()
            dao.clearParametres()
            dao.clearUtilisateurs()

            snapshot.utilisateurs.forEach { dao.insertUtilisateur(it) }
            dao.upsertParametres(snapshot.parametres)
            snapshot.annees.forEach { dao.insertAnnee(it) }
            snapshot.matieres.forEach { dao.insertMatiere(it) }
            snapshot.classes.forEach { dao.insertClasse(it) }
            dao.insertEleves(snapshot.eleves)
            snapshot.matieresClasses.forEach { dao.insertMatiereClasse(it) }
            dao.upsertNotes(snapshot.notes)
            snapshot.disciplines.forEach { dao.upsertDiscipline(it) }
            snapshot.clotures.forEach { dao.upsertCloture(it) }
        }
        db.ensureDefaultsSeeded()
    }
}

data class DatabaseSnapshot(
    val utilisateurs: List<Utilisateur>,
    val parametres: List<Parametre>,
    val annees: List<AnneeScolaire>,
    val matieres: List<Matiere>,
    val classes: List<Classe>,
    val eleves: List<Eleve>,
    val matieresClasses: List<MatiereClasse>,
    val notes: List<NoteEntity>,
    val disciplines: List<Discipline>,
    val clotures: List<SemestreCloture>
)
