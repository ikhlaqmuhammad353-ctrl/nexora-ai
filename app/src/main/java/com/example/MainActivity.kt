package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.domain.model.StudioDepartment
import com.example.ui.auth.AuthScreen
import com.example.ui.components.NexoraOrbPulse
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.departmentIconFor
import com.example.ui.screens.AgentsScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.CreditLedgerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DepartmentWorkspaceScreen
import com.example.ui.screens.EnterpriseHealthScreen
import com.example.ui.screens.IntegrationsAndSettingsScreen
import com.example.ui.screens.KnowledgeBaseScreen
import com.example.ui.screens.StudiosHubScreen
import com.example.ui.screens.TaskManagerScreen
import com.example.ui.screens.UniversalChecklistScreen
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraGlassBorder
import com.example.ui.theme.NexoraMidnight
import com.example.ui.theme.NexoraObsidian
import com.example.ui.theme.NexoraSurface
import com.example.ui.theme.NexoraSurfaceElevated
import com.example.ui.theme.NexoraTheme
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topNavItems = listOf(
    TopNavItem("dashboard", "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    TopNavItem("tasks", "Tasks", Icons.Filled.EventNote, Icons.Outlined.EventNote),
    TopNavItem("assistant", "Brain", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    TopNavItem("agents", "Agents", Icons.Filled.Groups, Icons.Outlined.Groups),
    TopNavItem("studios", "Studios", Icons.Filled.Hub, Icons.Outlined.Hub),
    TopNavItem("automation", "Flows", Icons.Filled.Build, Icons.Outlined.Build),
    TopNavItem("settings", "System", Icons.Filled.Settings, Icons.Outlined.Settings)
)

private val compactBottomBarRoutes = setOf("dashboard", "tasks", "assistant", "studios", "settings")

private val railDepartmentShortcuts = listOf(
    StudioDepartment.VIDEO_EDITOR to "Clip",
    StudioDepartment.VIDEO to "Video",
    StudioDepartment.IMAGE to "Image",
    StudioDepartment.CODING to "Code",
    StudioDepartment.RESEARCH to "Research",
    StudioDepartment.ANALYTICS to "Data"
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check configuration with launch intent before any UI or Firebase ops
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            NexoraRootApp(auth = firebaseAuth)
        }
    }
}

@Composable
private fun NexoraRootApp(auth: FirebaseAuth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        NexoraTheme(darkTheme = true) {
            Surface(modifier = Modifier.fillMaxSize()) {
                AuthScreen(onAuthSuccess = {})
            }
        }
    } else {
        key(user.uid) {
            val vm: NexoraViewModel = hiltViewModel<NexoraViewModel, NexoraViewModel.Factory>(
                key = user.uid
            ) { factory ->
                factory.create(
                    userId = user.uid,
                    displayName = user.displayName ?: "Nexora User",
                    email = user.email ?: ""
                )
            }
            val isDark by vm.isDarkTheme.collectAsStateWithLifecycle()
            NexoraTheme(darkTheme = isDark) {
                NexoraMainScaffold(viewModel = vm, onSignedOut = {})
            }
        }
    }
}

@Composable
private fun NexoraMainScaffold(
    viewModel: NexoraViewModel,
    onSignedOut: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentDeptArg = navBackStackEntry?.arguments?.getString("deptId")
    val snackbarHostState = remember { SnackbarHostState() }
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val preferNavigationRail by viewModel.preferNavigationRail.collectAsStateWithLifecycle()
    val scheduledTasks by viewModel.scheduledTasks.collectAsStateWithLifecycle()
    val ceoQueue by viewModel.ceoQueueSnapshot.collectAsStateWithLifecycle()
    val pendingTasksBadgeCount = remember(scheduledTasks, ceoQueue) {
        scheduledTasks.count { it.status != "COMPLETED" } + (ceoQueue?.pendingCount ?: 0)
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var drawerSearch by remember { mutableStateOf("") }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    LaunchedEffect(banner) {
        val msg = banner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val navigateToTopTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openDepartment: (String) -> Unit = { deptId ->
        navController.navigate("department/$deptId") {
            launchSingleTop = true
        }
    }

    val openKnowledge: () -> Unit = {
        navController.navigate("knowledge") {
            launchSingleTop = true
        }
    }

    val filteredDepartments = remember(drawerSearch) {
        val q = drawerSearch.trim().lowercase()
        StudioDepartment.entries.filter { dept ->
            q.isBlank() || dept.title.lowercase().contains(q) || dept.subtitle.lowercase().contains(q)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = NexoraMidnight,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .widthIn(max = 330.dp)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NexoraOrbPulse(isActive = false)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "NEXORA DEPARTMENTS",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "20 AI Studios & Core Systems",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraCyan
                                )
                            }
                        }
                        IconButton(
                            onClick = { scope.launch { drawerState.close() } },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_departments_drawer")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close departments drawer",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = drawerSearch,
                        onValueChange = { drawerSearch = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_department_search"),
                        placeholder = { Text("Search 20 departments...", maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search departments",
                                tint = NexoraCyan
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexoraCyan,
                            unfocusedBorderColor = NexoraGlassBorder
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item {
                            Text(
                                text = "CORE COMMAND",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        items(topNavItems, key = { "drawer_core_${it.route}" }) { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationDrawerItem(
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = selected,
                                onClick = {
                                    navigateToTopTab(item.route)
                                    scope.launch { drawerState.close() }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = NexoraSurfaceElevated,
                                    selectedIconColor = NexoraCyan,
                                    selectedTextColor = NexoraCyan,
                                    unselectedContainerColor = Color.Transparent
                                ),
                                modifier = Modifier.testTag("drawer_core_${item.route}")
                            )
                        }

                        item {
                            val selectedKnowledge = currentDestination?.hierarchy?.any { it.route == "knowledge" } == true
                            NavigationDrawerItem(
                                label = { Text("Knowledge Base", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = selectedKnowledge,
                                onClick = {
                                    openKnowledge()
                                    scope.launch { drawerState.close() }
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Default.Bookmark,
                                        contentDescription = "Knowledge Base"
                                    )
                                },
                                badge = { NexoraStatusPill("Memory", NexoraViolet) },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = NexoraSurfaceElevated,
                                    selectedIconColor = NexoraCyan,
                                    selectedTextColor = NexoraCyan,
                                    unselectedContainerColor = Color.Transparent
                                ),
                                modifier = Modifier.testTag("drawer_knowledge")
                            )
                        }

                        item {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = NexoraGlassBorder.copy(alpha = 0.5f)
                            )
                            Text(
                                text = "SPECIALIST DEPARTMENTS (${filteredDepartments.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        items(filteredDepartments, key = { "drawer_dept_${it.id}" }) { dept ->
                            val selected = currentDestination?.route?.startsWith("department") == true &&
                                currentDeptArg == dept.id
                            NavigationDrawerItem(
                                label = {
                                    Column {
                                        Text(
                                            text = dept.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = dept.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                selected = selected,
                                onClick = {
                                    openDepartment(dept.id)
                                    scope.launch { drawerState.close() }
                                },
                                icon = {
                                    Icon(
                                        imageVector = departmentIconFor(dept),
                                        contentDescription = dept.title
                                    )
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = NexoraSurfaceElevated,
                                    selectedIconColor = NexoraCyan,
                                    selectedTextColor = NexoraCyan,
                                    unselectedContainerColor = Color.Transparent
                                ),
                                modifier = Modifier.testTag("drawer_dept_${dept.id}")
                            )
                        }
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            val isCompactWidth = maxWidth < 600.dp
            val useRail = !isCompactWidth || preferNavigationRail

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = NexoraMidnight,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            topNavItems
                                .filter { it.route in compactBottomBarRoutes }
                                .forEach { item ->
                                    val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTopTab(item.route) },
                                        icon = {
                                            if (item.route == "tasks" && pendingTasksBadgeCount > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge(containerColor = NexoraCyan, contentColor = NexoraMidnight) {
                                                            Text(pendingTasksBadgeCount.coerceAtMost(99).toString())
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                        contentDescription = item.label
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = item.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NexoraCyan,
                                            selectedTextColor = NexoraCyan,
                                            indicatorColor = NexoraSurface
                                        ),
                                        modifier = Modifier.testTag("nav_${item.route}")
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
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = NexoraObsidian,
                            header = {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NexoraOrbPulse(isActive = ceoQueue?.isRunning == true)
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("rail_departments_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Menu,
                                            contentDescription = "Open all 20 departments drawer",
                                            tint = NexoraCyan
                                        )
                                    }
                                    if (isCompactWidth) {
                                        IconButton(
                                            onClick = { viewModel.toggleNavigationRail(false) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("rail_switch_bottom_bar_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SwapHoriz,
                                                contentDescription = "Switch to bottom navigation bar",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .verticalScroll(rememberScrollState())
                                .testTag("nexora_navigation_rail")
                        ) {
                            topNavItems.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTopTab(item.route) },
                                    icon = {
                                        if (item.route == "tasks" && pendingTasksBadgeCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = NexoraCyan, contentColor = NexoraMidnight) {
                                                        Text(pendingTasksBadgeCount.coerceAtMost(99).toString())
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        }
                                    },
                                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = NexoraCyan,
                                        selectedTextColor = NexoraCyan,
                                        indicatorColor = NexoraSurface
                                    ),
                                    modifier = Modifier.testTag("rail_${item.route}")
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier
                                    .width(40.dp)
                                    .padding(vertical = 8.dp),
                                color = NexoraGlassBorder.copy(alpha = 0.6f)
                            )
                            railDepartmentShortcuts.forEach { (dept, shortLabel) ->
                                val selected = currentDestination?.route?.startsWith("department") == true &&
                                    currentDeptArg == dept.id
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { openDepartment(dept.id) },
                                    icon = {
                                        Icon(
                                            imageVector = departmentIconFor(dept),
                                            contentDescription = dept.title
                                        )
                                    },
                                    label = { Text(shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = NexoraCyan,
                                        selectedTextColor = NexoraCyan,
                                        indicatorColor = NexoraSurface
                                    ),
                                    modifier = Modifier.testTag("rail_dept_${dept.id}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = "dashboard"
                        ) {
                            composable("dashboard") {
                                DashboardScreen(
                                    viewModel = viewModel,
                                    onOpenStudio = openDepartment,
                                    onOpenTab = navigateToTopTab,
                                    onOpenDepartmentsDrawer = { scope.launch { drawerState.open() } },
                                    onOpenKnowledge = openKnowledge
                                )
                            }
                            composable("tasks") {
                                TaskManagerScreen(
                                    viewModel = viewModel,
                                    onOpenDepartmentsDrawer = { scope.launch { drawerState.open() } }
                                )
                            }
                            composable("assistant") {
                                AssistantScreen(viewModel = viewModel)
                            }
                            composable("agents") {
                                AgentsScreen(
                                    viewModel = viewModel,
                                    onLaunchAgentInAssistant = { navigateToTopTab("assistant") }
                                )
                            }
                            composable("studios") {
                                StudiosHubScreen(
                                    onOpenStudio = openDepartment,
                                    onOpenKnowledge = openKnowledge
                                )
                            }
                            composable("automation") {
                                AutomationScreen(viewModel = viewModel)
                            }
                            composable("settings") {
                                IntegrationsAndSettingsScreen(
                                    viewModel = viewModel,
                                    onSignedOut = onSignedOut
                                )
                            }
                            composable("knowledge") {
                                KnowledgeBaseScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(
                                route = "department/{deptId}",
                                arguments = listOf(navArgument("deptId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val deptId = backStackEntry.arguments?.getString("deptId") ?: "research"
                                DepartmentWorkspaceScreen(
                                    departmentId = deptId,
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenStudio = openDepartment
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
