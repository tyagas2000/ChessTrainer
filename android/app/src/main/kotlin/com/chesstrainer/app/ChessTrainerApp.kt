package com.chesstrainer.app

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chesstrainer.app.ui.about.AboutLicensesScreen
import com.chesstrainer.app.ui.analysis.AnalysisScreen
import com.chesstrainer.app.ui.analysis.AnalysisViewModel
import com.chesstrainer.app.ui.editor.BoardEditorScreen
import com.chesstrainer.app.ui.engines.EnginesScreen
import com.chesstrainer.app.ui.engines.EnginesViewModel
import com.chesstrainer.app.ui.play.PlayScreen
import com.chesstrainer.app.ui.play.PlayViewModel
import com.chesstrainer.app.ui.puzzle.PuzzleMode
import com.chesstrainer.app.ui.puzzle.PuzzleViewModel
import com.chesstrainer.app.ui.stats.StatsScreen
import com.chesstrainer.app.ui.stats.StatsViewModel
import com.chesstrainer.app.ui.training.EndgameViewModel
import com.chesstrainer.app.ui.training.PuzzleRushViewModel
import com.chesstrainer.app.ui.training.RepertoireViewModel
import com.chesstrainer.app.ui.training.TrainingHubScreen
import com.chesstrainer.app.ui.training.TrainingSubMode
import com.chesstrainer.app.ui.training.VisionViewModel
import com.chesstrainer.app.ui.theme.AppThemeMode
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.CharcoalNavBar
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.ChessTrainerTheme
import com.chesstrainer.app.ui.theme.NavInactive
import com.chesstrainer.app.ui.theme.OledNavBar

enum class AppTab(@param:StringRes val labelRes: Int, val icon: ImageVector) {
    PLAY(R.string.tab_play, Icons.Default.PlayArrow),
    PUZZLE(R.string.tab_train, Icons.Default.Extension),
    ANALYSIS(R.string.tab_analysis, Icons.Default.Analytics),
    STATS(R.string.tab_stats, Icons.Default.BarChart),
    ENGINES(R.string.tab_engines, Icons.Default.Settings),
}

@Composable
fun ChessTrainerApp(container: AppContainer) {
    val profile by remember(container) {
        container.userDb.userProgressDao().observeProfile()
    }.collectAsStateWithLifecycle(initialValue = null)

    val themeMode = AppThemeMode.fromKey(profile?.themeMode)
    val boardTheme = BoardTheme.fromKey(profile?.boardTheme)
    val fullWidthBoard = profile?.fullWidthBoard ?: false

    LaunchedEffect(profile?.soundEnabled, profile?.hapticsEnabled) {
        container.soundAndHaptics.soundEnabled = profile?.soundEnabled ?: true
        container.soundAndHaptics.hapticsEnabled = profile?.hapticsEnabled ?: true
    }

    ChessTrainerTheme(themeMode = themeMode) {
        var currentTab by rememberSaveable { mutableStateOf(AppTab.PLAY) }
        var trainingSubMode by rememberSaveable { mutableStateOf(TrainingSubMode.PUZZLE) }
        var showBoardEditor by rememberSaveable { mutableStateOf(false) }
        var boardEditorInitialFen by rememberSaveable { mutableStateOf<String?>(null) }
        var showAboutLicenses by rememberSaveable { mutableStateOf(false) }

        val trainingFactory = remember(container) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
                    modelClass.isAssignableFrom(PuzzleRushViewModel::class.java) -> PuzzleRushViewModel(
                        puzzleDao = container.contentDb.puzzleDao(),
                        userDao = container.userDb.userProgressDao(),
                        soundAndHaptics = container.soundAndHaptics,
                    ) as T
                    modelClass.isAssignableFrom(RepertoireViewModel::class.java) -> RepertoireViewModel(
                        userDao = container.userDb.userProgressDao(),
                        openingDao = container.contentDb.openingDao(),
                        soundAndHaptics = container.soundAndHaptics,
                    ) as T
                    modelClass.isAssignableFrom(EndgameViewModel::class.java) -> EndgameViewModel(
                        userDao = container.userDb.userProgressDao(),
                        engineManager = container.engineManager,
                        soundAndHaptics = container.soundAndHaptics,
                    ) as T
                    modelClass.isAssignableFrom(VisionViewModel::class.java) -> VisionViewModel(
                        userDao = container.userDb.userProgressDao(),
                        soundAndHaptics = container.soundAndHaptics,
                    ) as T
                    else -> error("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }

        val playViewModel: PlayViewModel = viewModel(factory = PlayViewModel.factory(container))
        val puzzleViewModel: PuzzleViewModel = viewModel(factory = PuzzleViewModel.factory(container))
        val rushViewModel: PuzzleRushViewModel = viewModel(factory = trainingFactory)
        val repertoireViewModel: RepertoireViewModel = viewModel(factory = trainingFactory)
        val endgameViewModel: EndgameViewModel = viewModel(factory = trainingFactory)
        val visionViewModel: VisionViewModel = viewModel(factory = trainingFactory)
        val analysisViewModel: AnalysisViewModel = viewModel(factory = AnalysisViewModel.factory(container))
        val statsViewModel: StatsViewModel = viewModel(factory = StatsViewModel.factory(container))
        val enginesViewModel: EnginesViewModel = viewModel(factory = EnginesViewModel.factory(container))

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
            bottomBar = {
                CompactBottomBar(
                    themeMode = themeMode,
                    currentTab = currentTab,
                    onSelectTab = {
                        showBoardEditor = false
                        showAboutLicenses = false
                        currentTab = it
                    },
                )
            },
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                if (showAboutLicenses) {
                    AboutLicensesScreen(
                        onBack = { showAboutLicenses = false },
                    )
                } else if (showBoardEditor) {
                    BoardEditorScreen(
                        initialFen = boardEditorInitialFen,
                        boardTheme = boardTheme,
                        onBack = { showBoardEditor = false },
                        onPlayFromFen = { fen ->
                            showBoardEditor = false
                            playViewModel.startFromFen(fen)
                            currentTab = AppTab.PLAY
                        },
                        onAnalyzeFen = { fen ->
                            showBoardEditor = false
                            analysisViewModel.openPositionForAnalysis(fen)
                            currentTab = AppTab.ANALYSIS
                        },
                    )
                } else when (currentTab) {
                    AppTab.PLAY -> PlayScreen(
                        viewModel = playViewModel,
                        fullWidthBoard = fullWidthBoard,
                        boardTheme = boardTheme,
                        onToggleFullWidth = playViewModel::toggleFullWidthBoard,
                        onAnalyzeGame = { pgn ->
                            currentTab = AppTab.ANALYSIS
                            analysisViewModel.analyzeRawPgn(pgn)
                        },
                        onOpenBoardEditor = { fen ->
                            boardEditorInitialFen = fen
                            showBoardEditor = true
                        },
                    )
                    AppTab.PUZZLE -> TrainingHubScreen(
                        activeSubMode = trainingSubMode,
                        onSelectSubMode = { trainingSubMode = it },
                        puzzleViewModel = puzzleViewModel,
                        rushViewModel = rushViewModel,
                        repertoireViewModel = repertoireViewModel,
                        endgameViewModel = endgameViewModel,
                        visionViewModel = visionViewModel,
                        fullWidthBoard = fullWidthBoard,
                        boardTheme = boardTheme,
                        onToggleFullWidth = playViewModel::toggleFullWidthBoard,
                    )
                    AppTab.ANALYSIS -> AnalysisScreen(
                        viewModel = analysisViewModel,
                        fullWidthBoard = fullWidthBoard,
                        boardTheme = boardTheme,
                        onToggleFullWidth = playViewModel::toggleFullWidthBoard,
                        onPlayFromFen = { fen ->
                            playViewModel.startFromFen(fen)
                            currentTab = AppTab.PLAY
                        },
                        onOpenReviewDeck = {
                            puzzleViewModel.setMode(PuzzleMode.REVIEW_DECK)
                            trainingSubMode = TrainingSubMode.REVIEW
                            currentTab = AppTab.PUZZLE
                        },
                        onOpenBoardEditor = { fen ->
                            boardEditorInitialFen = fen
                            showBoardEditor = true
                        },
                    )
                    AppTab.STATS -> StatsScreen(
                        viewModel = statsViewModel,
                        onPracticeTheme = { themeKey ->
                            puzzleViewModel.openWithTheme(themeKey)
                            trainingSubMode = TrainingSubMode.PUZZLE
                            currentTab = AppTab.PUZZLE
                        },
                    )
                    AppTab.ENGINES -> EnginesScreen(
                        viewModel = enginesViewModel,
                        onOpenAboutLicenses = { showAboutLicenses = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactBottomBar(
    themeMode: AppThemeMode,
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    val barBg = if (themeMode == AppThemeMode.OLED) OledNavBar else CharcoalNavBar
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(barBg)
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val tint = if (selected) ChessGreen else NavInactive
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectTab(tab) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val tabLabel = stringResource(tab.labelRes)
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tabLabel,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tabLabel,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
