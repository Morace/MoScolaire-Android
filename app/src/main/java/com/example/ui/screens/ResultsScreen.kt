package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Classe
import com.example.domain.ClassStats
import com.example.domain.GradeCalculator
import com.example.ui.MoScolaireDataSnapshot
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.GradePill
import com.example.ui.components.SectionCard
import com.example.ui.components.SmallTag
import com.example.ui.components.openExportedFile
import com.example.ui.components.shareExportedFile
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.launch
import java.io.File
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    snapshot: MoScolaireDataSnapshot,
    selectedClasseId: Long?,
    onSelectClasse: (Long) -> Unit,
    onExportBulletinsPdf: suspend (Long, Int) -> Result<File>,
    onExportClassTablePdf: suspend (Long, Int) -> Result<File>,
    onExportClassTableXlsx: suspend (Long, Int) -> Result<File>,
    onGoToClasses: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeClasses = snapshot.activeClasses
    val activeClasse = activeClasses.firstOrNull { it.id == selectedClasseId } ?: activeClasses.firstOrNull()

    LaunchedEffect(activeClasse?.id) {
        if (activeClasse != null && selectedClasseId != activeClasse.id) {
            onSelectClasse(activeClasse.id)
        }
    }

    var period by remember { mutableIntStateOf(1) } // 1 = S1, 2 = S2, 3 = Année
    var tabIndex by remember { mutableIntStateOf(0) }
    var sortByRank by remember { mutableStateOf(true) }
    var classMenuOpen by remember { mutableStateOf(false) }
    var matMenuOpen by remember { mutableStateOf(false) }
    var selectedMatClasseId by remember(activeClasse?.id) { mutableStateOf<Long?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var lastExport by remember { mutableStateOf<Pair<File, String>?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Résultats & Exports") },
                actions = {
                    if (activeClasse != null) {
                        IconButton(
                            onClick = { showExportDialog = true },
                            modifier = Modifier.testTag("open_exports_button")
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = "Exporter PDF / Excel")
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
                    icon = Icons.Outlined.Assessment,
                    title = "Aucune classe à analyser",
                    subtitle = "Créez une classe et saisissez des notes pour afficher les classements et bulletins.",
                    actionLabel = "Gérer les classes",
                    onAction = onGoToClasses
                )
            }
            return@Scaffold
        }

        val isSingleSubjectMode = activeClasse.mode == Classe.MODE_MA_MATIERE
        val tabs = if (isSingleSubjectMode) listOf("Par matière") else {
            listOf("Classement", "Matière", "Récap", "Honneur", "Difficulté")
        }
        val safeTab = tabIndex.coerceIn(0, tabs.lastIndex)

        val subjects = snapshot.matieresFor(activeClasse.id)
        val chosenSubject = subjects.firstOrNull { it.first.id == selectedMatClasseId } ?: subjects.firstOrNull()

        val s1Results = remember(activeClasse.id, snapshot.notes, snapshot.eleves, snapshot.matieresClasses, snapshot.disciplines, snapshot.settings) {
            snapshot.semesterResults(activeClasse.id, 1)
        }
        val s2Results = remember(activeClasse.id, snapshot.notes, snapshot.eleves, snapshot.matieresClasses, snapshot.disciplines, snapshot.settings) {
            snapshot.semesterResults(activeClasse.id, 2)
        }
        val annualResults = remember(s1Results, s2Results, snapshot.settings) {
            GradeCalculator.computeAnnualResults(s1Results, s2Results, snapshot.settings)
        }
        val passage = GradeCalculator.parseDecimal(snapshot.settings.moyennePassage) ?: BigDecimal("10")

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Sélecteur Classe + Période
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = classMenuOpen,
                    onExpandedChange = { classMenuOpen = !classMenuOpen }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(selected = period == 1, onClick = { period = 1 }, label = { Text("S1") })
                    FilterChip(selected = period == 2, onClick = { period = 2 }, label = { Text("S2") })
                    if (!isSingleSubjectMode) {
                        FilterChip(selected = period == 3, onClick = { period = 3 }, label = { Text("Année") })
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { sortByRank = !sortByRank }) {
                        Text(if (sortByRank) "Tri : Rang" else "Tri : Nom")
                    }
                }
            }

            if (tabs.size > 1) {
                ScrollableTabRow(selectedTabIndex = safeTab, edgePadding = 12.dp) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(selected = safeTab == idx, onClick = { tabIndex = idx }, text = { Text(title) })
                    }
                }
            }

            val currentTabName = tabs[safeTab]
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (currentTabName) {
                    "Classement" -> {
                        val rows = if (period == 3) {
                            annualResults.map {
                                ResultRowUi(
                                    eleve = it.eleve,
                                    rang = it.rangAnnuel,
                                    moyenne = it.moyenneAnnuelleExact,
                                    appreciation = it.appreciation,
                                    distinctions = it.distinctions.shortSummary(),
                                    complete = it.s1.complete && it.s2.complete,
                                    decision = it.decision,
                                    tableauHonneur = it.distinctions.tableauHonneur
                                )
                            }
                        } else {
                            (if (period == 1) s1Results else s2Results).map {
                                ResultRowUi(
                                    eleve = it.eleve,
                                    rang = it.rang,
                                    moyenne = it.moyenneExact,
                                    appreciation = it.appreciation,
                                    distinctions = it.distinctions.shortSummary(),
                                    complete = it.complete,
                                    decision = "",
                                    tableauHonneur = it.distinctions.tableauHonneur
                                )
                            }
                        }
                        val stats = GradeCalculator.computeStats(rows.map { it.eleve to it.moyenne }, snapshot.settings)
                        item { StatsSummaryCard(stats, showStdDev = false) }
                        val sorted = if (sortByRank) {
                            rows.sortedWith(compareBy({ it.rang ?: Int.MAX_VALUE }, { it.eleve.nom }))
                        } else {
                            rows.sortedBy { it.eleve.nomComplet }
                        }
                        if (sorted.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Outlined.Assessment,
                                    title = "Aucun résultat",
                                    subtitle = "Saisissez des notes pour calculer les moyennes et les rangs."
                                )
                            }
                        } else {
                            items(sorted, key = { it.eleve.id }) { row ->
                                StudentResultCard(row)
                            }
                        }
                    }

                    "Matière", "Par matière" -> {
                        if (subjects.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Outlined.Assessment,
                                    title = "Aucune matière",
                                    subtitle = "Configurez d'abord au moins une matière dans la classe."
                                )
                            }
                        } else {
                            item {
                                ExposedDropdownMenuBox(
                                    expanded = matMenuOpen,
                                    onExpandedChange = { matMenuOpen = !matMenuOpen }
                                ) {
                                    OutlinedTextField(
                                        value = chosenSubject?.second?.nom ?: "",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Matière") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(matMenuOpen) },
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = matMenuOpen,
                                        onDismissRequest = { matMenuOpen = false }
                                    ) {
                                        subjects.forEach { (mc, m) ->
                                            DropdownMenuItem(
                                                text = { Text("${m.nom} (Bloc ${m.groupe})") },
                                                onClick = {
                                                    selectedMatClasseId = mc.id
                                                    matMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            if (chosenSubject != null) {
                                val src = if (period == 2) s2Results else s1Results
                                val pairs = src.mapNotNull { sr ->
                                    val ev = sr.subjects.firstOrNull { it.matiereClasse.id == chosenSubject.first.id }
                                    if (ev == null || ev.excludedSport) null else sr.eleve to ev
                                }
                                val stats = GradeCalculator.computeStats(pairs.map { it.first to it.second.msExact }, snapshot.settings)
                                item { StatsSummaryCard(stats, showStdDev = true) }
                                val sorted = if (sortByRank) {
                                    pairs.sortedWith(compareBy({ it.second.rang ?: Int.MAX_VALUE }, { it.first.nom }))
                                } else {
                                    pairs.sortedBy { it.first.nomComplet }
                                }
                                items(sorted, key = { it.first.id }) { (el, ev) ->
                                    SectionCard(contentPadding = PaddingValues(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                GradeCalculator.formatRank(ev.rang),
                                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.width(44.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(el.nomComplet, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    if (ev.matiereClasse.noteUnique) "Note unique"
                                                    else "MI: ${GradeCalculator.format2(ev.miExact)} • D1: ${GradeCalculator.format2(ev.d1Exact)} • D2: ${GradeCalculator.format2(ev.d2Exact)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            GradePill(
                                                text = GradeCalculator.format2(ev.msExact),
                                                valueForColor = ev.msDisplay?.toDouble()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "Récap" -> {
                        val pairs = if (period == 3) annualResults.map { it.eleve to it.moyenneAnnuelleExact }
                        else (if (period == 1) s1Results else s2Results).map { it.eleve to it.moyenneExact }
                        val stats = GradeCalculator.computeStats(pairs, snapshot.settings)
                        item { StatsSummaryCard(stats, showStdDev = true) }
                        item {
                            HighlightCard("Meilleur garçon", stats.meilleurGarcon?.first?.nomComplet, stats.meilleurGarcon?.second, StatusSuccess)
                            Spacer(Modifier.height(8.dp))
                            HighlightCard("Meilleure fille", stats.meilleureFille?.first?.nomComplet, stats.meilleureFille?.second, StatusSuccess)
                            Spacer(Modifier.height(8.dp))
                            HighlightCard("Dernier garçon", stats.dernierGarcon?.first?.nomComplet, stats.dernierGarcon?.second, StatusWarning)
                            Spacer(Modifier.height(8.dp))
                            HighlightCard("Dernière fille", stats.derniereFille?.first?.nomComplet, stats.derniereFille?.second, StatusWarning)
                        }
                    }

                    "Honneur" -> {
                        val honored = (if (period == 3) {
                            annualResults.filter { it.distinctions.tableauHonneur }.map {
                                ResultRowUi(it.eleve, it.rangAnnuel, it.moyenneAnnuelleExact, it.appreciation, it.distinctions.shortSummary(), true, it.decision, true)
                            }
                        } else {
                            (if (period == 1) s1Results else s2Results).filter { it.distinctions.tableauHonneur }.map {
                                ResultRowUi(it.eleve, it.rang, it.moyenneExact, it.appreciation, it.distinctions.shortSummary(), it.complete, "", true)
                            }
                        }).sortedBy { it.rang ?: Int.MAX_VALUE }

                        if (honored.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Outlined.EmojiEvents,
                                    title = "Aucun élève au Tableau d'honneur",
                                    subtitle = "Nécessite une moyenne ≥ ${snapshot.settings.seuilsDistinctions.tableauHonneurMin} sans blâme de conduite."
                                )
                            }
                        } else {
                            items(honored, key = { it.eleve.id }) { row -> StudentResultCard(row) }
                        }
                    }

                    "Difficulté" -> {
                        val struggling = (if (period == 3) {
                            annualResults.filter {
                                it.moyenneAnnuelleExact != null && GradeCalculator.round2(it.moyenneAnnuelleExact).compareTo(passage) < 0
                            }.map {
                                ResultRowUi(it.eleve, it.rangAnnuel, it.moyenneAnnuelleExact, it.appreciation, it.distinctions.shortSummary(), true, it.decision, false)
                            }
                        } else {
                            (if (period == 1) s1Results else s2Results).filter {
                                it.moyenneExact != null && GradeCalculator.round2(it.moyenneExact).compareTo(passage) < 0
                            }.map {
                                ResultRowUi(it.eleve, it.rang, it.moyenneExact, it.appreciation, it.distinctions.shortSummary(), it.complete, "", false)
                            }
                        }).sortedBy { it.moyenne ?: BigDecimal.ZERO }

                        if (struggling.isEmpty()) {
                            item {
                                EmptyStateBox(
                                    icon = Icons.Outlined.WarningAmber,
                                    title = "Aucun élève en difficulté",
                                    subtitle = "Tous les élèves évalués atteignent la moyenne de passage (${snapshot.settings.moyennePassage}/20)."
                                )
                            }
                        } else {
                            items(struggling, key = { it.eleve.id }) { row -> StudentResultCard(row) }
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog && activeClasse != null) {
        val exportSem = if (period == 2) 2 else 1
        AlertDialog(
            onDismissRequest = { if (!exporting) showExportDialog = false },
            title = { Text("Exporter — ${activeClasse.nom} (S$exportSem)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (exporting) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text("Génération du document…")
                        }
                    } else {
                        if (activeClasse.mode == Classe.MODE_PROFESSEUR_PRINCIPAL) {
                            Button(
                                onClick = {
                                    exporting = true
                                    scope.launch {
                                        onExportBulletinsPdf(activeClasse.id, exportSem)
                                            .onSuccess { file ->
                                                lastExport = file to "application/pdf"
                                                onShowMessage("Bulletins PDF générés : ${file.name}")
                                            }
                                            .onFailure { onShowMessage("Erreur PDF : ${it.message}") }
                                        exporting = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("export_bulletins_pdf_button")
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Bulletins individuels PDF (S$exportSem)")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                exporting = true
                                scope.launch {
                                    onExportClassTablePdf(activeClasse.id, exportSem)
                                        .onSuccess { file ->
                                            lastExport = file to "application/pdf"
                                            onShowMessage("Tableau PDF généré : ${file.name}")
                                        }
                                        .onFailure { onShowMessage("Erreur PDF : ${it.message}") }
                                    exporting = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("export_table_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Tableau de classe PDF (paysage)")
                        }
                        OutlinedButton(
                            onClick = {
                                exporting = true
                                scope.launch {
                                    onExportClassTableXlsx(activeClasse.id, exportSem)
                                        .onSuccess { file ->
                                            lastExport = file to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                            onShowMessage("Excel généré : ${file.name}")
                                        }
                                        .onFailure { onShowMessage("Erreur Excel : ${it.message}") }
                                    exporting = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("export_table_xlsx_button")
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Tableau de classe Excel (.xlsx)")
                        }

                        lastExport?.let { (file, mime) ->
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                color = StatusSuccess.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Prêt : ${file.name}", style = MaterialTheme.typography.labelLarge, color = StatusSuccess)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { openExportedFile(context, file, mime) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Ouvrir") }
                                        OutlinedButton(
                                            onClick = { shareExportedFile(context, file, mime, "Partager ${file.name}") },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Partager")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showExportDialog = false }, enabled = !exporting) { Text("Fermer") } }
        )
    }
}

private data class ResultRowUi(
    val eleve: com.example.data.model.Eleve,
    val rang: Int?,
    val moyenne: BigDecimal?,
    val appreciation: String,
    val distinctions: String,
    val complete: Boolean,
    val decision: String,
    val tableauHonneur: Boolean
)

@Composable
private fun StudentResultCard(row: ResultRowUi) {
    SectionCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                GradeCalculator.formatRank(row.rang),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(46.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(row.eleve.nomComplet, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (row.appreciation.isNotBlank()) SmallTag(row.appreciation, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    if (row.distinctions.isNotBlank()) SmallTag(row.distinctions, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    if (!row.complete) SmallTag("Incomplet", StatusWarning.copy(alpha = 0.16f), StatusWarning)
                    if (row.decision.isNotBlank()) {
                        SmallTag(
                            row.decision,
                            if (row.decision == "PASSE") StatusSuccess.copy(alpha = 0.16f) else StatusError.copy(alpha = 0.16f),
                            if (row.decision == "PASSE") StatusSuccess else StatusError
                        )
                    }
                }
            }
            GradePill(
                text = GradeCalculator.format2(row.moyenne),
                valueForColor = row.moyenne?.let { GradeCalculator.round2(it).toDouble() }
            )
        }
    }
}

@Composable
private fun StatsSummaryCard(stats: ClassStats, showStdDev: Boolean) {
    SectionCard(contentPadding = PaddingValues(14.dp)) {
        Text("Statistiques", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric("Évalués", "${stats.effectifEvalue}/${stats.effectifTotal}")
            Metric("Moy. classe", GradeCalculator.format2(stats.moyenneClasse))
            Metric("Réussite", stats.tauxReussiteGlobal?.let { "${GradeCalculator.format2(it)}%" } ?: "—")
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric("Garçons", stats.tauxReussiteGarcons?.let { "${GradeCalculator.format2(it)}%" } ?: "—")
            Metric("Filles", stats.tauxReussiteFilles?.let { "${GradeCalculator.format2(it)}%" } ?: "—")
            if (showStdDev) {
                Metric("Écart-type", GradeCalculator.format2(stats.ecartType))
            } else {
                Metric("Min / Max", "${GradeCalculator.format2(stats.minMoyenne)} / ${GradeCalculator.format2(stats.maxMoyenne)}")
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun HighlightCard(
    label: String,
    name: String?,
    value: BigDecimal?,
    accent: androidx.compose.ui.graphics.Color
) {
    SectionCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = accent)
                Text(name ?: "Aucun élève évalué", style = MaterialTheme.typography.titleMedium)
            }
            GradePill(
                text = GradeCalculator.format2(value),
                valueForColor = value?.let { GradeCalculator.round2(it).toDouble() }
            )
        }
    }
}
