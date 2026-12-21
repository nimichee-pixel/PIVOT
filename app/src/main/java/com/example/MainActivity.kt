package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.remote.MlsAndAddressClient
import com.example.data.repository.AiDesignRepository
import com.example.data.repository.FlipRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOutUser
import com.example.notifications.ProjectNotificationManager
import com.example.ui.FlipViewModel
import com.example.ui.UiState
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AiStudioSubTab
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BpoPortalHubScreen
import com.example.ui.screens.BpoTab
import com.example.ui.screens.BpoWelcomeScreen
import com.example.ui.screens.PivotAdminScreen
import com.example.ui.screens.PivotInspectorScreen
import com.example.ui.screens.PivotLandingScreen
import com.example.ui.screens.ContractorHubScreen
import com.example.ui.screens.CreateProjectDialog
import com.example.ui.screens.EstimatorScreen
import com.example.ui.screens.FinanceDashboardScreen
import com.example.ui.screens.FinishesScreen
import com.example.ui.screens.JoinProjectDialog
import com.example.ui.screens.MaterialsScreen
import com.example.ui.screens.MlsLookupDialog
import com.example.ui.screens.NotificationsAndProfileDialog
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PartnerPlatformScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.theme.FlipTrackTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class FlipTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW(R.string.tab_overview, Icons.Filled.HomeWork, Icons.Outlined.HomeWork),
    PROGRESS(R.string.tab_progress, Icons.Filled.Construction, Icons.Outlined.Construction),
    MATERIALS(R.string.tab_materials, Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart),
    AI_STUDIO(R.string.tab_ai_studio, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    FINANCE(R.string.tab_finance, Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance)
}

class MainActivity : ComponentActivity() {
    private var latestIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        latestIntent = intent
        // Must run before any UI, ViewModels, or Firebase AI / Firestore calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            FlipTrackTheme {
                FlipTrackRoot(incomingIntent = latestIntent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntent = intent
    }
}

@Composable
private fun FlipTrackRoot(incomingIntent: Intent?) {
    var currentScreen by rememberSaveable { mutableStateOf("welcome") } // "welcome", "realtor_nina", "runner", "admin_kavi"

    when (currentScreen) {
        "welcome" -> PivotLandingScreen(
            onOpenRealtorNina = { currentScreen = "realtor_nina" },
            onOpenRunner = { currentScreen = "runner" },
            onOpenAdminKavi = { currentScreen = "admin_kavi" }
        )
        "realtor_nina" -> PivotInspectorScreen(
            userRole = "nina",
            onLogout = { currentScreen = "welcome" }
        )
        "runner" -> PivotInspectorScreen(
            userRole = "runner",
            onLogout = { currentScreen = "welcome" }
        )
        "admin_kavi" -> PivotAdminScreen(
            onLogout = { currentScreen = "welcome" }
        )
        else -> PivotLandingScreen(
            onOpenRealtorNina = { currentScreen = "realtor_nina" },
            onOpenRunner = { currentScreen = "runner" },
            onOpenAdminKavi = { currentScreen = "admin_kavi" }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    userId: String,
    userEmail: String,
    userName: String,
    incomingIntent: Intent?,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FlipViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FlipViewModel(
                    repository = FlipRepository(db = db),
                    aiRepository = AiDesignRepository(),
                    mlsClient = MlsAndAddressClient(),
                    notificationManager = ProjectNotificationManager(app),
                    currentUserId = userId,
                    initialDisplayName = userName,
                    initialEmail = userEmail,
                    appContext = app
                )
            }
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val updatesState by viewModel.updatesState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val materialsState by viewModel.materialsState.collectAsStateWithLifecycle()
    val photosState by viewModel.photosState.collectAsStateWithLifecycle()
    val floorPlansState by viewModel.floorPlansState.collectAsStateWithLifecycle()
    val finishesState by viewModel.finishesState.collectAsStateWithLifecycle()
    val aiDesignsState by viewModel.aiDesignsState.collectAsStateWithLifecycle()
    val estimatesState by viewModel.estimatesState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val financialSummary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val liveAlerts by viewModel.liveAlerts.collectAsStateWithLifecycle()
    val addressResults by viewModel.addressResults.collectAsStateWithLifecycle()
    val isMlsBusy by viewModel.isMlsBusy.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(FlipTab.OVERVIEW) }
    var progressSubTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var aiInitialSubTab by remember { mutableStateOf(AiStudioSubTab.LISTING) }
    var showContractorHub by rememberSaveable { mutableStateOf(false) }
    var showPartnerHub by rememberSaveable { mutableStateOf(false) }
    var showBpoHub by rememberSaveable { mutableStateOf(false) }
    var showProjectSwitcherMenu by remember { mutableStateOf(false) }

    var showCreateProject by remember { mutableStateOf(false) }
    var showJoinProject by remember { mutableStateOf(false) }
    var showMlsDialog by remember { mutableStateOf(false) }
    var showAlertsDialog by remember { mutableStateOf(false) }
    var notifPermissionGranted by remember { mutableStateOf(viewModel.hasNotificationPermission()) }

    LaunchedEffect(incomingIntent) {
        if (incomingIntent != null && viewModel.handleIncomingIntent(incomingIntent)) {
            showPartnerHub = true
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    if (showContractorHub) {
        ContractorHubScreen(
            viewModel = viewModel,
            onClose = { showContractorHub = false }
        )
        return
    }

    if (showPartnerHub) {
        PartnerPlatformScreen(
            viewModel = viewModel,
            onClose = { showPartnerHub = false }
        )
        return
    }

    if (showBpoHub) {
        BpoPortalHubScreen(
            viewModel = viewModel,
            onClose = { showBpoHub = false }
        )
        return
    }

    BackHandler(enabled = currentTab != FlipTab.OVERVIEW) {
        currentTab = FlipTab.OVERVIEW
    }

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable(enabled = projects.isNotEmpty()) {
                                        showProjectSwitcherMenu = true
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("topbar_project_switcher")
                            ) {
                                Text(
                                    text = activeProject?.title ?: stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (projects.isNotEmpty()) {
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Switch Project Area",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showProjectSwitcherMenu,
                                onDismissRequest = { showProjectSwitcherMenu = false }
                            ) {
                                projects.forEach { proj ->
                                    val isActive = proj.id == activeProject?.id
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(proj.title, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "${proj.sectorEnum().label} • ${proj.scaleEnum().label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            if (isActive) Icon(Icons.Default.Check, contentDescription = null)
                                        },
                                        onClick = {
                                            viewModel.selectProject(proj.id)
                                            showProjectSwitcherMenu = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("New Project Area") },
                                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                    onClick = {
                                        showProjectSwitcherMenu = false
                                        showCreateProject = true
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    actions = {
                        IconButton(
                            onClick = { showPartnerHub = true },
                            modifier = Modifier.testTag("partner_hub_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "Partner Pipeline, AI Video Tutorials & Managed Tiers"
                            )
                        }
                        IconButton(
                            onClick = { showContractorHub = true },
                            modifier = Modifier.testTag("contractor_hub_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Engineering,
                                contentDescription = "Contractor Sign-Up, Profile & Billing"
                            )
                        }
                        IconButton(
                            onClick = { showBpoHub = true },
                            modifier = Modifier.testTag("bpo_hub_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Engineering,
                                contentDescription = "BPO & Field Inspection SaaS Hub"
                            )
                        }
                        IconButton(
                            onClick = { showAlertsDialog = true },
                            modifier = Modifier.testTag("alerts_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (liveAlerts.isNotEmpty()) {
                                        Badge { Text("${liveAlerts.size}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Real-time notifications and account"
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        FlipTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        FlipTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        when (currentTab) {
                            FlipTab.OVERVIEW -> OverviewScreen(
                                projectsState = projectsState,
                                activeProject = activeProject,
                                photosState = photosState,
                                financialSummary = financialSummary,
                                viewModel = viewModel,
                                onOpenNewProject = { showCreateProject = true },
                                onOpenJoinProject = { showJoinProject = true },
                                onOpenMlsDialog = { showMlsDialog = true },
                                onOpenFinanceTab = { currentTab = FlipTab.FINANCE },
                                onOpenEstimator = {
                                    progressSubTabIndex = 1
                                    currentTab = FlipTab.PROGRESS
                                },
                                onOpenPartnerHub = { showPartnerHub = true },
                                onOpenFinishes = {
                                    progressSubTabIndex = 2
                                    currentTab = FlipTab.PROGRESS
                                },
                                onOpenAiStudio = {
                                    aiInitialSubTab = AiStudioSubTab.LISTING
                                    currentTab = FlipTab.AI_STUDIO
                                },
                                onOpenFloorScanner = {
                                    aiInitialSubTab = AiStudioSubTab.FLOOR_SCANNER
                                    currentTab = FlipTab.AI_STUDIO
                                },
                                onOpenVisualMeasure = {
                                    aiInitialSubTab = AiStudioSubTab.VISUAL_MEASURE
                                    currentTab = FlipTab.AI_STUDIO
                                },
                                onOpenContractorHub = { showContractorHub = true }
                            )

                            FlipTab.PROGRESS -> Column(modifier = Modifier.fillMaxSize()) {
                                TabRow(selectedTabIndex = progressSubTabIndex.coerceIn(0, 2)) {
                                    Tab(
                                        selected = progressSubTabIndex == 0,
                                        onClick = { progressSubTabIndex = 0 },
                                        text = { Text("Updates", maxLines = 1) },
                                        modifier = Modifier.testTag("progress_subtab_updates")
                                    )
                                    Tab(
                                        selected = progressSubTabIndex == 1,
                                        onClick = { progressSubTabIndex = 1 },
                                        text = { Text("Estimator", maxLines = 1) },
                                        modifier = Modifier.testTag("progress_subtab_estimator")
                                    )
                                    Tab(
                                        selected = progressSubTabIndex == 2,
                                        onClick = { progressSubTabIndex = 2 },
                                        text = { Text("Finishes", maxLines = 1) },
                                        modifier = Modifier.testTag("progress_subtab_finishes")
                                    )
                                }
                                when (progressSubTabIndex) {
                                    0 -> ProgressScreen(
                                        activeProject = activeProject,
                                        updatesState = updatesState,
                                        tasksState = tasksState,
                                        viewModel = viewModel
                                    )
                                    1 -> EstimatorScreen(
                                        activeProject = activeProject,
                                        estimatesState = estimatesState,
                                        photosState = photosState,
                                        viewModel = viewModel
                                    )
                                    else -> FinishesScreen(
                                        activeProject = activeProject,
                                        finishesState = finishesState,
                                        viewModel = viewModel
                                    )
                                }
                            }

                            FlipTab.MATERIALS -> MaterialsScreen(
                                activeProject = activeProject,
                                materialsState = materialsState,
                                viewModel = viewModel
                            )

                            FlipTab.AI_STUDIO -> AiStudioScreen(
                                activeProject = activeProject,
                                photosState = photosState,
                                floorPlansState = floorPlansState,
                                aiDesignsState = aiDesignsState,
                                viewModel = viewModel,
                                initialSubTab = aiInitialSubTab
                            )

                            FlipTab.FINANCE -> FinanceDashboardScreen(
                                activeProject = activeProject,
                                summary = financialSummary,
                                expensesState = expensesState,
                                viewModel = viewModel
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateProject) {
        CreateProjectDialog(
            addressResults = addressResults,
            isMlsBusy = isMlsBusy,
            viewModel = viewModel,
            onDismiss = { showCreateProject = false }
        )
    }

    if (showJoinProject) {
        JoinProjectDialog(
            onDismiss = { showJoinProject = false },
            onJoin = { code, role ->
                viewModel.joinProjectByCode(code, role)
                showJoinProject = false
            }
        )
    }

    if (showMlsDialog && activeProject != null) {
        MlsLookupDialog(
            project = activeProject!!,
            isMlsBusy = isMlsBusy,
            viewModel = viewModel,
            onDismiss = { showMlsDialog = false }
        )
    }

    if (showAlertsDialog) {
        NotificationsAndProfileDialog(
            alerts = liveAlerts,
            displayName = viewModel.currentDisplayName(),
            hasNotificationPermission = notifPermissionGranted,
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onClearAlerts = { viewModel.clearAlerts() },
            onSignOut = {
                showAlertsDialog = false
                signOutUser(credentialManager, scope)
            },
            onDismiss = { showAlertsDialog = false }
        )
    }
}
