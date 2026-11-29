package app.cadence.voice.ui.settings

import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.cadence.voice.R
import app.cadence.voice.data.PreferencesManager
import app.cadence.voice.data.TranscriptionMode
import app.cadence.voice.engine.OnDeviceSttManager
import app.cadence.voice.ui.keyboard.rememberReduceMotion
import app.cadence.voice.ui.theme.CadenceIcons
import app.cadence.voice.ui.theme.CadenceOnAccent
import app.cadence.voice.ui.theme.CadenceTheme
import app.cadence.voice.ui.theme.LocalCadenceColors
import java.util.Locale

enum class ProviderConfigType {
    NONE, GEMINI, GROQ, ON_DEVICE
}

private enum class ThemeOption(val prefValue: Int, val label: String) {
    SYSTEM(PreferencesManager.THEME_SYSTEM, "System"),
    LIGHT(PreferencesManager.THEME_LIGHT, "Light"),
    DARK(PreferencesManager.THEME_DARK, "Dark");

    companion object {
        fun fromPref(value: Int): ThemeOption = entries.firstOrNull { it.prefValue == value } ?: SYSTEM
    }
}

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PreferencesManager
    private lateinit var onDeviceSttManager: OnDeviceSttManager

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        prefs = PreferencesManager(this)
        onDeviceSttManager = OnDeviceSttManager(this)

        setContent {
            var currentThemeMode by remember { mutableIntStateOf(prefs.themeMode) }
            val systemInDark = isSystemInDarkTheme()
            val isDark = when (currentThemeMode) {
                PreferencesManager.THEME_DARK -> true
                PreferencesManager.THEME_LIGHT -> false
                else -> systemInDark
            }

            CadenceTheme(isDark = isDark) {
                SyncSystemBars(isDark = isDark)
                SettingsScreen(
                    prefs = prefs,
                    onDeviceSttManager = onDeviceSttManager,
                    themeMode = currentThemeMode,
                    onSelectThemeMode = { nextMode ->
                        prefs.themeMode = nextMode
                        currentThemeMode = nextMode
                    },
                    onOpenKeyboardSettings = {
                        startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    },
                    onOpenKeyboardPicker = {
                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showInputMethodPicker()
                    }
                )
            }
        }
    }
}

@Composable
private fun SyncSystemBars(isDark: Boolean) {
    val view = LocalView.current
    val surfaceArgb = LocalCadenceColors.current.surfaceBackground.toArgb()
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = surfaceArgb
            @Suppress("DEPRECATION")
            window.navigationBarColor = surfaceArgb
            window.decorView.setBackgroundColor(surfaceArgb)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }
}

@Composable
fun SettingsScreen(
    prefs: PreferencesManager,
    onDeviceSttManager: OnDeviceSttManager,
    themeMode: Int,
    onSelectThemeMode: (Int) -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onOpenKeyboardPicker: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current
    val reduceMotion = rememberReduceMotion()

    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var groqApiKey by remember { mutableStateOf(prefs.groqApiKey) }
    var modelName by remember { mutableStateOf(prefs.modelName) }
    var selectedMode by remember { mutableStateOf(prefs.mode) }
    var targetLanguage by remember { mutableStateOf(prefs.targetLanguage) }
    var isSetupDetailsExpanded by remember { mutableStateOf(false) }
    var activeConfigDialog by remember { mutableStateOf(ProviderConfigType.NONE) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var showThemeMenu by remember { mutableStateOf(false) }
    var testText by remember { mutableStateOf("") }

    var isModelInstalled by remember { mutableStateOf(onDeviceSttManager.isModelInstalled()) }
    val downloadState by onDeviceSttManager.downloadState.collectAsState()
    LaunchedEffect(downloadState) {
        isModelInstalled = onDeviceSttManager.isModelInstalled()
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasMicPermission = isGranted
    }

    var isKeyboardEnabled by remember { mutableStateOf(isKeyboardServiceEnabled(context)) }
    var isKeyboardSelected by remember { mutableStateOf(isKeyboardCurrentlySelected(context)) }

    DisposableEffect(Unit) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                isKeyboardEnabled = isKeyboardServiceEnabled(context)
                isKeyboardSelected = isKeyboardCurrentlySelected(context)
            }
        }
        val uri = Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD)
        context.contentResolver.registerContentObserver(uri, false, observer)
        onDispose {
            context.contentResolver.unregisterContentObserver(observer)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isKeyboardEnabled = isKeyboardServiceEnabled(context)
                isKeyboardSelected = isKeyboardCurrentlySelected(context)
                isModelInstalled = onDeviceSttManager.isModelInstalled()
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val allSetupComplete = isKeyboardEnabled && isKeyboardSelected && hasMicPermission

    // Blur the page behind any sheet so attention stays on the keys being set up.
    // RenderEffect blur works on Android 12+; older phones keep the plain dim.
    val sheetOpen = showSecurityDialog || activeConfigDialog != ProviderConfigType.NONE
    val backdropBlur by animateDpAsState(
        targetValue = if (sheetOpen) 20.dp else 0.dp,
        animationSpec = tween(if (reduceMotion) 0 else 220),
        label = "BackdropBlur"
    )
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceBackground)
            .then(if (backdropBlur > 0.dp) Modifier.blur(backdropBlur) else Modifier),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            // =====================================================================
            // 1. HEADER: Cadence Mark + Security Key
            // =====================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) { heading() }
                ) {
                    Icon(
                        painter = painterResource(CadenceIcons.Mark),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Cadence",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        DuskIconKey(
                            iconRes = R.drawable.ic_contrast,
                            contentDescription = "Theme: ${ThemeOption.fromPref(themeMode).label}",
                            reduceMotion = reduceMotion,
                            onClick = { showThemeMenu = true }
                        )
                        ThemeMenu(
                            expanded = showThemeMenu,
                            selected = ThemeOption.fromPref(themeMode),
                            onSelect = { option ->
                                onSelectThemeMode(option.prefValue)
                                showThemeMenu = false
                            },
                            onDismiss = { showThemeMenu = false }
                        )
                    }
                    DuskIconKey(
                        iconRes = CadenceIcons.Lock,
                        contentDescription = "Security and privacy",
                        reduceMotion = reduceMotion,
                        onClick = { showSecurityDialog = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // =====================================================================
            // 2. GETTING STARTED: Dusk Gradient Primary Action + Remaining Steps
            // =====================================================================
            SectionLabel("Getting started")

            if (!allSetupComplete) {
                val allSteps = listOf(
                    SetupStepItem(
                        stepNumber = 1,
                        primaryTitle = "Enable Cadence keyboard",
                        rowTitle = "Enable keyboard",
                        isDone = isKeyboardEnabled,
                        iconRes = R.drawable.ic_settings,
                        onClick = onOpenKeyboardSettings
                    ),
                    SetupStepItem(
                        stepNumber = 2,
                        primaryTitle = "Select active keyboard",
                        rowTitle = "Select active keyboard",
                        isDone = isKeyboardSelected,
                        iconRes = R.drawable.ic_keyboard,
                        onClick = onOpenKeyboardPicker
                    ),
                    SetupStepItem(
                        stepNumber = 3,
                        primaryTitle = "Allow microphone access",
                        rowTitle = "Microphone access",
                        isDone = hasMicPermission,
                        iconRes = R.drawable.ic_mic,
                        onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                )
                val primaryStep = allSteps.first { !it.isDone }
                val otherSteps = allSteps.filter { it.stepNumber != primaryStep.stepNumber }

                DuskPrimaryActionPill(
                    title = primaryStep.primaryTitle,
                    stepText = "Step ${primaryStep.stepNumber} of 3",
                    iconRes = primaryStep.iconRes,
                    reduceMotion = reduceMotion,
                    onClick = primaryStep.onClick
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surfaceContainerLow)
                ) {
                    otherSteps.forEachIndexed { index, step ->
                        if (index > 0) SectionHairline()
                        SetupRow(
                            title = step.rowTitle,
                            isDone = step.isDone,
                            iconRes = step.iconRes,
                            onClick = step.onClick
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = if (isSetupDetailsExpanded) "Collapse setup steps" else "Expand setup steps",
                                onClick = { isSetupDetailsExpanded = !isSetupDetailsExpanded }
                            )
                            .semantics(mergeDescendants = true) {
                                stateDescription = if (isSetupDetailsExpanded) "Expanded" else "Collapsed"
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check_circle),
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Ready to dictate",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Keyboard enabled and active",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                                    color = colors.textSecondary
                                )
                            }
                        }

                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_drop_down),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = if (isSetupDetailsExpanded) 180f else 0f }
                        )
                    }

                    AnimatedVisibility(
                        visible = isSetupDetailsExpanded,
                        enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn(tween(150)) + expandVertically(tween(180)),
                        exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut(tween(120)) + shrinkVertically(tween(150))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SectionHairline(startIndent = 16)
                            SetupRow(
                                title = "Enable keyboard",
                                isDone = isKeyboardEnabled,
                                iconRes = R.drawable.ic_settings,
                                onClick = onOpenKeyboardSettings
                            )
                            SectionHairline()
                            SetupRow(
                                title = "Select active keyboard",
                                isDone = isKeyboardSelected,
                                iconRes = R.drawable.ic_keyboard,
                                onClick = onOpenKeyboardPicker
                            )
                            SectionHairline()
                            SetupRow(
                                title = "Microphone access",
                                isDone = hasMicPermission,
                                iconRes = R.drawable.ic_mic,
                                onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // =====================================================================
            // 3. SPEECH ENGINES: Single Quiet Tonal List (No Nested Cards/Badges)
            // =====================================================================
            SectionLabel("Speech engines")

            val isGeminiActive = !modelName.contains("whisper", true) &&
                !modelName.contains("groq", true) &&
                !modelName.contains("on-device", true) &&
                !modelName.contains("local", true)
            val isGroqActive = modelName.contains("whisper", true) || modelName.contains("groq", true)
            val isOnDeviceActive = modelName.contains("on-device", true) || modelName.contains("local", true)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surfaceContainerLow)
            ) {
                EngineListRow(
                    title = "Google Gemini",
                    subtitle = if (!prefs.isConfigured) {
                        "Add API key"
                    } else if (isGeminiActive) {
                        if (modelName == PreferencesManager.MODEL_FLASH_3_5) "Flash · Cloud"
                        else "Transcribe · Cloud"
                    } else {
                        "Ready"
                    },
                    iconRes = CadenceIcons.Gemini,
                    isSelected = isGeminiActive,
                    onSelect = {
                        val preferred = prefs.preferredGeminiModel
                        modelName = preferred
                        prefs.modelName = preferred
                        if (!prefs.isConfigured) {
                            activeConfigDialog = ProviderConfigType.GEMINI
                        }
                    },
                    onConfigure = { activeConfigDialog = ProviderConfigType.GEMINI }
                )

                SectionHairline()

                EngineListRow(
                    title = "Groq Cloud",
                    subtitle = if (prefs.isGroqConfigured) {
                        if (isGroqActive) "Whisper Turbo · Cloud" else "Ready"
                    } else {
                        "Add API key"
                    },
                    iconRes = CadenceIcons.Groq,
                    isSelected = isGroqActive,
                    onSelect = {
                        modelName = PreferencesManager.MODEL_GROQ_WHISPER_TURBO
                        prefs.modelName = PreferencesManager.MODEL_GROQ_WHISPER_TURBO
                        if (!prefs.isGroqConfigured) {
                            activeConfigDialog = ProviderConfigType.GROQ
                        }
                    },
                    onConfigure = { activeConfigDialog = ProviderConfigType.GROQ }
                )

                SectionHairline()

                EngineListRow(
                    title = "On-device speech",
                    subtitle = if (downloadState is OnDeviceSttManager.ModelState.Downloading) {
                        val p = (downloadState as OnDeviceSttManager.ModelState.Downloading).progressPercent
                        if (p > 0) "Downloading $p%" else "Downloading…"
                    } else if (downloadState is OnDeviceSttManager.ModelState.Extracting) {
                        "Installing…"
                    } else if (isModelInstalled) {
                        if (isOnDeviceActive) "Vosk · On phone" else "Ready"
                    } else {
                        "Download model"
                    },
                    iconRes = CadenceIcons.Local,
                    isSelected = isOnDeviceActive,
                    onSelect = {
                        modelName = PreferencesManager.MODEL_ON_DEVICE
                        prefs.modelName = PreferencesManager.MODEL_ON_DEVICE
                        if (!isModelInstalled) {
                            activeConfigDialog = ProviderConfigType.ON_DEVICE
                        }
                    },
                    onConfigure = { activeConfigDialog = ProviderConfigType.ON_DEVICE }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // =====================================================================
            // 4. VOICE MODE: Flat Dusk Segmented Pill (Matches VoiceKeyboardScreen)
            // =====================================================================
            SectionLabel("Voice mode")

            DuskSegmentedRow(
                options = TranscriptionMode.entries,
                selected = selectedMode,
                label = { it.title },
                groupLabel = "Voice mode",
                onSelect = { mode ->
                    selectedMode = mode
                    prefs.mode = mode
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = when (selectedMode) {
                    TranscriptionMode.SMART -> "Formats punctuation and clears verbal fillers automatically."
                    TranscriptionMode.VERBATIM -> "Transcribes speech raw and exact, word-for-word as spoken."
                    TranscriptionMode.TRANSLATE -> "Translates dictated speech directly into your target language."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            AnimatedVisibility(
                visible = selectedMode == TranscriptionMode.TRANSLATE,
                enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn(tween(150)) + expandVertically(tween(180)),
                exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut(tween(120)) + shrinkVertically(tween(150))
            ) {
                OutlinedTextField(
                    value = targetLanguage,
                    onValueChange = {
                        targetLanguage = it
                        prefs.targetLanguage = it
                    },
                    label = { Text("Target language") },
                    placeholder = { Text("Spanish, French, German, Hindi", color = colors.textMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.accent,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedContainerColor = colors.surfaceContainerLow,
                        unfocusedContainerColor = colors.surfaceContainerLow,
                        focusedLabelColor = colors.accent,
                        unfocusedLabelColor = colors.textSecondary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // =====================================================================
            // 6. DICTATION TEST PAD: Single Surface, Dusk Rim When Ready/Focused
            // =====================================================================
            SectionLabel("Dictation test")

            DictationTestField(
                value = testText,
                onValueChange = { testText = it },
                onClear = { testText = "" },
                showDuskRimAtRest = allSetupComplete
            )

            Spacer(modifier = Modifier.height(14.dp))

            // =====================================================================
            // 6. APP INFO: version on the left, privacy policy on the right
            // =====================================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (versionName.isNotEmpty()) "Cadence $versionName" else "Cadence",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                    color = colors.textMuted
                )
                ExternalKeyLink(
                    label = "Privacy policy",
                    url = "https://github.com/sidgonna/cadence/blob/main/PRIVACY.md",
                    fill = false
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showSecurityDialog) {
        SecurityDialog(onDismiss = { showSecurityDialog = false })
    }

    if (activeConfigDialog != ProviderConfigType.NONE) {
        when (activeConfigDialog) {
            ProviderConfigType.GEMINI -> {
                GeminiConfigDialog(
                    initialApiKey = apiKey,
                    initialModelName = prefs.preferredGeminiModel,
                    onDismiss = { activeConfigDialog = ProviderConfigType.NONE },
                    onSave = { newKey, newModel ->
                        apiKey = newKey
                        prefs.apiKey = newKey
                        modelName = newModel
                        prefs.modelName = newModel
                    }
                )
            }
            ProviderConfigType.GROQ -> {
                GroqConfigDialog(
                    initialApiKey = groqApiKey,
                    onDismiss = { activeConfigDialog = ProviderConfigType.NONE },
                    onSave = { newKey ->
                        groqApiKey = newKey
                        prefs.groqApiKey = newKey
                        modelName = PreferencesManager.MODEL_GROQ_WHISPER_TURBO
                        prefs.modelName = PreferencesManager.MODEL_GROQ_WHISPER_TURBO
                    }
                )
            }
            ProviderConfigType.ON_DEVICE -> {
                OnDeviceConfigDialog(
                    manager = onDeviceSttManager,
                    isInstalled = isModelInstalled,
                    onDismiss = { activeConfigDialog = ProviderConfigType.NONE }
                )
            }
            ProviderConfigType.NONE -> Unit
        }
    }
}

private data class SetupStepItem(
    val stepNumber: Int,
    val primaryTitle: String,
    val rowTitle: String,
    val isDone: Boolean,
    val iconRes: Int,
    val onClick: () -> Unit
)

@Composable
private fun DuskPrimaryActionPill(
    title: String,
    stepText: String,
    iconRes: Int,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalCadenceColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "PrimaryPillPress"
    )
    val gradientStops = colors.gradient

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .drawWithCache {
                val baseBrush = Brush.horizontalGradient(
                    0.0f to gradientStops[0],
                    0.68f to gradientStops[1],
                    1.0f to gradientStops[0]
                )
                val topSheen = Brush.radialGradient(
                    colors = listOf(gradientStops[2].copy(alpha = 0.22f), gradientStops[1].copy(alpha = 0f)),
                    center = Offset(size.width * 0.55f, 0f),
                    radius = size.height * 1.4f
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    drawRect(brush = topSheen)
                }
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                contentDescription = "$title, $stepText"
            }
            .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = CadenceOnAccent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = CadenceOnAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(gradientStops[0].copy(alpha = 0.72f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = CadenceOnAccent
            )
        }
    }
}

@Composable
private fun DuskIconKey(
    iconRes: Int,
    contentDescription: String,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalCadenceColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "IconKeyPress"
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (pressed) colors.surfaceContainerHighest else colors.surfaceContainerHigh)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun <T> DuskSegmentedRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    groupLabel: String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCadenceColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .selectableGroup()
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val itemLabel = label(option)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) }
                    )
                    .semantics {
                        contentDescription = "$groupLabel: $itemLabel"
                    }
                    .padding(4.dp)
                    .clip(CircleShape)
                    .then(if (isSelected) Modifier.background(colors.selectedPillBackground) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = itemLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) colors.selectedPillText else colors.unselectedPillText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DictationTestField(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    showDuskRimAtRest: Boolean
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val useGradientRim = showDuskRimAtRest || isFocused
    val gradientStops = colors.gradient
    val borderSubtle = colors.borderSubtle
    val fill = colors.surfaceContainerLow

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        interactionSource = interactionSource,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
        cursorBrush = SolidColor(colors.accent),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(22.dp))
            .drawWithCache {
                val radius = 22.dp.toPx()
                val rimStrokeWidth = (if (useGradientRim) 1.5.dp else 1.dp).toPx()
                val inset = rimStrokeWidth / 2f
                val rimBrush = Brush.sweepGradient(
                    gradientStops + gradientStops.first(),
                    center = Offset(size.width / 2f, size.height / 2f)
                )
                val stroke = Stroke(width = rimStrokeWidth)
                val corner = CornerRadius(radius - inset, radius - inset)
                onDrawBehind {
                    drawRoundRect(
                        color = fill,
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    if (useGradientRim) {
                        drawRoundRect(
                            brush = rimBrush,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - rimStrokeWidth, size.height - rimStrokeWidth),
                            cornerRadius = corner,
                            style = stroke,
                            alpha = if (isFocused) 1f else 0.85f
                        )
                    } else {
                        drawRoundRect(
                            color = borderSubtle,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - rimStrokeWidth, size.height - rimStrokeWidth),
                            cornerRadius = corner,
                            style = stroke
                        )
                    }
                }
            }
            .semantics {
                contentDescription = "Dictation test field"
            },
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = if (value.isNotEmpty()) 6.dp else 16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 2.dp)
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = "Tap here and speak with Cadence…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = "Clear dictation test text"
                            }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun SectionHairline(startIndent: Int = 50) {
    val colors = LocalCadenceColors.current
    HorizontalDivider(
        color = colors.outlineSubtle,
        thickness = 1.dp,
        modifier = Modifier.padding(start = startIndent.dp, end = 16.dp)
    )
}

@Composable
fun EnableDialogBlur() {
    val view = LocalView.current
    SideEffect {
        var parent: android.view.ViewParent? = view.parent
        var dialogWindow: android.view.Window? = null
        while (parent != null) {
            if (parent is DialogWindowProvider) {
                dialogWindow = parent.window
                break
            }
            parent = parent.parent
        }
        if (dialogWindow != null) {
            // The page behind is blurred in Compose, so a light dim is enough.
            dialogWindow.setDimAmount(0.28f)
            dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
    }
}

@Composable
fun SectionLabel(title: String) {
    val colors = LocalCadenceColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = colors.textSecondary,
        modifier = Modifier
            .padding(start = 4.dp, bottom = 8.dp)
            .semantics { heading() }
    )
}

@Composable
fun SetupRow(
    title: String,
    isDone: Boolean,
    iconRes: Int,
    onClick: () -> Unit
) {
    val colors = LocalCadenceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                stateDescription = if (isDone) "Completed" else "Not set up"
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (isDone) colors.accent else colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary
            )
        }

        if (isDone) {
            Icon(
                painter = painterResource(CadenceIcons.Check),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun EngineListRow(
    title: String,
    subtitle: String,
    iconRes: Int,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onConfigure: () -> Unit
) {
    val colors = LocalCadenceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 60.dp)
                .selectable(
                    selected = isSelected,
                    role = Role.RadioButton,
                    onClick = onSelect
                )
                .semantics {
                    stateDescription = if (isSelected) "Active, $subtitle" else subtitle
                }
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (isSelected) colors.accent else colors.textSecondary,
                modifier = Modifier.size(22.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = colors.textPrimary
                    )
                    if (isSelected) {
                        Icon(
                            painter = painterResource(CadenceIcons.Check),
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) colors.accent else colors.textSecondary
                )
            }
        }

        IconButton(
            onClick = onConfigure,
            modifier = Modifier
                .size(48.dp)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = "Configure $title"
                }
        ) {
            Icon(
                painter = painterResource(CadenceIcons.Settings),
                contentDescription = null,
                tint = if (isSelected) colors.accent else colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun isKeyboardServiceEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    val packageName = context.packageName
    return imm.enabledInputMethodList.any { it.packageName == packageName }
}

private fun isKeyboardCurrentlySelected(context: Context): Boolean {
    val currentIme = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.DEFAULT_INPUT_METHOD
    ) ?: ""
    return currentIme.contains(context.packageName)
}

// =============================================================================
// THEME MENU: System / Light / Dark from the header (Settings window only; the
// IME never opens popups)
// =============================================================================

@Composable
private fun ThemeMenu(
    expanded: Boolean,
    selected: ThemeOption,
    onSelect: (ThemeOption) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalCadenceColors.current
    MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(20.dp))) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            offset = DpOffset(0.dp, 8.dp),
            modifier = Modifier
                .widthIn(min = 168.dp)
                .background(colors.surfaceContainerHigh)
        ) {
            ThemeOption.entries.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = colors.textPrimary
                        )
                    },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(
                                painter = painterResource(CadenceIcons.Check),
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    onClick = { onSelect(option) },
                    contentPadding = MenuDefaults.DropdownMenuItemContentPadding,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.RadioButton
                            this.selected = isSelected
                            contentDescription = "Theme: ${option.label}"
                        }
                )
            }
        }
    }
}

// =============================================================================
// SHEETS: one shell for every dialog. Icon + title, one short line, content,
// actions. Everything starts on the same left edge. Masked keys + FLAG_SECURE.
// =============================================================================

@Composable
private fun CadenceSheet(
    iconRes: Int?,
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    dismissible: Boolean = true,
    showCancel: Boolean = false,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val colors = LocalCadenceColors.current
    // Own layout instead of AlertDialog: AlertDialog adds fixed 24dp gaps around the
    // buttons, which made short sheets look tall. Here: 24 top/sides, 12 bottom.
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
            usePlatformDefaultWidth = false
        )
    ) {
        EnableDialogBlur()
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surfaceContainerLow)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(28.dp))
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { heading() }
            ) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            content()
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(x = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (secondaryLabel != null) {
                    TextButton(onClick = onSecondary, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(secondaryLabel, style = MaterialTheme.typography.titleMedium, color = colors.textSecondary)
                    }
                }
                if (showCancel) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancel", style = MaterialTheme.typography.titleMedium, color = colors.textSecondary)
                    }
                }
                TextButton(
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(confirmLabel, style = MaterialTheme.typography.titleMedium, color = colors.accent)
                }
            }
        }
    }
}

/** One aligned fact: 20dp icon in a fixed column, text beside it. */
@Composable
private fun SheetPoint(iconRes: Int, text: String) {
    val colors = LocalCadenceColors.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SheetNote(text: String) {
    val colors = LocalCadenceColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = colors.textSecondary
    )
}

/** "API key" label with a compact "Get a key" link on the same line. */
@Composable
private fun KeyLabelRow(url: String) {
    val colors = LocalCadenceColors.current
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "API key",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                )
                .semantics(mergeDescendants = true) { contentDescription = "Get a free API key, opens in browser" }
                .padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Get a key", style = MaterialTheme.typography.labelLarge, color = colors.accent)
            Icon(
                painter = painterResource(R.drawable.ic_open_in_new),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SheetLabel(text: String) {
    val colors = LocalCadenceColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = colors.textSecondary,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SecurityDialog(onDismiss: () -> Unit) {
    CadenceSheet(
        iconRes = null,
        title = "Security",
        onDismiss = onDismiss,
        confirmLabel = "Got it",
        onConfirm = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SheetPoint(R.drawable.ic_lock, "API keys are encrypted with Android Keystore.")
            SheetPoint(CadenceIcons.Mic, "Audio is wiped from memory after each take.")
            SheetPoint(CadenceIcons.Local, "Password and PIN fields stay on your phone.")
            SheetPoint(CadenceIcons.Groq, "No analytics. Audio goes straight to the engine you pick.")
        }
    }
}

@Composable
private fun ApiKeyField(
    value: String,
    onValueChange: (String) -> Unit,
    isKeyVisible: Boolean,
    onToggleVisibility: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text("Paste your API key", color = colors.textMuted) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false),
        trailingIcon = {
            if (value.isEmpty()) {
                // Empty: one tap to paste. Filled: show / hide.
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = clipboard?.primaryClip
                        if (clip != null && clip.itemCount > 0) {
                            val pasteText = clip.getItemAt(0).text?.toString()?.trim().orEmpty()
                            if (pasteText.isNotBlank()) onValueChange(pasteText)
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(end = 4.dp)
                        .semantics { contentDescription = "Paste API key from clipboard" }
                ) {
                    Text("Paste", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                }
            } else {
                IconButton(
                    onClick = onToggleVisibility,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = if (isKeyVisible) "Hide API key" else "Show API key"
                        }
                ) {
                    Icon(
                        painter = painterResource(
                            if (isKeyVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                        ),
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            cursorColor = colors.accent,
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.borderSubtle,
            focusedContainerColor = colors.surfaceContainer,
            unfocusedContainerColor = colors.surfaceContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "API key" }
    )
}

/** Text link with an arrow. Start-aligned so it lines up with the text above it. */
@Composable
private fun ExternalKeyLink(
    label: String,
    url: String,
    fill: Boolean = true
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current
    Row(
        modifier = Modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = 48.dp)
            .clickable(
                role = Role.Button,
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            )
            .semantics(mergeDescendants = true) { contentDescription = "$label, opens in browser" }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = colors.accent)
        Icon(
            painter = painterResource(R.drawable.ic_open_in_new),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun GeminiConfigDialog(
    initialApiKey: String,
    initialModelName: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var tempKey by remember { mutableStateOf(initialApiKey) }
    val modelOptions = remember {
        listOf(
            PreferencesManager.MODEL_TRANSCRIBE_3_5 to "Transcribe",
            PreferencesManager.MODEL_FLASH_3_5 to "Flash"
        )
    }
    var tempModel by remember {
        mutableStateOf(
            if (initialModelName == PreferencesManager.MODEL_FLASH_3_5) PreferencesManager.MODEL_FLASH_3_5
            else PreferencesManager.MODEL_TRANSCRIBE_3_5
        )
    }
    var isKeyVisible by remember { mutableStateOf(false) }

    CadenceSheet(
        iconRes = CadenceIcons.Gemini,
        title = "Google Gemini",
        onDismiss = onDismiss,
        confirmLabel = "Save",
        onConfirm = {
            onSave(tempKey.trim(), tempModel)
            onDismiss()
        },
        showCancel = true
    ) {
        SheetLabel("Model")
        DuskSegmentedRow(
            options = modelOptions,
            selected = modelOptions.first { it.first == tempModel },
            label = { it.second },
            groupLabel = "Gemini model",
            onSelect = { tempModel = it.first }
        )
        Spacer(modifier = Modifier.height(8.dp))
        KeyLabelRow(url = "https://aistudio.google.com/app/apikey")
        ApiKeyField(
            value = tempKey,
            onValueChange = { tempKey = it },
            isKeyVisible = isKeyVisible,
            onToggleVisibility = { isKeyVisible = !isKeyVisible }
        )
        Spacer(modifier = Modifier.height(10.dp))
        SheetNote("Audio goes straight to Google with your key.")
    }
}

@Composable
private fun GroqConfigDialog(
    initialApiKey: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var tempKey by remember { mutableStateOf(initialApiKey) }
    var isKeyVisible by remember { mutableStateOf(false) }

    CadenceSheet(
        iconRes = CadenceIcons.Groq,
        title = "Groq Cloud",
        onDismiss = onDismiss,
        confirmLabel = "Save",
        onConfirm = {
            onSave(tempKey.trim())
            onDismiss()
        },
        showCancel = true
    ) {
        KeyLabelRow(url = "https://console.groq.com/keys")
        ApiKeyField(
            value = tempKey,
            onValueChange = { tempKey = it },
            isKeyVisible = isKeyVisible,
            onToggleVisibility = { isKeyVisible = !isKeyVisible }
        )
        Spacer(modifier = Modifier.height(10.dp))
        SheetNote("Uses Whisper Turbo. Audio goes straight to Groq with your key.")
    }
}

@Composable
private fun OnDeviceConfigDialog(
    manager: OnDeviceSttManager,
    isInstalled: Boolean,
    onDismiss: () -> Unit
) {
    val colors = LocalCadenceColors.current
    val observed by manager.downloadState.collectAsState()
    // The download runs at app level; this sheet only shows it. Closing never stops it.
    val modelState: OnDeviceSttManager.ModelState = when {
        observed is OnDeviceSttManager.ModelState.Downloading ||
            observed is OnDeviceSttManager.ModelState.Extracting ||
            observed is OnDeviceSttManager.ModelState.Error -> observed!!
        isInstalled -> OnDeviceSttManager.ModelState.Ready
        else -> OnDeviceSttManager.ModelState.NotInstalled
    }
    val currentInstalled = isInstalled && modelState !is OnDeviceSttManager.ModelState.Downloading &&
        modelState !is OnDeviceSttManager.ModelState.Extracting
    val isBusy = modelState is OnDeviceSttManager.ModelState.Downloading ||
        modelState is OnDeviceSttManager.ModelState.Extracting

    CadenceSheet(
        iconRes = CadenceIcons.Local,
        title = "On-device speech",
        onDismiss = onDismiss,
        confirmLabel = if (isBusy) "Hide" else "Close",
        onConfirm = onDismiss,
        showCancel = false,
        secondaryLabel = if (modelState is OnDeviceSttManager.ModelState.Downloading) "Stop download" else null,
        onSecondary = { manager.cancelDownload() }
    ) {
        SheetNote("Works offline. Audio never leaves your phone.")
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceContainer)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "English model",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary
                )
                Text(
                    text = when {
                        currentInstalled -> "Installed · 40 MB"
                        modelState is OnDeviceSttManager.ModelState.Extracting -> "Checking and unpacking…"
                        modelState is OnDeviceSttManager.ModelState.Downloading -> "Downloading…"
                        else -> "40 MB download"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (currentInstalled) colors.accent else colors.textSecondary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            if (currentInstalled) {
                IconButton(
                    onClick = { manager.deleteModel() },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = "Delete offline model"
                        }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        tint = colors.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else if (!isBusy) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .background(colors.selectedPillBackground)
                        .clickable(
                            role = Role.Button,
                            onClick = { manager.startDownload() }
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Download offline English model"
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cloud_download),
                        contentDescription = null,
                        tint = colors.selectedPillText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (modelState is OnDeviceSttManager.ModelState.Error) "Retry" else "Download",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.selectedPillText
                    )
                }
            }
        }

        when (val state = modelState) {
            is OnDeviceSttManager.ModelState.Downloading -> {
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { if (state.progressPercent > 0) state.progressPercent / 100f else 0.02f },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.surfaceContainerHigh
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "%d%% · %.1f of %.1f MB",
                        state.progressPercent,
                        state.downloadedMb,
                        state.totalMb
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textMuted,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            is OnDeviceSttManager.ModelState.Extracting -> {
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.surfaceContainerHigh
                )
            }
            is OnDeviceSttManager.ModelState.Error -> {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            else -> Unit
        }
    }
}
