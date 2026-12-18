package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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
import kotlinx.coroutines.flow.Flow

@Dao
interface MoScolaireDao {
    // --- Utilisateur ---
    @Query("SELECT * FROM utilisateur LIMIT 1")
    fun observeUtilisateur(): Flow<Utilisateur?>

    @Query("SELECT * FROM utilisateur LIMIT 1")
    suspend fun getUtilisateur(): Utilisateur?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUtilisateur(utilisateur: Utilisateur): Long

    @Update
    suspend fun updateUtilisateur(utilisateur: Utilisateur)

    // --- Paramètres ---
    @Query("SELECT * FROM parametre")
    fun observeParametres(): Flow<List<Parametre>>

    @Query("SELECT * FROM parametre")
    suspend fun getAllParametres(): List<Parametre>

    @Query("SELECT valeur FROM parametre WHERE cle = :cle LIMIT 1")
    suspend fun getParametreValue(cle: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParametre(parametre: Parametre)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParametres(parametres: List<Parametre>)

    // --- Années scolaires ---
    @Query("SELECT * FROM annee_scolaire ORDER BY libelle DESC")
    fun observeAnnees(): Flow<List<AnneeScolaire>>

    @Query("SELECT * FROM annee_scolaire ORDER BY libelle DESC")
    suspend fun getAllAnnees(): List<AnneeScolaire>

    @Query("SELECT * FROM annee_scolaire WHERE active = 1 LIMIT 1")
    fun observeActiveAnnee(): Flow<AnneeScolaire?>

    @Query("SELECT * FROM annee_scolaire WHERE active = 1 LIMIT 1")
    suspend fun getActiveAnnee(): AnneeScolaire?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnee(annee: AnneeScolaire): Long

    @Query("UPDATE annee_scolaire SET active = 0")
    suspend fun deactivateAllAnnees()

    @Query("UPDATE annee_scolaire SET active = 1 WHERE id = :id")
    suspend fun activateAnnee(id: Long)

    @Delete
    suspend fun deleteAnnee(annee: AnneeScolaire)

    // --- Matières globales ---
    @Query("SELECT * FROM matiere ORDER BY groupe ASC, nom ASC")
    fun observeMatieres(): Flow<List<Matiere>>

    @Query("SELECT * FROM matiere ORDER BY groupe ASC, nom ASC")
    suspend fun getAllMatieres(): List<Matiere>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMatiere(matiere: Matiere): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMatieres(matieres: List<Matiere>)

    @Update
    suspend fun updateMatiere(matiere: Matiere)

    @Delete
    suspend fun deleteMatiere(matiere: Matiere)

    // --- Classes ---
    @Query("SELECT * FROM classe ORDER BY nom ASC")
    fun observeAllClasses(): Flow<List<Classe>>

    @Query("SELECT * FROM classe ORDER BY nom ASC")
    suspend fun getAllClasses(): List<Classe>

    @Query("SELECT * FROM classe WHERE annee_scolaire_id = :anneeId ORDER BY nom ASC")
    fun observeClassesForAnnee(anneeId: Long): Flow<List<Classe>>

    @Query("SELECT * FROM classe WHERE id = :id LIMIT 1")
    suspend fun getClasseById(id: Long): Classe?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClasse(classe: Classe): Long

    @Update
    suspend fun updateClasse(classe: Classe)

    @Delete
    suspend fun deleteClasse(classe: Classe)

    // --- Élèves ---
    @Query("SELECT * FROM eleve ORDER BY classe_id ASC, ordre ASC, nom ASC, prenom ASC")
    fun observeAllEleves(): Flow<List<Eleve>>

    @Query("SELECT * FROM eleve ORDER BY classe_id ASC, ordre ASC")
    suspend fun getAllEleves(): List<Eleve>

    @Query("SELECT * FROM eleve WHERE classe_id = :classeId ORDER BY ordre ASC, nom ASC, prenom ASC")
    fun observeElevesForClasse(classeId: Long): Flow<List<Eleve>>

    @Query("SELECT * FROM eleve WHERE classe_id = :classeId ORDER BY ordre ASC, nom ASC, prenom ASC")
    suspend fun getElevesForClasse(classeId: Long): List<Eleve>

    @Query("SELECT COALESCE(MAX(ordre), 0) FROM eleve WHERE classe_id = :classeId")
    suspend fun getMaxOrdre(classeId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEleve(eleve: Eleve): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEleves(eleves: List<Eleve>)

    @Update
    suspend fun updateEleve(eleve: Eleve)

    @Update
    suspend fun updateEleves(eleves: List<Eleve>)

    @Delete
    suspend fun deleteEleve(eleve: Eleve)

    // --- Matières par classe ---
    @Query("SELECT * FROM matiere_classe ORDER BY id ASC")
    fun observeAllMatieresClasses(): Flow<List<MatiereClasse>>

    @Query("SELECT * FROM matiere_classe ORDER BY id ASC")
    suspend fun getAllMatieresClasses(): List<MatiereClasse>

    @Query("SELECT * FROM matiere_classe WHERE classe_id = :classeId ORDER BY id ASC")
    fun observeMatieresForClasse(classeId: Long): Flow<List<MatiereClasse>>

    @Query("SELECT * FROM matiere_classe WHERE classe_id = :classeId ORDER BY id ASC")
    suspend fun getMatieresForClasse(classeId: Long): List<MatiereClasse>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatiereClasse(matiereClasse: MatiereClasse): Long

    @Update
    suspend fun updateMatiereClasse(matiereClasse: MatiereClasse)

    @Delete
    suspend fun deleteMatiereClasse(matiereClasse: MatiereClasse)

    // --- Notes ---
    @Query("SELECT * FROM note")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query(
        "SELECT * FROM note WHERE matiere_classe_id IN (SELECT id FROM matiere_classe WHERE classe_id = :classeId)"
    )
    fun observeNotesForClasse(classeId: Long): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM note WHERE eleve_id = :eleveId AND matiere_classe_id = :matiereClasseId AND semestre = :semestre AND type = :type LIMIT 1"
    )
    suspend fun getNote(
        eleveId: Long,
        matiereClasseId: Long,
        semestre: Int,
        type: String
    ): NoteEntity?

    @Query(
        "SELECT * FROM note WHERE matiere_classe_id = :matiereClasseId AND semestre = :semestre AND type IN ('I1','I2','I3','I4') AND absente = 0 AND valeur != ''"
    )
    suspend fun getI1ToInNotes(matiereClasseId: Long, semestre: Int): List<NoteEntity>

    @Query(
        "SELECT COUNT(*) FROM note WHERE matiere_classe_id = :matiereClasseId AND type IN ('I1','I2','I3','I4') AND absente = 0 AND valeur != ''"
    )
    suspend fun countExistingI1ToInNotes(matiereClasseId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Query(
        "DELETE FROM note WHERE eleve_id = :eleveId AND matiere_classe_id = :matiereClasseId AND semestre = :semestre AND type = :type"
    )
    suspend fun deleteNoteKey(eleveId: Long, matiereClasseId: Long, semestre: Int, type: String)

    // --- Discipline ---
    @Query("SELECT * FROM discipline")
    fun observeAllDisciplines(): Flow<List<Discipline>>

    @Query("SELECT * FROM discipline")
    suspend fun getAllDisciplines(): List<Discipline>

    @Query("SELECT * FROM discipline WHERE eleve_id = :eleveId AND semestre = :semestre LIMIT 1")
    suspend fun getDiscipline(eleveId: Long, semestre: Int): Discipline?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiscipline(discipline: Discipline)

    // --- Clôture de semestre ---
    @Query("SELECT * FROM semestre_cloture")
    fun observeAllClotures(): Flow<List<SemestreCloture>>

    @Query("SELECT * FROM semestre_cloture")
    suspend fun getAllClotures(): List<SemestreCloture>

    @Query("SELECT * FROM semestre_cloture WHERE classe_id = :classeId AND semestre = :semestre LIMIT 1")
    suspend fun getCloture(classeId: Long, semestre: Int): SemestreCloture?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCloture(cloture: SemestreCloture)

    // --- Purge pour restauration ---
    @Query("DELETE FROM note")
    suspend fun clearNotes()

    @Query("DELETE FROM discipline")
    suspend fun clearDisciplines()

    @Query("DELETE FROM semestre_cloture")
    suspend fun clearClotures()

    @Query("DELETE FROM matiere_classe")
    suspend fun clearMatieresClasses()

    @Query("DELETE FROM eleve")
    suspend fun clearEleves()

    @Query("DELETE FROM classe")
    suspend fun clearClasses()

    @Query("DELETE FROM matiere")
    suspend fun clearMatieres()

    @Query("DELETE FROM annee_scolaire")
    suspend fun clearAnnees()

    @Query("DELETE FROM parametre")
    suspend fun clearParametres()

    @Query("DELETE FROM utilisateur")
    suspend fun clearUtilisateurs()
}
