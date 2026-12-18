package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupEntry
import com.example.data.backup.BackupManager
import com.example.data.excel.GradeSheetImportPreview
import com.example.data.excel.StudentImportRow
import com.example.data.excel.XlsxManager
import com.example.data.local.MoScolaireDatabase
import com.example.data.model.AnneeScolaire
import com.example.data.model.Classe
import com.example.data.model.Discipline
import com.example.data.model.Eleve
import com.example.data.model.Matiere
import com.example.data.model.MatiereClasse
import com.example.data.model.NoteEntity
import com.example.data.model.SemestreCloture
import com.example.data.model.Utilisateur
import com.example.data.pdf.PdfExporter
import com.example.data.repository.MoScolaireRepository
import com.example.data.security.PasswordHasher
import com.example.domain.GradeCalculator
import com.example.domain.ParamKeys
import com.example.domain.SchoolSettings
import com.example.domain.StudentAnnualResult
import com.example.domain.StudentSemesterResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface AuthState {
    data object Loading : AuthState
    data object NeedsSetup : AuthState
    data class ShowRecoveryCode(val username: String, val code: String) : AuthState
    data class Locked(val username: String) : AuthState
    data object Authenticated : AuthState
}

enum class MainTab(val label: String) {
    ACCUEIL("Accueil"),
    CLASSES("Classes"),
    SAISIE("Saisie"),
    RESULTATS("Résultats")
}

data class MoScolaireDataSnapshot(
    val utilisateur: Utilisateur? = null,
    val settings: SchoolSettings = SchoolSettings(),
    val annees: List<AnneeScolaire> = emptyList(),
    val activeAnnee: AnneeScolaire? = null,
    val matieres: List<Matiere> = emptyList(),
    val classes: List<Classe> = emptyList(),
    val eleves: List<Eleve> = emptyList(),
    val matieresClasses: List<MatiereClasse> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val disciplines: List<Discipline> = emptyList(),
    val clotures: List<SemestreCloture> = emptyList()
) {
    val activeClasses: List<Classe>
        get() = activeAnnee?.let { an -> classes.filter { it.anneeScolaireId == an.id } } ?: classes

    val activeElevesCount: Int
        get() {
            val activeIds = activeClasses.map { it.id }.toSet()
            return eleves.count { it.classeId in activeIds }
        }

    val matieresById: Map<Long, Matiere>
        get() = matieres.associateBy { it.id }

    fun elevesFor(classeId: Long): List<Eleve> =
        eleves.filter { it.classeId == classeId }.sortedBy { it.ordre }

    fun matieresFor(classeId: Long): List<Pair<MatiereClasse, Matiere>> =
        matieresClasses
            .filter { it.classeId == classeId }
            .mapNotNull { mc -> matieresById[mc.matiereId]?.let { mc to it } }
            .sortedWith(compareBy({ it.second.groupe }, { it.second.nom }))

    fun isCloture(classeId: Long, semestre: Int): Boolean =
        clotures.any { it.classeId == classeId && it.semestre == semestre && it.cloture }

    fun clotureInfo(classeId: Long, semestre: Int): SemestreCloture? =
        clotures.firstOrNull { it.classeId == classeId && it.semestre == semestre }

    fun semesterResults(classeId: Long, semestre: Int): List<StudentSemesterResult> {
        val els = elevesFor(classeId)
        val mcs = matieresClasses.filter { it.classeId == classeId }
        val mcIds = mcs.map { it.id }.toSet()
        val classNotes = notes.filter { it.matiereClasseId in mcIds }
        val elIds = els.map { it.id }.toSet()
        val classDisc = disciplines.filter { it.eleveId in elIds }
        return GradeCalculator.computeSemesterResults(
            eleves = els,
            matieresClasse = mcs,
            matieresById = matieresById,
            allNotes = classNotes,
            disciplines = classDisc,
            semestre = semestre,
            settings = settings
        )
    }

    fun annualResults(classeId: Long): List<StudentAnnualResult> {
        val s1 = semesterResults(classeId, 1)
        val s2 = semesterResults(classeId, 2)
        return GradeCalculator.computeAnnualResults(s1, s2, settings)
    }
}

class MoScolaireViewModel(application: Application) : AndroidViewModel(application) {
    private val db = MoScolaireDatabase.getInstance(application)
    val repository = MoScolaireRepository(db)
    private val backupManager = BackupManager(application, repository)

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _selectedTab = MutableStateFlow(MainTab.ACCUEIL)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedClasseId = MutableStateFlow<Long?>(null)
    val selectedClasseId: StateFlow<Long?> = _selectedClasseId.asStateFlow()

    private val _selectedSemestre = MutableStateFlow(1)
    val selectedSemestre: StateFlow<Int> = _selectedSemestre.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _backups = MutableStateFlow<List<BackupEntry>>(emptyList())
    val backups: StateFlow<List<BackupEntry>> = _backups.asStateFlow()

    @Suppress("UNCHECKED_CAST")
    val data: StateFlow<MoScolaireDataSnapshot> = combine(
        repository.utilisateur,
        repository.parametres,
        repository.annees,
        repository.activeAnnee,
        repository.matieres,
        repository.classes,
        repository.eleves,
        repository.matieresClasses,
        repository.notes,
        repository.disciplines,
        repository.clotures
    ) { arr: Array<Any?> ->
        val params = arr[1] as Map<String, String>
        MoScolaireDataSnapshot(
            utilisateur = arr[0] as Utilisateur?,
            settings = SchoolSettings.fromMap(params),
            annees = arr[2] as List<AnneeScolaire>,
            activeAnnee = arr[3] as AnneeScolaire?,
            matieres = arr[4] as List<Matiere>,
            classes = arr[5] as List<Classe>,
            eleves = arr[6] as List<Eleve>,
            matieresClasses = arr[7] as List<MatiereClasse>,
            notes = arr[8] as List<NoteEntity>,
            disciplines = arr[9] as List<Discipline>,
            clotures = arr[10] as List<SemestreCloture>
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MoScolaireDataSnapshot()
    )

    init {
        viewModelScope.launch {
            repository.initDefaults()
            val user = repository.getUtilisateur()
            _authState.value = if (user == null) {
                AuthState.NeedsSetup
            } else {
                AuthState.Locked(user.nomUtilisateur)
            }
            refreshBackups()
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun showMessage(msg: String) {
        _message.value = msg
    }

    fun selectTab(tab: MainTab) {
        _showSettings.value = false
        _selectedTab.value = tab
    }

    fun openSettings(open: Boolean) {
        _showSettings.value = open
        if (open) refreshBackups()
    }

    fun selectClasse(id: Long?) {
        _selectedClasseId.value = id
    }

    fun selectSemestre(sem: Int) {
        _selectedSemestre.value = sem.coerceIn(1, 2)
    }

    fun openClassForGradeEntry(classeId: Long) {
        _selectedClasseId.value = classeId
        _showSettings.value = false
        _selectedTab.value = MainTab.SAISIE
    }

    fun openClassForResults(classeId: Long) {
        _selectedClasseId.value = classeId
        _showSettings.value = false
        _selectedTab.value = MainTab.RESULTATS
    }

    // --- Authentification & Sécurité ---
    fun createAccount(username: String, password: String, confirmPassword: String) {
        val u = username.trim()
        if (u.isEmpty()) {
            showMessage("Veuillez saisir un nom d'utilisateur.")
            return
        }
        if (password.length < 6) {
            showMessage("Le mot de passe doit contenir au moins 6 caractères.")
            return
        }
        if (password != confirmPassword) {
            showMessage("Les mots de passe ne correspondent pas.")
            return
        }
        viewModelScope.launch {
            _authBusy.value = true
            try {
                val (passHash, recCode, recHash) = withContext(Dispatchers.Default) {
                    val code = PasswordHasher.generateRecoveryCode()
                    val normalized = PasswordHasher.normalizeRecoveryCode(code)
                    Triple(PasswordHasher.hash(password), code, PasswordHasher.hash(normalized))
                }
                repository.createUtilisateur(u, passHash, recHash)
                _authState.value = AuthState.ShowRecoveryCode(u, recCode)
            } catch (e: Exception) {
                showMessage("Erreur : ${e.message ?: "création impossible"}")
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun confirmRecoveryCodeSaved() {
        _authState.value = AuthState.Authenticated
    }

    fun login(password: String) {
        if (password.isEmpty()) {
            showMessage("Veuillez saisir votre mot de passe.")
            return
        }
        viewModelScope.launch {
            _authBusy.value = true
            try {
                val user = repository.getUtilisateur()
                if (user == null) {
                    _authState.value = AuthState.NeedsSetup
                    return@launch
                }
                val ok = withContext(Dispatchers.Default) {
                    PasswordHasher.verify(password, user.hashMotDePasse)
                }
                if (ok) {
                    _authState.value = AuthState.Authenticated
                } else {
                    showMessage("Mot de passe incorrect.")
                }
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun lockApp() {
        viewModelScope.launch {
            val user = repository.getUtilisateur()
            if (user != null) _authState.value = AuthState.Locked(user.nomUtilisateur)
        }
    }

    fun resetPasswordWithRecovery(recoveryInput: String, newPassword: String, onSuccess: () -> Unit) {
        if (newPassword.length < 6) {
            showMessage("Le nouveau mot de passe doit contenir au moins 6 caractères.")
            return
        }
        viewModelScope.launch {
            _authBusy.value = true
            try {
                val user = repository.getUtilisateur() ?: return@launch
                val normalized = PasswordHasher.normalizeRecoveryCode(recoveryInput)
                val ok = withContext(Dispatchers.Default) {
                    PasswordHasher.verify(normalized, user.hashCodeRecuperation)
                }
                if (!ok) {
                    showMessage("Code de récupération invalide.")
                    return@launch
                }
                val newHash = withContext(Dispatchers.Default) { PasswordHasher.hash(newPassword) }
                repository.updatePasswordHash(newHash)
                showMessage("Mot de passe réinitialisé avec succès.")
                onSuccess()
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun changePassword(oldPassword: String, newPassword: String, onSuccess: () -> Unit) {
        if (newPassword.length < 6) {
            showMessage("Le nouveau mot de passe doit contenir au moins 6 caractères.")
            return
        }
        viewModelScope.launch {
            val user = repository.getUtilisateur() ?: return@launch
            val ok = withContext(Dispatchers.Default) {
                PasswordHasher.verify(oldPassword, user.hashMotDePasse)
            }
            if (!ok) {
                showMessage("Mot de passe actuel incorrect.")
                return@launch
            }
            val newHash = withContext(Dispatchers.Default) { PasswordHasher.hash(newPassword) }
            repository.updatePasswordHash(newHash)
            showMessage("Mot de passe modifié.")
            onSuccess()
        }
    }

    fun changeUnlockCode(oldCode: String, newCode: String, onSuccess: () -> Unit) {
        if (newCode.trim().length < 4) {
            showMessage("Le code de déblocage doit contenir au moins 4 caractères.")
            return
        }
        viewModelScope.launch {
            val stored = repository.getUnlockCodeHash().orEmpty()
            val ok = withContext(Dispatchers.Default) {
                PasswordHasher.verify(oldCode, stored)
            }
            if (!ok) {
                showMessage("Code de déblocage actuel incorrect.")
                return@launch
            }
            val newHash = withContext(Dispatchers.Default) { PasswordHasher.hash(newCode.trim()) }
            repository.setParametre(ParamKeys.CODE_DEBLOCAGE_HASH, newHash)
            showMessage("Code de déblocage modifié.")
            onSuccess()
        }
    }

    fun unlockSemestre(classeId: Long, semestre: Int, code: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val stored = repository.getUnlockCodeHash().orEmpty()
            val ok = withContext(Dispatchers.Default) {
                PasswordHasher.verify(code.trim(), stored)
            }
            if (ok) {
                repository.setSemestreCloture(classeId, semestre, false)
                showMessage("Semestre $semestre déverrouillé.")
                onResult(true)
            } else {
                showMessage("Code de déblocage incorrect.")
                onResult(false)
            }
        }
    }

    fun lockSemestre(classeId: Long, semestre: Int) {
        viewModelScope.launch {
            repository.setSemestreCloture(classeId, semestre, true)
            showMessage("Semestre $semestre clôturé et verrouillé.")
        }
    }

    // --- Paramètres ---
    fun saveSchoolSettings(updated: SchoolSettings) {
        viewModelScope.launch {
            repository.setParametres(
                mapOf(
                    ParamKeys.MINISTERE to updated.ministere.trim(),
                    ParamKeys.PAYS to updated.pays.trim(),
                    ParamKeys.DEVISE to updated.devise.trim(),
                    ParamKeys.ETABLISSEMENT to updated.etablissement.trim(),
                    ParamKeys.ADRESSE to updated.adresse.trim(),
                    ParamKeys.TELEPHONE to updated.telephone.trim(),
                    ParamKeys.DIRECTEUR to updated.directeur.trim(),
                    ParamKeys.TITRE_SIGNATAIRE to updated.titreSignataire.trim(),
                    ParamKeys.LIEU_BULLETIN to updated.lieuBulletin.trim(),
                    ParamKeys.MOYENNE_PASSAGE to (GradeCalculator.normalizeDecimalText(updated.moyennePassage) ?: "10"),
                    ParamKeys.SEUILS_APPRECIATION to SchoolSettings.appreciationToJson(updated.seuilsAppreciation),
                    ParamKeys.SEUILS_DISTINCTIONS to SchoolSettings.distinctionsToJson(updated.seuilsDistinctions)
                )
            )
            showMessage("Paramètres enregistrés.")
        }
    }

    fun updateAppearance(theme: String, font: String, size: String) {
        viewModelScope.launch {
            repository.setParametres(
                mapOf(
                    ParamKeys.THEME to theme,
                    ParamKeys.POLICE to font,
                    ParamKeys.TAILLE_POLICE to size
                )
            )
        }
    }

    // --- Années scolaires ---
    fun addAnnee(libelle: String, makeActive: Boolean = true) {
        if (libelle.isBlank()) return
        viewModelScope.launch {
            repository.addAnnee(libelle, makeActive)
            showMessage("Année scolaire « $libelle » ajoutée.")
        }
    }

    fun activateAnnee(id: Long) {
        viewModelScope.launch {
            repository.setActiveAnnee(id)
            _selectedClasseId.value = null
            showMessage("Année scolaire activée.")
        }
    }

    fun deleteAnnee(annee: AnneeScolaire) {
        if (annee.active) {
            showMessage("Impossible de supprimer l'année scolaire active.")
            return
        }
        viewModelScope.launch {
            repository.deleteAnnee(annee)
            showMessage("Année supprimée.")
        }
    }

    // --- Matières globales ---
    fun addMatiere(nom: String, groupe: String) {
        if (nom.isBlank()) return
        viewModelScope.launch {
            val id = repository.addMatiere(nom, groupe)
            if (id == -1L) showMessage("Cette matière existe déjà.")
            else showMessage("Matière « ${nom.trim()} » ajoutée.")
        }
    }

    fun deleteMatiere(matiere: Matiere) {
        viewModelScope.launch {
            repository.deleteMatiere(matiere)
            showMessage("Matière supprimée.")
        }
    }

    // --- Classes & configuration ---
    fun saveClasse(classe: Classe, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val activeId = data.value.activeAnnee?.id ?: return@launch
            val savedId = repository.saveClasse(
                if (classe.anneeScolaireId == 0L) classe.copy(anneeScolaireId = activeId) else classe
            )
            _selectedClasseId.value = savedId
            showMessage("Classe « ${classe.nom} » enregistrée.")
            onSaved(savedId)
        }
    }

    fun deleteClasse(classe: Classe) {
        viewModelScope.launch {
            repository.deleteClasse(classe)
            if (_selectedClasseId.value == classe.id) _selectedClasseId.value = null
            showMessage("Classe supprimée.")
        }
    }

    fun saveMatiereClasse(mc: MatiereClasse, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            if (mc.id != 0L && mc.modeInterrogations == MatiereClasse.MODE_MI && !mc.noteUnique) {
                val existingI1 = repository.countExistingI1ToInNotes(mc.id)
                if (existingI1 > 0) {
                    val msg = "Bascule en mode MI refusée : des notes I1..In existent déjà."
                    showMessage(msg)
                    onError(msg)
                    return@launch
                }
            }
            repository.saveMatiereClasse(mc)
            showMessage("Matière configurée.")
        }
    }

    fun deleteMatiereClasse(mc: MatiereClasse) {
        viewModelScope.launch {
            repository.deleteMatiereClasse(mc)
            showMessage("Matière retirée de la classe.")
        }
    }

    // --- Élèves ---
    fun saveEleve(eleve: Eleve) {
        viewModelScope.launch {
            repository.saveEleve(eleve)
            showMessage("Élève enregistré.")
        }
    }

    fun deleteEleve(eleve: Eleve) {
        viewModelScope.launch {
            repository.deleteEleve(eleve)
            showMessage("Élève supprimé.")
        }
    }

    fun moveEleve(classeId: Long, eleveId: Long, delta: Int) {
        viewModelScope.launch { repository.moveEleve(classeId, eleveId, delta) }
    }

    // --- Notes & Discipline ---
    fun saveNote(
        classeId: Long,
        eleveId: Long,
        matiereClasseId: Long,
        semestre: Int,
        type: String,
        value: String,
        absente: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.saveNote(classeId, eleveId, matiereClasseId, semestre, type, value, absente)
            res.onFailure { err -> showMessage(err.message ?: "Erreur d'enregistrement") }
        }
    }

    fun saveDiscipline(discipline: Discipline) {
        viewModelScope.launch {
            repository.saveDiscipline(discipline)
            showMessage("Discipline enregistrée.")
        }
    }

    // --- Import Excel Élèves ---
    suspend fun readStudentsPreview(classeId: Long, uri: Uri): Result<List<StudentImportRow>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sheets = XlsxManager.readWorkbook(getApplication(), uri)
                val first = sheets.firstOrNull() ?: error("Le fichier Excel ne contient aucune feuille.")
                XlsxManager.parseStudentsFromSheet(first, data.value.elevesFor(classeId))
            }
        }

    fun commitStudentImport(classeId: Long, rows: List<StudentImportRow>, onDone: () -> Unit) {
        viewModelScope.launch {
            val elevesToInsert = rows.map { r ->
                Eleve(
                    classeId = classeId,
                    nom = r.nom.trim().uppercase(),
                    prenom = r.prenom.trim(),
                    sexe = r.sexe,
                    dateNaissance = r.dateNaissance.takeIf { it.isNotBlank() },
                    lieuNaissance = r.lieuNaissance.takeIf { it.isNotBlank() }
                )
            }
            repository.insertElevesBatch(classeId, elevesToInsert)
            showMessage("${elevesToInsert.size} élève(s) importé(s).")
            onDone()
        }
    }

    // --- Import Excel Notes multi-feuilles ---
    suspend fun readGradesPreview(classeId: Long, uri: Uri): Result<List<GradeSheetImportPreview>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val snap = data.value
                val sheets = XlsxManager.readWorkbook(getApplication(), uri)
                val mcs = snap.matieresClasses.filter { it.classeId == classeId }
                val counts = mcs.associate { it.id to repository.countExistingI1ToInNotes(it.id) }
                XlsxManager.parseGradeWorkbook(
                    sheets = sheets,
                    matieresClasses = mcs,
                    matieresById = snap.matieresById,
                    eleves = snap.elevesFor(classeId),
                    existingI1CountsByMcId = counts
                )
            }
        }

    fun commitGradesImport(
        classeId: Long,
        semestre: Int,
        previews: List<GradeSheetImportPreview>,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val validSheets = previews.filter { it.blockedReason == null && it.matchedMc != null }
            val notesBatch = mutableListOf<NoteEntity>()
            val bareme = GradeCalculator.parseDecimal(data.value.settings.bareme) ?: java.math.BigDecimal("20")

            for (sheet in validSheets) {
                val mc = sheet.matchedMc ?: continue
                if (sheet.switchesToMiMode) {
                    repository.saveMatiereClasse(mc.copy(modeInterrogations = MatiereClasse.MODE_MI))
                }
                for (row in sheet.parsedRows) {
                    val elId = row.eleveId ?: continue
                    fun push(type: String, raw: String) {
                        val norm = GradeCalculator.normalizeDecimalText(raw)
                        if (norm != null) {
                            val err = GradeCalculator.validateGradeInput(norm, bareme)
                            if (err == null) {
                                notesBatch.add(
                                    NoteEntity(
                                        eleveId = elId,
                                        matiereClasseId = mc.id,
                                        semestre = semestre,
                                        type = type,
                                        valeur = norm,
                                        absente = false
                                    )
                                )
                            }
                        }
                    }
                    if (mc.noteUnique) {
                        push("C", row.c)
                    } else if (sheet.switchesToMiMode || mc.modeInterrogations == MatiereClasse.MODE_MI) {
                        push("MI", row.mi)
                        push("D1", row.d1)
                        push("D2", row.d2)
                    } else {
                        row.iNotes.forEach { (type, value) -> push(type, value) }
                        push("D1", row.d1)
                        push("D2", row.d2)
                    }
                }
            }
            val result = repository.saveNotesBatch(classeId, semestre, notesBatch)
            result.onSuccess {
                showMessage("${notesBatch.size} note(s) importée(s) depuis Excel.")
                onDone()
            }.onFailure { err ->
                showMessage(err.message ?: "Import impossible")
            }
        }
    }

    // --- Exports PDF & Excel ---
    private fun exportDir(): File =
        File(getApplication<Application>().filesDir, "exports").apply { if (!exists()) mkdirs() }

    suspend fun generateBulletinsPdf(classeId: Long, semestre: Int): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val snap = data.value
                val classe = snap.classes.first { it.id == classeId }
                val annee = snap.annees.firstOrNull { it.id == classe.anneeScolaireId }?.libelle ?: "—"
                val safeName = classe.nom.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val file = File(exportDir(), "Bulletins_${safeName}_S${semestre}.pdf")
                PdfExporter.exportBulletinsPdf(
                    context = getApplication(),
                    outputFile = file,
                    classe = classe,
                    anneeLabel = annee,
                    semestre = semestre,
                    settings = snap.settings,
                    s1Results = snap.semesterResults(classeId, 1),
                    s2Results = snap.semesterResults(classeId, 2),
                    annualResults = snap.annualResults(classeId)
                )
                file
            }
        }

    suspend fun generateClassTablePdf(classeId: Long, semestre: Int): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val snap = data.value
                val classe = snap.classes.first { it.id == classeId }
                val annee = snap.annees.firstOrNull { it.id == classe.anneeScolaireId }?.libelle ?: "—"
                val safeName = classe.nom.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val file = File(exportDir(), "Tableau_${safeName}_S${semestre}.pdf")
                PdfExporter.exportClassTablePdf(
                    outputFile = file,
                    classe = classe,
                    anneeLabel = annee,
                    periodLabel = "Semestre $semestre",
                    settings = snap.settings,
                    subjects = snap.matieresFor(classeId),
                    results = snap.semesterResults(classeId, semestre)
                )
                file
            }
        }

    suspend fun generateClassTableXlsx(classeId: Long, semestre: Int): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val snap = data.value
                val classe = snap.classes.first { it.id == classeId }
                val safeName = classe.nom.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val file = File(exportDir(), "Tableau_${safeName}_S${semestre}.xlsx")
                XlsxManager.exportClassSheetXlsx(
                    outputFile = file,
                    className = classe.nom,
                    periodLabel = "Semestre $semestre",
                    results = snap.semesterResults(classeId, semestre),
                    subjects = snap.matieresFor(classeId)
                )
                file
            }
        }

    // --- Sauvegarde & Restauration ---
    fun refreshBackups() {
        _backups.value = backupManager.listBackups()
    }

    fun triggerAutoBackup() {
        viewModelScope.launch {
            backupManager.createAutoBackup()
            refreshBackups()
        }
    }

    fun createManualBackup(onCreated: (File) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { backupManager.createBackupFile("moscolaire_manuel") }
                .onSuccess { file ->
                    refreshBackups()
                    showMessage("Sauvegarde créée : ${file.name}")
                    onCreated(file)
                }
                .onFailure { showMessage("Erreur de sauvegarde : ${it.message}") }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            backupManager.exportBackupToUri(uri)
                .onSuccess { showMessage("Sauvegarde exportée avec succès.") }
                .onFailure { showMessage("Échec de l'export : ${it.message}") }
        }
    }

    fun restoreFromUri(uri: Uri) {
        viewModelScope.launch {
            backupManager.restoreFromUri(uri)
                .onSuccess {
                    val u = repository.getUtilisateur()
                    if (u != null) _authState.value = AuthState.Authenticated
                    showMessage("Données restaurées avec succès.")
                }
                .onFailure { showMessage("Fichier invalide : ${it.message}") }
        }
    }

    fun restoreFromFile(file: File) {
        viewModelScope.launch {
            backupManager.restoreFromFile(file)
                .onSuccess { showMessage("Sauvegarde restaurée.") }
                .onFailure { showMessage("Erreur de restauration : ${it.message}") }
        }
    }
}
