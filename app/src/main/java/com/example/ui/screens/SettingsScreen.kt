package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupEntry
import com.example.data.model.AnneeScolaire
import com.example.data.model.Matiere
import com.example.domain.SchoolSettings
import com.example.ui.MoScolaireDataSnapshot
import com.example.ui.components.SectionCard
import com.example.ui.components.SmallTag
import com.example.ui.components.shareExportedFile
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    snapshot: MoScolaireDataSnapshot,
    backups: List<BackupEntry>,
    onBack: () -> Unit,
    onSaveSettings: (SchoolSettings) -> Unit,
    onUpdateAppearance: (String, String, String) -> Unit,
    onChangePassword: (String, String, () -> Unit) -> Unit,
    onChangeUnlockCode: (String, String, () -> Unit) -> Unit,
    onAddMatiere: (String, String) -> Unit,
    onDeleteMatiere: (Matiere) -> Unit,
    onAddAnnee: (String) -> Unit,
    onActivateAnnee: (Long) -> Unit,
    onDeleteAnnee: (AnneeScolaire) -> Unit,
    onCreateBackup: ((File) -> Unit) -> Unit,
    onExportBackupUri: (Uri) -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    onRestoreBackupFile: (File) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Établissement", "Matières", "Apparence", "Compte", "Années", "Sauvegarde")

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackupUri(uri) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onRestoreBackupUri(uri) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("Paramètres") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 12.dp) {
                tabs.forEachIndexed { i, title ->
                    Tab(selected = tabIndex == i, onClick = { tabIndex = i }, text = { Text(title) })
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tabIndex) {
                    0 -> item {
                        var s by remember(snapshot.settings) { mutableStateOf(snapshot.settings) }
                        SectionCard {
                            Text("En-tête des bulletins", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(value = s.etablissement, onValueChange = { s = s.copy(etablissement = it) }, label = { Text("Nom de l'établissement") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = s.ministere, onValueChange = { s = s.copy(ministere = it) }, label = { Text("Ministère") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = s.pays, onValueChange = { s = s.copy(pays = it) }, label = { Text("Pays") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = s.devise, onValueChange = { s = s.copy(devise = it) }, label = { Text("Devise") }, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = s.adresse, onValueChange = { s = s.copy(adresse = it) }, label = { Text("Adresse / B.P.") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = s.telephone, onValueChange = { s = s.copy(telephone = it) }, label = { Text("Téléphone") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = s.directeur, onValueChange = { s = s.copy(directeur = it) }, label = { Text("Nom du directeur / proviseur") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = s.titreSignataire, onValueChange = { s = s.copy(titreSignataire = it) }, label = { Text("Titre signataire") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = s.lieuBulletin, onValueChange = { s = s.copy(lieuBulletin = it) }, label = { Text("Lieu") }, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = s.moyennePassage, onValueChange = { s = s.copy(moyennePassage = it) }, label = { Text("Moyenne de passage (/20)") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { onSaveSettings(s) },
                                modifier = Modifier.fillMaxWidth().testTag("save_school_settings_button")
                            ) { Text("Enregistrer") }
                        }
                    }

                    1 -> {
                        item {
                            var nom by remember { mutableStateOf("") }
                            var groupe by remember { mutableStateOf("A") }
                            SectionCard {
                                Text("Ajouter une matière globale", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = nom,
                                    onValueChange = { nom = it },
                                    label = { Text("Nom de la matière") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("A" to "A • Littéraire", "B" to "B • Scientifique", "C" to "C • Conduite").forEach { (k, lbl) ->
                                        FilterChip(selected = groupe == k, onClick = { groupe = k }, label = { Text(lbl) })
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        onAddMatiere(nom, groupe)
                                        nom = ""
                                    },
                                    enabled = nom.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ajouter la matière")
                                }
                            }
                        }
                        items(snapshot.matieres, key = { it.id }) { m ->
                            SectionCard(contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.nom, style = MaterialTheme.typography.titleSmall)
                                        SmallTag("Bloc ${m.groupe}")
                                    }
                                    IconButton(onClick = { onDeleteMatiere(m) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Supprimer", tint = StatusError)
                                    }
                                }
                            }
                        }
                    }

                    2 -> item {
                        val s = snapshot.settings
                        SectionCard {
                            Text("Thème", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("clair" to "Clair", "sombre" to "Sombre", "bleu" to "Bleu scolaire").forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = s.theme == k,
                                        onClick = { onUpdateAppearance(k, s.police, s.taillePolice) },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("Police", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("moderne" to "Moderne", "classique" to "Classique", "compacte" to "Compacte").forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = s.police == k,
                                        onClick = { onUpdateAppearance(s.theme, k, s.taillePolice) },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("Taille du texte", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("petite" to "Petite", "normale" to "Normale", "grande" to "Grande").forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = s.taillePolice == k,
                                        onClick = { onUpdateAppearance(s.theme, s.police, k) },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                        }
                    }

                    3 -> {
                        item {
                            var oldP by remember { mutableStateOf("") }
                            var newP by remember { mutableStateOf("") }
                            SectionCard {
                                Text("Changer le mot de passe", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = oldP, onValueChange = { oldP = it }, label = { Text("Mot de passe actuel") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = newP, onValueChange = { newP = it }, label = { Text("Nouveau mot de passe (min. 6)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { onChangePassword(oldP, newP) { oldP = ""; newP = "" } },
                                    enabled = oldP.isNotBlank() && newP.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Mettre à jour le mot de passe") }
                            }
                        }
                        item {
                            var oldC by remember { mutableStateOf("") }
                            var newC by remember { mutableStateOf("") }
                            SectionCard {
                                Text("Changer le code de déblocage", style = MaterialTheme.typography.titleMedium)
                                Text("Utilisé pour rouvrir un semestre clôturé (défaut initial : Momo).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = oldC, onValueChange = { oldC = it }, label = { Text("Code actuel") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = newC, onValueChange = { newC = it }, label = { Text("Nouveau code (min. 4)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { onChangeUnlockCode(oldC, newC) { oldC = ""; newC = "" } },
                                    enabled = oldC.isNotBlank() && newC.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Mettre à jour le code") }
                            }
                        }
                    }

                    4 -> {
                        item {
                            var libelle by remember { mutableStateOf("") }
                            SectionCard {
                                Text("Nouvelle année scolaire", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = libelle, onValueChange = { libelle = it }, label = { Text("Ex. 2027-2028") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { onAddAnnee(libelle); libelle = "" },
                                    enabled = libelle.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Ajouter et activer") }
                            }
                        }
                        items(snapshot.annees, key = { it.id }) { a ->
                            SectionCard(contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(a.libelle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    if (a.active) {
                                        SmallTag("Active", StatusSuccess.copy(alpha = 0.14f), StatusSuccess)
                                    } else {
                                        OutlinedButton(onClick = { onActivateAnnee(a.id) }) { Text("Activer") }
                                        IconButton(onClick = { onDeleteAnnee(a) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Supprimer", tint = StatusError)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    5 -> {
                        item {
                            SectionCard {
                                Text("Sauvegardes hors ligne", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Dernière sauvegarde : ${snapshot.settings.derniereSauvegarde.ifBlank { "Aucune" }}\nRotation automatique des 10 dernières copies à la fermeture.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { onCreateBackup {} },
                                    modifier = Modifier.fillMaxWidth().testTag("manual_backup_button")
                                ) {
                                    Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sauvegarder maintenant")
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { exportBackupLauncher.launch("moscolaire_sauvegarde.json") },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Exporter") }
                                    OutlinedButton(
                                        onClick = { importBackupLauncher.launch(arrayOf("application/json")) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Restaurer fichier") }
                                }
                            }
                        }
                        if (backups.isNotEmpty()) {
                            item {
                                Text("Copies locales (${backups.size}/10)", style = MaterialTheme.typography.titleSmall)
                            }
                            items(backups, key = { it.name }) { b ->
                                SectionCard(contentPadding = PaddingValues(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(b.dateFormatted, style = MaterialTheme.typography.titleSmall)
                                            Text("${b.sizeKb} Ko • ${b.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { shareExportedFile(context, b.file, "application/json", "Partager sauvegarde") }) {
                                            Icon(Icons.Outlined.Share, contentDescription = "Partager")
                                        }
                                        IconButton(onClick = { onRestoreBackupFile(b.file) }) {
                                            Icon(Icons.Outlined.Restore, contentDescription = "Restaurer")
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
}
