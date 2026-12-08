package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.AiAssistantRepository
import com.example.data.AppLanguage
import com.example.data.DukaanRepository
import com.example.data.UiState
import com.example.data.UserPreferencesRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSignOut
import com.example.ui.components.LanguageTogglePill
import com.example.ui.i18n.rememberAppStrings
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.DukaanGrowTheme
import com.example.viewmodel.DukaanViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object DukaanRoutes {
    const val DASHBOARD = "dashboard"
    const val INVENTORY = "inventory"
    const val BILLING = "billing"
    const val CUSTOMERS = "customers"
    const val AI = "ai"
    const val EXPENSES = "expenses"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun DukaanApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { UserPreferencesRepository(context.applicationContext) }

    val savedLanguage by prefsRepo.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val savedDarkMode by prefsRepo.darkModeFlow.collectAsStateWithLifecycle(initialValue = true)
    val strings = rememberAppStrings(savedLanguage)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    DukaanGrowTheme(darkTheme = savedDarkMode) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                language = savedLanguage,
                strings = strings,
                onLanguageChange = { lang -> scope.launch { prefsRepo.setLanguage(lang) } },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedDukaanShell(
                    uid = uid,
                    userEmail = user.email.orEmpty(),
                    userDisplayName = user.displayName.orEmpty(),
                    prefsRepo = prefsRepo,
                    savedLanguage = savedLanguage,
                    savedDarkMode = savedDarkMode
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedDukaanShell(
    uid: String,
    userEmail: String,
    userDisplayName: String,
    prefsRepo: UserPreferencesRepository,
    savedLanguage: AppLanguage,
    savedDarkMode: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DukaanViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DukaanViewModel(
                    repository = DukaanRepository(db),
                    aiRepository = AiAssistantRepository(),
                    prefsRepository = prefsRepo,
                    currentUserId = uid,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val movementsState by viewModel.stockMovementsState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val aiHistoryState by viewModel.aiHistoryState.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val activeLanguage = profile?.let { AppLanguage.fromCode(it.language) } ?: savedLanguage
    val strings = rememberAppStrings(activeLanguage)

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DukaanRoutes.DASHBOARD

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val bottomDestinations = listOf(
        NavDestination(DukaanRoutes.DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard, "nav_dashboard"),
        NavDestination(DukaanRoutes.INVENTORY, strings.navInventory, Icons.Filled.Inventory2, "nav_inventory"),
        NavDestination(DukaanRoutes.BILLING, strings.navBilling, Icons.Filled.ReceiptLong, "nav_billing"),
        NavDestination(DukaanRoutes.CUSTOMERS, strings.navCustomers, Icons.Filled.People, "nav_customers"),
        NavDestination(DukaanRoutes.AI, strings.navAi, Icons.Filled.AutoAwesome, "nav_ai"),
    )

    val railDestinations = bottomDestinations + listOf(
        NavDestination(DukaanRoutes.EXPENSES, strings.navExpenses, Icons.Filled.AccountBalanceWallet, "nav_expenses"),
        NavDestination(DukaanRoutes.SETTINGS, strings.navSettings, Icons.Filled.Settings, "nav_settings"),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.titleLarge,
                                color = BurnishedGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        LanguageTogglePill(
                            current = activeLanguage,
                            onSelect = { viewModel.setLanguage(it) }
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = { navigateTo(DukaanRoutes.EXPENSES) },
                            modifier = Modifier.testTag("top_expenses_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalanceWallet,
                                contentDescription = strings.navExpenses,
                                tint = if (currentRoute == DukaanRoutes.EXPENSES) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { navigateTo(DukaanRoutes.SETTINGS) },
                            modifier = Modifier.testTag("top_settings_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = strings.navSettings,
                                tint = if (currentRoute == DukaanRoutes.SETTINGS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        bottomDestinations.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(dest.icon, contentDescription = dest.label, modifier = Modifier.size(22.dp))
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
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
                if (isWide) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        railDestinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = DukaanRoutes.DASHBOARD
                    ) {
                        composable(DukaanRoutes.DASHBOARD) {
                            DashboardScreen(
                                profileState = profileState,
                                productsState = productsState,
                                invoicesState = invoicesState,
                                metrics = metrics,
                                language = activeLanguage,
                                strings = strings,
                                onNavigateToInventory = { navigateTo(DukaanRoutes.INVENTORY) },
                                onNavigateToBilling = { navigateTo(DukaanRoutes.BILLING) },
                                onNavigateToExpenses = { navigateTo(DukaanRoutes.EXPENSES) },
                                onNavigateToAi = { navigateTo(DukaanRoutes.AI) },
                                onLoadSampleData = { viewModel.loadSampleData() },
                                onClearSampleData = { viewModel.clearSampleData() },
                                onRetry = { /* snapshot streams auto-retry */ }
                            )
                        }
                        composable(DukaanRoutes.INVENTORY) {
                            InventoryScreen(
                                productsState = productsState,
                                movementsState = movementsState,
                                strings = strings,
                                onSaveProduct = { existing, name, sku, cat, buy, sell, stock, threshold, unit, desc ->
                                    viewModel.saveProduct(existing, name, sku, cat, buy, sell, stock, threshold, unit, desc)
                                },
                                onAdjustStock = { prod, delta, reason ->
                                    viewModel.adjustStock(prod, delta, reason)
                                },
                                onDeleteProduct = { viewModel.deleteProduct(it) },
                                onLoadSampleData = { viewModel.loadSampleData() }
                            )
                        }
                        composable(DukaanRoutes.BILLING) {
                            BillingScreen(
                                profileState = profileState,
                                productsState = productsState,
                                customersState = customersState,
                                invoicesState = invoicesState,
                                language = activeLanguage,
                                strings = strings,
                                onCreateInvoice = { cust, name, phone, gstin, items, discount, gst, paid, status, notes ->
                                    viewModel.createInvoice(cust, name, phone, gstin, items, discount, gst, paid, status, notes)
                                },
                                onUpdateInvoiceStatus = { inv, status, paid, notes ->
                                    viewModel.updateInvoiceStatus(inv, status, paid, notes)
                                },
                                onLoadSampleData = { viewModel.loadSampleData() }
                            )
                        }
                        composable(DukaanRoutes.CUSTOMERS) {
                            CustomersScreen(
                                customersState = customersState,
                                invoicesState = invoicesState,
                                strings = strings,
                                onSaveCustomer = { existing, name, phone, email, gstin, addr, notes ->
                                    viewModel.saveCustomer(existing, name, phone, email, gstin, addr, notes)
                                },
                                onDeleteCustomer = { viewModel.deleteCustomer(it) },
                                onLoadSampleData = { viewModel.loadSampleData() }
                            )
                        }
                        composable(DukaanRoutes.AI) {
                            AiAssistantScreen(
                                aiUiState = aiUiState,
                                aiHistoryState = aiHistoryState,
                                defaultLanguage = activeLanguage,
                                strings = strings,
                                onGenerate = { task, lang, prompt ->
                                    viewModel.generateAiContent(task, lang, prompt)
                                }
                            )
                        }
                        composable(DukaanRoutes.EXPENSES) {
                            ExpensesScreen(
                                profileState = profileState,
                                expensesState = expensesState,
                                invoicesState = invoicesState,
                                metrics = metrics,
                                strings = strings,
                                onSaveExpense = { existing, title, cat, amt, notes, dateMillis ->
                                    viewModel.saveExpense(existing, title, cat, amt, notes, dateMillis)
                                },
                                onDeleteExpense = { viewModel.deleteExpense(it) },
                                onLoadSampleData = { viewModel.loadSampleData() }
                            )
                        }
                        composable(DukaanRoutes.SETTINGS) {
                            SettingsScreen(
                                profileState = profileState,
                                language = activeLanguage,
                                darkMode = savedDarkMode,
                                hasSampleData = metrics.hasSampleData,
                                strings = strings,
                                onLanguageChange = { viewModel.setLanguage(it) },
                                onDarkModeChange = { viewModel.setDarkMode(it) },
                                onSaveProfile = { biz, owner, phone, gstin, addr, lang, dark ->
                                    viewModel.updateBusinessProfile(biz, owner, phone, gstin, addr, lang, dark)
                                },
                                onLoadSampleData = { viewModel.loadSampleData() },
                                onClearSampleData = { viewModel.clearSampleData() },
                                onSignOut = {
                                    performSignOut(credentialManager, scope)
                                },
                                onDeleteAccountData = {
                                    viewModel.deleteAllDataAndSignOut {
                                        performSignOut(credentialManager, scope)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
