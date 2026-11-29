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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.launch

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
    var testText by remember { mutableStateOf("") }

    var isModelInstalled by remember { mutableStateOf(onDeviceSttManager.isModelInstalled()) }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceBackground),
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

                DuskIconKey(
                    iconRes = CadenceIcons.Lock,
                    contentDescription = "Security and privacy",
                    reduceMotion = reduceMotion,
                    onClick = { showSecurityDialog = true }
                )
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
                    subtitle = if (isModelInstalled) {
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
            // 5. THEME: System / Light / Dark Dusk Segmented Pill
            // =====================================================================
            SectionLabel("Theme")

            DuskSegmentedRow(
                options = ThemeOption.entries,
                selected = ThemeOption.fromPref(themeMode),
                label = { it.label },
                groupLabel = "Theme",
                onSelect = { option -> onSelectThemeMode(option.prefValue) }
            )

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
            // 7. FOOTER: Privacy Policy Link (48dp Target)
            // =====================================================================
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/sidgonna/cadence/blob/main/PRIVACY.md"))
                                )
                            }
                        )
                        .semantics {
                            contentDescription = "Privacy policy, opens in browser"
                        }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Privacy policy",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accent
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_open_in_new),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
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
                    onModelInstalledChanged = { installed ->
                        isModelInstalled = installed
                    },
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
            dialogWindow.setDimAmount(0.40f)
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
// DIALOGS: Masked Keys + FLAG_SECURE + 48dp Targets + Zero Nested Cards
// =============================================================================

@Composable
private fun SecurityDialog(onDismiss: () -> Unit) {
    val colors = LocalCadenceColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, colors.borderSubtle, RoundedCornerShape(28.dp)),
        title = {
            EnableDialogBlur()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(CadenceIcons.Lock),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Cadence security",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Keys and voice stay protected",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "API keys stay in Android Keystore (AES-256-GCM).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "Mic audio is wiped from RAM right after transcription.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "Password and PIN fields always stay on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "No analytics or middlemen—direct TLS to your chosen engine.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Got it",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accent
                )
            }
        },
        containerColor = colors.surfaceContainerLow,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
private fun ApiKeyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    isKeyVisible: Boolean,
    onToggleVisibility: () -> Unit,
    onPaste: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = colors.textMuted) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false),
        trailingIcon = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(
                            role = Role.Button,
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = clipboard?.primaryClip
                                if (clip != null && clip.itemCount > 0) {
                                    val pasteText = clip.getItemAt(0).text?.toString()?.trim().orEmpty()
                                    if (pasteText.isNotBlank()) {
                                        onPaste(pasteText)
                                    }
                                }
                            }
                        )
                        .semantics {
                            contentDescription = "Paste API key from clipboard"
                        }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Paste",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    }
                }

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
                            if (isKeyVisible) R.drawable.ic_visibility else R.drawable.ic_visibility_off
                        ),
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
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
            unfocusedContainerColor = colors.surfaceContainer,
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.textSecondary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ExternalKeyLink(
    label: String,
    url: String
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            )
            .semantics {
                contentDescription = "$label, opens in browser"
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.accent
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            painter = painterResource(R.drawable.ic_open_in_new),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(15.dp)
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
    val colors = LocalCadenceColors.current
    var tempKey by remember { mutableStateOf(initialApiKey) }
    val modelOptions = remember {
        listOf(
            PreferencesManager.MODEL_TRANSCRIBE_3_5 to "Transcribe",
            PreferencesManager.MODEL_FLASH_3_5 to "Flash"
        )
    }
    var tempModel by remember {
        mutableStateOf(
            if (initialModelName == PreferencesManager.MODEL_FLASH_3_5) {
                PreferencesManager.MODEL_FLASH_3_5
            } else {
                PreferencesManager.MODEL_TRANSCRIBE_3_5
            }
        )
    }
    var isKeyVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, colors.borderSubtle, RoundedCornerShape(28.dp)),
        title = {
            EnableDialogBlur()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(CadenceIcons.Gemini),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Google Gemini",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "API key and model",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Model",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )

                DuskSegmentedRow(
                    options = modelOptions,
                    selected = modelOptions.first { it.first == tempModel },
                    label = { it.second },
                    groupLabel = "Gemini model",
                    onSelect = { tempModel = it.first }
                )

                Spacer(modifier = Modifier.height(16.dp))

                ApiKeyField(
                    value = tempKey,
                    onValueChange = { tempKey = it },
                    label = "Gemini API key",
                    placeholder = "Paste Gemini API key",
                    isKeyVisible = isKeyVisible,
                    onToggleVisibility = { isKeyVisible = !isKeyVisible },
                    onPaste = { tempKey = it }
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "When active, each recording is sent directly to Google (Gemini API) using your key. Password fields never leave the phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                ExternalKeyLink(
                    label = "Get a key at Google AI Studio",
                    url = "https://aistudio.google.com/app/apikey"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(tempKey, tempModel)
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save", style = MaterialTheme.typography.titleMedium, color = colors.accent)
            }
        },
        containerColor = colors.surfaceContainerLow,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
private fun GroqConfigDialog(
    initialApiKey: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = LocalCadenceColors.current
    var tempKey by remember { mutableStateOf(initialApiKey) }
    var isKeyVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, colors.borderSubtle, RoundedCornerShape(28.dp)),
        title = {
            EnableDialogBlur()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(CadenceIcons.Groq),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Groq Cloud",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Whisper Turbo API key",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ApiKeyField(
                    value = tempKey,
                    onValueChange = { tempKey = it },
                    label = "Groq API key",
                    placeholder = "Paste Groq API key",
                    isKeyVisible = isKeyVisible,
                    onToggleVisibility = { isKeyVisible = !isKeyVisible },
                    onPaste = { tempKey = it }
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "When active, each recording is sent directly to Groq using your key. Password fields never leave the phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                ExternalKeyLink(
                    label = "Get a key at Groq Console",
                    url = "https://console.groq.com/keys"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(tempKey)
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save", style = MaterialTheme.typography.titleMedium, color = colors.accent)
            }
        },
        containerColor = colors.surfaceContainerLow,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
private fun OnDeviceConfigDialog(
    manager: OnDeviceSttManager,
    isInstalled: Boolean,
    onModelInstalledChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalCadenceColors.current
    val coroutineScope = rememberCoroutineScope()
    var currentInstalled by remember { mutableStateOf(isInstalled) }
    var modelState by remember {
        mutableStateOf<OnDeviceSttManager.ModelState>(
            if (isInstalled) OnDeviceSttManager.ModelState.Ready else OnDeviceSttManager.ModelState.NotInstalled
        )
    }
    val isBusy = modelState is OnDeviceSttManager.ModelState.Downloading ||
        modelState is OnDeviceSttManager.ModelState.Extracting

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        modifier = Modifier.border(1.dp, colors.borderSubtle, RoundedCornerShape(28.dp)),
        title = {
            EnableDialogBlur()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(CadenceIcons.Local),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "On-device speech",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Vosk engine · Offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Transcribes speech offline on your phone without sending audio over the internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = colors.outlineSubtle, thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offline English model",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = when {
                                currentInstalled -> "Installed (~40 MB)"
                                modelState is OnDeviceSttManager.ModelState.Extracting -> "Verifying and unpacking…"
                                modelState is OnDeviceSttManager.ModelState.Downloading -> "Downloading…"
                                else -> "Not downloaded (~40 MB)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (currentInstalled) colors.accent else colors.textSecondary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }

                    if (currentInstalled) {
                        IconButton(
                            onClick = {
                                manager.deleteModel()
                                currentInstalled = false
                                onModelInstalledChanged(false)
                                modelState = OnDeviceSttManager.ModelState.NotInstalled
                            },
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
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(colors.selectedPillBackground)
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        coroutineScope.launch {
                                            manager.downloadAndInstallModel { state ->
                                                modelState = state
                                                if (state is OnDeviceSttManager.ModelState.Ready) {
                                                    currentInstalled = true
                                                    onModelInstalledChanged(true)
                                                }
                                            }
                                        }
                                    }
                                )
                                .semantics {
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
                                modifier = Modifier.size(16.dp)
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
                                "%d%% (%.1f / %.1f MB)",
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

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(CadenceIcons.Lock),
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Audio stays on this phone.",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                        color = colors.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close", style = MaterialTheme.typography.titleMedium, color = colors.accent)
            }
        },
        containerColor = colors.surfaceContainerLow,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(28.dp)
    )
}
