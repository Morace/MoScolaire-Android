package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.excel.StudentImportRow
import com.example.data.excel.XlsxManager
import com.example.data.model.Classe
import com.example.data.model.Eleve
import com.example.data.model.Matiere
import com.example.data.model.MatiereClasse
import com.example.domain.GradeCalculator
import com.example.ui.MoScolaireDataSnapshot
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.SectionCard
import com.example.ui.components.SmallTag
import com.example.ui.components.UnlockSemesterDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassesScreen(
    snapshot: MoScolaireDataSnapshot,
    selectedClasseId: Long?,
    onSelectClasse: (Long?) -> Unit,
    onSaveClasse: (Classe, (Long) -> Unit) -> Unit,
    onDeleteClasse: (Classe) -> Unit,
    onSaveMatiereClasse: (MatiereClasse) -> Unit,
    onDeleteMatiereClasse: (MatiereClasse) -> Unit,
    onSaveEleve: (Eleve) -> Unit,
    onDeleteEleve: (Eleve) -> Unit,
    onMoveEleve: (Long, Long, Int) -> Unit,
    onReadStudentsImport: suspend (Long, Uri) -> Result<List<StudentImportRow>>,
    onCommitStudentsImport: (Long, List<StudentImportRow>, () -> Unit) -> Unit,
    onLockSemestre: (Long, Int) -> Unit,
    onUnlockSemestre: (Long, Int, String, (Boolean) -> Unit) -> Unit,
    onOpenGrades: (Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val activeClasse = selectedClasseId?.let { id -> snapshot.activeClasses.firstOrNull { it.id == id } }
    if (activeClasse != null) {
        BackHandler { onSelectClasse(null) }
        ClassDetailView(
            classe = activeClasse,
            snapshot = snapshot,
            onBack = { onSelectClasse(null) },
            onSaveClasse = { onSaveClasse(it) {} },
            onDeleteClasse = {
                onDeleteClasse(it)
                onSelectClasse(null)
            },
            onSaveMatiereClasse = onSaveMatiereClasse,
            onDeleteMatiereClasse = onDeleteMatiereClasse,
            onSaveEleve = onSaveEleve,
            onDeleteEleve = onDeleteEleve,
            onMoveEleve = onMoveEleve,
            onReadStudentsImport = onReadStudentsImport,
            onCommitStudentsImport = onCommitStudentsImport,
            onLockSemestre = onLockSemestre,
            onUnlockSemestre = onUnlockSemestre,
            onOpenGrades = onOpenGrades,
            onShowMessage = onShowMessage
        )
        return
    }

    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Mes classes")
                        Text(
                            "Année ${snapshot.activeAnnee?.libelle ?: "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("add_class_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Nouvelle classe")
            }
        }
    ) { padding ->
        if (snapshot.activeClasses.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                EmptyStateBox(
                    icon = Icons.Outlined.Class,
                    title = "Aucune classe pour cette année",
                    subtitle = "Créez votre première classe pour ajouter vos élèves, configurer les coefficients et saisir les notes.",
                    actionLabel = "Créer une classe",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(snapshot.activeClasses, key = { it.id }) { cl ->
                    val eleveCount = snapshot.elevesFor(cl.id).size
                    val matCount = snapshot.matieresFor(cl.id).size
                    val s1Lock = snapshot.isCloture(cl.id, 1)
                    val s2Lock = snapshot.isCloture(cl.id, 2)
                    val modeLabel = if (cl.mode == Classe.MODE_PROFESSEUR_PRINCIPAL) {
                        "Professeur principal"
                    } else {
                        "Ma matière"
                    }
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectClasse(cl.id) }
                            .testTag("class_card_${cl.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cl.nom, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "${cl.niveau.ifBlank { "Niveau non précisé" }} • $modeLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (s1Lock || s2Lock) {
                                    SmallTag(
                                        text = listOfNotNull("S1".takeIf { s1Lock }, "S2".takeIf { s2Lock }).joinToString(" & ") + " clos",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmallTag(
                                    text = "$eleveCount élève(s)",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                SmallTag(text = "$matCount matière(s)")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ClassFormDialog(
            initial = null,
            matieres = snapshot.matieres,
            onDismiss = { showCreateDialog = false },
            onSave = { classe ->
                onSaveClasse(classe) { id ->
                    showCreateDialog = false
                    onSelectClasse(id)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassDetailView(
    classe: Classe,
    snapshot: MoScolaireDataSnapshot,
    onBack: () -> Unit,
    onSaveClasse: (Classe) -> Unit,
    onDeleteClasse: (Classe) -> Unit,
    onSaveMatiereClasse: (MatiereClasse) -> Unit,
    onDeleteMatiereClasse: (MatiereClasse) -> Unit,
    onSaveEleve: (Eleve) -> Unit,
    onDeleteEleve: (Eleve) -> Unit,
    onMoveEleve: (Long, Long, Int) -> Unit,
    onReadStudentsImport: suspend (Long, Uri) -> Result<List<StudentImportRow>>,
    onCommitStudentsImport: (Long, List<StudentImportRow>, () -> Unit) -> Unit,
    onLockSemestre: (Long, Int) -> Unit,
    onUnlockSemestre: (Long, Int, String, (Boolean) -> Unit) -> Unit,
    onOpenGrades: (Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var showEditClass by remember { mutableStateOf(false) }
    var showDeleteClass by remember { mutableStateOf(false) }
    var showEleveDialog by remember { mutableStateOf<Eleve?>(null) }
    var showNewEleve by remember { mutableStateOf(false) }
    var eleveToDelete by remember { mutableStateOf<Eleve?>(null) }
    var showAddMatiereClasse by remember { mutableStateOf(false) }
    var editMatiereClasse by remember { mutableStateOf<Pair<MatiereClasse, Matiere>?>(null) }
    var unlockSemesterTarget by remember { mutableStateOf<Int?>(null) }
    var importPreview by remember { mutableStateOf<List<StudentImportRow>?>(null) }

    val scope = rememberCoroutineScope()
    val eleves = snapshot.elevesFor(classe.id)
    val matieresClasse = snapshot.matieresFor(classe.id)

    val xlsxPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onReadStudentsImport(classe.id, uri)
                    .onSuccess { rows ->
                        if (rows.isEmpty()) onShowMessage("Aucun élève détecté dans le fichier.")
                        else importPreview = rows
                    }
                    .onFailure { onShowMessage("Erreur lecture Excel : ${it.message}") }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = {
                    Column {
                        Text(classe.nom)
                        Text(
                            if (classe.mode == Classe.MODE_PROFESSEUR_PRINCIPAL) "Professeur principal" else "Ma matière",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onOpenGrades(classe.id) }) {
                        Icon(Icons.Outlined.EditNote, contentDescription = "Saisir les notes")
                    }
                    IconButton(onClick = { showEditClass = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Modifier la classe")
                    }
                    IconButton(onClick = { showDeleteClass = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Supprimer la classe")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryTabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text("Élèves (${eleves.size})") }
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text("Matières (${matieresClasse.size})") }
                )
                Tab(
                    selected = tabIndex == 2,
                    onClick = { tabIndex = 2 },
                    text = { Text("Clôture") }
                )
            }

            when (tabIndex) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { showNewEleve = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_student_button")
                                ) {
                                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ajouter")
                                }
                                OutlinedButton(
                                    onClick = {
                                        xlsxPicker.launch(
                                            arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("import_students_excel_button")
                                ) {
                                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Excel .xlsx")
                                }
                            }
                        }

                        if (eleves.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Outlined.PersonAdd,
                                    title = "Aucun élève inscrit",
                                    subtitle = "Ajoutez vos élèves manuellement ou importez une liste Excel (.xlsx)."
                                )
                            }
                        } else {
                            itemsIndexed(eleves, key = { _, el -> el.id }) { idx, el ->
                                SectionCard(contentPadding = PaddingValues(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                "${el.ordre}",
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(el.nomComplet, style = MaterialTheme.typography.titleMedium)
                                            Spacer(Modifier.height(3.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                SmallTag(
                                                    text = if (el.sexe == "F") "Fille" else "Garçon",
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (el.redoublant) SmallTag("Red.", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                                if (el.inapteSport) SmallTag("Inapte EPS")
                                                if (el.eleveSpecial) SmallTag("Spécial")
                                            }
                                        }
                                        IconButton(
                                            onClick = { onMoveEleve(classe.id, el.id, -1) },
                                            enabled = idx > 0
                                        ) {
                                            Icon(Icons.Outlined.ArrowUpward, contentDescription = "Monter", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onMoveEleve(classe.id, el.id, 1) },
                                            enabled = idx < eleves.lastIndex
                                        ) {
                                            Icon(Icons.Outlined.ArrowDownward, contentDescription = "Descendre", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { showEleveDialog = el }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Modifier", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { eleveToDelete = el }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Supprimer", tint = StatusError, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Button(
                                onClick = { showAddMatiereClasse = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_class_subject_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Associer une matière")
                            }
                        }
                        if (matieresClasse.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Outlined.Book,
                                    title = "Aucune matière configurée",
                                    subtitle = "Associez les matières (Français, Maths, Conduite…) avec leurs coefficients et nombre d'interrogations."
                                )
                            }
                        } else {
                            items(matieresClasse, key = { it.first.id }) { (mc, mat) ->
                                SectionCard(contentPadding = PaddingValues(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(mat.nom, style = MaterialTheme.typography.titleMedium)
                                                SmallTag("Bloc ${mat.groupe}")
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            val info = if (mc.noteUnique) {
                                                "Note unique (C/20) • Coef 1"
                                            } else {
                                                val mode = if (mc.modeInterrogations == MatiereClasse.MODE_MI) "Mode MI direct" else "${mc.nombreInterrogations} interros"
                                                "Coef ${mc.coefficient.replace('.', ',')} • $mode"
                                            }
                                            Text(
                                                info,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (mc.enseignant.isNotBlank()) {
                                                Text(
                                                    "Prof : ${mc.enseignant}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = { editMatiereClasse = mc to mat }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Configurer")
                                        }
                                        IconButton(onClick = { onDeleteMatiereClasse(mc) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Retirer", tint = StatusError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "La clôture verrouille définitivement les notes du semestre. Le déverrouillage exige votre code de déblocage (par défaut : Momo).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(1, 2).forEach { sem ->
                            val info = snapshot.clotureInfo(classe.id, sem)
                            val locked = info?.cloture == true
                            SectionCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                        contentDescription = null,
                                        tint = if (locked) StatusError else StatusSuccess,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Semestre $sem", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            if (locked) "Clôturé le ${info?.dateCloture ?: "—"}" else "Ouvert à la saisie",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (locked) StatusError else StatusSuccess
                                        )
                                    }
                                    if (locked) {
                                        OutlinedButton(onClick = { unlockSemesterTarget = sem }) {
                                            Text("Déverrouiller")
                                        }
                                    } else {
                                        Button(onClick = { onLockSemestre(classe.id, sem) }) {
                                            Text("Clôturer")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditClass) {
        ClassFormDialog(
            initial = classe,
            matieres = snapshot.matieres,
            onDismiss = { showEditClass = false },
            onSave = {
                onSaveClasse(it)
                showEditClass = false
            }
        )
    }
    if (showDeleteClass) {
        ConfirmDeleteDialog(
            title = "Supprimer ${classe.nom} ?",
            message = "Tous les élèves, notes et disciplines de cette classe seront supprimés.",
            onDismiss = { showDeleteClass = false },
            onConfirm = {
                showDeleteClass = false
                onDeleteClasse(classe)
            }
        )
    }
    if (showNewEleve || showEleveDialog != null) {
        StudentFormDialog(
            classeId = classe.id,
            initial = showEleveDialog,
            onDismiss = {
                showNewEleve = false
                showEleveDialog = null
            },
            onSave = {
                onSaveEleve(it)
                showNewEleve = false
                showEleveDialog = null
            }
        )
    }
    eleveToDelete?.let { el ->
        ConfirmDeleteDialog(
            title = "Supprimer ${el.nomComplet} ?",
            message = "Ses notes et données de discipline seront supprimées.",
            onDismiss = { eleveToDelete = null },
            onConfirm = {
                onDeleteEleve(el)
                eleveToDelete = null
            }
        )
    }
    if (showAddMatiereClasse) {
        val usedIds = matieresClasse.map { it.second.id }.toSet()
        val available = snapshot.matieres.filter { it.id !in usedIds }
        ClassSubjectFormDialog(
            classeId = classe.id,
            availableMatieres = available,
            existing = null,
            onDismiss = { showAddMatiereClasse = false },
            onSave = {
                onSaveMatiereClasse(it)
                showAddMatiereClasse = false
            }
        )
    }
    editMatiereClasse?.let { (mc, mat) ->
        ClassSubjectFormDialog(
            classeId = classe.id,
            availableMatieres = listOf(mat),
            existing = mc to mat,
            onDismiss = { editMatiereClasse = null },
            onSave = {
                onSaveMatiereClasse(it)
                editMatiereClasse = null
            }
        )
    }
    unlockSemesterTarget?.let { sem ->
        UnlockSemesterDialog(
            semestre = sem,
            onDismiss = { unlockSemesterTarget = null },
            onConfirm = { code ->
                onUnlockSemestre(classe.id, sem, code) { ok ->
                    if (ok) unlockSemesterTarget = null
                }
            }
        )
    }
    importPreview?.let { initialRows ->
        StudentImportPreviewDialog(
            initialRows = initialRows,
            existingKeys = eleves.map {
                "${GradeCalculator.normalizeText(it.nom)}|${GradeCalculator.normalizeText(it.prenom)}"
            }.toSet(),
            onDismiss = { importPreview = null },
            onConfirm = { cleanRows ->
                onCommitStudentsImport(classe.id, cleanRows) {
                    importPreview = null
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassFormDialog(
    initial: Classe?,
    matieres: List<Matiere>,
    onDismiss: () -> Unit,
    onSave: (Classe) -> Unit
) {
    var nom by remember { mutableStateOf(initial?.nom ?: "") }
    var niveau by remember { mutableStateOf(initial?.niveau ?: "") }
    var mode by remember { mutableStateOf(initial?.mode ?: Classe.MODE_PROFESSEUR_PRINCIPAL) }
    var selectedMatId by remember { mutableStateOf(initial?.matiereUniqueId ?: matieres.firstOrNull()?.id) }
    var matMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouvelle classe" else "Modifier la classe") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nom,
                    onValueChange = { nom = it },
                    label = { Text("Nom de la classe (ex. 3ème A)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("class_name_input")
                )
                OutlinedTextField(
                    value = niveau,
                    onValueChange = { niveau = it },
                    label = { Text("Niveau (ex. 3ème, Tle D)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Mode de gestion", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == Classe.MODE_PROFESSEUR_PRINCIPAL,
                        onClick = { mode = Classe.MODE_PROFESSEUR_PRINCIPAL },
                        label = { Text("Prof. principal") }
                    )
                    FilterChip(
                        selected = mode == Classe.MODE_MA_MATIERE,
                        onClick = { mode = Classe.MODE_MA_MATIERE },
                        label = { Text("Ma matière") }
                    )
                }
                if (mode == Classe.MODE_MA_MATIERE && matieres.isNotEmpty()) {
                    val selectedMat = matieres.firstOrNull { it.id == selectedMatId }
                    ExposedDropdownMenuBox(
                        expanded = matMenuOpen,
                        onExpandedChange = { matMenuOpen = !matMenuOpen }
                    ) {
                        OutlinedTextField(
                            value = selectedMat?.nom ?: "Choisir une matière",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Matière enseignée") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(matMenuOpen) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = matMenuOpen,
                            onDismissRequest = { matMenuOpen = false }
                        ) {
                            matieres.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("${m.nom} (Bloc ${m.groupe})") },
                                    onClick = {
                                        selectedMatId = m.id
                                        matMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val c = Classe(
                        id = initial?.id ?: 0L,
                        nom = nom.trim(),
                        niveau = niveau.trim(),
                        anneeScolaireId = initial?.anneeScolaireId ?: 0L,
                        mode = mode,
                        matiereUniqueId = if (mode == Classe.MODE_MA_MATIERE) selectedMatId else null
                    )
                    onSave(c)
                },
                enabled = nom.isNotBlank() && (mode == Classe.MODE_PROFESSEUR_PRINCIPAL || selectedMatId != null),
                modifier = Modifier.testTag("save_class_button")
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun StudentFormDialog(
    classeId: Long,
    initial: Eleve?,
    onDismiss: () -> Unit,
    onSave: (Eleve) -> Unit
) {
    var nom by remember { mutableStateOf(initial?.nom ?: "") }
    var prenom by remember { mutableStateOf(initial?.prenom ?: "") }
    var sexe by remember { mutableStateOf(initial?.sexe ?: "M") }
    var dateNaissance by remember { mutableStateOf(initial?.dateNaissance ?: "") }
    var lieuNaissance by remember { mutableStateOf(initial?.lieuNaissance ?: "") }
    var redoublant by remember { mutableStateOf(initial?.redoublant ?: false) }
    var inapteSport by remember { mutableStateOf(initial?.inapteSport ?: false) }
    var eleveSpecial by remember { mutableStateOf(initial?.eleveSpecial ?: false) }
    var absAnnuelles by remember { mutableStateOf(initial?.absencesAnnuellesNonJustifiees?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Ajouter un élève" else "Modifier l'élève") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nom,
                    onValueChange = { nom = it },
                    label = { Text("Nom *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_nom_input")
                )
                OutlinedTextField(
                    value = prenom,
                    onValueChange = { prenom = it },
                    label = { Text("Prénom(s) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_prenom_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(selected = sexe == "M", onClick = { sexe = "M" }, label = { Text("Masculin (M)") })
                    FilterChip(selected = sexe == "F", onClick = { sexe = "F" }, label = { Text("Féminin (F)") })
                }
                OutlinedTextField(
                    value = dateNaissance,
                    onValueChange = { dateNaissance = it },
                    label = { Text("Date de naissance (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lieuNaissance,
                    onValueChange = { lieuNaissance = it },
                    label = { Text("Lieu de naissance (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = absAnnuelles,
                    onValueChange = { absAnnuelles = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Abs. annuelles non justifiées (h)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = redoublant, onCheckedChange = { redoublant = it })
                    Text("Redoublant(e)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = inapteSport, onCheckedChange = { inapteSport = it })
                    Text("Inapte au sport (exclut EPS)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = eleveSpecial, onCheckedChange = { eleveSpecial = it })
                    Text("Élève spécial (saisie libre)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        Eleve(
                            id = initial?.id ?: 0L,
                            classeId = classeId,
                            nom = nom.trim().uppercase(),
                            prenom = prenom.trim(),
                            sexe = sexe,
                            dateNaissance = dateNaissance.trim().takeIf { it.isNotEmpty() },
                            lieuNaissance = lieuNaissance.trim().takeIf { it.isNotEmpty() },
                            redoublant = redoublant,
                            inapteSport = inapteSport,
                            eleveSpecial = eleveSpecial,
                            absencesAnnuellesNonJustifiees = absAnnuelles.toIntOrNull(),
                            ordre = initial?.ordre ?: 1
                        )
                    )
                },
                enabled = nom.isNotBlank() && prenom.isNotBlank(),
                modifier = Modifier.testTag("save_student_button")
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassSubjectFormDialog(
    classeId: Long,
    availableMatieres: List<Matiere>,
    existing: Pair<MatiereClasse, Matiere>?,
    onDismiss: () -> Unit,
    onSave: (MatiereClasse) -> Unit
) {
    var selectedMat by remember { mutableStateOf(existing?.second ?: availableMatieres.firstOrNull()) }
    var menuOpen by remember { mutableStateOf(false) }
    var coef by remember { mutableStateOf(existing?.first?.coefficient ?: "1") }
    var nbInterro by remember { mutableIntStateOf(existing?.first?.nombreInterrogations ?: 3) }
    var enseignant by remember { mutableStateOf(existing?.first?.enseignant ?: "") }
    var noteUnique by remember {
        mutableStateOf(existing?.first?.noteUnique ?: (existing?.second?.groupe == "C"))
    }
    var modeInterro by remember {
        mutableStateOf(existing?.first?.modeInterrogations ?: MatiereClasse.MODE_I1_IN)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Associer une matière" else existing.second.nom) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (availableMatieres.isEmpty()) {
                    Text("Toutes les matières globales sont déjà associées à cette classe. Ajoutez-en dans Paramètres > Matières.")
                } else {
                    if (existing == null) {
                        ExposedDropdownMenuBox(
                            expanded = menuOpen,
                            onExpandedChange = { menuOpen = !menuOpen }
                        ) {
                            OutlinedTextField(
                                value = selectedMat?.nom ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Matière") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menuOpen) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                availableMatieres.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text("${m.nom} (Bloc ${m.groupe})") },
                                        onClick = {
                                            selectedMat = m
                                            noteUnique = m.groupe == "C"
                                            menuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = noteUnique, onCheckedChange = { noteUnique = it })
                        Text("Note unique sur 20 (Conduite / EPS, coef 1)")
                    }
                    if (!noteUnique) {
                        OutlinedTextField(
                            value = coef,
                            onValueChange = { coef = it },
                            label = { Text("Coefficient (ex. 2 ou 1.5)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Mode des interrogations", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = modeInterro == MatiereClasse.MODE_I1_IN,
                                onClick = { modeInterro = MatiereClasse.MODE_I1_IN },
                                label = { Text("I1..In") }
                            )
                            FilterChip(
                                selected = modeInterro == MatiereClasse.MODE_MI,
                                onClick = { modeInterro = MatiereClasse.MODE_MI },
                                label = { Text("MI direct") }
                            )
                        }
                        if (modeInterro == MatiereClasse.MODE_I1_IN) {
                            Text("Nombre d'interrogations", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4).forEach { n ->
                                    FilterChip(
                                        selected = nbInterro == n,
                                        onClick = { nbInterro = n },
                                        label = { Text("$n") }
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = enseignant,
                        onValueChange = { enseignant = it },
                        label = { Text("Nom de l'enseignant (optionnel)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val mat = selectedMat
            val coefOk = noteUnique || ((GradeCalculator.parseDecimal(coef)?.toDouble() ?: 0.0) > 0.0)
            Button(
                onClick = {
                    if (mat != null) {
                        onSave(
                            MatiereClasse(
                                id = existing?.first?.id ?: 0L,
                                classeId = classeId,
                                matiereId = mat.id,
                                coefficient = if (noteUnique) "1" else coef,
                                nombreInterrogations = nbInterro,
                                enseignant = enseignant.trim(),
                                noteUnique = noteUnique,
                                modeInterrogations = if (noteUnique) MatiereClasse.MODE_I1_IN else modeInterro
                            )
                        )
                    }
                },
                enabled = mat != null && coefOk
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun StudentImportPreviewDialog(
    initialRows: List<StudentImportRow>,
    existingKeys: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<StudentImportRow>) -> Unit
) {
    var rows by remember { mutableStateOf(initialRows) }
    val errCount = rows.count { it.error != null }

    fun revalidate(updated: List<StudentImportRow>) {
        rows = XlsxManager.validateStudentImportRows(updated, existingKeys)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aperçu import élèves (${rows.size})") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    if (errCount == 0) "Aucune erreur détectée. Prêt à importer."
                    else "$errCount erreur(s) restante(s) : corrigez ou supprimez les lignes en rouge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (errCount == 0) StatusSuccess else StatusError,
                    fontWeight = FontWeight.SemiBold
                )
                rows.forEachIndexed { idx, r ->
                    Surface(
                        color = if (r.error != null) StatusError.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Ligne ${r.rowNumber}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                if (r.error != null) {
                                    Text(r.error, style = MaterialTheme.typography.labelSmall, color = StatusError)
                                }
                                IconButton(
                                    onClick = { revalidate(rows.toMutableList().apply { removeAt(idx) }) }
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Retirer", tint = StatusError, modifier = Modifier.size(18.dp))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = r.nom,
                                    onValueChange = { v ->
                                        revalidate(rows.toMutableList().apply { this[idx] = r.copy(nom = v) })
                                    },
                                    label = { Text("Nom") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = r.prenom,
                                    onValueChange = { v ->
                                        revalidate(rows.toMutableList().apply { this[idx] = r.copy(prenom = v) })
                                    },
                                    label = { Text("Prénom") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = r.sexe == "M",
                                    onClick = { revalidate(rows.toMutableList().apply { this[idx] = r.copy(sexe = "M") }) },
                                    label = { Text("M") }
                                )
                                FilterChip(
                                    selected = r.sexe == "F",
                                    onClick = { revalidate(rows.toMutableList().apply { this[idx] = r.copy(sexe = "F") }) },
                                    label = { Text("F") }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(rows) },
                enabled = rows.isNotEmpty() && errCount == 0
            ) { Text("Importer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
