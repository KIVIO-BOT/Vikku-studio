package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.data.ModProfileEntity
import com.example.core.data.ProjectEntity
import com.example.core.data.StudioRepository
import com.example.core.model.ProjectType
import com.example.feature.apkstudio.ApkStudioScreen
import com.example.feature.apkstudio.ApkStudioTab
import com.example.feature.apkstudio.ApkStudioViewModel
import com.example.feature.codestudio.CodeStudioScreen
import com.example.feature.codestudio.CodeStudioViewModel
import com.example.feature.home.HomeScreen
import com.example.feature.pets.FloatingParticlesLayer
import com.example.feature.projects.ProjectsScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.tools.ModToolAction
import com.example.feature.tools.ToolsScreen
import com.example.ui.components.VikkuLogoEmblem
import com.example.ui.components.VikkuSplashOverlay
import com.example.ui.theme.LocalVikkuColors
import com.example.ui.theme.VikkuStudioTheme

enum class StudioDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    PROJECTS("projects", "Projects", "Projects", Icons.Rounded.Folder, Icons.Outlined.Folder),
    APK_STUDIO("apk_studio", "APK Studio", "APK", Icons.Rounded.Android, Icons.Outlined.Android),
    CODE_STUDIO("code_studio", "Code Studio", "Code", Icons.Rounded.Code, Icons.Outlined.Code),
    TOOLS("tools", "Toolbox", "Tools", Icons.Rounded.Build, Icons.Outlined.Build),
    SETTINGS("settings", "Settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VikkuStudioApp() {
    val context = LocalContext.current
    val repository = remember { StudioRepository(context.applicationContext) }

    val mainViewModel: StudioMainViewModel = viewModel(
        factory = StudioMainViewModel.Factory(context, repository)
    )
    val apkViewModel: ApkStudioViewModel = viewModel(
        factory = ApkStudioViewModel.Factory(context, repository)
    )
    val codeViewModel: CodeStudioViewModel = viewModel(
        factory = CodeStudioViewModel.Factory(repository)
    )

    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val allProjects by mainViewModel.allProjects.collectAsStateWithLifecycle()
    val recentProjects by mainViewModel.recentProjects.collectAsStateWithLifecycle()
    val modProfiles by mainViewModel.modProfiles.collectAsStateWithLifecycle()
    val storageStats by mainViewModel.storageStats.collectAsStateWithLifecycle()
    val keystoreInfo by mainViewModel.keystoreInfo.collectAsStateWithLifecycle()
    val mainToast by mainViewModel.toastMessage.collectAsStateWithLifecycle()

    val apkState by apkViewModel.uiState.collectAsStateWithLifecycle()
    val codeState by codeViewModel.uiState.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(true) }
    var pendingImageEntryPath by remember { mutableStateOf<String?>(null) }
    var pendingZipExportProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var pendingPostImportTab by remember { mutableStateOf<ApkStudioTab?>(null) }
    var pendingPostImportProfile by remember { mutableStateOf<ModProfileEntity?>(null) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: StudioDestination.HOME.route
    val currentDest = StudioDestination.entries.firstOrNull { it.route == currentRoute }
        ?: StudioDestination.HOME

    fun navigateTo(dest: StudioDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(mainToast) {
        mainToast?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearToast()
        }
    }
    LaunchedEffect(apkState.statusBanner) {
        apkState.statusBanner?.let {
            mainViewModel.refreshStorageStats()
            mainViewModel.refreshKeystoreInfo()
            snackbarHostState.showSnackbar(it)
            apkViewModel.clearMessages()
        }
    }
    LaunchedEffect(apkState.analysis?.workspaceId) {
        if (apkState.analysis != null) {
            pendingPostImportProfile?.let { prof ->
                apkViewModel.applyModProfile(prof)
                pendingPostImportProfile = null
            }
            pendingPostImportTab?.let { tab ->
                apkViewModel.selectTab(tab)
                pendingPostImportTab = null
            }
        }
    }
    LaunchedEffect(codeState.statusBanner) {
        codeState.statusBanner?.let {
            mainViewModel.refreshStorageStats()
            snackbarHostState.showSnackbar(it)
            codeViewModel.clearMessages()
        }
    }
    LaunchedEffect(codeState.errorMessage) {
        codeState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            codeViewModel.clearMessages()
        }
    }

    // SAF & Photo Picker Launchers (zero broad storage permissions)
    val apkImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            apkViewModel.importApk(uri)
            navigateTo(StudioDestination.APK_STUDIO)
        } else {
            pendingPostImportTab = null
            pendingPostImportProfile = null
        }
    }

    val apkExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        if (uri != null) {
            apkViewModel.exportRebuiltApk(uri)
        }
    }

    val zipExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val target = pendingZipExportProject ?: codeState.activeProject
        if (uri != null && target != null) {
            mainViewModel.exportProjectZip(target, uri)
        }
        pendingZipExportProject = null
    }

    val iconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            apkViewModel.stageIconReplacementForAllMipmaps(uri)
        }
    }

    val entryImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val entryPath = pendingImageEntryPath
        if (uri != null && entryPath != null) {
            apkViewModel.stageImageReplacement(entryPath, uri)
        }
        pendingImageEntryPath = null
    }

    fun launchApkImport() {
        apkImportLauncher.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
    }

    fun openProjectInStudio(project: ProjectEntity) {
        if (project.type == ProjectType.APK_MOD.name) {
            apkViewModel.loadProject(project)
            navigateTo(StudioDestination.APK_STUDIO)
        } else {
            codeViewModel.openProject(project)
            navigateTo(StudioDestination.CODE_STUDIO)
        }
    }

    VikkuStudioTheme(
        themePreference = settings.themePreference,
        accentPreset = settings.accentPreset
    ) {
        val ext = LocalVikkuColors.current

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        navigationIcon = {
                            if (currentDest == StudioDestination.SETTINGS) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("topbar_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                            } else {
                                Box(modifier = Modifier.padding(start = 12.dp, end = 4.dp)) {
                                    VikkuLogoEmblem(size = 30.dp, glowEnabled = false)
                                }
                            }
                        },
                        title = {
                            Text(
                                text = if (currentDest == StudioDestination.HOME) "VIKKU Studio" else currentDest.label,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            if (currentDest != StudioDestination.SETTINGS) {
                                IconButton(
                                    onClick = { navigateTo(StudioDestination.SETTINGS) },
                                    modifier = Modifier.testTag("topbar_settings_button")
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Open settings")
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail && currentDest != StudioDestination.SETTINGS) {
                        val bottomTabs = listOf(
                            StudioDestination.HOME,
                            StudioDestination.PROJECTS,
                            StudioDestination.APK_STUDIO,
                            StudioDestination.CODE_STUDIO,
                            StudioDestination.TOOLS
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            bottomTabs.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.shortLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ext.accentPrimary,
                                        selectedTextColor = ext.accentPrimary,
                                        indicatorColor = ext.accentPrimary.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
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
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.size(8.dp))
                            StudioDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.shortLabel) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        FloatingParticlesLayer(
                            enabled = settings.animationsEnabled && settings.particlesEnabled
                        )

                        NavHost(
                            navController = navController,
                            startDestination = StudioDestination.HOME.route
                        ) {
                            composable(StudioDestination.HOME.route) {
                                HomeScreen(
                                    settings = settings,
                                    recentProjects = recentProjects,
                                    storageStats = storageStats,
                                    onImportApkClick = { launchApkImport() },
                                    onCreateCodeProject = { name, type, pkg ->
                                        codeViewModel.createProject(name, type, pkg)
                                        navigateTo(StudioDestination.CODE_STUDIO)
                                    },
                                    onOpenProject = { openProjectInStudio(it) },
                                    onSeeAllProjects = { navigateTo(StudioDestination.PROJECTS) },
                                    onQuickNavigateApkTab = { tab ->
                                        apkViewModel.selectTab(tab)
                                        navigateTo(StudioDestination.APK_STUDIO)
                                    },
                                    onOpenCodeStudio = { navigateTo(StudioDestination.CODE_STUDIO) },
                                    onOpenTools = { navigateTo(StudioDestination.TOOLS) }
                                )
                            }

                            composable(StudioDestination.PROJECTS.route) {
                                ProjectsScreen(
                                    projects = allProjects,
                                    animationsEnabled = settings.animationsEnabled,
                                    onImportApkClick = { launchApkImport() },
                                    onCreateCodeProject = { name, type, pkg ->
                                        codeViewModel.createProject(name, type, pkg)
                                        navigateTo(StudioDestination.CODE_STUDIO)
                                    },
                                    onOpenProject = { openProjectInStudio(it) },
                                    onBackupProjectZip = { proj ->
                                        pendingZipExportProject = proj
                                        zipExportLauncher.launch("${proj.name.replace(" ", "_")}_backup.zip")
                                    },
                                    onDuplicateProject = { mainViewModel.duplicateProject(it) },
                                    onDeleteProject = { mainViewModel.deleteProject(it) }
                                )
                            }

                            composable(StudioDestination.APK_STUDIO.route) {
                                ApkStudioScreen(
                                    uiState = apkState,
                                    animationsEnabled = settings.animationsEnabled,
                                    onImportApkClick = { launchApkImport() },
                                    onSelectTab = { apkViewModel.selectTab(it) },
                                    onStageAppName = { apkViewModel.stageAppName(it) },
                                    onPickAppIcon = {
                                        iconPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onPickImageForEntry = { path ->
                                        pendingImageEntryPath = path
                                        entryImagePickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onOpenEntryPreview = { apkViewModel.openEntryPreview(it) },
                                    onCloseEntryPreview = { apkViewModel.closeEntryPreview() },
                                    onStageTextReplacement = { p, txt -> apkViewModel.stageTextReplacement(p, txt) },
                                    onStageArscString = { idx, v -> apkViewModel.stageArscString(idx, v) },
                                    onToggleCleanup = { apkViewModel.toggleCleanupEntry(it) },
                                    onCleanupAllCandidates = { apkViewModel.stageAllCleanupCandidates() },
                                    onUpdateQueries = { rq, sq -> apkViewModel.updateSearchQueries(rq, sq) },
                                    onSetSigningOptions = { v1, v2 -> apkViewModel.setSigningOptions(v1, v2) },
                                    onRebuildAndSign = { apkViewModel.rebuildAndSignApk() },
                                    onExportRebuiltApk = {
                                        val base = (apkState.stagedMod.newAppName ?: apkState.analysis?.appLabel ?: "app")
                                            .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                        apkExportLauncher.launch("${base}_vikku_signed.apk")
                                    },
                                    onRestoreOriginal = { apkViewModel.restoreOriginal() }
                                )
                            }

                            composable(StudioDestination.CODE_STUDIO.route) {
                                val codeProjects = remember(allProjects) {
                                    allProjects.filter { it.type != ProjectType.APK_MOD.name }
                                }
                                CodeStudioScreen(
                                    uiState = codeState,
                                    settings = settings,
                                    availableCodeProjects = codeProjects,
                                    onCreateProject = { name, type, pkg ->
                                        codeViewModel.createProject(name, type, pkg)
                                    },
                                    onOpenProject = { codeViewModel.openProject(it) },
                                    onSelectFile = { codeViewModel.selectFile(it) },
                                    onEditorTextChange = { codeViewModel.updateEditorText(it) },
                                    onUndo = { codeViewModel.undo() },
                                    onRedo = { codeViewModel.redo() },
                                    onSaveNow = { codeViewModel.saveActiveFileNow(silent = false) },
                                    onCreateFile = { codeViewModel.createNewFile(it) },
                                    onDeleteFile = { codeViewModel.deleteFile(it) },
                                    onToggleSearch = { codeViewModel.toggleSearchBar() },
                                    onUpdateSearch = { q, r -> codeViewModel.updateSearch(q, r) },
                                    onReplaceNext = { codeViewModel.replaceNext() },
                                    onReplaceAll = { codeViewModel.replaceAll() },
                                    onRunValidation = { codeViewModel.runLocalValidationAndBuildCheck() },
                                    onDismissBuildLogs = { codeViewModel.setBuildLogsVisible(false) },
                                    onExportZip = {
                                        val proj = codeState.activeProject
                                        if (proj != null) {
                                            pendingZipExportProject = proj
                                            zipExportLauncher.launch("${proj.name.replace(" ", "_")}.zip")
                                        }
                                    }
                                )
                            }

                            composable(StudioDestination.TOOLS.route) {
                                ToolsScreen(
                                    hasActiveApk = apkState.analysis != null,
                                    activeApkName = apkState.analysis?.appLabel,
                                    modProfiles = modProfiles,
                                    onInvokeTool = { action ->
                                        if (action == ModToolAction.PROJECT_BACKUP) {
                                            val proj = apkState.activeProject ?: codeState.activeProject
                                            if (proj != null) {
                                                pendingZipExportProject = proj
                                                zipExportLauncher.launch("${proj.name.replace(" ", "_")}_backup.zip")
                                            } else {
                                                navigateTo(StudioDestination.PROJECTS)
                                            }
                                            return@ToolsScreen
                                        }
                                        if (action == ModToolAction.RESTORE_ORIGINAL) {
                                            if (apkState.analysis != null) {
                                                apkViewModel.restoreOriginal()
                                                navigateTo(StudioDestination.APK_STUDIO)
                                            } else {
                                                mainViewModel.showToast("Import an APK first to restore its original resources.")
                                            }
                                            return@ToolsScreen
                                        }

                                        val targetTab = when (action) {
                                            ModToolAction.RENAME_APP,
                                            ModToolAction.CHANGE_ICON,
                                            ModToolAction.REPLACE_LOGO -> ApkStudioTab.BRANDING
                                            ModToolAction.EDIT_TEXT,
                                            ModToolAction.REPLACE_IMAGES,
                                            ModToolAction.RESOURCE_CLEANUP -> ApkStudioTab.RESOURCES
                                            ModToolAction.APK_ANALYZER -> ApkStudioTab.ANALYZER
                                            ModToolAction.APK_SIGNER,
                                            ModToolAction.APK_REBUILDER -> ApkStudioTab.BUILD
                                            else -> ApkStudioTab.ANALYZER
                                        }
                                        if (apkState.analysis == null) {
                                            pendingPostImportTab = targetTab
                                            launchApkImport()
                                        } else {
                                            apkViewModel.selectTab(targetTab)
                                            navigateTo(StudioDestination.APK_STUDIO)
                                        }
                                    },
                                    onApplyProfile = { profile ->
                                        if (apkState.analysis == null) {
                                            pendingPostImportProfile = profile
                                            pendingPostImportTab = ApkStudioTab.BUILD
                                            launchApkImport()
                                        } else {
                                            apkViewModel.applyModProfile(profile)
                                            apkViewModel.selectTab(ApkStudioTab.BUILD)
                                            navigateTo(StudioDestination.APK_STUDIO)
                                        }
                                    },
                                    onSaveProfile = { name, desc, targetName, clean, v1, v2 ->
                                        mainViewModel.saveModProfile(name, desc, targetName, clean, v1, v2)
                                    },
                                    onDeleteProfile = { mainViewModel.deleteModProfile(it) }
                                )
                            }

                            composable(StudioDestination.SETTINGS.route) {
                                BackHandler { navController.popBackStack() }
                                SettingsScreen(
                                    settings = settings,
                                    keystoreInfo = keystoreInfo,
                                    storageStats = storageStats,
                                    onSetTheme = { mainViewModel.setThemePreference(it) },
                                    onSetAccent = { mainViewModel.setAccentPreset(it) },
                                    onSetPetType = { mainViewModel.setPetType(it) },
                                    onSetAnimations = { mainViewModel.setAnimationsEnabled(it) },
                                    onSetParticles = { mainViewModel.setParticlesEnabled(it) },
                                    onSetAutosave = { mainViewModel.setAutosaveEnabled(it) },
                                    onSetLineNumbers = { mainViewModel.setShowLineNumbers(it) },
                                    onSetFontSize = { mainViewModel.setEditorFontSize(it) },
                                    onRegenerateKeystore = { alias, cn -> mainViewModel.regenerateKeystore(alias, cn) },
                                    onClearCaches = { mainViewModel.clearCaches() }
                                )
                            }
                        }
                    }
                }
            }

            VikkuSplashOverlay(
                visible = showSplash,
                animationsEnabled = settings.animationsEnabled,
                onDismissed = { showSplash = false }
            )
        }
    }
}
