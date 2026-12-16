package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.SentimentAiService
import com.example.core.AppwriteManager
import com.example.core.LocalAppPrefs
import com.example.core.PreferencesManager
import com.example.core.createLocalizedContext
import com.example.core.findActivity
import com.example.core.signOut
import com.example.data.UoGRepository
import com.example.model.SystemConfig
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuditLogsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DecisionSupportScreen
import com.example.ui.screens.FeedbackDetailAndSentimentScreen
import com.example.ui.screens.FeedbackHistoryScreen
import com.example.ui.screens.InstitutionalStructureScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.RoleDashboardScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SubmitFeedbackScreen
import com.example.ui.screens.UserManagementScreen
import com.example.ui.screens.WelcomeAndLanguageScreen
import com.example.ui.theme.UoGFeedbackTheme
import com.example.ui.theme.UoGNavy
import com.example.viewmodel.ActionState
import com.example.viewmodel.DataUiState
import com.example.viewmodel.UoGViewModel
import kotlinx.coroutines.launch

object Routes {
    const val DASHBOARD = "dashboard"
    const val HISTORY = "history"
    const val ANALYTICS = "analytics"
    const val DECISIONS = "decisions"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val SUBMIT_FEEDBACK = "submit_feedback/{techIssue}"
    const val FEEDBACK_DETAIL = "feedback_detail/{feedbackId}"
    const val NOTIFICATIONS = "notifications"
    const val USERS = "users"
    const val STRUCTURE = "structure"
    const val AUDIT_LOGS = "audit_logs"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppwriteManager.ensureInitialized(applicationContext)
        enableEdgeToEdge()

        setContent {
            val baseContext = LocalContext.current
            val prefsManager = remember(baseContext) { PreferencesManager(baseContext.applicationContext) }
            val appPrefs by prefsManager.prefsFlow.collectAsStateWithLifecycle(initialValue = LocalAppPrefs())
            val isAmharic = appPrefs.languageCode == "am"
            val localizedContext = remember(baseContext, appPrefs.languageCode) {
                val currentLang = baseContext.resources.configuration.locales.get(0)?.language
                if (currentLang == appPrefs.languageCode) {
                    baseContext
                } else {
                    baseContext.createLocalizedContext(appPrefs.languageCode)
                }
            }

            CompositionLocalProvider(LocalContext provides localizedContext) {
                UoGFeedbackTheme(
                    darkTheme = appPrefs.darkMode,
                    isAmharic = isAmharic
                ) {
                    AppRoot(
                        appPrefs = appPrefs,
                        prefsManager = prefsManager
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun AppRoot(
    appPrefs: LocalAppPrefs,
    prefsManager: PreferencesManager
) {
    val context = LocalContext.current
    val currentUser by AppwriteManager.authState.collectAsStateWithLifecycle()
    val sessionChecked by AppwriteManager.sessionChecked.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val isAmharic = appPrefs.languageCode == "am"

    LaunchedEffect(Unit) {
        AppwriteManager.refreshSession(context)
    }

    var showSplash by remember { mutableStateOf(true) }
    var showWelcome by remember(appPrefs.onboardingCompleted) {
        mutableStateOf(!appPrefs.onboardingCompleted)
    }

    if (showSplash || !sessionChecked) {
        SplashScreen(onFinished = { showSplash = false })
        return
    }

    val user = currentUser
    if (user == null) {
        if (showWelcome) {
            WelcomeAndLanguageScreen(
                isAmharic = isAmharic,
                onSelectLanguage = { lang -> scope.launch { prefsManager.setLanguage(lang) } },
                onContinueToLogin = {
                    scope.launch { prefsManager.setOnboardingCompleted(true) }
                    showWelcome = false
                }
            )
        } else {
            AuthScreen(
                isAmharic = isAmharic,
                onToggleLanguage = {
                    val next = if (isAmharic) "en" else "am"
                    scope.launch { prefsManager.setLanguage(next) }
                },
                onBackToWelcome = { showWelcome = true },
                onAuthSuccess = { /* Reactive AppwriteManager.authState transitions automatically */ }
            )
        }
    } else {
        val uid = user.id
        key(uid) {
            AuthenticatedShell(
                currentUserId = uid,
                isAmharic = isAmharic,
                darkMode = appPrefs.darkMode,
                prefsManager = prefsManager
            )
        }
    }
}

private data class NavTabItem(
    val route: String,
    val labelEn: String,
    val labelAm: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    isAmharic: Boolean,
    darkMode: Boolean,
    prefsManager: PreferencesManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    val authScope = (activity as? LifecycleOwner)?.lifecycleScope ?: scope

    val viewModel: UoGViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                UoGViewModel(
                    repository = UoGRepository(app),
                    aiService = SentimentAiService(),
                    prefsManager = prefsManager,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val profileUi by viewModel.userProfileState.collectAsStateWithLifecycle()
    val historyUi by viewModel.studentHistoryState.collectAsStateWithLifecycle()
    val instFeedbackUi by viewModel.institutionalFeedbackState.collectAsStateWithLifecycle()
    val unitsUi by viewModel.institutionalUnitsState.collectAsStateWithLifecycle()
    val recsUi by viewModel.recommendationsState.collectAsStateWithLifecycle()
    val pubNotifsUi by viewModel.publicNotificationsState.collectAsStateWithLifecycle()
    val dirNotifsUi by viewModel.directNotificationsState.collectAsStateWithLifecycle()
    val allUsersUi by viewModel.allUsersState.collectAsStateWithLifecycle()
    val auditLogsUi by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val systemConfigUi by viewModel.systemConfigState.collectAsStateWithLifecycle()
    val previewRole by viewModel.previewRole.collectAsStateWithLifecycle()
    val actionState by viewModel.actionState.collectAsStateWithLifecycle()
    val mlBundle by viewModel.mlAnalyticsState.collectAsStateWithLifecycle()
    val aiAssistantState by viewModel.aiAssistantState.collectAsStateWithLifecycle()

    val profile = (profileUi as? DataUiState.Success)?.data ?: UserProfile(
        userId = currentUserId,
        role = if (viewModel.isBootstrappedAdmin) UserRole.SYSTEM_ADMIN.name else UserRole.STUDENT.name
    )
    val isAdminUser = viewModel.isBootstrappedAdmin || profile.parsedRole == UserRole.SYSTEM_ADMIN
    val effectiveRole = if (isAdminUser && previewRole != null) previewRole!! else profile.parsedRole

    val studentHistory = (historyUi as? DataUiState.Success)?.data.orEmpty()
    val institutionalFeedback = (instFeedbackUi as? DataUiState.Success)?.data.orEmpty()
    val units = (unitsUi as? DataUiState.Success)?.data.orEmpty()
    val recommendations = (recsUi as? DataUiState.Success)?.data.orEmpty()
    val publicNotifications = (pubNotifsUi as? DataUiState.Success)?.data.orEmpty()
    val directNotifications = (dirNotifsUi as? DataUiState.Success)?.data.orEmpty()
    val allUsers = (allUsersUi as? DataUiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsUi as? DataUiState.Success)?.data.orEmpty()
    val systemConfig = (systemConfigUi as? DataUiState.Success)?.data ?: SystemConfig()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionState) {
        when (val st = actionState) {
            is ActionState.Success -> {
                snackbarHostState.showSnackbar(st.message)
                viewModel.clearActionState()
            }
            is ActionState.Error -> {
                snackbarHostState.showSnackbar(st.message)
                viewModel.clearActionState()
            }
            else -> Unit
        }
    }

    val tabs = remember(effectiveRole) {
        buildList {
            add(NavTabItem(Routes.DASHBOARD, "Dashboard", "ዳሽቦርድ", Icons.Filled.Dashboard))
            add(NavTabItem(Routes.HISTORY, "Feedback", "አስተያየት", Icons.Filled.History))
            if (effectiveRole != UserRole.STUDENT) {
                add(NavTabItem(Routes.ANALYTICS, "Analytics", "ትንታኔ", Icons.Filled.Analytics))
                add(NavTabItem(Routes.DECISIONS, "Decisions", "ምክረ ሀሳቦች", Icons.Filled.Lightbulb))
            }
            add(NavTabItem(Routes.SETTINGS, "Settings", "ቅንብሮች", Icons.Filled.Settings))
        }
    }
    val topLevelRoutes = remember(tabs) { tabs.map { it.route }.toSet() }
    val showMainChrome = currentRoute in topLevelRoutes

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showMainChrome) {
                NavigationRail {
                    tabs.forEach { tab ->
                        NavigationRailItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(Routes.DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.labelEn) },
                            label = { Text(if (isAmharic) tab.labelAm else tab.labelEn) }
                        )
                    }
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = if (showMainChrome) ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (showMainChrome) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = if (isAmharic) "ጎንደር ዩኒቨርሲቲ AI" else "UoG Student Feedback AI",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = UoGNavy,
                                titleContentColor = Color.White,
                                actionIconContentColor = Color.White
                            ),
                            actions = {
                                IconButton(onClick = { navController.navigate(Routes.NOTIFICATIONS) }) {
                                    Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && showMainChrome) {
                        NavigationBar {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(Routes.DASHBOARD) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.labelEn) },
                                    label = { Text(if (isAmharic) tab.labelAm else tab.labelEn) }
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (showMainChrome && effectiveRole == UserRole.STUDENT && currentRoute != Routes.SETTINGS) {
                        FloatingActionButton(
                            onClick = { navController.navigate("submit_feedback/false") },
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.White
                        ) {
                            Icon(Icons.Filled.Lightbulb, contentDescription = "Submit Feedback")
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD
                    ) {
                        composable(Routes.DASHBOARD) {
                            RoleDashboardScreen(
                                profile = profile,
                                effectiveRole = effectiveRole,
                                isAdminUser = isAdminUser,
                                previewRole = previewRole,
                                onSelectPreviewRole = { viewModel.setPreviewRole(it) },
                                isAmharic = isAmharic,
                                studentHistory = studentHistory,
                                institutionalFeedback = institutionalFeedback,
                                recommendations = recommendations,
                                notifications = publicNotifications + directNotifications,
                                totalUsersCount = allUsers.size,
                                onNavigateSubmitFeedback = { tech -> navController.navigate("submit_feedback/$tech") },
                                onNavigateHistory = { navController.navigate(Routes.HISTORY) },
                                onNavigateFeedbackDetail = { id -> navController.navigate("feedback_detail/$id") },
                                onNavigateDecisionSupport = { navController.navigate(Routes.DECISIONS) },
                                onNavigateAnalytics = { navController.navigate(Routes.ANALYTICS) },
                                onNavigateReports = { navController.navigate(Routes.REPORTS) },
                                onNavigateNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                onNavigateProfile = { navController.navigate(Routes.SETTINGS) },
                                onNavigateUsers = { navController.navigate(Routes.USERS) },
                                onNavigateStructure = { navController.navigate(Routes.STRUCTURE) },
                                onNavigateAuditLogs = { navController.navigate(Routes.AUDIT_LOGS) }
                            )
                        }

                        composable(Routes.HISTORY) {
                            FeedbackHistoryScreen(
                                isAmharic = isAmharic,
                                isStaffOrAdmin = effectiveRole != UserRole.STUDENT,
                                studentHistory = studentHistory,
                                institutionalFeedback = institutionalFeedback,
                                onOpenDetail = { id -> navController.navigate("feedback_detail/$id") },
                                onEditPending = { item, subj, desc, rating, lang ->
                                    viewModel.editPendingFeedbackWithAi(item, subj, desc, rating, lang)
                                }
                            )
                        }

                        composable(Routes.ANALYTICS) {
                            AnalyticsScreen(
                                isAmharic = isAmharic,
                                feedbackEntries = institutionalFeedback,
                                mlBundle = mlBundle
                            )
                        }

                        composable(Routes.DECISIONS) {
                            DecisionSupportScreen(
                                profile = profile,
                                effectiveRole = effectiveRole,
                                isAmharic = isAmharic,
                                feedbackEntries = institutionalFeedback,
                                recommendations = recommendations,
                                actionState = actionState,
                                aiAssistantState = aiAssistantState,
                                onAskAi = { question -> viewModel.askInstitutionalAi(question, isAmharic) },
                                onClearAiAnswer = { viewModel.clearAiAssistant() },
                                onGenerateRecommendations = { entries, scopeLabel ->
                                    viewModel.generateDecisionSupportRecommendations(
                                        entries,
                                        scopeLabel,
                                        if (isAmharic) "am" else "en"
                                    )
                                },
                                onUpdateDecision = { rec, status, prio, notes, approver ->
                                    viewModel.updateRecommendationDecision(rec, status, prio, notes, approver)
                                }
                            )
                        }

                        composable(Routes.REPORTS) {
                            ReportsScreen(
                                isAmharic = isAmharic,
                                feedbackEntries = institutionalFeedback,
                                recommendations = recommendations
                            )
                        }

                        composable(Routes.SETTINGS) {
                            ProfileAndSettingsScreen(
                                profile = profile,
                                units = units,
                                systemConfig = systemConfig,
                                isAdminUser = isAdminUser,
                                isAmharic = isAmharic,
                                darkMode = darkMode,
                                onToggleDarkMode = { viewModel.setDarkMode(it) },
                                onSelectLanguage = { viewModel.setLanguage(it, profile) },
                                onSaveProfile = { name, sid, cid, cname, did, dname, pid, ay, sem, lang ->
                                    viewModel.saveProfile(name, sid, cid, cname, did, dname, pid, ay, sem, lang)
                                },
                                onSaveSystemConfig = { viewModel.saveSystemConfig(it) },
                                onNavigateUsers = { navController.navigate(Routes.USERS) },
                                onNavigateStructure = { navController.navigate(Routes.STRUCTURE) },
                                onNavigateAuditLogs = { navController.navigate(Routes.AUDIT_LOGS) },
                                onSignOut = {
                                    signOut(context, authScope)
                                }
                            )
                        }

                        composable(
                            route = Routes.SUBMIT_FEEDBACK,
                            arguments = listOf(navArgument("techIssue") { type = NavType.BoolType })
                        ) { backStackEntry ->
                            val tech = backStackEntry.arguments?.getBoolean("techIssue") ?: false
                            SubmitFeedbackScreen(
                                profile = profile,
                                units = units,
                                isAmharic = isAmharic,
                                initialTechnicalIssue = tech,
                                actionState = actionState,
                                onSubmit = { anon, cid, cname, did, dname, pname, ay, sem, ccode, cnameCourse, cat, subj, desc, lang, rating ->
                                    viewModel.submitFeedbackWithAi(
                                        userProfile = profile,
                                        anonymousSubmission = anon,
                                        collegeId = cid,
                                        collegeName = cname,
                                        departmentId = did,
                                        departmentName = dname,
                                        programName = pname,
                                        academicYear = ay,
                                        semester = sem,
                                        courseCode = ccode,
                                        courseName = cnameCourse,
                                        category = cat,
                                        subject = subj,
                                        description = desc,
                                        language = lang,
                                        rating = rating,
                                        onComplete = { feedbackId ->
                                            navController.popBackStack()
                                            navController.navigate("feedback_detail/$feedbackId")
                                        }
                                    )
                                },
                                onClearAction = { viewModel.clearActionState() },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = Routes.FEEDBACK_DETAIL,
                            arguments = listOf(navArgument("feedbackId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val fbId = backStackEntry.arguments?.getString("feedbackId").orEmpty()
                            FeedbackDetailAndSentimentScreen(
                                feedbackId = fbId,
                                isAmharic = isAmharic,
                                effectiveRole = effectiveRole,
                                institutionalFeedback = institutionalFeedback,
                                studentHistory = studentHistory,
                                mlModel = mlBundle.model,
                                onUpdateReview = { fb, status, note ->
                                    viewModel.updateFeedbackReview(fb, status, note)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.NOTIFICATIONS) {
                            NotificationsScreen(
                                isAmharic = isAmharic,
                                canPublish = effectiveRole != UserRole.STUDENT,
                                publicNotifications = publicNotifications,
                                directNotifications = directNotifications,
                                onPublishAnnouncement = { tEn, tAm, mEn, mAm, role ->
                                    viewModel.publishAnnouncement(tEn, tAm, mEn, mAm, role)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.USERS) {
                            UserManagementScreen(
                                isAmharic = isAmharic,
                                users = allUsers,
                                units = units,
                                onUpdateUserRole = { target, role, active, cid, cname, did, dname ->
                                    viewModel.updateUserRole(target, role, active, cid, cname, did, dname)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.STRUCTURE) {
                            InstitutionalStructureScreen(
                                isAmharic = isAmharic,
                                units = units,
                                onSaveUnit = { id, type, code, nEn, nAm, pid, campus, active ->
                                    viewModel.saveInstitutionalUnit(id, type, code, nEn, nAm, pid, campus, active)
                                },
                                onToggleActive = { viewModel.toggleUnitActive(it) },
                                onLoadSampleDemo = { viewModel.loadSampleDemoDataset() },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.AUDIT_LOGS) {
                            AuditLogsScreen(
                                isAmharic = isAmharic,
                                logs = auditLogs,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
