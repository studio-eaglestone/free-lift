package com.studioeaglestone.freelift

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.studioeaglestone.freelift.content.ContentCheckResult
import com.studioeaglestone.freelift.content.PendingContentUpdate
import com.studioeaglestone.freelift.core.isBaseRoadmapProgram
import com.studioeaglestone.freelift.core.RoadmapStage
import com.studioeaglestone.freelift.core.LocaleTags
import com.studioeaglestone.freelift.core.WorkoutInsights
import com.studioeaglestone.freelift.data.FailureMode
import com.studioeaglestone.freelift.data.failureMode
import com.studioeaglestone.freelift.i18n.LanguageRepository
import com.studioeaglestone.freelift.ui.ContentUpdateDialog
import com.studioeaglestone.freelift.ui.FreeLiftViewModel
import com.studioeaglestone.freelift.ui.HistoryScreen
import com.studioeaglestone.freelift.ui.OnboardingScreen
import com.studioeaglestone.freelift.ui.ProgramsScreen
import com.studioeaglestone.freelift.ui.SettingsScreen
import com.studioeaglestone.freelift.ui.WorkoutScreen
import com.studioeaglestone.freelift.ui.WorkoutSummaryDialog
import com.studioeaglestone.freelift.ui.cycleSummaryLine
import com.studioeaglestone.freelift.ui.levelRankName
import com.studioeaglestone.freelift.ui.periodizationSummaryLine
import com.studioeaglestone.freelift.ui.wasRecoverySession
import com.studioeaglestone.freelift.ui.theme.FreeLiftTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val languageRepository = LanguageRepository.getInstance(applicationContext)
        setContent {
            FreeLiftTheme {
                FreeLiftApp(languageRepository)
            }
        }
    }
}

private enum class AppTab(val labelKey: String, val icon: ImageVector) {
    Workout("nav.workout", Icons.Filled.Home),
    Programs("nav.programs", Icons.AutoMirrored.Filled.List),
    History("nav.history", Icons.Filled.DateRange),
    Settings("nav.settings", Icons.Filled.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FreeLiftApp(languageRepository: LanguageRepository) {
    val viewModel: FreeLiftViewModel = viewModel()
    val languageState by languageRepository.state.collectAsState()
    var locale by rememberSaveable { mutableStateOf(languageRepository.initialLocale()) }
    var followSystem by rememberSaveable { mutableStateOf(languageRepository.isFollowingSystem()) }
    val configuration = LocalConfiguration.current
    val systemLocale = remember(configuration, languageState.packs) { languageRepository.systemLocale() }
    var tab by rememberSaveable { mutableStateOf(AppTab.Workout) }
    val strings = remember(locale, languageState.packs) { languageRepository.stringsFor(locale) }
    val scope = rememberCoroutineScope()
    var pendingContent by remember { mutableStateOf<PendingContentUpdate?>(null) }
    var contentBusy by remember { mutableStateOf(false) }
    var contentFailed by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel.data.onboardingDone) {
        if (!viewModel.data.onboardingDone) return@LaunchedEffect
        val result = viewModel.checkContentUpdate()
        if (result is ContentCheckResult.Available) pendingContent = result.pending
    }

    LaunchedEffect(followSystem, configuration, languageState.packs) {
        if (followSystem) {
            val resolved = languageRepository.systemLocale()
            if (resolved != locale) locale = resolved
        } else if (LocaleTags.matchLocale(locale, languageState.packs.keys) == null) {
            languageRepository.clearLocale()
            followSystem = true
            locale = languageRepository.systemLocale()
        }
    }

    LaunchedEffect(locale) {
        viewModel.setLocale(locale)
    }
    LaunchedEffect(viewModel.data.onboardingDone) {
        if (viewModel.data.onboardingDone) tab = AppTab.Workout
    }

    if (!viewModel.data.onboardingDone) {
        OnboardingScreen(
            viewModel = viewModel,
            strings = strings,
            languageRepository = languageRepository,
            currentLocale = locale,
            followSystem = followSystem,
            systemLocale = systemLocale,
            onSelectLocale = { code ->
                languageRepository.saveLocale(code)
                followSystem = false
                if (code != locale) locale = code
            },
            onFollowSystem = {
                languageRepository.clearLocale()
                followSystem = true
                locale = languageRepository.systemLocale()
            },
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_logo),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(strings["app_name"])
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(strings[item.labelKey]) },
                    )
                }
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when (tab) {
            AppTab.Workout -> WorkoutScreen(
                viewModel = viewModel,
                strings = strings,
                modifier = contentModifier,
                onOpenPrograms = { tab = AppTab.Programs },
                onOpenSettings = { tab = AppTab.Settings },
            )
            AppTab.Programs -> ProgramsScreen(
                viewModel = viewModel,
                strings = strings,
                modifier = contentModifier,
            )
            AppTab.History -> HistoryScreen(
                viewModel = viewModel,
                strings = strings,
                modifier = contentModifier,
                onOpenSettings = { tab = AppTab.Settings },
            )
            AppTab.Settings -> SettingsScreen(
                languageRepository = languageRepository,
                strings = strings,
                currentLocale = locale,
                followSystem = followSystem,
                systemLocale = systemLocale,
                onSelectLocale = { code ->
                    languageRepository.saveLocale(code)
                    followSystem = false
                    if (code != locale) locale = code
                },
                onFollowSystem = {
                    languageRepository.clearLocale()
                    followSystem = true
                    locale = languageRepository.systemLocale()
                },
                onPreferencesChanged = {
                    locale = languageRepository.initialLocale()
                    followSystem = languageRepository.isFollowingSystem()
                },
                viewModel = viewModel,
                modifier = contentModifier,
            )
        }
    }
    }

    pendingContent?.let { pending ->
        ContentUpdateDialog(
            pending = pending,
            strings = strings,
            busy = contentBusy,
            failed = contentFailed,
            onDownload = {
                if (!contentBusy) {
                    contentBusy = true
                    contentFailed = false
                    scope.launch {
                        val installed = viewModel.installContentUpdate(pending)
                        contentBusy = false
                        if (installed) {
                            pendingContent = null
                        } else {
                            contentFailed = true
                        }
                    }
                }
            },
            onLater = {
                viewModel.declineContentUpdate(pending)
                pendingContent = null
                contentFailed = false
            },
        )
    }

    viewModel.lastFinishedSession?.let { session ->
        val activeProgram = viewModel.program(viewModel.data.activeProgramId, locale)
        val nextDayTitle = activeProgram?.dayTitle(viewModel.data.nextDayIndex).orEmpty()
        WorkoutSummaryDialog(
            session = session,
            strings = strings,
            unit = viewModel.settings.unit,
            nextDayTitle = nextDayTitle,
            cycleLine = if (isBaseRoadmapProgram(viewModel.data.activeProgramId, viewModel.data.customProgramOrigins) &&
                !viewModel.settings.periodicDeloadEnabled
            ) {
                cycleSummaryLine(viewModel.data, strings, System.currentTimeMillis())
            } else {
                null
            },
            periodizationLine = periodizationSummaryLine(viewModel.data, viewModel.settings, strings),
            recoveryWeek = wasRecoverySession(viewModel.data, viewModel.settings),
            levelUpLine = viewModel.justReachedLevel?.let { rank ->
                val nextRank = rank.next() ?: return@let null
                strings.format(
                    "workout.summary_level_up",
                    "from" to levelRankName(nextRank, strings),
                    "to" to levelRankName(rank, strings),
                )
            },
            celebrationEnabled = viewModel.settings.celebrationAnimationEnabled &&
                !WorkoutInsights.hasFailure(session),
            newAchievements = viewModel.newlyUnlockedAchievements,
            failureCounts = if (viewModel.settings.failureMode() == FailureMode.REPEAT_DELOAD) {
                viewModel.data.progress.mapValues { it.value.consecutiveFailures }
            } else {
                emptyMap()
            },
            onDismiss = viewModel::dismissSummary,
        )
    }
}
