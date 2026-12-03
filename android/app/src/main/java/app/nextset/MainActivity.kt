@file:Suppress("ktlint:standard:no-wildcard-imports")

package app.nextset

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Window
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class AppPalette(
    val background: Color,
    val surface: Color,
    val accent: Color,
    val secondary: Color,
    val muted: Color,
    val text: Color,
    val light: Boolean = false,
) {
    fun colorScheme() = if (light) {
        lightColorScheme(
            background = background,
            surface = surface,
            primary = accent,
            secondary = secondary,
            onBackground = text,
            onSurface = text,
        )
    } else {
        darkColorScheme(
            background = background,
            surface = surface,
            primary = accent,
            onPrimary = Color.Black,
            secondary = secondary,
            onBackground = text,
            onSurface = text,
        )
    }
}

private val purplePro =
    AppPalette(Color(0xFF211F2A), Color(0xFF312F3B), Color(0xFFAA91EA), Color(0xFFC4B5ED), Color(0xFFB3AEBD), Color(0xFFF4F1F8))
internal val LocalPalette = staticCompositionLocalOf { purplePro }
internal fun paletteFor(theme: DiaryTheme) = when (theme) {
    DiaryTheme.PURPLE_PRO -> purplePro
    DiaryTheme.LIME_ENERGY -> AppPalette(
        Color(0xFF20251D),
        Color(0xFF30372C),
        Color(0xFFB7D994),
        Color(0xFFD1E5B9),
        Color(0xFFADB7A4),
        Color(0xFFF2F5EE),
    )
    DiaryTheme.BLUE_TECH -> AppPalette(
        Color(0xFF202632),
        Color(0xFF2F3848),
        Color(0xFF83A5DE),
        Color(0xFFB4C9EC),
        Color(0xFFAAB2C0),
        Color(0xFFF2F5FA),
    )
    DiaryTheme.ORANGE_POWER -> AppPalette(
        Color(0xFF26211E),
        Color(0xFF39312C),
        Color(0xFFE5A77D),
        Color(0xFFF0C2A0),
        Color(0xFFBBA99D),
        Color(0xFFFFF7F2),
    )
    DiaryTheme.LIGHT_CLEAN -> AppPalette(
        Color(0xFFF4F3F6),
        Color(0xFFFFFFFF),
        Color(0xFF7763A8),
        Color(0xFF806FAE),
        Color(0xFF6E6878),
        Color(0xFF282431),
        light = true,
    )
    DiaryTheme.GRAPHITE_MINIMAL -> AppPalette(
        Color(0xFF24272A),
        Color(0xFF34383D),
        Color(0xFFB6BEC6),
        Color(0xFFD1D6DC),
        Color(0xFFAEB4BA),
        Color(0xFFF1F3F5),
    )
}

@Composable
private fun ThemedSpotterIcon() {
    val palette = LocalPalette.current
    val colorFilter = remember(palette) {
        val background = palette.background
        val highlight = palette.secondary
        val red = highlight.red - background.red
        val green = highlight.green - background.green
        val blue = highlight.blue - background.blue

        // Map the artwork's luminance to the palette while preserving the original shading.
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    .2126f * red, .7152f * red, .0722f * red, 0f, background.red * 255f,
                    .2126f * green, .7152f * green, .0722f * green, 0f, background.green * 255f,
                    .2126f * blue, .7152f * blue, .0722f * blue, 0f, background.blue * 255f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }

    Image(
        painter = painterResource(R.drawable.next_set_spotter),
        contentDescription = null,
        modifier = Modifier.size(30.dp).clip(CircleShape),
        colorFilter = colorFilter,
    )
}

internal fun DiaryTheme.title() = when (this) {
    DiaryTheme.PURPLE_PRO -> "Purple Pro"
    DiaryTheme.LIME_ENERGY -> "Lime Energy"
    DiaryTheme.BLUE_TECH -> "Blue Tech"
    DiaryTheme.ORANGE_POWER -> "Orange Power"
    DiaryTheme.LIGHT_CLEAN -> "Light Clean"
    DiaryTheme.GRAPHITE_MINIMAL -> "Graphite Minimal"
}
private val tabs = listOf("Главная", "Зал", "План", "Прогресс", "История")
private data class OnboardingStoryStep(val tab: String?, val title: String, val message: String)

private val onboardingStory = listOf(
    OnboardingStoryStep(
        null,
        "Привет! Я маскот Next Set",
        "Здесь ты составляешь планы тренировок, отмечаешь подходы, видишь личные рекорды и сохраняешь историю. Я проведу тебя по основным разделам. Готов?",
    ),
    OnboardingStoryStep(
        "Зал",
        "Зал · твои тренировки",
        "Создай шаблон тренировки и добавь в него упражнения. Для каждого упражнения можно задать подходы, повторы и вес. Здесь же редактируй и упорядочивай свои тренировки.",
    ),
    OnboardingStoryStep(
        "Зал",
        "Каталог упражнений",
        "Открой каталог упражнений, чтобы найти движение и посмотреть технику. Выбери его и добавь в шаблон тренировки.",
    ),
    OnboardingStoryStep(
        "План",
        "План · расписание на неделю",
        "Собери программу из шаблонов Зала, назначь тренировкам дни недели и порядок. Так приложение будет знать, какую тренировку предложить на Главной.",
    ),
    OnboardingStoryStep(
        "План",
        "Даты и повторы",
        "Выбери дату начала сегодня или позже, настрой дату окончания и повторы программы. Проверь расписание и сделай программу действующей, чтобы она появилась на Главной.",
    ),
    OnboardingStoryStep(
        "План",
        "Список программ",
        "Нажми на название программы, чтобы раскрыть тренировки и расписание. Действующая программа отмечена в списке.",
    ),
    OnboardingStoryStep(
        "Главная",
        "Главная · что делать сегодня",
        "Главная показывает тренировку из действующего плана на сегодня. Нажми кнопку начала, чтобы перейти в Зал. Если тренировки нет, приложение подскажет, что делать дальше.",
    ),
    OnboardingStoryStep(
        "Зал",
        "Во время тренировки",
        "Отмечай выполненные подходы, при необходимости меняй вес и повторы. Таймер отдыха появится между подходами. Закончив, заверши тренировку — она сохранится в истории.",
    ),
    OnboardingStoryStep(
        "Прогресс",
        "Прогресс и рекорды",
        "Здесь смотри личные рекорды и результаты по упражнениям. В Настройках можно выбрать упражнения, которые попадут в список рекордов.",
    ),
    OnboardingStoryStep(
        "История",
        "История тренировок",
        "Все завершённые тренировки сохраняются здесь. Открой запись, чтобы посмотреть выполненные упражнения и подходы.",
    ),
    OnboardingStoryStep(
        "Обмен",
        "Обмен · профиль и тренер",
        "Здесь отображаются профиль Next Set, Telegram и ID. Подключи Telegram, затем передай ID тренеру, чтобы настроить связь для отправки отчётов.",
    ),
    OnboardingStoryStep(
        "Обмен",
        "Выбор и отправка отчёта",
        "Нажми «Отправить тренировку», выбери завершённую запись и отправь её тренеру. Для самостоятельного переноса используй локальную копию в разделе архива.",
    ),
    OnboardingStoryStep(
        "Настройки",
        "Настройки под себя",
        "Выбери цветовую схему, длительность отдыха и упражнения для рекордов. Настройки применяются в твоём личном профиле.",
    ),
)
private const val onboardingVersion = 4
private enum class NavigationIcon { HOME, GYM, PLAN, PROGRESS, HISTORY, EXCHANGE, SETTINGS, MORE, PAUSE, PLAY, SKIP, BACK }
private val tabIcons = listOf(NavigationIcon.HOME, NavigationIcon.GYM, NavigationIcon.PLAN, NavigationIcon.PROGRESS, NavigationIcon.HISTORY)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                TelegramCredentialStore.migrate(getSharedPreferences("telegram_profile", MODE_PRIVATE))
            }
        }
        setContent {
            val vm: DiaryViewModel = viewModel()
            NextSetApp(vm, window)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NextSetApp(vm: DiaryViewModel, window: Window) {
    val state by vm.snapshot.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val onboardingPreferences = remember(context) {
        context.getSharedPreferences("reptrack_ui", android.content.Context.MODE_PRIVATE)
    }
    var showFirstRunGuide by rememberSaveable {
        mutableStateOf(onboardingPreferences.getInt("onboarding_version", 0) < onboardingVersion)
    }
    var onboardingStep by rememberSaveable { mutableIntStateOf(0) }
    var onboardingOpened by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf("Главная") }
    var historyTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var backStack by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    fun navigate(destination: String) {
        if (destination == tab) return
        backStack = ArrayList(backStack + tab)
        tab = destination
        if (showFirstRunGuide) {
            onboardingStory.indexOfFirst { it.tab == destination }.takeIf { it >= 0 }?.let { onboardingStep = it }
        }
    }
    fun selectTab(destination: String) {
        historyTarget = null
        backStack = arrayListOf()
        tab = destination
        if (showFirstRunGuide) {
            onboardingStory.indexOfFirst { it.tab == destination }.takeIf { it >= 0 }?.let { onboardingStep = it }
        }
    }
    var confirm by remember { mutableStateOf<String?>(null) }
    var exerciseScreen by rememberSaveable { mutableStateOf<String?>(null) }
    var templateExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    fun openExercise(name: String, templateId: String? = null) {
        templateExerciseId = templateId
        exerciseScreen = name
    }
    var catalogScreen by rememberSaveable { mutableStateOf(false) }
    var catalogQuery by rememberSaveable { mutableStateOf("") }
    var catalogMuscle by rememberSaveable { mutableStateOf<String?>(null) }
    var catalogTargetPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var catalogSelectedNames by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var reportSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var tick by remember { mutableLongStateOf(0L) }
    fun goToOnboardingStep(step: Int) {
        val next = step.coerceIn(onboardingStory.indices)
        onboardingStep = next
        historyTarget = null
        backStack = arrayListOf()
        tab = onboardingStory[next].tab ?: "Главная"
    }
    fun dismissFirstRunGuide() {
        onboardingPreferences.edit().putInt("onboarding_version", onboardingVersion).apply()
        showFirstRunGuide = false
    }
    fun advanceFirstRunGuide() {
        if (onboardingStep == onboardingStory.lastIndex) {
            dismissFirstRunGuide()
        } else {
            goToOnboardingStep(onboardingStep + 1)
        }
    }
    fun previousFirstRunGuideStep() {
        if (onboardingStep > 0) goToOnboardingStep(onboardingStep - 1)
    }
    LaunchedEffect(state.activeSession?.id) {
        while (state.activeSession != null) {
            delay(1000)
            tick++
        }
    }

    val palette = paletteFor(state.settings.theme)
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = palette.light
            isAppearanceLightNavigationBars = palette.light
        }
    }
    val recordPreferences = rememberRecordPreferences(state.activeProfileId)
    val programStore = rememberWorkoutPrograms(state.activeProfileId)
    val activeProgram = programStore.active
    var today by remember { mutableStateOf(java.time.LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = java.time.LocalDate.now()
            delay(15_000)
        }
    }
    val plannedTodayIds = activeProgram?.workoutIdsOn(today).orEmpty()
    val plannedToday = plannedTodayIds.mapNotNull { id ->
        state.plans.firstOrNull { it.id == id && it.exercises.isNotEmpty() }
    }
    val completedToday = state.history.filter {
        it.status == SessionStatus.COMPLETED && it.workoutDate() == today
    }.groupingBy { it.planId }.eachCount().toMutableMap()
    val workoutToday = plannedToday.firstOrNull { template ->
        val completed = completedToday[template.id] ?: 0
        if (completed > 0) {
            completedToday[template.id] = completed - 1
            false
        } else {
            true
        }
    }
    val workoutOpen = tab == "Зал" && state.activeSession != null && exerciseScreen == null && !catalogScreen
    val showBottomNavigation = exerciseScreen == null && !catalogScreen
    val canGoBack = exerciseScreen != null || catalogScreen || historyTarget != null || tab != "Главная"
    fun goBack() {
        when {
            exerciseScreen != null -> exerciseScreen = null
            catalogScreen -> catalogScreen = false
            historyTarget != null && backStack.isEmpty() -> historyTarget = null
            else -> {
                if (tab == "История") historyTarget = null
                tab = backStack.lastOrNull() ?: "Главная"
                backStack = ArrayList(backStack.dropLast(1))
            }
        }
    }
    BackHandler(enabled = canGoBack, onBack = ::goBack)
    LaunchedEffect(showFirstRunGuide, state.loading, state.activeSession?.id) {
        if (showFirstRunGuide && !state.loading && state.activeSession == null && !onboardingOpened) {
            onboardingOpened = true
            goToOnboardingStep(0)
        }
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.colorScheme(),
            shapes = MaterialTheme.shapes.copy(
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(16.dp),
            ),
        ) {
            Scaffold(
                containerColor = LocalPalette.current.background,
                topBar = {
                    TopAppBar(
                        title = {
                            if (exerciseScreen != null) {
                                Text(
                                    if (LocalDensity.current.fontScale >= 1.5f) "Упражнение" else exerciseScreen.orEmpty(),
                                    color = LocalPalette.current.text,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (catalogScreen) {
                                Text("Каталог упражнений", color = LocalPalette.current.text, fontWeight = FontWeight.Bold)
                            } else if (workoutOpen) {
                                Column {
                                    Text(
                                        state.activeSession?.planName?.removePrefix("Демо · ").orEmpty(),
                                        color = LocalPalette.current.text,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                    Text(
                                        "${((System.currentTimeMillis() - (state.activeSession?.startedAt ?: 0L)) / 60000L).coerceAtLeast(
                                            0,
                                        )} мин · тренировка",
                                        color = LocalPalette.current.muted,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ThemedSpotterIcon()
                                    Spacer(Modifier.width(8.dp))
                                    Text("Next ", color = LocalPalette.current.text, fontWeight = FontWeight.Bold)
                                    Text("Set", color = LocalPalette.current.secondary, fontWeight = FontWeight.Bold)
                                }
                            }
                        },
                        navigationIcon = {
                            if (exerciseScreen !=
                                null
                            ) {
                                IconButton(
                                    onClick = {
                                        exerciseScreen = null
                                    },
                                    modifier = Modifier.semantics {
                                        contentDescription = "Назад"
                                    }.testTag("exercise-back"),
                                ) { NavigationGlyph(NavigationIcon.BACK) }
                            } else if (catalogScreen) {
                                IconButton(
                                    onClick = { catalogScreen = false },
                                    modifier = Modifier.semantics {
                                        contentDescription =
                                            "Назад"
                                    }.testTag("catalog-back"),
                                ) { NavigationGlyph(NavigationIcon.BACK) }
                            } else if (tab !in tabs) {
                                IconButton(
                                    onClick = ::goBack,
                                    modifier = Modifier.semantics { contentDescription = "Назад" }.testTag("nested-back"),
                                ) { NavigationGlyph(NavigationIcon.BACK) }
                            }
                        },
                        actions = {
                            if (showBottomNavigation) {
                                IconButton(
                                    onClick = {
                                        navigate("Обмен")
                                    },
                                    modifier = Modifier.semantics {
                                        contentDescription = "Обмен"
                                    }.then(
                                        if (showFirstRunGuide && onboardingStep in 10..11) {
                                            Modifier.border(2.dp, LocalPalette.current.secondary, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ).testTag("open-exchange"),
                                ) { NavigationGlyph(NavigationIcon.EXCHANGE) }
                                IconButton(
                                    onClick = {
                                        navigate("Настройки")
                                    },
                                    modifier = Modifier.semantics {
                                        contentDescription = "Настройки"
                                    }.then(
                                        if (showFirstRunGuide && onboardingStory.getOrNull(onboardingStep)?.tab == "Настройки") {
                                            Modifier.border(2.dp, LocalPalette.current.secondary, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ).testTag("open-settings"),
                                ) { NavigationGlyph(NavigationIcon.SETTINGS) }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = LocalPalette.current.background,
                            titleContentColor = LocalPalette.current.text,
                        ),
                    )
                },
                bottomBar = {
                    val workoutSession = state.activeSession?.takeIf { workoutOpen || (tab == "Зал" && exerciseScreen != null) }
                    val navigationInsets = Modifier.navigationBarsPadding()
                    Column(if (workoutSession != null) navigationInsets.imePadding() else navigationInsets) {
                        if (showFirstRunGuide && !state.loading && state.activeSession == null) {
                            FirstRunGuidePanel(
                                step = onboardingStep,
                                onNext = ::advanceFirstRunGuide,
                                onPrevious = ::previousFirstRunGuideStep,
                                onSkip = ::dismissFirstRunGuide,
                            )
                        }
                        if (workoutSession != null) {
                            WorkoutBottomBar(workoutSession, tick, pause = vm::pauseRest, resume = vm::resumeRest, skip = vm::skipRest) {
                                confirm = "finish"
                            }
                        }
                        if (showBottomNavigation) {
                            val navigationModifier = Modifier.fillMaxWidth().background(
                                LocalPalette.current.background,
                            ).padding(horizontal = 4.dp, vertical = 4.dp)
                            val largeFont = LocalDensity.current.fontScale >= 1.5f
                            val navigationItem: @Composable (Int, Modifier) -> Unit = { index, itemModifier ->
                                val item = tabs[index]
                                val selected = tab == item
                                val onboardingTarget = showFirstRunGuide && onboardingStory.getOrNull(onboardingStep)?.tab == item
                                val tag = listOf("home", "gym", "plan", "progress", "history")[index]
                                Column(
                                    itemModifier.heightIn(min = 56.dp)
                                        .then(
                                            if (onboardingTarget) {
                                                Modifier.border(2.dp, LocalPalette.current.secondary, RoundedCornerShape(12.dp))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .semantics {
                                            contentDescription = item
                                            this.selected = selected
                                        }
                                        .clickable(interactionSource = null, indication = null) { selectTab(item) }
                                        .testTag("nav-$tag")
                                        .padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Box(
                                        Modifier.size(
                                            30.dp,
                                        ).background(
                                            if (selected) LocalPalette.current.accent.copy(alpha = .18f) else Color.Transparent,
                                            CircleShape,
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CompositionLocalProvider(
                                            LocalContentColor provides
                                                if (selected) LocalPalette.current.secondary else LocalPalette.current.muted,
                                        ) {
                                            NavigationGlyph(tabIcons[index])
                                        }
                                    }
                                    Text(
                                        item,
                                        color = if (selected) LocalPalette.current.secondary else LocalPalette.current.muted,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 2,
                                        modifier = Modifier.testTag("nav-label-$tag"),
                                    )
                                }
                            }
                            if (largeFont) {
                                Column(navigationModifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.fillMaxWidth()) { (0..2).forEach { navigationItem(it, Modifier.weight(1f)) } }
                                    Row(Modifier.fillMaxWidth()) { (3..4).forEach { navigationItem(it, Modifier.weight(1f)) } }
                                }
                            } else {
                                Row(navigationModifier, horizontalArrangement = Arrangement.SpaceEvenly) {
                                    tabs.indices.forEach { navigationItem(it, Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                    Box(
                        Modifier.widthIn(max = 600.dp).fillMaxSize().switchOnSwipe(
                            enabled = showBottomNavigation && !state.loading && tab in tabs,
                        ) { step ->
                            tabs.getOrNull(tabs.indexOf(tab) + step)?.let(::selectTab)
                        },
                    ) {
                        if (state.loading) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        } else if (exerciseScreen !=
                            null
                        ) {
                            val templateExercise = state.plans.asSequence().flatMap { it.exercises.asSequence() }
                                .firstOrNull { it.id == templateExerciseId }
                            ExerciseDetailScreen(
                                exerciseScreen!!,
                                state,
                                vm,
                                tick,
                                Modifier.fillMaxSize(),
                                templateExercise,
                                onBack = { exerciseScreen = null },
                            ) { id ->
                                historyTarget = id
                                navigate("История")
                                exerciseScreen = null
                                catalogScreen = false
                            }
                        } else if (catalogScreen) {
                            ExerciseCatalogContent(
                                entries = exerciseCatalog,
                                selectForPlan = catalogTargetPlanId != null,
                                selectedMuscle = catalogMuscle?.let { runCatching { ExerciseMuscleGroup.valueOf(it) }.getOrNull() },
                                onMuscleSelected = { catalogMuscle = it?.name },
                                query = catalogQuery,
                                onQueryChanged = { catalogQuery = it },
                                selectedNames = catalogSelectedNames.toSet(),
                                onToggleSelected = { name, selected ->
                                    catalogSelectedNames =
                                        if (selected) catalogSelectedNames + name else catalogSelectedNames - name
                                },
                                onOpenExercise = { openExercise(it) },
                                onAddSelected = {
                                    catalogTargetPlanId?.let { id -> vm.addExercises(id, catalogSelectedNames) }
                                    catalogSelectedNames =
                                        emptyList()
                                    catalogTargetPlanId = null
                                    catalogScreen = false
                                },
                                modifier = Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding(),
                            )
                        } else {
                            when (tab) {
                                "Зал" -> GymScreen(
                                    state,
                                    vm,
                                    Modifier.fillMaxSize(),
                                    onboardingStep,
                                    { confirm = it },
                                    openCatalog = { templateId ->
                                        catalogSelectedNames = emptyList()
                                        catalogQuery = ""
                                        catalogMuscle = null
                                        catalogTargetPlanId = templateId
                                        catalogScreen = true
                                    },
                                    openExercise = { openExercise(it) },
                                    templates = { openCatalog ->
                                        WorkoutTemplates(state, vm, openCatalog, onboardingStep) { exercise ->
                                            openExercise(exercise.name, exercise.id)
                                        }
                                    },
                                )
                                "План" -> WorkoutProgramScreen(programStore, state, today, Modifier.fillMaxSize()) { navigate("Зал") }
                                "История" -> HistoryScreen(
                                    state.history,
                                    state.settings.weightUnit,
                                    historyTarget,
                                    {
                                        historyTarget = null
                                    },
                                    Modifier.fillMaxSize(),
                                    state.activeProfile?.kind == ProfileKind.PERSONAL,
                                    { id ->
                                        reportSessionId = id
                                        navigate("Обмен")
                                    },
                                    { vm.deleteHistoryEntry(it) }, { vm.clearHistory() },
                                ) { openExercise(it) }
                                "Прогресс" -> ProgressScreen(state, Modifier.fillMaxSize()) { id ->
                                    historyTarget = id
                                    navigate("История")
                                }
                                "Настройки" -> ScreenColumn(Modifier.fillMaxSize()) {
                                    ScreenTitle("Настройки", "Локальные параметры приложения")
                                    DiaryPreferences(
                                        state.settings,
                                        recordPreferences,
                                        (
                                            exerciseCatalog.map { it.name } +
                                                state.history.flatMap { session -> session.exercises.map { it.name } }
                                            ).distinct().sorted(),
                                        vm,
                                    )
                                }
                                "Обмен" -> PersonalExchangeScreen(state, vm, Modifier.fillMaxSize(), reportSessionId) {
                                    reportSessionId = null
                                }
                                else -> HomeScreen(
                                    state, activeProgram, today, plannedToday.isNotEmpty(), workoutToday, recordPreferences,
                                    vm, Modifier.fillMaxSize(), onboardingStep,
                                ) { navigate(it) }
                            }
                        }
                        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)) }
                    }
                }
            }
        }

        confirm?.let { action ->
            val session = state.activeSession
            val finishing = action == "finish"
            AlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text(if (finishing) "Завершить тренировку?" else "Отменить тренировку?") },
                text = {
                    Text(
                        if (finishing) {
                            "Завершённая тренировка появится в истории. При отмене результат не сохранится."
                        } else {
                            "Отменённая тренировка не попадёт в аналитику."
                        },
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        session?.let {
                            if (finishing) {
                                vm.finish(it.id)
                                it.completionPercent()?.let { percent ->
                                    Toast.makeText(context, "Выполнено $percent% рабочих подходов", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                vm.cancel(it.id)
                            }
                        }
                        confirm = null
                    }, modifier = Modifier.testTag("confirm-finish-workout")) {
                        Text(if (finishing) "Завершить" else "Отменить сессию")
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { confirm = null }) { Text("Назад") }
                        if (finishing) {
                            TextButton(onClick = {
                                session?.let { vm.cancel(it.id) }
                                confirm = null
                            }) {
                                Text("Отменить", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun FirstRunGuidePanel(step: Int, onNext: () -> Unit, onPrevious: () -> Unit, onSkip: () -> Unit) {
    val current = onboardingStory[step.coerceIn(onboardingStory.indices)]
    var messageExpanded by rememberSaveable(step) { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("first-run-story"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, LocalPalette.current.secondary.copy(alpha = .55f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(
                    painter = painterResource(R.drawable.rest_mascot),
                    contentDescription = "Маскот Next Set",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.size(40.dp).clip(CircleShape),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${step + 1}/${onboardingStory.size} · ${current.title}",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        current.message,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("onboarding-message"),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalPalette.current.muted,
                        maxLines = if (messageExpanded) Int.MAX_VALUE else 2,
                        overflow = if (messageExpanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = { messageExpanded = !messageExpanded },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) { Text(if (messageExpanded) "Свернуть" else "Подробнее") }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) {
                    TextButton(onClick = onPrevious, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("Назад")
                    }
                }
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.testTag("onboarding-skip"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) { Text("Пропустить") }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onNext,
                    modifier = Modifier.testTag("onboarding-next"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                ) { Text(if (step == onboardingStory.lastIndex) "Начать" else "Далее") }
            }
        }
    }
}

@Composable
private fun WorkoutBottomBar(
    session: TrainingSession,
    tick: Long,
    pause: (String) -> Unit,
    resume: (String) -> Unit,
    skip: (String) -> Unit,
    finish: () -> Unit,
) {
    val now = remember(tick) { System.currentTimeMillis() }
    val sets = session.exercises.asSequence().flatMap { it.sets.asSequence() }.toList()
    val resting = sets.firstOrNull { set -> (set.restUntil ?: 0L) > now || set.restRemaining > 0L }
    val restJustFinished = resting == null &&
        sets.mapNotNull { it.restUntil }
            .filter { it <= now && now - it <= 5_000L }.maxOrNull() != null
    Column(
        Modifier.fillMaxWidth().background(
            LocalPalette.current.surface,
        ).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (resting != null) {
            val seconds = resting.restUntil?.let { ((it - now) / 1000L).coerceAtLeast(0L) } ?: (resting.restRemaining / 1000L)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Отдых  %02d:%02d".format(seconds / 60, seconds % 60),
                    color = LocalPalette.current.secondary,
                    fontWeight = FontWeight.Bold,
                )
                Row {
                    IconButton(
                        onClick = {
                            if (resting.restUntil !=
                                null
                            ) {
                                pause(resting.id)
                            } else {
                                resume(resting.id)
                            }
                        },
                        modifier = Modifier.size(48.dp).semantics {
                            contentDescription =
                                if (resting.restUntil !=
                                    null
                                ) {
                                    "Приостановить отдых"
                                } else {
                                    "Продолжить отдых"
                                }
                        },
                    ) {
                        NavigationGlyph(
                            if (resting.restUntil !=
                                null
                            ) {
                                NavigationIcon.PAUSE
                            } else {
                                NavigationIcon.PLAY
                            },
                        )
                    }
                    IconButton(
                        onClick = { skip(resting.id) },
                        modifier = Modifier.size(48.dp).semantics {
                            contentDescription =
                                "Пропустить отдых"
                        },
                    ) { NavigationGlyph(NavigationIcon.SKIP) }
                }
            }
        } else if (restJustFinished) {
            Text(
                "Отдых завершён",
                color = LocalPalette.current.secondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics {
                    liveRegion =
                        LiveRegionMode.Polite
                }.testTag("rest-complete"),
            )
        }
        Button(onClick = finish, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("finish-workout")) {
            Text("Завершить тренировку")
        }
    }
}

@Composable
private fun NavigationGlyph(icon: NavigationIcon) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(w * x1, h * y1),
            end = androidx.compose.ui.geometry.Offset(w * x2, h * y2),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        when (icon) {
            NavigationIcon.HOME -> {
                line(.14f, .48f, .5f, .14f)
                line(.5f, .14f, .86f, .48f)
                line(.25f, .44f, .25f, .86f)
                line(.75f, .44f, .75f, .86f)
                line(.25f, .86f, .75f, .86f)
                line(.45f, .86f, .45f, .62f)
                line(.55f, .86f, .55f, .62f)
            }
            NavigationIcon.GYM -> {
                line(.25f, .5f, .75f, .5f)
                line(.18f, .3f, .18f, .7f)
                line(.3f, .34f, .3f, .66f)
                line(.7f, .34f, .7f, .66f)
                line(.82f, .3f, .82f, .7f)
                line(.18f, .5f, .3f, .5f)
                line(.7f, .5f, .82f, .5f)
            }
            NavigationIcon.PLAN -> {
                line(.16f, .28f, .84f, .28f)
                line(.16f, .3f, .16f, .82f)
                line(.84f, .3f, .84f, .82f)
                line(.16f, .82f, .84f, .82f)
                line(.32f, .14f, .32f, .38f)
                line(.68f, .14f, .68f, .38f)
                line(.32f, .5f, .32f, .5f)
                line(.5f, .5f, .5f, .5f)
                line(.68f, .5f, .68f, .5f)
                line(.32f, .67f, .32f, .67f)
                line(.5f, .67f, .5f, .67f)
                line(.68f, .67f, .68f, .67f)
            }
            NavigationIcon.PROGRESS -> {
                line(.16f, .82f, .16f, .58f)
                line(.38f, .82f, .38f, .43f)
                line(.6f, .82f, .6f, .27f)
                line(.82f, .82f, .82f, .14f)
                line(.12f, .86f, .88f, .86f)
            }
            NavigationIcon.HISTORY -> {
                drawCircle(
                    color,
                    radius = w * .34f,
                    center = androidx.compose.ui.geometry.Offset(w * .5f, h * .52f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                )
                line(.5f, .3f, .5f, .53f)
                line(.5f, .53f, .66f, .63f)
            }
            NavigationIcon.EXCHANGE -> {
                line(.16f, .34f, .77f, .34f)
                line(.77f, .34f, .63f, .2f)
                line(.77f, .34f, .63f, .48f)
                line(.84f, .66f, .23f, .66f)
                line(.23f, .66f, .37f, .52f)
                line(.23f, .66f, .37f, .8f)
            }
            NavigationIcon.SETTINGS -> {
                drawCircle(
                    color,
                    radius = w * .25f,
                    center = androidx.compose.ui.geometry.Offset(w * .5f, h * .5f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                )
                repeat(8) { index ->
                    val angle = Math.PI / 4 * index
                    line(
                        .5f + kotlin.math.cos(angle).toFloat() * .29f,
                        .5f + kotlin.math.sin(angle).toFloat() * .29f,
                        .5f + kotlin.math.cos(angle).toFloat() * .43f,
                        .5f + kotlin.math.sin(angle).toFloat() * .43f,
                    )
                }
            }
            NavigationIcon.MORE -> repeat(3) { index ->
                drawCircle(
                    color,
                    radius = w * .065f,
                    center = androidx.compose.ui.geometry.Offset(
                        w * .5f,
                        h * (.25f + index * .25f),
                    ),
                )
            }
            NavigationIcon.PAUSE -> {
                line(.34f, .22f, .34f, .78f)
                line(.66f, .22f, .66f, .78f)
            }
            NavigationIcon.PLAY -> {
                drawPath(
                    androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * .32f, h * .2f)
                        lineTo(
                            w * .78f,
                            h * .5f,
                        )
                        lineTo(w * .32f, h * .8f)
                        close()
                    },
                    color,
                )
            }
            NavigationIcon.SKIP -> {
                line(.2f, .2f, .58f, .5f)
                line(.58f, .5f, .2f, .8f)
                line(.2f, .5f, .58f, .5f)
                line(.72f, .2f, .72f, .8f)
            }
            NavigationIcon.BACK -> {
                line(.76f, .5f, .24f, .5f)
                line(.24f, .5f, .48f, .26f)
                line(.24f, .5f, .48f, .74f)
            }
        }
    }
}

@Composable
internal fun ScreenColumn(
    modifier: Modifier,
    scrollState: ScrollState = rememberScrollState(),
    onViewportPositioned: (LayoutCoordinates) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxSize().onGloballyPositioned(onViewportPositioned).verticalScroll(scrollState).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
internal fun ScreenTitle(title: String, subtitle: String) {
    Column {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = LocalPalette.current.text)
        Text(subtitle, color = LocalPalette.current.muted)
    }
}

@Composable
private fun PrimaryActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
    enabled: Boolean = true,
) {
    val brush = Brush.horizontalGradient(
        listOf(LocalPalette.current.accent.copy(alpha = .9f), LocalPalette.current.secondary.copy(alpha = .9f)),
    )
    val taggedModifier = tag?.let { modifier.testTag(it) } ?: modifier
    Button(
        onClick = onClick,
        modifier = taggedModifier.fillMaxWidth().heightIn(min = 50.dp),
        contentPadding = PaddingValues(0.dp),
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.Black),
    ) {
        Row(
            Modifier.fillMaxWidth().height(50.dp).background(brush, RoundedCornerShape(14.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            NavigationGlyph(NavigationIcon.PLAY)
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color.Black, fontWeight = FontWeight.Bold)
        }
    }
}

private val restDayPhrases = listOf(
    "Сегодня день ебейшего отдыха",
    "Сегодня качаем чилл",
    "По плану — охуенно отдохнуть",
    "Диван зовёт. Мышцы одобряют",
    "Сегодня рекорд по отдыху",
    "Мышцы растут, ты кайфуешь",
)

@Composable
private fun HomeScreen(
    state: DiarySnapshot,
    program: WorkoutProgram?,
    today: java.time.LocalDate,
    plannedToday: Boolean,
    workoutToday: TrainingPlan?,
    recordPreferences: RecordPreferences,
    vm: DiaryViewModel,
    modifier: Modifier,
    onboardingStep: Int,
    navigate: (String) -> Unit,
) {
    val active = state.activeSession
    val needsPlan = program == null || state.plans.none { it.exercises.isNotEmpty() }
    var starting by remember { mutableStateOf(false) }
    var showRest by remember { mutableStateOf(false) }
    var showPlanHelp by remember { mutableStateOf(false) }
    val weekCount = state.history.count { it.status == SessionStatus.COMPLETED && it.workoutDate() in today.minusDays(6)..today }
    val headline = when {
        active != null -> "Тренировка в процессе"
        workoutToday != null -> workoutToday.name
        plannedToday -> "Тренировки на сегодня выполнены"
        needsPlan -> "Составь свой план"
        else -> "Сегодня без тренировки"
    }
    if (showRest || showPlanHelp) {
        Dialog(onDismissRequest = {
            showRest = false
            showPlanHelp = false
        }) {
            Surface(
                modifier = Modifier.widthIn(max = 320.dp),
                shape = RoundedCornerShape(24.dp),
                color = LocalPalette.current.surface,
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (showPlanHelp) {
                        Text("Начнём тренироваться", color = LocalPalette.current.secondary, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Image(painterResource(R.drawable.rest_mascot), contentDescription = null, modifier = Modifier.size(92.dp))
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 2.dp),
                            color = LocalPalette.current.accent.copy(alpha = .18f),
                        ) {
                            Text(
                                if (showPlanHelp) {
                                    "Создай тренировку в Зале, добавь её в план и утверди расписание. Начни совершенствовать себя!"
                                } else {
                                    restDayPhrases[Math.floorMod(today.toEpochDay(), restDayPhrases.size.toLong()).toInt()]
                                },
                                Modifier.padding(12.dp),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (showPlanHelp) {
                        TextButton(onClick = {
                            navigate("План")
                            showPlanHelp = false
                        }, modifier = Modifier.align(Alignment.End)) { Text("Открыть план") }
                    }
                }
            }
        }
    }
    ScreenColumn(modifier) {
        Card(
            colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface),
            border = BorderStroke(1.dp, LocalPalette.current.accent.copy(alpha = .32f)),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(headline, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "За 7 дней · " + russianCount(weekCount, "тренировка", "тренировки", "тренировок"),
                            color = LocalPalette.current.secondary,
                        )
                    }
                    HomeHeroArtwork(Modifier.size(64.dp), LocalPalette.current.accent, LocalPalette.current.secondary)
                }
                PrimaryActionButton(
                    when {
                        active != null -> "Продолжить тренировку"
                        workoutToday != null || starting -> "Начать тренировку"
                        needsPlan -> "Составить план"
                        else -> "Сегодня отдых"
                    },
                    {
                        if (!starting) {
                            when {
                                active != null -> navigate("Зал")
                                workoutToday != null -> {
                                    starting = true
                                    vm.start(workoutToday.id) { error ->
                                        starting = false
                                        if (error == null) navigate("Зал")
                                    }
                                }
                                needsPlan -> showPlanHelp = true
                                else -> showRest = true
                            }
                        }
                    },
                    if (onboardingStep == 6) {
                        Modifier.border(2.dp, LocalPalette.current.secondary, RoundedCornerShape(16.dp)).padding(2.dp)
                    } else {
                        Modifier
                    },
                    "start-workout",
                )
            }
        }
        val names = state.plans.associate { it.id to it.name }
        WorkoutCalendar(
            history = state.history,
            scheduled = { day ->
                program?.workoutIdsOn(day)?.mapNotNull(names::get)?.joinToString(", ")?.takeIf { it.isNotEmpty() }
            },
        )
        Card(colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Рекорды", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (recordPreferences.selectedNames.isEmpty()) {
                    Text("Выбери упражнения в настройках.", color = LocalPalette.current.muted)
                    TextButton(onClick = { navigate("Настройки") }) { Text("Выбрать упражнения") }
                }
                recordPreferences.selectedNames.sorted().forEach { name ->
                    val record = calculateProgress(state.history, name).maxWeightKg
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, Modifier.weight(1f))
                        Text(record?.let { formatWeight(it, state.settings.weightUnit) } ?: "—", color = LocalPalette.current.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun GymScreen(
    state: DiarySnapshot,
    vm: DiaryViewModel,
    modifier: Modifier,
    onboardingStep: Int,
    confirm: (String) -> Unit,
    openCatalog: (String?) -> Unit,
    openExercise: (String) -> Unit,
    templates: @Composable ((String?) -> Unit) -> Unit,
) {
    val session = state.activeSession
    val scrollState = rememberScrollState()
    var viewportCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val scrollScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var replacementFor by remember { mutableStateOf<String?>(null) }
    var exerciseActionsFor by remember { mutableStateOf<String?>(null) }
    var showCommentDialog by remember(session?.id) { mutableStateOf(false) }
    var commentDraft by rememberSaveable(session?.id) { mutableStateOf(session?.comment.orEmpty()) }
    ScreenColumn(modifier, scrollState, { viewportCoordinates = it }) {
        if (session == null) {
            OutlinedButton(
                onClick = { openCatalog(null) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).then(
                    if (onboardingStep == 2) {
                        Modifier.border(2.dp, LocalPalette.current.secondary, RoundedCornerShape(14.dp))
                    } else {
                        Modifier
                    },
                ),
            ) {
                Text("Каталог упражнений")
            }
            templates(openCatalog)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Упражнения ${session.exercises.count { exercise ->
                            exercise.skipped || exercise.sets.any { it.done }
                        }}/${session.exercises.size}",
                        color = LocalPalette.current.muted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        "Подходы ${session.completedSets}/${session.totalSets}",
                        color = LocalPalette.current.muted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                LinearProgressIndicator(
                    progress = {
                        if (session.totalSets ==
                            0
                        ) {
                            0f
                        } else {
                            session.completedSets.toFloat() / session.totalSets
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(
                        4.dp,
                    ),
                    color = LocalPalette.current.accent,
                    trackColor = LocalPalette.current.surface,
                )
                TextButton(onClick = {
                    commentDraft = session.comment
                    showCommentDialog = true
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(
                        if (session.comment.isBlank()) "Комментарий" else "Комментарий: ${session.comment}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            session.exercises.forEach { exercise ->
                var expanded by rememberSaveable(session.id, exercise.id) { mutableStateOf(exercise.position == 0) }
                val complete = exercise.isComplete
                Card(
                    modifier = Modifier.testTag("workout-exercise-card"),
                    border = BorderStroke(
                        1.dp,
                        if (complete) {
                            LocalPalette.current.secondary
                        } else if (expanded) {
                            LocalPalette.current.accent
                        } else {
                            LocalPalette.current.muted.copy(alpha = 0.2f)
                        },
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            complete -> LocalPalette.current.secondary.copy(alpha = .14f)
                            expanded -> LocalPalette.current.accent.copy(alpha = .06f)
                            else -> LocalPalette.current.surface
                        },
                    ),
                ) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ExerciseArtwork(exercise.name, Modifier.size(48.dp))
                            Column(
                                Modifier.weight(1f).clickable { expanded = !expanded }.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    "${exercise.position + 1}. ${exercise.name}",
                                    fontWeight = FontWeight.SemiBold,
                                    color = LocalPalette.current.text,
                                    maxLines = if (LocalConfiguration.current.screenWidthDp <
                                        390
                                    ) {
                                        3
                                    } else {
                                        2
                                    },
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    exerciseGuideFor(exercise.name)?.primaryMuscles?.joinToString(" · ") { it.compactLabel }
                                        ?: "Группа не указана",
                                    color = LocalPalette.current.muted,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (complete) {
                                    Text(
                                        "✓ Выполнено",
                                        color = LocalPalette.current.secondary,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            val arrowColor = LocalPalette.current.muted
                            IconButton(
                                onClick = { expanded = !expanded },
                                modifier = Modifier.size(48.dp).semantics {
                                    contentDescription =
                                        if (expanded) "Свернуть ${exercise.name}" else "Развернуть ${exercise.name}"
                                },
                            ) {
                                Canvas(Modifier.size(18.dp)) {
                                    val top = if (expanded) size.height * .62f else size.height * .38f
                                    val bottom = if (expanded) size.height * .38f else size.height * .62f
                                    drawLine(arrowColor, Offset(size.width * .24f, top), Offset(size.width * .5f, bottom), 2.dp.toPx())
                                    drawLine(arrowColor, Offset(size.width * .5f, bottom), Offset(size.width * .76f, top), 2.dp.toPx())
                                }
                            }
                            if (expanded) {
                                Box {
                                    IconButton(
                                        onClick = { exerciseActionsFor = exercise.id },
                                        modifier = Modifier.size(48.dp).semantics {
                                            contentDescription =
                                                "Действия для упражнения ${exercise.name}"
                                        },
                                    ) { NavigationGlyph(NavigationIcon.MORE) }
                                    DropdownMenu(expanded = exerciseActionsFor == exercise.id, onDismissRequest = {
                                        exerciseActionsFor = null
                                    }) {
                                        DropdownMenuItem(text = { Text(if (exercise.skipped) "Вернуть" else "Пропустить") }, onClick = {
                                            vm.skipExercise(exercise.id, !exercise.skipped)
                                            exerciseActionsFor =
                                                null
                                        })
                                        DropdownMenuItem(text = { Text("Заменить") }, onClick = {
                                            replacementFor = exercise.id
                                            exerciseActionsFor =
                                                null
                                        })
                                    }
                                }
                            }
                        }
                        if (expanded) {
                            state.history.asSequence().flatMap {
                                it.exercises.asSequence()
                            }.firstOrNull { it.name == exercise.name }?.let { previous ->
                                val prev = previous.sets.filter {
                                    it.done && !it.skipped && it.kind == SetKind.WORK
                                }.joinToString(" · ") {
                                    "${displayWeight(it.weight, state.settings.weightUnit).ifBlank { "—" }}×${it.reps.ifBlank { "—" }}"
                                }
                                if (prev.isNotBlank()) {
                                    Text(
                                        "Прошлый раз · $prev",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LocalPalette.current.muted,
                                    )
                                }
                            }
                            TextButton(onClick = {
                                openExercise(exercise.name)
                            }, modifier = Modifier.heightIn(min = 48.dp).testTag("exercise-details")) { Text("Открыть упражнение") }
                            if (exercise.skipped) {
                                Text("Упражнение пропущено", color = LocalPalette.current.muted)
                            } else {
                                if (LocalDensity.current.fontScale <
                                    1.3f
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "№",
                                            Modifier.width(48.dp),
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                        Text(
                                            "Вес, ${state.settings.weightUnit.label()}",
                                            Modifier.weight(1f),
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                        Text(
                                            "Повторы",
                                            Modifier.weight(1f),
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                        Spacer(Modifier.width(48.dp))
                                        Spacer(Modifier.width(48.dp))
                                    }
                                } else {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "Вес, ${state.settings.weightUnit.label()}",
                                            Modifier.weight(1f),
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                        Text(
                                            "Повторы",
                                            Modifier.weight(1f),
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                                exercise.sets.forEachIndexed { index, set ->
                                    SetEditor(index, set, vm, exercise.tracksLoad, state.settings.weightUnit, exercise.name) { row ->
                                        scrollScope.launch {
                                            delay(250)
                                            repeat(2) {
                                                viewportCoordinates?.let { viewport ->
                                                    val rowBottom = row.localToWindow(Offset.Zero).y + row.size.height
                                                    val viewportBottom = viewport.localToWindow(Offset.Zero).y + viewport.size.height
                                                    val overflow = rowBottom - viewportBottom + with(density) { 8.dp.toPx() }
                                                    if (overflow > 0f) {
                                                        scrollState.animateScrollTo(
                                                            (scrollState.value + overflow.toInt()).coerceAtMost(scrollState.maxValue),
                                                        )
                                                    }
                                                }
                                                delay(120)
                                            }
                                        }
                                    }
                                }
                            }
                            if (!exercise.skipped) {
                                OutlinedButton(onClick = {
                                    vm.addSet(exercise.id)
                                }, modifier = Modifier.fillMaxWidth()) { Text("Добавить подход") }
                            }
                        }
                    }
                }
            }
        }
        if (session != null) Spacer(Modifier.height(136.dp))
        Spacer(Modifier.height(8.dp))
    }
    if (session != null && showCommentDialog) {
        AlertDialog(
            onDismissRequest = { showCommentDialog = false },
            title = { Text("Комментарий к тренировке") },
            text = {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = {
                        commentDraft = it
                        vm.updateComment(session.id, it)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Комментарий") },
                )
            },
            confirmButton = { TextButton(onClick = { showCommentDialog = false }) { Text("Готово") } },
        )
    }
    session?.exercises?.firstOrNull { it.id == replacementFor }?.let { exercise ->
        val savedOptions = remember(state.plans) {
            state.plans.flatMap { it.exercises }
                .distinctBy { normalizeExerciseCatalogLabel(it.name) }
        }
        val group = exerciseCatalogEntryForName(exercise.name)?.primaryMuscles?.joinToString(" · ") { it.compactLabel }
        val candidates = remember(exercise.name, savedOptions, state.settings.defaultRestSeconds) {
            if (group == null) {
                savedOptions.filterNot { normalizeExerciseCatalogLabel(it.name) == normalizeExerciseCatalogLabel(exercise.name) }
                    .map { it to emptyList<String>() }
            } else {
                val byCatalogId = savedOptions.mapNotNull { option ->
                    exerciseCatalogEntryForName(option.name)?.id?.let { it to option }
                }.toMap()
                exerciseCatalogReplacements(exercise.name).map { entry ->
                    val option = byCatalogId[entry.id]?.copy(name = entry.name)
                        ?: PlanExercise(entry.id, entry.name, restSeconds = state.settings.defaultRestSeconds)
                    option to (entry.aliases + entry.equipment)
                }
            }
        }
        var search by rememberSaveable(exercise.id) { mutableStateOf("") }
        val query = normalizeExerciseCatalogLabel(search)
        val visible = remember(candidates, query) {
            candidates.filter { (option, keywords) ->
                normalizeExerciseCatalogLabel(option.name).contains(query) ||
                    keywords.any { normalizeExerciseCatalogLabel(it).contains(query) }
            }
        }
        AlertDialog(
            onDismissRequest = { replacementFor = null },
            title = { Text("Заменить упражнение") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExerciseArtwork(exercise.name, Modifier.size(48.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(exercise.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                group?.let { "Основная нагрузка · $it" } ?: "Группа не указана · упражнения из шаблонов",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Поиск замены") },
                        singleLine = true,
                    )
                    if (visible.isEmpty()) {
                        Text("Подходящие упражнения не найдены")
                    } else {
                        LazyColumn(Modifier.heightIn(max = 300.dp)) {
                            items(visible, key = { (option, _) -> option.id }) { (option, _) ->
                                DropdownMenuItem(text = { Text(option.name) }, onClick = {
                                    vm.replaceExercise(exercise.id, option)
                                    replacementFor = null
                                })
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { replacementFor = null }) { Text("Отмена") } },
        )
    }
}

internal data class ExerciseGuide(
    val equipment: String,
    val primaryMuscles: List<ExerciseMuscleGroup>,
    val secondaryMuscles: List<ExerciseMuscleGroup>,
    val steps: List<String>,
    val sourceLabel: String,
    val sourceUrl: String,
    val muscleSourceName: String,
    val setup: String = "",
    val breathing: String = "",
    val commonMistakes: List<String> = emptyList(),
    val safetyNotes: String = "",
    val isCatalogEntry: Boolean = false,
)

internal fun exerciseGuideFor(name: String): ExerciseGuide? = exerciseCatalogEntryForName(name)?.let { entry ->
    ExerciseGuide(
        equipment = entry.equipment,
        primaryMuscles = entry.primaryMuscles,
        secondaryMuscles = entry.secondaryMuscles,
        steps = entry.steps,
        sourceLabel = "Каталог Next Set",
        sourceUrl = "",
        muscleSourceName = entry.name,
        setup = entry.setup,
        breathing = entry.breathing,
        commonMistakes = entry.commonMistakes,
        safetyNotes = entry.safetyNotes,
        isCatalogEntry = true,
    )
} ?: verifiedGuideFor(name)

internal fun targetMuscleGroupsForExercises(names: Iterable<String>): List<ExerciseMuscleGroup> =
    names.flatMap { exerciseGuideFor(it)?.primaryMuscles.orEmpty() }.distinct()

internal fun verifiedGuideFor(name: String): ExerciseGuide? {
    val key = name.lowercase(Locale.ROOT).replace('ё', 'е').replace(Regex("[^a-zа-я]+"), " ").trim()
    return when (key) {
        "жим штанги средним хватом", "barbell bench press medium grip" -> ExerciseGuide(
            equipment = "Штанга и горизонтальная скамья",
            primaryMuscles = listOf(ExerciseMuscleGroup.CHEST),
            secondaryMuscles = listOf(ExerciseMuscleGroup.TRICEPS, ExerciseMuscleGroup.SHOULDERS),
            steps = listOf(
                "Ляг на скамью, поставь стопы на пол и возьмись за гриф чуть шире плеч.",
                "Сведи и опусти лопатки; удерживай корпус и стопы устойчиво.",
                "Опускай гриф к середине груди, контролируя движение локтей.",
                "Выжми гриф вверх до почти прямых рук, не отрывая лопатки от скамьи.",
            ),
            sourceLabel = "NASM · Barbell Bench Press",
            sourceUrl = "https://www.nasm.org/resource-center/exercise-library/barbell-bench-press",
            muscleSourceName = "Barbell Bench Press - Medium Grip",
        )
        "тяга верхнего блока широким хватом", "wide grip lat pulldown cable" -> ExerciseGuide(
            equipment = "Верхний блок и широкий прямой гриф",
            primaryMuscles = listOf(ExerciseMuscleGroup.LATS),
            secondaryMuscles = listOf(ExerciseMuscleGroup.BICEPS, ExerciseMuscleGroup.MIDDLE_BACK, ExerciseMuscleGroup.SHOULDERS),
            steps = listOf(
                "Зафиксируй бёдра под валиками, поставь стопы на пол и возьмись за гриф широким хватом сверху.",
                "Сохраняй устойчивое положение корпуса и опусти плечи от ушей.",
                "Веди локти вниз к рёбрам и тяни гриф к верхней части груди.",
                "Плавно верни гриф вверх, не раскачивая корпус и не пожимая плечами.",
            ),
            sourceLabel = "NASM · Lat Pulldown: хват и техника",
            sourceUrl = "https://www.nasm.org/resource-center/blog/training/the-biomechanics-of-the-lat-pulldown-muscles-grip-and-form",
            muscleSourceName = "Wide-Grip Lat Pulldown",
        )
        "приседания со штангой", "barbell squat" -> ExerciseGuide(
            equipment = "Штанга и стойки",
            primaryMuscles = listOf(ExerciseMuscleGroup.QUADRICEPS),
            secondaryMuscles = listOf(
                ExerciseMuscleGroup.CALVES,
                ExerciseMuscleGroup.GLUTES,
                ExerciseMuscleGroup.HAMSTRINGS,
                ExerciseMuscleGroup.LOWER_BACK,
            ),
            steps = listOf(
                "Установи гриф на стойках чуть ниже уровня плеч и расположи его на верхней части спины.",
                "Возьмись за гриф шире плеч, напряги корпус и отойди от стоек.",
                "Отводи таз назад и опускайся, удерживая спину ровной и грудь поднятой.",
                "Упрись всей стопой в пол и поднимись, разгибая таз и колени вместе.",
            ),
            sourceLabel = "ACE · Back Squat",
            sourceUrl = "https://www.acefitness.org/resources/everyone/exercise-library/11/back-squat/",
            muscleSourceName = "Barbell Squat",
        )
        "жим ногами", "leg press machine", "seated leg press" -> ExerciseGuide(
            equipment = "Тренажёр для жима ногами",
            primaryMuscles = listOf(ExerciseMuscleGroup.QUADRICEPS),
            secondaryMuscles = listOf(ExerciseMuscleGroup.CALVES, ExerciseMuscleGroup.GLUTES, ExerciseMuscleGroup.HAMSTRINGS),
            steps = listOf(
                "Настрой сиденье так, чтобы стопы полностью стояли на платформе, а колени в исходном положении были примерно под прямым углом.",
                "Прижми спину и таз к спинке; сохраняй это положение во время движения.",
                "Плавно выжми платформу, не отрывая пятки; не переразгибай и не блокируй колени.",
                "Контролируемо верни платформу, не прижимая бёдра к корпусу.",
            ),
            sourceLabel = "ACE · Seated Leg Press",
            sourceUrl = "https://www.acefitness.org/resources/everyone/exercise-library/154/seated-leg-press/",
            muscleSourceName = "Leg Press",
        )
        "тяга нижнего блока узким хватом", "seated cable rows" -> ExerciseGuide(
            equipment = "Нижний блок и рукоять узким хватом",
            primaryMuscles = listOf(ExerciseMuscleGroup.MIDDLE_BACK),
            secondaryMuscles = listOf(ExerciseMuscleGroup.BICEPS, ExerciseMuscleGroup.LATS, ExerciseMuscleGroup.SHOULDERS),
            steps = listOf(
                "Сядь лицом к блоку, поставь стопы на платформу и возьмись за рукоять нейтральным хватом.",
                "Сохраняй ровное положение спины и устойчивый корпус.",
                "Веди локти назад вдоль корпуса и тяни рукоять к нижней части рёбер.",
                "Плавно выпрями руки, не округляя спину и не раскачиваясь.",
            ),
            sourceLabel = "NASM · Seated Machine Row, Close Grip",
            sourceUrl = "https://www.nasm.org/resource-center/exercise-library/seated-machine-row-close-grip",
            muscleSourceName = "Seated Cable Rows",
        )
        "попеременные молотки с гантелями", "alternate hammer curl dumbbells alternating" -> ExerciseGuide(
            equipment = "Пара гантелей",
            primaryMuscles = listOf(ExerciseMuscleGroup.BICEPS),
            secondaryMuscles = listOf(ExerciseMuscleGroup.FOREARMS),
            steps = listOf(
                "Встань устойчиво, держи гантели у бёдер нейтральным хватом: ладони обращены друг к другу.",
                "Сохраняя локти около корпуса и запястья ровными, согни одну руку.",
                "Подними гантель без раскачивания туловища.",
                "Медленно опусти её и повтори другой рукой.",
            ),
            sourceLabel = "ACE · Hammer Curl",
            sourceUrl = "https://www.acefitness.org/resources/everyone/exercise-library/10/hammer-curl/",
            muscleSourceName = "Alternate Hammer Curl",
        )
        else -> null
    }
}

@Composable
private fun ExerciseDetailScreen(
    name: String,
    state: DiarySnapshot,
    vm: DiaryViewModel,
    tick: Long,
    modifier: Modifier,
    templateExercise: PlanExercise?,
    onBack: () -> Unit,
    openSession: (String) -> Unit,
) {
    val tabTitles = listOf("Подходы", "Техника", "Мышцы")
    val pagerState = key(name) { rememberPagerState { tabTitles.size } }
    val scope = rememberCoroutineScope()
    val largeFont = LocalDensity.current.fontScale >= 1.3f
    val guide = remember(name) { exerciseGuideFor(name) }
    val related = state.history.flatMap { session ->
        session.exercises.filter { it.name == name && !it.skipped && it.tracksLoad }.map { session to it }
    }.sortedByDescending { it.first.endedAt ?: it.first.startedAt }
    val workingSets = related.flatMap { it.second.sets }.filter { it.done && !it.skipped && it.kind == SetKind.WORK }
    val recordEntry = related.flatMap { (session, item) ->
        item.sets.filter { it.done && !it.skipped && it.kind == SetKind.WORK }.mapNotNull { set ->
            parseFiniteWeight(set.weight)?.takeIf {
                it >
                    0.0
            }?.let { it to session.id }
        }
    }.maxByOrNull { it.first }
    val record = recordEntry?.first
    val context = LocalContext.current
    val activeExercise = state.activeSession?.exercises?.firstOrNull { it.name == name }

    Surface(modifier = modifier.fillMaxSize(), color = LocalPalette.current.background) {
        Column {
            val tabContent: @Composable () -> Unit = {
                tabTitles.forEachIndexed { index, title ->
                    val tag = listOf("tab-sets", "tab-technique", "tab-muscles")[index]
                    Tab(selected = pagerState.currentPage == index, onClick = {
                        scope.launch { pagerState.scrollToPage(index) }
                    }, modifier = Modifier.testTag(tag), text = { Text(title) })
                }
            }
            if (largeFont) {
                ScrollableTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = LocalPalette.current.background,
                    edgePadding = 16.dp,
                    tabs = tabContent,
                )
            } else {
                TabRow(selectedTabIndex = pagerState.currentPage, containerColor = LocalPalette.current.background, tabs = tabContent)
            }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).testTag("exercise-detail-pager"),
            ) { page ->
                val detailScrollState = rememberScrollState()
                LaunchedEffect(pagerState.settledPage) {
                    if (pagerState.settledPage != page) detailScrollState.scrollTo(0)
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(detailScrollState).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (largeFont) {
                        Text(
                            name,
                            modifier = Modifier.fillMaxWidth().testTag("exercise-screen-title"),
                            color = LocalPalette.current.text,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    when (page) {
                        0 -> {
                            ExerciseArtwork(name, Modifier.fillMaxWidth().height(190.dp))
                            templateExercise?.let { exercise ->
                                val reps = exercise.targetReps.ifBlank { "—" }
                                Text("По шаблону · ${exercise.plannedSets} × $reps", fontWeight = FontWeight.Bold)
                            }
                            val stackSummaryCards = largeFont || LocalConfiguration.current.screenWidthDp <= 400
                            val previousWorkoutCard: @Composable (Modifier) -> Unit = { cardModifier ->
                                Card(
                                    cardModifier.clickable(enabled = related.isNotEmpty()) {
                                        related.firstOrNull()?.first?.id?.let(openSession)
                                    },
                                    colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface),
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            "Прошлый раз",
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        val (session, item) = related.firstOrNull() ?: (null to null)
                                        Text(
                                            session?.let {
                                                date(it.endedAt ?: it.startedAt)
                                            } ?: "Нет данных",
                                            color = LocalPalette.current.text,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            item?.sets?.filter {
                                                it.done && !it.skipped && it.kind == SetKind.WORK
                                            }?.joinToString(" · ") { "${displayWeight(it.weight, state.settings.weightUnit)}×${it.reps}" }
                                                ?: "",
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                            val personalRecordCard: @Composable (Modifier) -> Unit = { cardModifier ->
                                Card(
                                    cardModifier.clickable(enabled = recordEntry != null) {
                                        recordEntry?.second?.let(openSession)
                                    },
                                    colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface),
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            "Личный рекорд",
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Text(
                                            record?.let {
                                                formatWeight(it, state.settings.weightUnit)
                                            } ?: "—",
                                            color = LocalPalette.current.secondary,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Text(
                                            "по завершённым подходам",
                                            color = LocalPalette.current.muted,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                            if (stackSummaryCards) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    previousWorkoutCard(Modifier.fillMaxWidth())
                                    personalRecordCard(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    previousWorkoutCard(Modifier.weight(1f))
                                    personalRecordCard(Modifier.weight(1f))
                                }
                            }
                            if (activeExercise != null) {
                                Text("Текущие подходы", color = LocalPalette.current.text, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "№",
                                        Modifier.width(48.dp),
                                        color = LocalPalette.current.muted,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    Text(
                                        "Вес, ${state.settings.weightUnit.label()}",
                                        Modifier.weight(1f),
                                        color = LocalPalette.current.muted,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    Text(
                                        "Повторы",
                                        Modifier.weight(1f),
                                        color = LocalPalette.current.muted,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    Spacer(Modifier.width(48.dp))
                                    Spacer(Modifier.width(48.dp))
                                }
                                activeExercise.sets.forEachIndexed { index, set ->
                                    SetEditor(index, set, vm, activeExercise.tracksLoad, state.settings.weightUnit, activeExercise.name)
                                }
                                OutlinedButton(onClick = {
                                    vm.addSet(activeExercise.id)
                                }, modifier = Modifier.fillMaxWidth()) { Text("Добавить подход") }
                            } else {
                                related.firstOrNull()?.let { (_, latest) ->
                                    Text("Подходы прошлого выполнения", color = LocalPalette.current.text, fontWeight = FontWeight.Bold)
                                    latest.sets.filter { it.done && !it.skipped }.forEachIndexed { index, set ->
                                        Row(
                                            Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("${index + 1}", Modifier.width(48.dp), color = LocalPalette.current.muted)
                                            Text(
                                                displayWeight(set.weight, state.settings.weightUnit).ifBlank {
                                                    "—"
                                                },
                                                Modifier.weight(1f),
                                                color = LocalPalette.current.text,
                                            )
                                            Text(set.reps.ifBlank { "—" }, Modifier.weight(1f), color = LocalPalette.current.text)
                                            Text(
                                                if (set.kind ==
                                                    SetKind.WORK
                                                ) {
                                                    "Рабочий"
                                                } else {
                                                    "Разминка"
                                                },
                                                color = LocalPalette.current.muted,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            ExerciseTechniqueMedia(name, Modifier.fillMaxWidth())
                            if (guide == null) {
                                Text(
                                    "Инструкция для этого варианта пока не добавлена",
                                    color = LocalPalette.current.text,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Иллюстрация помогает узнать упражнение, но не заменяет инструкцию.",
                                    color = LocalPalette.current.muted,
                                )
                            } else {
                                Text(guide.equipment, color = LocalPalette.current.muted, style = MaterialTheme.typography.bodySmall)
                                if (guide.setup.isNotBlank()) {
                                    Text(
                                        "Исходное положение",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalPalette.current.text,
                                    )
                                    Text(guide.setup, color = LocalPalette.current.text)
                                }
                                Text(
                                    "Техника выполнения",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = LocalPalette.current.text,
                                )
                                guide.steps.forEachIndexed { index, step ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                                        Surface(shape = CircleShape, color = LocalPalette.current.accent) {
                                            Text(
                                                "${index + 1}",
                                                Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                                color = LocalPalette.current.background,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Text(step, Modifier.weight(1f), color = LocalPalette.current.text)
                                    }
                                }
                                if (guide.breathing.isNotBlank()) {
                                    Text(
                                        "Дыхание",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalPalette.current.text,
                                    )
                                    Text(guide.breathing, color = LocalPalette.current.text)
                                }
                                if (guide.commonMistakes.isNotEmpty()) {
                                    Text(
                                        "Частые ошибки",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalPalette.current.text,
                                    )
                                    guide.commonMistakes.forEach { mistake -> Text("• $mistake", color = LocalPalette.current.text) }
                                }
                                if (guide.safetyNotes.isNotBlank()) {
                                    Text(
                                        "Безопасность",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalPalette.current.text,
                                    )
                                    Text(guide.safetyNotes, color = LocalPalette.current.muted)
                                }
                                Card(
                                    Modifier.fillMaxWidth().clickable { scope.launch { pagerState.scrollToPage(2) } },
                                    colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface),
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            "Целевые мышцы · открыть карту",
                                            color = LocalPalette.current.text,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(guide.primaryMuscles.joinToString(" · ") { it.label }, color = LocalPalette.current.secondary)
                                        if (guide.secondaryMuscles.isNotEmpty()) {
                                            Text(
                                                "Также работают: ${guide.secondaryMuscles.joinToString(" · ") {
                                                    it.label
                                                }}",
                                                color = LocalPalette.current.muted,
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                                if (guide.isCatalogEntry) {
                                    Text(
                                        "Описание подготовлено для каталога Next Set. Иллюстрация носит ознакомительный характер.",
                                        color = LocalPalette.current.muted,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                } else {
                                    Text(
                                        "Инструкция подготовлена по материалу ${guide.sourceLabel}.",
                                        color = LocalPalette.current.muted,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    TextButton(onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(guide.sourceUrl))) }
                                    }) { Text("Источник: ${guide.sourceLabel}") }
                                }
                            }
                        }
                        else -> {
                            if (guide == null) {
                                ExerciseMediaPlaceholder("Карта мышц не добавлена")
                                Text("Не определяем группы мышц по одному только названию упражнения.", color = LocalPalette.current.muted)
                            } else {
                                ExerciseMuscleMap(
                                    primary = guide.primaryMuscles,
                                    secondary = guide.secondaryMuscles,
                                    primaryColor = LocalPalette.current.accent,
                                    secondaryColor = LocalPalette.current.secondary,
                                    modifier = Modifier.fillMaxWidth().testTag("muscle-map"),
                                )
                                Text(
                                    "Основная нагрузка",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = LocalPalette.current.text,
                                )
                                guide.primaryMuscles.forEach { group ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(Modifier.size(8.dp).background(LocalPalette.current.accent, CircleShape))
                                        Text(group.label, color = LocalPalette.current.text, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                                if (guide.secondaryMuscles.isNotEmpty()) {
                                    Text(
                                        "Дополнительно",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = LocalPalette.current.text,
                                    )
                                    guide.secondaryMuscles.forEach { group ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(Modifier.size(8.dp).background(LocalPalette.current.secondary, CircleShape))
                                            Text(group.label, color = LocalPalette.current.text, style = MaterialTheme.typography.bodyLarge)
                                        }
                                    }
                                }
                                Text(
                                    "Зоны на карте — группы из разметки упражнения; схема показывает их расположение, а не точную биомеханику.",
                                    color = LocalPalette.current.muted,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (guide.isCatalogEntry) {
                                    Text(
                                        "Мышечная разметка каталога Next Set · ${guide.muscleSourceName}",
                                        color = LocalPalette.current.muted,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                } else {
                                    TextButton(onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse("https://github.com/yuhonas/free-exercise-db/blob/main/dist/exercises.json"),
                                                ),
                                            )
                                        }
                                    }) {
                                        Text("Мышцы: Free Exercise DB · ${guide.muscleSourceName}")
                                    }
                                }
                                Text(
                                    "Анатомическая иллюстрация: Surya Mouly / muscle_mapper · MIT",
                                    color = LocalPalette.current.muted,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseMediaPlaceholder(label: String) {
    val iconColor = LocalPalette.current.secondary
    Card(colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface)) {
        Column(
            Modifier.fillMaxWidth().height(156.dp).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.size(48.dp)) {
                val color = iconColor
                drawRect(
                    color,
                    topLeft = androidx.compose.ui.geometry.Offset(size.width * .13f, size.height * .13f),
                    size = androidx.compose.ui.geometry.Size(
                        size.width * .74f,
                        size.height * .74f,
                    ),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                )
                drawCircle(
                    color,
                    radius = size.width * .08f,
                    center = androidx.compose.ui.geometry.Offset(
                        size.width * .37f,
                        size.height * .38f,
                    ),
                )
                drawLine(
                    color,
                    androidx.compose.ui.geometry.Offset(size.width * .24f, size.height * .72f),
                    androidx.compose.ui.geometry.Offset(
                        size.width * .45f,
                        size.height * .51f,
                    ),
                    2.dp.toPx(),
                )
                drawLine(
                    color,
                    androidx.compose.ui.geometry.Offset(size.width * .45f, size.height * .51f),
                    androidx.compose.ui.geometry.Offset(
                        size.width * .73f,
                        size.height * .71f,
                    ),
                    2.dp.toPx(),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(label, color = LocalPalette.current.muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SetEditor(
    index: Int,
    set: TrainingSet,
    vm: DiaryViewModel,
    tracksLoad: Boolean,
    unit: WeightUnit,
    exerciseName: String,
    onFieldFocused: ((LayoutCoordinates) -> Unit)? = null,
) {
    var weight by remember(set.id, set.weight, unit) { mutableStateOf(displayWeight(set.weight, unit)) }
    var reps by remember(set.id, exerciseName) { mutableStateOf(set.reps) }
    var menu by remember { mutableStateOf(false) }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var rowCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val focusCallback: (() -> Unit)? = onFieldFocused?.let { callback -> { rowCoordinates?.let(callback) } }
    val largeFont = LocalDensity.current.fontScale >= 1.3f
    val rowModifier = Modifier.fillMaxWidth().bringIntoViewRequester(bringIntoViewRequester).onGloballyPositioned {
        rowCoordinates = it
    }.testTag("workout-set-row").background(
        if (index %
            2 ==
            0
        ) {
            LocalPalette.current.background.copy(alpha = .45f)
        } else {
            Color.Transparent
        },
        MaterialTheme.shapes.small,
    )
    val setNumber: @Composable () -> Unit = {
        Row(Modifier.width(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(
                "${index + 1}",
                color = LocalPalette.current.text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (set.kind == SetKind.WARMUP) Text("Р", color = LocalPalette.current.muted, style = MaterialTheme.typography.labelSmall)
        }
    }
    val setActions: @Composable () -> Unit = {
        Checkbox(
            checked = set.done,
            onCheckedChange = { vm.toggleSet(set) },
            modifier = Modifier.size(48.dp).semantics {
                contentDescription =
                    "Отметить подход ${index + 1}"
            },
        )
        Box {
            IconButton(
                onClick = { menu = true },
                modifier = Modifier.size(48.dp).semantics {
                    contentDescription =
                        "Действия для подхода ${index + 1}"
                },
            ) { NavigationGlyph(NavigationIcon.MORE) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = {
                    Text(
                        if (set.kind ==
                            SetKind.WORK
                        ) {
                            "Отметить разминкой"
                        } else {
                            "Отметить рабочим"
                        },
                    )
                }, onClick = {
                    vm.setKind(
                        set.id,
                        if (set.kind ==
                            SetKind.WORK
                        ) {
                            SetKind.WARMUP
                        } else {
                            SetKind.WORK
                        },
                    )
                    menu = false
                })
                DropdownMenuItem(text = { Text("Удалить подход") }, onClick = {
                    vm.removeSet(set.id)
                    menu = false
                })
            }
        }
    }
    val setFields: @Composable RowScope.() -> Unit = {
        if (tracksLoad) {
            CompactNumberField(
                weight,
                "Вес ${unit.label()}",
                Modifier.weight(1f),
                KeyboardType.Decimal,
                bringIntoViewRequester,
                focusCallback,
            ) {
                weight =
                    it
                vm.updateSet(set.id, weight = canonicalWeight(weight, unit))
            }
            CompactNumberField(reps, "Повторы", Modifier.weight(1f), KeyboardType.Number, bringIntoViewRequester, focusCallback) {
                reps = it
                vm.updateSet(set.id, reps = reps)
            }
        } else {
            Text("—", Modifier.weight(2f), color = LocalPalette.current.muted)
        }
    }
    if (largeFont && tracksLoad) {
        Column(rowModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                setNumber()
                Spacer(Modifier.weight(1f))
                setActions()
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                setFields()
            }
        }
    } else {
        Row(
            rowModifier.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            setNumber()
            setFields()
            setActions()
        }
    }
}

@Composable
private fun CompactNumberField(
    value: String,
    label: String,
    modifier: Modifier,
    keyboardType: KeyboardType,
    bringIntoViewRequester: BringIntoViewRequester,
    onFocused: (() -> Unit)?,
    onValueChange: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    Surface(
        modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        color = LocalPalette.current.background,
        border = BorderStroke(1.dp, LocalPalette.current.muted.copy(alpha = .25f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (value.isEmpty()) {
                Text(
                    label,
                    color = LocalPalette.current.muted.copy(alpha = .7f),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = { next ->
                    onValueChange(
                        next.filter {
                            it.isDigit() ||
                                (keyboardType == KeyboardType.Decimal && (it == '.' || it == ','))
                        }.take(
                            if (keyboardType ==
                                KeyboardType.Decimal
                            ) {
                                8
                            } else {
                                4
                            },
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 8.dp).onFocusEvent {
                    if (it.isFocused) {
                        if (onFocused != null) onFocused() else scope.launch { bringIntoViewRequester.bringIntoView() }
                    }
                }.semantics { contentDescription = label },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = LocalPalette.current.text,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
private fun WorkoutTemplates(
    state: DiarySnapshot,
    vm: DiaryViewModel,
    openCatalog: (String) -> Unit,
    onboardingStep: Int,
    openExercise: (PlanExercise) -> Unit,
) {
    var selectedPlanId by rememberSaveable { mutableStateOf(state.nextPlan?.id ?: state.plans.firstOrNull()?.id) }
    val selectedPlan = state.plans.firstOrNull { it.id == selectedPlanId } ?: state.nextPlan ?: state.plans.firstOrNull()
    var addToPlan by remember { mutableStateOf<TrainingPlan?>(null) }
    var exerciseName by remember { mutableStateOf("") }
    var createPlan by remember { mutableStateOf(false) }
    var showPresets by rememberSaveable { mutableStateOf(false) }
    var renamePlan by remember { mutableStateOf<TrainingPlan?>(null) }
    var deletePlan by remember { mutableStateOf<TrainingPlan?>(null) }
    var editExercise by remember { mutableStateOf<Pair<TrainingPlan, PlanExercise>?>(null) }
    var removeExercise by remember { mutableStateOf<Pair<TrainingPlan, PlanExercise>?>(null) }
    var exerciseActionsFor by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Шаблоны тренировок", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Button(
            onClick = { createPlan = true },
            modifier = Modifier.fillMaxWidth().then(
                if (onboardingStep == 1) {
                    Modifier.border(2.dp, LocalPalette.current.secondary, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                },
            ),
        ) { Text("Создать тренировку") }
        OutlinedButton(onClick = { showPresets = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Выбрать готовую тренировку")
        }
        if (state.plans.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.plans.sortedBy { it.position }.forEach { plan ->
                    val selected = selectedPlan?.id == plan.id
                    FilterChip(selected = selected, onClick = {
                        selectedPlanId = plan.id
                    }, label = {
                        Text(
                            plan.name.removePrefix("Демо · "),
                            maxLines = 1,
                        )
                    })
                }
            }
        }
        selectedPlan?.let { plan ->
            Card(colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                plan.name.removePrefix("Демо · "),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = LocalPalette.current.text,
                            )
                        }
                        Box {
                            var menu by remember(plan.id) { mutableStateOf(false) }
                            IconButton(
                                onClick = { menu = true },
                                modifier = Modifier.semantics {
                                    contentDescription =
                                        "Действия плана ${plan.name.removePrefix("Демо · ")}"
                                },
                            ) { NavigationGlyph(NavigationIcon.MORE) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Переименовать") }, onClick = {
                                    renamePlan = plan
                                    menu = false
                                })
                                DropdownMenuItem(text = { Text("Дублировать") }, onClick = {
                                    vm.duplicatePlan(plan.id)
                                    menu = false
                                })
                                DropdownMenuItem(text = { Text("Удалить") }, enabled = state.activeSession?.planId != plan.id, onClick = {
                                    deletePlan =
                                        plan
                                    menu = false
                                })
                            }
                        }
                    }
                    plan.exercises.forEachIndexed { index, exercise ->
                        Box {
                            CompactPlanExerciseRow(
                                exercise = exercise,
                                position = index + 1,
                                groupLabel = exerciseGuideFor(exercise.name)?.primaryMuscles?.joinToString(" · ") {
                                    it.compactLabel
                                }.orEmpty(),
                                summary = "${exercise.plannedSets}×${exercise.targetReps.ifBlank {
                                    "—"
                                }} · ${displayWeight(exercise.targetWeight, state.settings.weightUnit).ifBlank { "без веса" }}",
                                onOpen = { openExercise(exercise) },
                                onMove = { exerciseActionsFor = exercise.id },
                                onMenu = { exerciseActionsFor = exercise.id },
                            )
                            DropdownMenu(
                                expanded = exerciseActionsFor == exercise.id,
                                onDismissRequest = { exerciseActionsFor = null },
                            ) {
                                DropdownMenuItem(text = { Text("Выше") }, enabled = index > 0, onClick = {
                                    vm.moveExercise(exercise.id, plan.id, -1)
                                    exerciseActionsFor =
                                        null
                                })
                                DropdownMenuItem(text = { Text("Ниже") }, enabled = index < plan.exercises.lastIndex, onClick = {
                                    vm.moveExercise(exercise.id, plan.id, 1)
                                    exerciseActionsFor =
                                        null
                                })
                                DropdownMenuItem(text = { Text("Изменить") }, onClick = {
                                    editExercise = plan to exercise
                                    exerciseActionsFor =
                                        null
                                })
                                DropdownMenuItem(text = { Text("Удалить") }, onClick = {
                                    removeExercise = plan to exercise
                                    exerciseActionsFor =
                                        null
                                })
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { openCatalog(plan.id) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Каталог") }
                        OutlinedButton(onClick = {
                            addToPlan = plan
                            exerciseName = ""
                        }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Ввести вручную") }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    addToPlan?.let { plan ->
        AlertDialog(onDismissRequest = { addToPlan = null }, title = { Text("Новое упражнение · ${plan.name}") }, text = {
            OutlinedTextField(value = exerciseName, onValueChange = { exerciseName = it }, label = { Text("Название") }, singleLine = true)
        }, confirmButton = {
            TextButton(onClick = {
                vm.addExercise(plan.id, exerciseName)
                addToPlan = null
            }) { Text("Добавить") }
        }, dismissButton = {
            TextButton(onClick = {
                addToPlan =
                    null
            }) { Text("Назад") }
        })
    }
    if (showPresets) {
        AlertDialog(
            onDismissRequest = { showPresets = false },
            title = { Text("Готовые тренировки") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    workoutPresetsByGroup.forEach { (group, preset) ->
                        TextButton(onClick = {
                            showPresets = false
                            vm.addWorkoutPreset(preset) { selectedPlanId = it }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(group.presetLabel, Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPresets = false }) { Text("Закрыть") }
            },
        )
    }
    if (createPlan) {
        PlanNameDialog("Новая тренировка", "", onDismiss = { createPlan = false }, onSave = {
            vm.createPlan(it)
            createPlan = false
        })
    }
    renamePlan?.let { plan ->
        PlanNameDialog("Переименовать тренировку", plan.name, onDismiss = { renamePlan = null }, onSave = {
            vm.renamePlan(plan.id, it)
            renamePlan =
                null
        })
    }
    deletePlan?.let { plan ->
        AlertDialog(onDismissRequest = {
            deletePlan = null
        }, title = { Text("Удалить «${plan.name}»?") }, text = { Text("Завершённая история останется без изменений.") }, confirmButton = {
            TextButton(onClick = {
                vm.deletePlan(plan.id)
                deletePlan =
                    null
            }) { Text("Удалить") }
        }, dismissButton = { TextButton(onClick = { deletePlan = null }) { Text("Назад") } })
    }
    editExercise?.let { (_, exercise) ->
        ExercisePlanDialog(exercise, state.settings.weightUnit, onDismiss = { editExercise = null }, onSave = {
            vm.updateExercise(it)
            editExercise =
                null
        })
    }
    removeExercise?.let { (plan, exercise) ->
        AlertDialog(onDismissRequest = {
            removeExercise = null
        }, title = {
            Text("Убрать упражнение?")
        }, text = { Text("«${exercise.name}» будет удалено из плана «${plan.name}». Завершённая история не изменится.") }, confirmButton = {
            TextButton(onClick = {
                vm.deleteExercise(exercise.id)
                removeExercise =
                    null
            }) { Text("Удалить") }
        }, dismissButton = { TextButton(onClick = { removeExercise = null }) { Text("Назад") } })
    }
}

@Composable
private fun PlanNameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember(title, initial) { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onDismiss, title = {
        Text(title)
    }, text = {
        OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
    }, confirmButton = {
        TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Сохранить") }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text("Назад") } })
}

@Composable
private fun ExercisePlanDialog(exercise: PlanExercise, unit: WeightUnit, onDismiss: () -> Unit, onSave: (PlanExercise) -> Unit) {
    var name by remember(exercise.id) { mutableStateOf(exercise.name) }
    var sets by remember(exercise.id) { mutableStateOf(exercise.plannedSets.toString()) }
    var weight by remember(exercise.id, exercise.targetWeight, unit) { mutableStateOf(displayWeight(exercise.targetWeight, unit)) }
    var reps by remember(exercise.id) { mutableStateOf(exercise.targetReps) }
    var rest by remember(exercise.id) { mutableStateOf(exercise.restSeconds.toString()) }
    var tracksLoad by remember(exercise.id) { mutableStateOf(exercise.tracksLoad) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Параметры упражнения") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Упражнение") }, singleLine = true)
            OutlinedTextField(sets, {
                sets = it.filter(Char::isDigit).take(2)
            }, modifier = Modifier.testTag("plan-exercise-sets"), label = {
                Text("Подходов в плане")
            }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(weight, {
                weight = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(8)
            }, label = {
                Text("Целевой вес, ${unit.label()}")
            }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(reps, {
                reps = it.filter(Char::isDigit).take(4)
            }, label = {
                Text("Целевые повторы")
            }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(rest, {
                rest = it.filter(Char::isDigit).take(3)
            }, label = { Text("Отдых, секунд") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(tracksLoad, { tracksLoad = it })
                Text("Учитывать вес в силовой аналитике")
            }
        }
    }, confirmButton = {
        TextButton(onClick = {
            onSave(
                exercise.copy(
                    name = name,
                    plannedSets = sets.toIntOrNull() ?: 3,
                    targetWeight = canonicalWeight(weight, unit),
                    targetReps = reps,
                    restSeconds =
                    rest.toIntOrNull() ?: 90,
                    tracksLoad = tracksLoad,
                ),
            )
        }, enabled = name.isNotBlank()) { Text("Сохранить") }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text("Назад") } })
}

internal fun java.io.InputStream.readLimited(limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        total += count
        require(total <= limit) { "Файл слишком большой" }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

@Composable
private fun HistoryScreen(
    history: List<TrainingSession>,
    unit: WeightUnit,
    targetId: String?,
    clearTarget: () -> Unit,
    modifier: Modifier,
    canSend: Boolean,
    resend: (String) -> Unit,
    deleteEntry: (String) -> Unit,
    clearHistory: () -> Unit,
    openExercise: (String) -> Unit,
) {
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf("Всё время") }
    val periodDays = when (period) {
        "7 дней" -> 7
        "Месяц" -> 30
        else -> null
    }
    val since = periodDays?.let { System.currentTimeMillis() - it * 86_400_000L }
    val filtered = history.filter { since == null || (it.endedAt ?: it.startedAt) >= since }
    ScreenColumn(modifier) {
        ScreenTitle("История", "Завершённые тренировки")
        if (history.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("Очистить историю") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("7 дней", "Месяц", "Всё время").forEach { value ->
                FilterChip(selected = period == value, onClick = { period = value }, label = { Text(value) })
            }
        }
        if (history.isEmpty()) Text("История появится после завершения тренировки.", color = LocalPalette.current.muted)
        targetId?.let { id ->
            history.firstOrNull { it.id == id }?.let { session ->
                Text("Тренировка из графика", color = LocalPalette.current.secondary, fontWeight = FontWeight.Bold)
                SessionHistoryCard(session, unit, canSend, { resend(session.id) }, { deleteId = session.id }, openExercise)
                TextButton(onClick = clearTarget, modifier = Modifier.heightIn(min = 48.dp)) { Text("Показать всю историю") }
            }
        }
        val visibleHistory = filtered.filter { it.id != targetId }
        if (history.isNotEmpty() && visibleHistory.isEmpty() && !(targetId != null && filtered.any { it.id == targetId })) {
            Text("За выбранный период тренировок нет.", color = LocalPalette.current.muted)
            TextButton(onClick = {
                period = "Всё время"
            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Сбросить период") }
        }
        visibleHistory.groupBy { session ->
            SimpleDateFormat("LLLL yyyy", Locale.forLanguageTag("ru")).format(
                Date(
                    session.endedAt ?: session.startedAt,
                ),
            ).replaceFirstChar { it.titlecase(Locale.forLanguageTag("ru")) }
        }.forEach { (month, sessions) ->
            Text(month, color = LocalPalette.current.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            sessions.forEach { session ->
                SessionHistoryCard(session, unit, canSend, { resend(session.id) }, { deleteId = session.id }, openExercise)
            }
        }
    }
    if (confirmClear || deleteId != null) {
        AlertDialog(
            onDismissRequest = {
                confirmClear = false
                deleteId = null
            },
            title = { Text(if (confirmClear) "Очистить историю?" else "Удалить тренировку?") },
            text = {
                Text(
                    if (confirmClear) {
                        "Все записи тренировок текущего профиля будут удалены."
                    } else {
                        "Запись тренировки будет удалена из истории."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (confirmClear) clearHistory() else deleteId?.let(deleteEntry)
                    if (confirmClear || deleteId == targetId) clearTarget()
                    confirmClear = false
                    deleteId = null
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmClear = false
                    deleteId = null
                }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun SessionHistoryCard(
    session: TrainingSession,
    unit: WeightUnit,
    canSend: Boolean = false,
    resend: () -> Unit = {},
    delete: () -> Unit = {},
    openExercise: (String) -> Unit = {},
) {
    var expanded by rememberSaveable(session.id) { mutableStateOf(false) }
    BackHandler(enabled = expanded) { expanded = false }
    Card(colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(onClickLabel = if (expanded) "Свернуть тренировку" else "Раскрыть тренировку") {
                        expanded = !expanded
                    }.semantics { stateDescription = if (expanded) "Развёрнута" else "Свёрнута" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(session.planName, fontWeight = FontWeight.Bold, color = LocalPalette.current.text)
                    Text(
                        "${date(session.endedAt ?: session.startedAt)} · ${session.completedSets} рабочих подходов",
                        color = LocalPalette.current.muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    formatWeight(session.exercises.sumOf { it.workingVolumeKg() }, unit),
                    color = LocalPalette.current.secondary,
                    fontWeight = FontWeight.Bold,
                )
                DownChevron(Modifier.rotate(if (expanded) 180f else 0f))
            }
            if (expanded) {
                val duration = workoutDurationMinutes(session)?.let { "$it мин" } ?: "длительность не указана"
                Text(
                    "$duration · ${session.exercises.size} упражнений",
                    color = LocalPalette.current.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                session.completionPercent()?.let { percent ->
                    Text("Выполнено $percent% рабочих подходов", color = LocalPalette.current.secondary)
                }
                if (session.comment.isNotBlank()) Text(session.comment, color = LocalPalette.current.secondary)
                TextButton(onClick = delete) { Text("Удалить тренировку") }
                if (canSend) {
                    OutlinedButton(onClick = resend, modifier = Modifier.fillMaxWidth()) {
                        Text("Отправить тренировку через Telegram")
                    }
                }
                session.exercises.forEach { exercise ->
                    val volume = exercise.workingVolumeKg()
                    val groups = targetMuscleGroupsForExercises(listOf(exercise.name)).joinToString(" · ") { it.compactLabel }
                    Column(
                        Modifier.fillMaxWidth().clickable { openExercise(exercise.name) }.padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(exercise.name, color = LocalPalette.current.text, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(groups.ifBlank { null }, if (volume > 0) formatWeight(volume, unit) else null)
                                .joinToString(" · ").ifBlank { "Без учтённого веса" },
                            color = LocalPalette.current.muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

private fun workoutDurationMinutes(session: TrainingSession): Long? = if (session.comment.contains("время и длительность неизвестны")) {
    null
} else {
    session.endedAt?.let { (it - session.startedAt).coerceAtLeast(0) / 60000L }
}

private fun russianCount(count: Int, one: String, few: String, many: String): String {
    val remainder100 = count % 100
    val form = when {
        remainder100 in 11..14 -> many
        count % 10 == 1 -> one
        count % 10 in 2..4 -> few
        else -> many
    }
    return "$count $form"
}

internal fun date(epoch: Long): String = SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("ru")).format(Date(epoch))
private fun kg(value: Double): String = if (value % 1.0 ==
    0.0
) {
    value.toLong().toString()
} else {
    String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
}
private fun WeightUnit.label() = if (this == WeightUnit.KG) "кг" else "lb"
private fun displayWeight(storedKg: String, unit: WeightUnit): String {
    val value = storedKg.replace(',', '.').toDoubleOrNull() ?: return storedKg
    return kg(fromKilograms(value, unit))
}
private fun formatWeight(storedKg: Double, unit: WeightUnit) = "${kg(fromKilograms(storedKg, unit))} ${unit.label()}"
private fun canonicalWeight(displayValue: String, unit: WeightUnit) = parseWeightToKilograms(displayValue, unit)
