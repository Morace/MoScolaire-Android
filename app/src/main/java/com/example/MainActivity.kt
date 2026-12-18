package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AuthState
import com.example.ui.MainTab
import com.example.ui.MoScolaireViewModel
import com.example.ui.screens.ClassesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GradeEntryScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.RecoveryCodeScreen
import com.example.ui.screens.ResultsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupAccountScreen
import com.example.ui.theme.MoScolaireTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MoScolaireViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val snapshot by viewModel.data.collectAsStateWithLifecycle()
            val authState by viewModel.authState.collectAsStateWithLifecycle()
            val authBusy by viewModel.authBusy.collectAsStateWithLifecycle()
            val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
            val selectedClasseId by viewModel.selectedClasseId.collectAsStateWithLifecycle()
            val selectedSemestre by viewModel.selectedSemestre.collectAsStateWithLifecycle()
            val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
            val backups by viewModel.backups.collectAsStateWithLifecycle()
            val message by viewModel.message.collectAsStateWithLifecycle()

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(message) {
                val msg = message
                if (msg != null) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.consumeMessage()
                }
            }

            MoScolaireTheme(
                themeKey = snapshot.settings.theme,
                fontKey = snapshot.settings.police,
                sizeKey = snapshot.settings.taillePolice
            ) {
                when (val auth = authState) {
                    AuthState.Loading -> {
                        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { p ->
                            Box(
                                modifier = Modifier.fillMaxSize().padding(p),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator() }
                        }
                    }

                    AuthState.NeedsSetup -> {
                        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { p ->
                            Box(modifier = Modifier.fillMaxSize().padding(p)) {
                                SetupAccountScreen(
                                    busy = authBusy,
                                    onCreate = viewModel::createAccount
                                )
                            }
                        }
                    }

                    is AuthState.ShowRecoveryCode -> {
                        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { p ->
                            Box(modifier = Modifier.fillMaxSize().padding(p)) {
                                RecoveryCodeScreen(
                                    code = auth.code,
                                    onCopy = { viewModel.showMessage("Code de récupération copié.") },
                                    onConfirmed = viewModel::confirmRecoveryCodeSaved
                                )
                            }
                        }
                    }

                    is AuthState.Locked -> {
                        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { p ->
                            Box(modifier = Modifier.fillMaxSize().padding(p)) {
                                LoginScreen(
                                    username = auth.username,
                                    busy = authBusy,
                                    onLogin = viewModel::login,
                                    onResetPassword = viewModel::resetPasswordWithRecovery
                                )
                            }
                        }
                    }

                    AuthState.Authenticated -> {
                        if (showSettings) {
                            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { _ ->
                                SettingsScreen(
                                    snapshot = snapshot,
                                    backups = backups,
                                    onBack = { viewModel.openSettings(false) },
                                    onSaveSettings = viewModel::saveSchoolSettings,
                                    onUpdateAppearance = viewModel::updateAppearance,
                                    onChangePassword = viewModel::changePassword,
                                    onChangeUnlockCode = viewModel::changeUnlockCode,
                                    onAddMatiere = viewModel::addMatiere,
                                    onDeleteMatiere = viewModel::deleteMatiere,
                                    onAddAnnee = { viewModel.addAnnee(it, makeActive = true) },
                                    onActivateAnnee = viewModel::activateAnnee,
                                    onDeleteAnnee = viewModel::deleteAnnee,
                                    onCreateBackup = viewModel::createManualBackup,
                                    onExportBackupUri = viewModel::exportBackupToUri,
                                    onRestoreBackupUri = viewModel::restoreFromUri,
                                    onRestoreBackupFile = viewModel::restoreFromFile
                                )
                            }
                        } else {
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                bottomBar = {
                                    NavigationBar {
                                        MainTab.entries.forEach { tab ->
                                            val selected = selectedTab == tab
                                            val icon = when (tab) {
                                                MainTab.ACCUEIL -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                                MainTab.CLASSES -> if (selected) Icons.Filled.Class else Icons.Outlined.Class
                                                MainTab.SAISIE -> if (selected) Icons.Filled.EditNote else Icons.Outlined.EditNote
                                                MainTab.RESULTATS -> if (selected) Icons.Filled.Assessment else Icons.Outlined.Assessment
                                            }
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { viewModel.selectTab(tab) },
                                                icon = { Icon(icon, contentDescription = tab.label) },
                                                label = { Text(tab.label) }
                                            )
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    when (selectedTab) {
                                        MainTab.ACCUEIL -> DashboardScreen(
                                            snapshot = snapshot,
                                            onQuickGrades = { viewModel.selectTab(MainTab.SAISIE) },
                                            onQuickClasses = { viewModel.selectTab(MainTab.CLASSES) },
                                            onQuickBulletins = { viewModel.selectTab(MainTab.RESULTATS) },
                                            onOpenSettings = { viewModel.openSettings(true) },
                                            onLockApp = viewModel::lockApp,
                                            onOpenClass = { id ->
                                                viewModel.selectClasse(id)
                                                viewModel.selectTab(MainTab.CLASSES)
                                            }
                                        )

                                        MainTab.CLASSES -> ClassesScreen(
                                            snapshot = snapshot,
                                            selectedClasseId = selectedClasseId,
                                            onSelectClasse = viewModel::selectClasse,
                                            onSaveClasse = viewModel::saveClasse,
                                            onDeleteClasse = viewModel::deleteClasse,
                                            onSaveMatiereClasse = { mc -> viewModel.saveMatiereClasse(mc) },
                                            onDeleteMatiereClasse = viewModel::deleteMatiereClasse,
                                            onSaveEleve = viewModel::saveEleve,
                                            onDeleteEleve = viewModel::deleteEleve,
                                            onMoveEleve = viewModel::moveEleve,
                                            onReadStudentsImport = viewModel::readStudentsPreview,
                                            onCommitStudentsImport = viewModel::commitStudentImport,
                                            onLockSemestre = viewModel::lockSemestre,
                                            onUnlockSemestre = viewModel::unlockSemestre,
                                            onOpenGrades = viewModel::openClassForGradeEntry,
                                            onShowMessage = viewModel::showMessage
                                        )

                                        MainTab.SAISIE -> GradeEntryScreen(
                                            snapshot = snapshot,
                                            selectedClasseId = selectedClasseId,
                                            selectedSemestre = selectedSemestre,
                                            onSelectClasse = viewModel::selectClasse,
                                            onSelectSemestre = viewModel::selectSemestre,
                                            onSaveNote = viewModel::saveNote,
                                            onSaveDiscipline = viewModel::saveDiscipline,
                                            onUnlockSemestre = viewModel::unlockSemestre,
                                            onReadGradesImport = viewModel::readGradesPreview,
                                            onCommitGradesImport = viewModel::commitGradesImport,
                                            onGoToClasses = { viewModel.selectTab(MainTab.CLASSES) },
                                            onShowMessage = viewModel::showMessage
                                        )

                                        MainTab.RESULTATS -> ResultsScreen(
                                            snapshot = snapshot,
                                            selectedClasseId = selectedClasseId,
                                            onSelectClasse = viewModel::selectClasse,
                                            onExportBulletinsPdf = viewModel::generateBulletinsPdf,
                                            onExportClassTablePdf = viewModel::generateClassTablePdf,
                                            onExportClassTableXlsx = viewModel::generateClassTableXlsx,
                                            onGoToClasses = { viewModel.selectTab(MainTab.CLASSES) },
                                            onShowMessage = viewModel::showMessage
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.triggerAutoBackup()
    }
}
