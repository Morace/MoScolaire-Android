package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.excel.GradeSheetImportPreview
import com.example.data.model.Discipline
import com.example.data.model.Matiere
import com.example.data.model.MatiereClasse
import com.example.domain.GradeCalculator
import com.example.domain.SubjectEvaluation
import com.example.ui.MoScolaireDataSnapshot
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.GradePill
import com.example.ui.components.SectionCard
import com.example.ui.components.SmallTag
import com.example.ui.components.UnlockSemesterDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradeEntryScreen(
    snapshot: MoScolaireDataSnapshot,
    selectedClasseId: Long?,
    selectedSemestre: Int,
    onSelectClasse: (Long) -> Unit,
    onSelectSemestre: (Int) -> Unit,
    onSaveNote: (Long, Long, Long, Int, String, String, Boolean) -> Unit,
    onSaveDiscipline: (Discipline) -> Unit,
    onUnlockSemestre: (Long, Int, String, (Boolean) -> Unit) -> Unit,
    onReadGradesImport: suspend (Long, Uri) -> Result<List<GradeSheetImportPreview>>,
    onCommitGradesImport: (Long, Int, List<GradeSheetImportPreview>, () -> Unit) -> Unit,
    onGoToClasses: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val activeClasses = snapshot.activeClasses
    val activeClasse = activeClasses.firstOrNull { it.id == selectedClasseId } ?: activeClasses.firstOrNull()

    LaunchedEffect(activeClasse?.id) {
        if (activeClasse != null && selectedClasseId != activeClasse.id) {
            onSelectClasse(activeClasse.id)
        }
    }

    var classMenuOpen by remember { mutableStateOf(false) }
    var studentIndex by remember(activeClasse?.id) { mutableIntStateOf(0) }
    var showProgressDialog by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var missingWarningTarget by remember { mutableStateOf<Int?>(null) }
    var gradeImportPreview by remember { mutableStateOf<List<GradeSheetImportPreview>?>(null) }
    val scope = rememberCoroutineScope()

    val xlsxPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val cid = activeClasse?.id ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                onReadGradesImport(cid, uri)
                    .onSuccess { previews ->
                        if (previews.isEmpty()) onShowMessage("Aucune feuille exploitable trouvée.")
                        else gradeImportPreview = previews
                    }
                    .onFailure { onShowMessage("Erreur import Excel : ${it.message}") }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saisie des notes") },
                actions = {
                    if (activeClasse != null) {
                        IconButton(
                            onClick = {
                                xlsxPicker.launch(
                                    arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                )
                            },
                            modifier = Modifier.testTag("import_grades_excel_button")
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = "Importer Excel notes")
                        }
                        IconButton(
                            onClick = { showProgressDialog = true },
                            modifier = Modifier.testTag("view_progress_button")
                        ) {
                            Icon(Icons.Outlined.Checklist, contentDescription = "Voir la progression")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (activeClasse == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                EmptyStateBox(
                    icon = Icons.Outlined.EditNote,
                    title = "Aucune classe disponible",
                    subtitle = "Créez d'abord une classe et ajoutez vos élèves pour saisir les notes.",
                    actionLabel = "Gérer les classes",
                    onAction = onGoToClasses
                )
            }
            return@Scaffold
        }

        val eleves = snapshot.elevesFor(activeClasse.id)
        val semResults = remember(activeClasse.id, selectedSemestre, snapshot.notes, snapshot.eleves, snapshot.matieresClasses, snapshot.disciplines, snapshot.settings) {
            snapshot.semesterResults(activeClasse.id, selectedSemestre)
        }
        val locked = snapshot.isCloture(activeClasse.id, selectedSemestre)
        val bareme = GradeCalculator.parseDecimal(snapshot.settings.bareme) ?: BigDecimal("20")

        val safeIdx = if (eleves.isEmpty()) 0 else studentIndex.coerceIn(0, eleves.lastIndex)
        val currentResult = semResults.firstOrNull { it.eleve.id == eleves.getOrNull(safeIdx)?.id }
        val completedCount = semResults.count { it.complete }
        val progress = if (semResults.isEmpty()) 0f else completedCount.toFloat() / semResults.size.toFloat()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sélecteurs Classe + Semestre
            item {
                SectionCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = classMenuOpen,
                            onExpandedChange = { classMenuOpen = !classMenuOpen },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = activeClasse.nom,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Classe") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(classMenuOpen) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = classMenuOpen,
                                onDismissRequest = { classMenuOpen = false }
                            ) {
                                activeClasses.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c.nom) },
                                        onClick = {
                                            onSelectClasse(c.id)
                                            classMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = selectedSemestre == 1,
                                onClick = { onSelectSemestre(1) },
                                label = { Text("S1") }
                            )
                            FilterChip(
                                selected = selectedSemestre == 2,
                                onClick = { onSelectSemestre(2) },
                                label = { Text("S2") }
                            )
                        }
                    }

                    if (semResults.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Progression : $completedCount / ${semResults.size} élèves complets",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { showProgressDialog = true }) {
                                Text("Détails")
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (locked) {
                item {
                    Surface(
                        color = StatusError.copy(alpha = 0.10f),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = StatusError)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Semestre $selectedSemestre clôturé",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StatusError
                                )
                                Text(
                                    "Lecture seule. Déverrouillez pour modifier.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            OutlinedButton(onClick = { showUnlockDialog = true }) {
                                Text("Débloquer")
                            }
                        }
                    }
                }
            }

            if (eleves.isEmpty()) {
                item {
                    EmptyStateBox(
                        icon = Icons.Outlined.EditNote,
                        title = "Aucun élève dans ${activeClasse.nom}",
                        subtitle = "Ajoutez des élèves dans l'onglet Classes pour commencer la saisie."
                    )
                }
            } else if (currentResult != null) {
                // Carte élève actif + navigation
                item {
                    SectionCard(contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Élève ${safeIdx + 1} sur ${eleves.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(currentResult.eleve.nomComplet, style = MaterialTheme.typography.titleLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallTag(if (currentResult.eleve.sexe == "F") "Fille" else "Garçon")
                                    if (currentResult.eleve.inapteSport) SmallTag("Inapte EPS")
                                    if (currentResult.eleve.eleveSpecial) SmallTag("Élève spécial")
                                    if (currentResult.complete) {
                                        SmallTag("Complet", StatusSuccess.copy(alpha = 0.14f), StatusSuccess)
                                    } else {
                                        SmallTag("Incomplet", StatusWarning.copy(alpha = 0.16f), StatusWarning)
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Moyenne", style = MaterialTheme.typography.labelSmall)
                                GradePill(
                                    text = GradeCalculator.format2(currentResult.moyenneExact),
                                    valueForColor = currentResult.moyenneDisplay?.toDouble()
                                )
                            }
                        }
                    }
                }

                // Matières en cartes
                if (currentResult.subjects.isEmpty()) {
                    item {
                        EmptyStateBox(
                            icon = Icons.Outlined.EditNote,
                            title = "Aucune matière configurée",
                            subtitle = "Configurez les matières de cette classe avant la saisie des notes."
                        )
                    }
                } else {
                    items(currentResult.subjects, key = { "${currentResult.eleve.id}_${it.matiereClasse.id}_$selectedSemestre" }) { eval ->
                        val studentNotes = snapshot.notes.filter {
                            it.eleveId == currentResult.eleve.id &&
                                it.matiereClasseId == eval.matiereClasse.id &&
                                it.semestre == selectedSemestre
                        }
                        SubjectGradeCard(
                            eval = eval,
                            notesByType = studentNotes.associateBy { it.type },
                            locked = locked,
                            bareme = bareme,
                            onSave = { type, value, absente ->
                                onSaveNote(
                                    activeClasse.id,
                                    currentResult.eleve.id,
                                    eval.matiereClasse.id,
                                    selectedSemestre,
                                    type,
                                    value,
                                    absente
                                )
                            }
                        )
                    }
                }

                // Surveillance & Discipline
                item {
                    DisciplineCard(
                        eleveId = currentResult.eleve.id,
                        semestre = selectedSemestre,
                        initial = currentResult.discipline,
                        onSave = onSaveDiscipline
                    )
                }

                // Navigation Précédent / Suivant / Terminer
                item {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (safeIdx > 0) studentIndex = safeIdx - 1 },
                            enabled = safeIdx > 0,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("prev_student_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Précédent")
                        }
                        val isLast = safeIdx >= eleves.lastIndex
                        Button(
                            onClick = {
                                val nextIdx = if (isLast) -1 else safeIdx + 1
                                if (!currentResult.complete && !currentResult.eleve.eleveSpecial) {
                                    missingWarningTarget = nextIdx
                                } else {
                                    if (isLast) onShowMessage("Saisie terminée ($completedCount/${semResults.size} élèves complets).")
                                    else studentIndex = nextIdx
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("next_student_button")
                        ) {
                            Text(if (isLast) "Terminer" else "Suivant")
                            if (!isLast) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    // Avertissement notes manquantes
    missingWarningTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { missingWarningTarget = null },
            icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = StatusWarning) },
            title = { Text("Notes incomplètes") },
            text = { Text("Certaines notes manquent encore pour cet élève (hors EPS si inapte). Voulez-vous continuer quand même ?") },
            confirmButton = {
                Button(onClick = {
                    missingWarningTarget = null
                    if (target == -1) onShowMessage("Saisie enregistrée (avec notes manquantes).")
                    else studentIndex = target
                }) { Text("Continuer") }
            },
            dismissButton = {
                TextButton(onClick = { missingWarningTarget = null }) { Text("Rester ici") }
            }
        )
    }

    // Modale de progression
    if (showProgressDialog && activeClasse != null) {
        val semResults = snapshot.semesterResults(activeClasse.id, selectedSemestre)
        AlertDialog(
            onDismissRequest = { showProgressDialog = false },
            title = { Text("Progression — ${activeClasse.nom} (S$selectedSemestre)") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    semResults.forEachIndexed { idx, res ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    studentIndex = idx
                                    showProgressDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (res.complete) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = if (res.complete) StatusSuccess else StatusWarning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(res.eleve.nomComplet, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (res.complete) "Complet • Moy : ${GradeCalculator.format2(res.moyenneExact)}"
                                        else "Incomplet • Moy partielle : ${GradeCalculator.format2(res.moyenneExact)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showProgressDialog = false }) { Text("Fermer") } }
        )
    }

    if (showUnlockDialog && activeClasse != null) {
        UnlockSemesterDialog(
            semestre = selectedSemestre,
            onDismiss = { showUnlockDialog = false },
            onConfirm = { code ->
                onUnlockSemestre(activeClasse.id, selectedSemestre, code) { ok ->
                    if (ok) showUnlockDialog = false
                }
            }
        )
    }

    gradeImportPreview?.let { previews ->
        if (activeClasse != null) {
            AlertDialog(
                onDismissRequest = { gradeImportPreview = null },
                title = { Text("Import notes Excel (S$selectedSemestre)") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        previews.forEach { p ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (p.blockedReason != null) StatusError.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Feuille : ${p.sheetName}", style = MaterialTheme.typography.titleSmall)
                                    if (p.blockedReason != null) {
                                        Text(p.blockedReason, style = MaterialTheme.typography.bodySmall, color = StatusError)
                                    } else {
                                        val matchedCount = p.parsedRows.count { it.eleveId != null }
                                        Text(
                                            "Matière : ${p.matchedMatiere?.nom} • $matchedCount / ${p.parsedRows.size} élève(s) reconnus",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusSuccess
                                        )
                                        if (p.switchesToMiMode) {
                                            Text(
                                                "Passera automatiquement en mode MI direct.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StatusWarning
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    val hasValid = previews.any { it.blockedReason == null && it.matchedMc != null }
                    val isLocked = snapshot.isCloture(activeClasse.id, selectedSemestre)
                    Button(
                        onClick = {
                            onCommitGradesImport(activeClasse.id, selectedSemestre, previews) {
                                gradeImportPreview = null
                            }
                        },
                        enabled = hasValid && !isLocked
                    ) { Text("Importer les feuilles valides") }
                },
                dismissButton = { TextButton(onClick = { gradeImportPreview = null }) { Text("Annuler") } }
            )
        }
    }
}

@Composable
private fun SubjectGradeCard(
    eval: SubjectEvaluation,
    notesByType: Map<String, com.example.data.model.NoteEntity>,
    locked: Boolean,
    bareme: BigDecimal,
    onSave: (type: String, value: String, absente: Boolean) -> Unit
) {
    val mc = eval.matiereClasse
    val mat = eval.matiere
    SectionCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(mat.nom, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (mc.noteUnique) "Note unique • Coef 1" else "Bloc ${mat.groupe} • Coef ${GradeCalculator.formatClean(eval.coefExact)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (eval.excludedSport) {
                SmallTag("Inapte (exclue)")
            } else {
                GradePill(
                    text = GradeCalculator.format2(eval.msExact),
                    valueForColor = eval.msDisplay?.toDouble()
                )
            }
        }

        if (!eval.excludedSport) {
            Spacer(Modifier.height(10.dp))
            if (mc.noteUnique) {
                GradeFieldRow(
                    label = "Note C / ${GradeCalculator.formatClean(bareme)}",
                    initialValue = notesByType["C"]?.valeur ?: "",
                    initialAbsent = notesByType["C"]?.absente == true,
                    locked = locked,
                    bareme = bareme,
                    onCommit = { v, a -> onSave("C", v, a) }
                )
            } else if (mc.modeInterrogations == MatiereClasse.MODE_MI) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradeFieldBox("MI", notesByType["MI"]?.valeur ?: "", notesByType["MI"]?.absente == true, locked, bareme, Modifier.weight(1f)) { v, a -> onSave("MI", v, a) }
                    GradeFieldBox("D1", notesByType["D1"]?.valeur ?: "", notesByType["D1"]?.absente == true, locked, bareme, Modifier.weight(1f)) { v, a -> onSave("D1", v, a) }
                    GradeFieldBox("D2", notesByType["D2"]?.valeur ?: "", notesByType["D2"]?.absente == true, locked, bareme, Modifier.weight(1f)) { v, a -> onSave("D2", v, a) }
                }
            } else {
                val n = mc.nombreInterrogations.coerceIn(2, 4)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..n).forEach { i ->
                        val t = "I$i"
                        GradeFieldBox(t, notesByType[t]?.valeur ?: "", notesByType[t]?.absente == true, locked, bareme, Modifier.weight(1f)) { v, a -> onSave(t, v, a) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradeFieldBox("D1", notesByType["D1"]?.valeur ?: "", notesByType["D1"]?.absente == true, locked, bareme, Modifier.weight(1f)) { v, a -> onSave("D1", v, a) }
                    GradeFieldBox("D2", notesByType["D2"]?.valeur ?: "", notesByType["D2"]?.absente == true, locked, bareme, Modifier.weight(1f)) { v, a -> onSave("D2", v, a) }
                }
            }

            // Affichage verrouillé en temps réel : MI, MS, Note coef, Appréciation
            Spacer(Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!mc.noteUnique) {
                        LiveValue("MI", GradeCalculator.format2(eval.miExact))
                    }
                    LiveValue("MS", GradeCalculator.format2(eval.msExact))
                    LiveValue("N. coef", GradeCalculator.format2(eval.noteCoefExact))
                    LiveValue("Appr.", eval.appreciation.ifBlank { "—" })
                }
            }
        }
    }
}

@Composable
private fun GradeFieldBox(
    label: String,
    initialValue: String,
    initialAbsent: Boolean,
    locked: Boolean,
    bareme: BigDecimal,
    modifier: Modifier = Modifier,
    onCommit: (String, Boolean) -> Unit
) {
    var text by remember(initialValue, initialAbsent) { mutableStateOf(if (initialAbsent) "" else initialValue) }
    var absent by remember(initialAbsent) { mutableStateOf(initialAbsent) }
    val error = if (absent) null else GradeCalculator.validateGradeInput(text, bareme)

    Column(modifier = modifier) {
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val filtered = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                text = filtered
                if (filtered.isNotEmpty()) absent = false
                if (GradeCalculator.validateGradeInput(filtered, bareme) == null) {
                    onCommit(filtered, false)
                }
            },
            label = { Text(label) },
            placeholder = { Text(if (absent) "ABS" else "—") },
            enabled = !locked,
            isError = error != null,
            supportingText = if (error != null) ({ Text(error) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun GradeFieldRow(
    label: String,
    initialValue: String,
    initialAbsent: Boolean,
    locked: Boolean,
    bareme: BigDecimal,
    onCommit: (String, Boolean) -> Unit
) {
    var text by remember(initialValue, initialAbsent) { mutableStateOf(if (initialAbsent) "" else initialValue) }
    var absent by remember(initialAbsent) { mutableStateOf(initialAbsent) }
    val error = if (absent) null else GradeCalculator.validateGradeInput(text, bareme)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val filtered = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                text = filtered
                if (filtered.isNotEmpty()) absent = false
                if (GradeCalculator.validateGradeInput(filtered, bareme) == null) {
                    onCommit(filtered, false)
                }
            },
            label = { Text(label) },
            enabled = !locked && !absent,
            isError = error != null,
            supportingText = if (error != null) ({ Text(error) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = absent,
                enabled = !locked,
                onCheckedChange = { checked ->
                    absent = checked
                    if (checked) {
                        text = ""
                        onCommit("", true)
                    } else {
                        onCommit(text, false)
                    }
                }
            )
            Text("Abs.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LiveValue(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun DisciplineCard(
    eleveId: Long,
    semestre: Int,
    initial: Discipline?,
    onSave: (Discipline) -> Unit
) {
    var absJ by remember(eleveId, semestre, initial) { mutableStateOf((initial?.absencesJustifiees ?: 0).toString()) }
    var absNJ by remember(eleveId, semestre, initial) { mutableStateOf((initial?.absencesNonJustifiees ?: 0).toString()) }
    var consignes by remember(eleveId, semestre, initial) { mutableStateOf((initial?.consignes ?: 0).toString()) }
    var exclusion by remember(eleveId, semestre, initial) { mutableStateOf((initial?.exclusionJours ?: 0).toString()) }
    var avert by remember(eleveId, semestre, initial) { mutableStateOf(initial?.avertissementConduite ?: false) }
    var blame by remember(eleveId, semestre, initial) { mutableStateOf(initial?.blameConduite ?: false) }

    SectionCard(contentPadding = PaddingValues(14.dp)) {
        Text("Surveillance & Discipline (S$semestre)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = absJ,
                onValueChange = { absJ = it.filter(Char::isDigit) },
                label = { Text("Abs. J (h)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = absNJ,
                onValueChange = { absNJ = it.filter(Char::isDigit) },
                label = { Text("Abs. NJ (h)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = consignes,
                onValueChange = { consignes = it.filter(Char::isDigit) },
                label = { Text("Cons.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = exclusion,
            onValueChange = { exclusion = it.filter(Char::isDigit) },
            label = { Text("Exclusion (jours)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = avert, onCheckedChange = { avert = it })
            Text("Avertissement conduite", style = MaterialTheme.typography.bodySmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = blame, onCheckedChange = { blame = it })
            Text("Blâme conduite (bloque le Tableau d'honneur)", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                onSave(
                    Discipline(
                        id = initial?.id ?: 0L,
                        eleveId = eleveId,
                        semestre = semestre,
                        absencesJustifiees = absJ.toIntOrNull() ?: 0,
                        absencesNonJustifiees = absNJ.toIntOrNull() ?: 0,
                        consignes = consignes.toIntOrNull() ?: 0,
                        avertissementConduite = avert,
                        blameConduite = blame,
                        exclusionJours = exclusion.toIntOrNull() ?: 0
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Enregistrer la discipline")
        }
    }
}
