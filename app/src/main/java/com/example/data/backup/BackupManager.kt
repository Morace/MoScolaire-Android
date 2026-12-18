package com.example.data.backup

import android.content.Context
import android.net.Uri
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
import com.example.data.repository.DatabaseSnapshot
import com.example.data.repository.MoScolaireRepository
import com.example.domain.ParamKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupEntry(
    val file: File,
    val name: String,
    val dateFormatted: String,
    val sizeKb: Long
)

class BackupManager(
    private val context: Context,
    private val repository: MoScolaireRepository
) {
    private val backupDir: File
        get() = File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }

    private val maxAutoBackups = 10

    suspend fun createBackupFile(prefix: String = "moscolaire_backup"): File =
        withContext(Dispatchers.IO) {
            val snapshot = repository.snapshotDatabase()
            val json = serialize(snapshot)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.FRANCE).format(Date())
            val file = File(backupDir, "${prefix}_$stamp.json")
            file.writeText(json, Charsets.UTF_8)
            val dateReadable = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date())
            repository.setParametre(ParamKeys.DERNIERE_SAUVEGARDE, dateReadable)
            rotateBackups()
            file
        }

    suspend fun createAutoBackup() {
        try {
            if (repository.getUtilisateur() != null) {
                createBackupFile("auto_moscolaire")
            }
        } catch (_: Exception) {
            // Ignorer silencieusement à la fermeture en arrière-plan
        }
    }

    suspend fun exportBackupToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = repository.snapshotDatabase()
            val json = serialize(snapshot)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Impossible d'ouvrir la destination")
            val dateReadable = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date())
            repository.setParametre(ParamKeys.DERNIERE_SAUVEGARDE, dateReadable)
        }
    }

    suspend fun restoreFromUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() } ?: error("Impossible de lire le fichier")
            val snapshot = deserialize(text)
            repository.restoreDatabase(snapshot)
        }
    }

    suspend fun restoreFromFile(file: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = deserialize(file.readText(Charsets.UTF_8))
            repository.restoreDatabase(snapshot)
        }
    }

    fun listBackups(): List<BackupEntry> {
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
        return backupDir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                BackupEntry(
                    file = f,
                    name = f.name,
                    dateFormatted = fmt.format(Date(f.lastModified())),
                    sizeKb = maxOf(1L, f.length() / 1024L)
                )
            } ?: emptyList()
    }

    private fun rotateBackups() {
        val files = backupDir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > maxAutoBackups) {
            files.drop(maxAutoBackups).forEach { it.delete() }
        }
    }

    private fun serialize(s: DatabaseSnapshot): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("app", "MoScolaire")
        root.put("timestamp", System.currentTimeMillis())

        root.put("utilisateurs", JSONArray().apply {
            s.utilisateurs.forEach { u ->
                put(JSONObject().apply {
                    put("id", u.id)
                    put("nom_utilisateur", u.nomUtilisateur)
                    put("hash_mot_de_passe", u.hashMotDePasse)
                    put("hash_code_recuperation", u.hashCodeRecuperation)
                    put("date_creation", u.dateCreation)
                })
            }
        })
        root.put("parametres", JSONArray().apply {
            s.parametres.forEach { p ->
                put(JSONObject().apply {
                    put("cle", p.cle)
                    put("valeur", p.valeur)
                })
            }
        })
        root.put("annees", JSONArray().apply {
            s.annees.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("libelle", a.libelle)
                    put("active", a.active)
                })
            }
        })
        root.put("matieres", JSONArray().apply {
            s.matieres.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("nom", m.nom)
                    put("groupe", m.groupe)
                })
            }
        })
        root.put("classes", JSONArray().apply {
            s.classes.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("nom", c.nom)
                    put("niveau", c.niveau)
                    put("annee_scolaire_id", c.anneeScolaireId)
                    put("mode", c.mode)
                    if (c.matiereUniqueId != null) put("matiere_unique_id", c.matiereUniqueId)
                })
            }
        })
        root.put("eleves", JSONArray().apply {
            s.eleves.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("classe_id", e.classeId)
                    put("nom", e.nom)
                    put("prenom", e.prenom)
                    put("sexe", e.sexe)
                    if (e.dateNaissance != null) put("date_naissance", e.dateNaissance)
                    if (e.lieuNaissance != null) put("lieu_naissance", e.lieuNaissance)
                    put("redoublant", e.redoublant)
                    put("inapte_sport", e.inapteSport)
                    put("eleve_special", e.eleveSpecial)
                    if (e.absencesAnnuellesNonJustifiees != null) {
                        put("absences_annuelles_non_justifiees", e.absencesAnnuellesNonJustifiees)
                    }
                    put("ordre", e.ordre)
                })
            }
        })
        root.put("matieres_classes", JSONArray().apply {
            s.matieresClasses.forEach { mc ->
                put(JSONObject().apply {
                    put("id", mc.id)
                    put("classe_id", mc.classeId)
                    put("matiere_id", mc.matiereId)
                    put("coefficient", mc.coefficient)
                    put("nombre_interrogations", mc.nombreInterrogations)
                    put("enseignant", mc.enseignant)
                    put("note_unique", mc.noteUnique)
                    put("mode_interrogations", mc.modeInterrogations)
                })
            }
        })
        root.put("notes", JSONArray().apply {
            s.notes.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("eleve_id", n.eleveId)
                    put("matiere_classe_id", n.matiereClasseId)
                    put("semestre", n.semestre)
                    put("type", n.type)
                    put("valeur", n.valeur)
                    put("absente", n.absente)
                })
            }
        })
        root.put("disciplines", JSONArray().apply {
            s.disciplines.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("eleve_id", d.eleveId)
                    put("semestre", d.semestre)
                    put("absences_justifiees", d.absencesJustifiees)
                    put("absences_non_justifiees", d.absencesNonJustifiees)
                    put("consignes", d.consignes)
                    put("avertissement_conduite", d.avertissementConduite)
                    put("blame_conduite", d.blameConduite)
                    put("exclusion_jours", d.exclusionJours)
                })
            }
        })
        root.put("clotures", JSONArray().apply {
            s.clotures.forEach { cl ->
                put(JSONObject().apply {
                    put("id", cl.id)
                    put("classe_id", cl.classeId)
                    put("semestre", cl.semestre)
                    put("cloture", cl.cloture)
                    if (cl.dateCloture != null) put("date_cloture", cl.dateCloture)
                })
            }
        })
        return root.toString(2)
    }

    private fun deserialize(text: String): DatabaseSnapshot {
        val root = JSONObject(text)
        require(root.optString("app") == "MoScolaire") { "Fichier de sauvegarde MoScolaire invalide." }

        fun <T> readArray(key: String, mapFn: (JSONObject) -> T): List<T> {
            val arr = root.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { mapFn(arr.getJSONObject(it)) }
        }

        return DatabaseSnapshot(
            utilisateurs = readArray("utilisateurs") { o ->
                Utilisateur(
                    id = o.getLong("id"),
                    nomUtilisateur = o.getString("nom_utilisateur"),
                    hashMotDePasse = o.getString("hash_mot_de_passe"),
                    hashCodeRecuperation = o.getString("hash_code_recuperation"),
                    dateCreation = o.optLong("date_creation", System.currentTimeMillis())
                )
            },
            parametres = readArray("parametres") { o ->
                Parametre(o.getString("cle"), o.optString("valeur", ""))
            },
            annees = readArray("annees") { o ->
                AnneeScolaire(
                    id = o.getLong("id"),
                    libelle = o.getString("libelle"),
                    active = o.optBoolean("active", false)
                )
            },
            matieres = readArray("matieres") { o ->
                Matiere(
                    id = o.getLong("id"),
                    nom = o.getString("nom"),
                    groupe = o.optString("groupe", "A")
                )
            },
            classes = readArray("classes") { o ->
                Classe(
                    id = o.getLong("id"),
                    nom = o.getString("nom"),
                    niveau = o.optString("niveau", ""),
                    anneeScolaireId = o.getLong("annee_scolaire_id"),
                    mode = o.optString("mode", Classe.MODE_PROFESSEUR_PRINCIPAL),
                    matiereUniqueId = if (o.has("matiere_unique_id")) o.getLong("matiere_unique_id") else null
                )
            },
            eleves = readArray("eleves") { o ->
                Eleve(
                    id = o.getLong("id"),
                    classeId = o.getLong("classe_id"),
                    nom = o.getString("nom"),
                    prenom = o.optString("prenom", ""),
                    sexe = o.optString("sexe", "M"),
                    dateNaissance = if (o.has("date_naissance")) o.optString("date_naissance") else null,
                    lieuNaissance = if (o.has("lieu_naissance")) o.optString("lieu_naissance") else null,
                    redoublant = o.optBoolean("redoublant", false),
                    inapteSport = o.optBoolean("inapte_sport", false),
                    eleveSpecial = o.optBoolean("eleve_special", false),
                    absencesAnnuellesNonJustifiees = if (o.has("absences_annuelles_non_justifiees")) o.getInt("absences_annuelles_non_justifiees") else null,
                    ordre = o.optInt("ordre", 1)
                )
            },
            matieresClasses = readArray("matieres_classes") { o ->
                MatiereClasse(
                    id = o.getLong("id"),
                    classeId = o.getLong("classe_id"),
                    matiereId = o.getLong("matiere_id"),
                    coefficient = o.optString("coefficient", "1"),
                    nombreInterrogations = o.optInt("nombre_interrogations", 3),
                    enseignant = o.optString("enseignant", ""),
                    noteUnique = o.optBoolean("note_unique", false),
                    modeInterrogations = o.optString("mode_interrogations", MatiereClasse.MODE_I1_IN)
                )
            },
            notes = readArray("notes") { o ->
                NoteEntity(
                    id = o.getLong("id"),
                    eleveId = o.getLong("eleve_id"),
                    matiereClasseId = o.getLong("matiere_classe_id"),
                    semestre = o.getInt("semestre"),
                    type = o.getString("type"),
                    valeur = o.optString("valeur", ""),
                    absente = o.optBoolean("absente", false)
                )
            },
            disciplines = readArray("disciplines") { o ->
                Discipline(
                    id = o.getLong("id"),
                    eleveId = o.getLong("eleve_id"),
                    semestre = o.getInt("semestre"),
                    absencesJustifiees = o.optInt("absences_justifiees", 0),
                    absencesNonJustifiees = o.optInt("absences_non_justifiees", 0),
                    consignes = o.optInt("consignes", 0),
                    avertissementConduite = o.optBoolean("avertissement_conduite", false),
                    blameConduite = o.optBoolean("blame_conduite", false),
                    exclusionJours = o.optInt("exclusion_jours", 0)
                )
            },
            clotures = readArray("clotures") { o ->
                SemestreCloture(
                    id = o.getLong("id"),
                    classeId = o.getLong("classe_id"),
                    semestre = o.getInt("semestre"),
                    cloture = o.optBoolean("cloture", false),
                    dateCloture = if (o.has("date_cloture")) o.optString("date_cloture") else null
                )
            }
        )
    }
}
