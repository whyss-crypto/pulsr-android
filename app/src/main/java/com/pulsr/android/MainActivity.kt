package com.pulsr.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pulsr.android.data.HealthConnectSource
import com.pulsr.android.store.CoachEngine
import com.pulsr.android.store.DataSourceMode
import com.pulsr.android.store.JournalStore
import com.pulsr.android.store.MetricsStore
import com.pulsr.android.ui.screens.BodyAgeScreen
import com.pulsr.android.ui.screens.CoachScreen
import com.pulsr.android.ui.screens.HealthMonitorScreen
import com.pulsr.android.ui.screens.JournalInsightsScreen
import com.pulsr.android.ui.screens.JournalScreen
import com.pulsr.android.ui.screens.OnboardingScreen
import com.pulsr.android.ui.screens.RecoveryDetailScreen
import com.pulsr.android.ui.screens.SettingsScreen
import com.pulsr.android.ui.screens.SleepDetailScreen
import com.pulsr.android.ui.screens.StrainDetailScreen
import com.pulsr.android.ui.screens.StressScreen
import com.pulsr.android.ui.screens.TodayScreen
import com.pulsr.android.ui.screens.TrendsScreen
import com.pulsr.android.ui.theme.PulsrColors
import com.pulsr.android.ui.theme.PulsrTheme
import kotlinx.coroutines.launch

private object Routes {
    const val TODAY = "today"
    const val TRENDS = "trends"
    const val JOURNAL = "journal"
    const val COACH = "coach"
    const val RECOVERY = "recovery"
    const val SLEEP = "sleep"
    const val STRAIN = "strain"
    const val STRESS = "stress"
    const val BODY_AGE = "body_age"
    const val HEALTH_MONITOR = "health_monitor"
    const val JOURNAL_INSIGHTS = "journal_insights"
}

private data class TabItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val TABS = listOf(
    TabItem(Routes.TODAY, "Today", Icons.Rounded.RadioButtonChecked),
    TabItem(Routes.TRENDS, "Trends", Icons.Rounded.ShowChart),
    TabItem(Routes.JOURNAL, "Journal", Icons.Rounded.MenuBook),
    TabItem(Routes.COACH, "Coach", Icons.Rounded.AutoAwesome)
)

class MainActivity : ComponentActivity() {
    private var coachEngine: CoachEngine? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val metricsStore = MetricsStore(applicationContext)
        val journalStore = JournalStore(applicationContext)
        val engine = CoachEngine(applicationContext).also { coachEngine = it }

        setContent {
            PulsrTheme {
                PulsrAppRoot(
                    metricsStore = metricsStore,
                    journalStore = journalStore,
                    coachEngine = engine
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        coachEngine?.close()
        coachEngine = null
    }
}

@Composable
private fun PulsrAppRoot(
    metricsStore: MetricsStore,
    journalStore: JournalStore,
    coachEngine: CoachEngine
) {
    val state by metricsStore.state.collectAsState()
    val journalEntries by journalStore.entries.collectAsState()
    val coachState by coachEngine.state.collectAsState()
    val scope = rememberCoroutineScope()

    var isConnectingHealth by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        scope.launch {
            metricsStore.setSource(DataSourceMode.HEALTH)
            metricsStore.setHasOnboarded(true)
            metricsStore.load()
            isConnectingHealth = false
        }
    }

    LaunchedEffect(state.hasOnboarded) {
        if (state.hasOnboarded && state.days.isEmpty()) {
            metricsStore.load()
        }
    }

    if (!state.hasOnboarded) {
        OnboardingScreen(
            healthConnectAvailable = state.healthConnectAvailable,
            isConnecting = isConnectingHealth,
            onConnectHealth = {
                isConnectingHealth = true
                healthPermissionLauncher.launch(HealthConnectSource.READ_PERMISSIONS)
            },
            onExploreDemo = {
                metricsStore.setSource(DataSourceMode.DEMO)
                metricsStore.setHasOnboarded(true)
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.TODAY
    val showTabBar = currentRoute in TABS.map { it.route } && !showSettings

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Routes.TODAY,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Routes.TODAY) {
                TodayScreen(
                    state = state,
                    onStep = { metricsStore.step(it) },
                    onRefresh = { scope.launch { metricsStore.load() } },
                    onOpenSettings = { showSettings = true },
                    onOpenRecovery = { navController.navigate(Routes.RECOVERY) },
                    onOpenSleep = { navController.navigate(Routes.SLEEP) },
                    onOpenStrain = { navController.navigate(Routes.STRAIN) },
                    onOpenHealthMonitor = { navController.navigate(Routes.HEALTH_MONITOR) },
                    onOpenStress = { navController.navigate(Routes.STRESS) },
                    onOpenBodyAge = { navController.navigate(Routes.BODY_AGE) },
                    onUseDemoData = { metricsStore.setSource(DataSourceMode.DEMO) }
                )
            }
            composable(Routes.TRENDS) {
                TrendsScreen(
                    state = state,
                    onOpenBodyAge = { navController.navigate(Routes.BODY_AGE) }
                )
            }
            composable(Routes.JOURNAL) {
                JournalScreen(
                    state = state,
                    entries = journalEntries,
                    journalStore = journalStore,
                    onOpenInsights = { navController.navigate(Routes.JOURNAL_INSIGHTS) }
                )
            }
            composable(Routes.COACH) {
                CoachScreen(
                    metricsState = state,
                    journalStore = journalStore,
                    coachState = coachState,
                    coachEngine = coachEngine
                )
            }
            composable(Routes.RECOVERY) {
                RecoveryDetailScreen(state = state, onBack = { navController.popBackStack() })
            }
            composable(Routes.SLEEP) {
                SleepDetailScreen(state = state, onBack = { navController.popBackStack() })
            }
            composable(Routes.STRAIN) {
                StrainDetailScreen(state = state, onBack = { navController.popBackStack() })
            }
            composable(Routes.STRESS) {
                StressScreen(state = state, onBack = { navController.popBackStack() })
            }
            composable(Routes.BODY_AGE) {
                BodyAgeScreen(state = state, onBack = { navController.popBackStack() })
            }
            composable(Routes.HEALTH_MONITOR) {
                HealthMonitorScreen(state = state, onBack = { navController.popBackStack() })
            }
            composable(Routes.JOURNAL_INSIGHTS) {
                JournalInsightsScreen(
                    state = state,
                    journalStore = journalStore,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        if (showTabBar) {
            FloatingTabBar(
                currentRoute = currentRoute,
                onSelect = { route ->
                    if (route != currentRoute) {
                        navController.navigate(route) {
                            popUpTo(Routes.TODAY) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }

        if (showSettings) {
            SettingsScreen(
                state = state,
                onSaveProfile = { metricsStore.updateProfile(it) },
                onSelectSource = { metricsStore.setSource(it) },
                onRequestHealthPermissions = {
                    healthPermissionLauncher.launch(HealthConnectSource.READ_PERMISSIONS)
                },
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
private fun FloatingTabBar(
    currentRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(PulsrColors.screen.copy(alpha = 0.85f))
            .background(PulsrColors.glassSurface)
            .border(1.dp, PulsrColors.glassBorder, CircleShape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        TABS.forEach { tab ->
            val selected = currentRoute == tab.route
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (selected) PulsrColors.primaryText.copy(alpha = 0.12f) else Color.Transparent)
                    .clickable { onSelect(tab.route) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) PulsrColors.primaryText else PulsrColors.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = tab.label,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) PulsrColors.primaryText else PulsrColors.secondaryText
                )
            }
        }
    }
}
