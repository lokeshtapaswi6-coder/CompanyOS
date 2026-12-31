package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.CompanyRepository
import com.example.data.firebase.OperationsRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.performSignOut
import com.example.data.model.CompanyRole
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingWizardScreen
import com.example.ui.employee.EmployeePortalShell
import com.example.ui.executive.ExecutiveShell
import com.example.ui.theme.CompanyOSTheme
import com.example.ui.theme.DarkCanvas
import com.example.ui.theme.RoyalBlue600
import com.example.ui.theme.SkyCanvas
import com.example.ui.viewmodel.EmployeePortalViewModel
import com.example.ui.viewmodel.ExecutiveViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("companyos_ui_prefs", Context.MODE_PRIVATE)
        setContent {
            var isDarkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", false)) }
            CompanyOSTheme(darkTheme = isDarkMode) {
                CompanyOSRoot(
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = { enabled ->
                        isDarkMode = enabled
                        prefs.edit().putBoolean("dark_mode", enabled).apply()
                    }
                )
            }
        }
    }
}

@Composable
private fun CompanyOSRoot(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var checkedAutoSignIn by remember { mutableStateOf(currentUser != null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (!checkedAutoSignIn) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    checkedAutoSignIn = true
                },
                onUnauthenticated = { checkedAutoSignIn = true },
                scope = scope
            )
        }
    }

    if (currentUser == null) {
        if (!checkedAutoSignIn) {
            LoadingCanvas(isDarkMode)
        } else {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
        return
    }

    val user = currentUser!!
    val uid = user.uid
    val db = remember(context) {
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    }
    val companyRepo = remember(db) { CompanyRepository(db) }
    val opsRepo = remember(db, companyRepo) { OperationsRepository(db, companyRepo) }

    // Key by uid so account switches cleanly tear down all listeners and ViewModels
    key(uid) {
        val sessionVm: SessionViewModel = viewModel(
            key = "session_$uid",
            factory = viewModelFactory {
                initializer { SessionViewModel(uid, companyRepo) }
            }
        )
        val sessionState by sessionVm.uiState.collectAsState()
        val isBusy by sessionVm.isBusy.collectAsState()
        var sessionError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(sessionVm) {
            sessionVm.messages.collect { msg ->
                if (!msg.equals("Workspace created.", ignoreCase = true)) {
                    sessionError = msg
                }
            }
        }

        val doSignOut: () -> Unit = {
            performSignOut(credentialManager, scope) {
                currentUser = null
            }
        }

        when {
            sessionState.isLoading -> LoadingCanvas(isDarkMode)

            sessionState.showOnboarding || sessionState.activeWorkspace == null -> {
                OnboardingWizardScreen(
                    defaultEmail = user.email.orEmpty(),
                    canCancel = sessionState.links.isNotEmpty(),
                    isBusy = isBusy,
                    errorMessage = sessionError ?: sessionState.error,
                    onRetry = if (sessionState.error != null) {
                        {
                            sessionError = null
                            sessionVm.retrySync()
                        }
                    } else null,
                    onSignOut = doSignOut,
                    onCancel = {
                        sessionError = null
                        sessionVm.closeOnboardingIfHasCompany()
                    },
                    onCreate = { name, legal, cat, mode, email, phone, addr, taxId, curCode, curSym, regime, bps, fy, prefix ->
                        sessionError = null
                        sessionVm.createCompany(
                            name, legal, cat, mode, email, phone, addr, taxId,
                            curCode, curSym, regime, bps, fy, prefix
                        )
                    }
                )
            }

            else -> {
                val active = sessionState.activeWorkspace!!
                // Key by (uid, companyId, role) so switching companies strictly destroys previous tenant listeners
                key(uid, active.companyId, active.role) {
                    if (active.role == CompanyRole.EMPLOYEE) {
                        val empVm: EmployeePortalViewModel = viewModel(
                            key = "emp_${uid}_${active.companyId}",
                            factory = viewModelFactory {
                                initializer { EmployeePortalViewModel(uid, active.companyId, companyRepo, opsRepo) }
                            }
                        )
                        EmployeePortalShell(
                            viewModel = empVm,
                            companyId = active.companyId,
                            companyName = active.companyName,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName.orEmpty().ifBlank { "Employee" },
                            companyLinks = sessionState.links,
                            onSwitchCompany = { sessionVm.switchCompany(it) },
                            onCreateNewCompany = { sessionVm.openNewCompanyWizard() },
                            onSignOut = doSignOut
                        )
                    } else {
                        val execVm: ExecutiveViewModel = viewModel(
                            key = "exec_${uid}_${active.companyId}_${active.role.name}",
                            factory = viewModelFactory {
                                initializer { ExecutiveViewModel(uid, active.companyId, active.role, companyRepo, opsRepo) }
                            }
                        )
                        ExecutiveShell(
                            viewModel = execVm,
                            companyId = active.companyId,
                            companyName = active.companyName,
                            role = active.role,
                            companyLinks = sessionState.links,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = onToggleDarkMode,
                            onSwitchCompany = { sessionVm.switchCompany(it) },
                            onCreateNewCompany = { sessionVm.openNewCompanyWizard() },
                            onSignOut = doSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingCanvas(isDarkMode: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize().background(if (isDarkMode) DarkCanvas else SkyCanvas),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = RoyalBlue600)
    }
}
