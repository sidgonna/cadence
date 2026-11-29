package com.gemini.voicetype.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import android.net.Uri
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.gemini.voicetype.R
import com.gemini.voicetype.data.PreferencesManager
import com.gemini.voicetype.data.TranscriptionMode
import com.gemini.voicetype.engine.OnDeviceSttManager
import com.gemini.voicetype.ui.theme.CadenceIcons
import com.gemini.voicetype.ui.theme.CadenceTheme
import com.gemini.voicetype.ui.theme.LocalCadenceColors
import kotlinx.coroutines.launch

enum class ProviderConfigType {
    NONE, GEMINI, GROQ, ON_DEVICE
}

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PreferencesManager
    private lateinit var onDeviceSttManager: OnDeviceSttManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferencesManager(this)
        onDeviceSttManager = OnDeviceSttManager(this)

        setContent {
            var currentThemeMode by remember { mutableStateOf(prefs.themeMode) }
            val systemInDark = isSystemInDarkTheme()
            val isDark = when (currentThemeMode) {
                PreferencesManager.THEME_DARK -> true
                PreferencesManager.THEME_LIGHT -> false
                else -> systemInDark
            }

            CadenceTheme(isDark = isDark) {
                SettingsScreen(
                    prefs = prefs,
                    onDeviceSttManager = onDeviceSttManager,
                    isDark = isDark,
                    onToggleTheme = {
                        val nextMode = if (isDark) PreferencesManager.THEME_LIGHT else PreferencesManager.THEME_DARK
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
fun SettingsScreen(
    prefs: PreferencesManager,
    onDeviceSttManager: OnDeviceSttManager,
    @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    onToggleTheme: () -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onOpenKeyboardPicker: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current

    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var groqApiKey by remember { mutableStateOf(prefs.groqApiKey) }
    var modelName by remember { mutableStateOf(prefs.modelName) }
    var selectedMode by remember { mutableStateOf(prefs.mode) }
    var targetLanguage by remember { mutableStateOf(prefs.targetLanguage) }
    var isSetupDetailsExpanded by remember { mutableStateOf(false) }
    var activeConfigDialog by remember { mutableStateOf(ProviderConfigType.NONE) }
    var showSecurityDialog by remember { mutableStateOf(false) }

    // On-Device Model state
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

    // Real-time ContentObserver for instant keyboard selection reactivity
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

    // Lifecycle observer for onResume updates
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surfaceBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // =========================================================================
        // 1. HERO HEADER: Brand Title, Theme Switcher & Security Shield
        // =========================================================================
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cadence_mark),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Cadence",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Dynamic Theme Mode Toggle Button (48dp touch bounds)
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerLow)
                            .border(1.dp, colors.cardBorder, CircleShape)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Toggle Light/Dark Theme"
                            }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_theme_toggle),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { showSecurityDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerLow)
                            .border(1.dp, colors.cardBorder, CircleShape)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Security"
                            }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lock),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (showSecurityDialog) {
                AlertDialog(
                    onDismissRequest = { showSecurityDialog = false },
                    title = {
                        EnableDialogBlur()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lock),
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "Cadence Security",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Keys on device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "API keys stay in Android Keystore (AES-256-GCM).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                "Mic audio is wiped from RAM after send.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                "Password fields always stay on this phone.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                "No analytics. Direct TLS to the engine you pick.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showSecurityDialog = false }) {
                            Text("Got it", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    containerColor = colors.surfaceContainerLowest,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.border(1.dp, colors.cardBorder, RoundedCornerShape(28.dp))
                )
            }

            }

            Spacer(modifier = Modifier.height(24.dp))

            // =========================================================================
            // 2. SECTION: SYSTEM STATUS & SETUP
            // =========================================================================
            SectionLabel("Getting started")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(20.dp))
            ) {
                if (allSetupComplete && !isSetupDetailsExpanded) {
                    // Collapsed "Ready to Use" Card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isSetupDetailsExpanded = true }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check_circle),
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "System ready",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Keyboard enabled and active",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_drop_down),
                            contentDescription = "Expand",
                            tint = colors.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    // Full Step-by-Step Checklist
                    if (allSetupComplete) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isSetupDetailsExpanded = false }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Setup Checklist", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.textMuted)
                            Icon(
                                painter = painterResource(R.drawable.ic_keyboard_arrow_up),
                                contentDescription = "Collapse",
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        HorizontalDivider(color = colors.cardBorder, thickness = 1.dp)
                    }

                    SetupRow(
                        title = "Enable Keyboard",
                        isDone = isKeyboardEnabled,
                        iconRes = R.drawable.ic_settings,
                        onClick = onOpenKeyboardSettings
                    )
                    HorizontalDivider(color = colors.cardBorder, thickness = 1.dp)
                    SetupRow(
                        title = "Select as Active Keyboard",
                        isDone = isKeyboardSelected,
                        iconRes = R.drawable.ic_keyboard,
                        onClick = onOpenKeyboardPicker
                    )
                    HorizontalDivider(color = colors.cardBorder, thickness = 1.dp)
                    SetupRow(
                        title = "Microphone Access",
                        isDone = hasMicPermission,
                        iconRes = R.drawable.ic_mic,
                        onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // =========================================================================
            // 3. SECTION: SPEECH ENGINES & PROVIDERS
            // =========================================================================
            SectionLabel("Speech engines")

            val isGeminiActive = !modelName.contains("whisper", true) && !modelName.contains("groq", true) && !modelName.contains("on-device", true) && !modelName.contains("local", true)
            val isGroqActive = modelName.contains("whisper", true) || modelName.contains("groq", true)
            val isOnDeviceActive = modelName.contains("on-device", true) || modelName.contains("local", true)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(20.dp))
            ) {
                // 1. Google Gemini
                EngineListRow(
                    title = "Google Gemini",
                    subtitle = if (!prefs.isConfigured) {
                        "Add API key"
                    } else if (isGeminiActive) {
                        if (modelName == PreferencesManager.MODEL_FLASH_3_5) "Flash • Cloud"
                        else "Transcribe • Cloud"
                    } else {
                        "Ready"
                    },
                    iconRes = CadenceIcons.Gemini,
                    isSelected = isGeminiActive,
                    isReady = prefs.isConfigured,
                    onSelect = {
                        modelName = PreferencesManager.MODEL_TRANSCRIBE_3_5
                        prefs.modelName = PreferencesManager.MODEL_TRANSCRIBE_3_5
                        if (!prefs.isConfigured) {
                            activeConfigDialog = ProviderConfigType.GEMINI
                        }
                    },
                    onConfigure = {
                        activeConfigDialog = ProviderConfigType.GEMINI
                    }
                )

                HorizontalDivider(color = colors.cardBorder, thickness = 1.dp)

                // 2. Groq Cloud
                EngineListRow(
                    title = "Groq Cloud",
                    subtitle = if (prefs.isGroqConfigured) {
                        if (isGroqActive) "Whisper Turbo • Cloud" else "Ready"
                    } else "Add API key",
                    iconRes = CadenceIcons.Groq,
                    isSelected = isGroqActive,
                    isReady = prefs.isGroqConfigured,
                    onSelect = {
                        modelName = PreferencesManager.MODEL_GROQ_WHISPER_TURBO
                        prefs.modelName = PreferencesManager.MODEL_GROQ_WHISPER_TURBO
                        if (!prefs.isGroqConfigured) {
                            activeConfigDialog = ProviderConfigType.GROQ
                        }
                    },
                    onConfigure = {
                        activeConfigDialog = ProviderConfigType.GROQ
                    }
                )

                HorizontalDivider(color = colors.cardBorder, thickness = 1.dp)

                // 3. On-Device Speech
                EngineListRow(
                    title = "On-Device Speech",
                    subtitle = if (isModelInstalled) {
                        if (isOnDeviceActive) "Vosk • On device" else "Ready"
                    } else "Download model",
                    iconRes = CadenceIcons.Local,
                    isSelected = isOnDeviceActive,
                    isReady = isModelInstalled,
                    onSelect = {
                        modelName = PreferencesManager.MODEL_ON_DEVICE
                        prefs.modelName = PreferencesManager.MODEL_ON_DEVICE
                        if (!isModelInstalled) {
                            activeConfigDialog = ProviderConfigType.ON_DEVICE
                        }
                    },
                    onConfigure = {
                        activeConfigDialog = ProviderConfigType.ON_DEVICE
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // =========================================================================
            // 4. SECTION: VOICE MODES
            // =========================================================================
            SectionLabel("Voice mode")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.chipTrackBackground)
                        .border(1.dp, colors.cardBorder, CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TranscriptionMode.values().forEach { mode ->
                        val isSelected = mode == selectedMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (isSelected) colors.selectedPillBackground else Color.Transparent)
                                .clickable {
                                    selectedMode = mode
                                    prefs.mode = mode
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.title,
                                color = if (isSelected) colors.selectedPillText else colors.unselectedPillText,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = when (selectedMode) {
                        TranscriptionMode.SMART -> "Smart: Automatically formats grammar, punctuation, and clears verbal fillers (ums/ahs)."
                        TranscriptionMode.VERBATIM -> "Verbatim: Transcribes speech raw and exact, word-for-word as spoken."
                        TranscriptionMode.TRANSLATE -> "Translate: Transcribes speech directly translated into your target language."
                    },
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    lineHeight = 16.sp
                )

                AnimatedVisibility(
                    visible = selectedMode == TranscriptionMode.TRANSLATE,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        OutlinedTextField(
                            value = targetLanguage,
                            onValueChange = {
                                targetLanguage = it
                                prefs.targetLanguage = it
                            },
                            label = { Text("Target Language", color = colors.textSecondary) },
                            placeholder = { Text("e.g. Spanish, French, German, Hindi", color = colors.textMuted) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary,
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.cardBorder,
                                focusedContainerColor = colors.chipTrackBackground,
                                unfocusedContainerColor = colors.chipTrackBackground
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // =========================================================================
            // 5. SECTION: DICTATION TEST PAD
            // =========================================================================
            SectionLabel("Dictation test")

            var testText by remember { mutableStateOf("") }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(20.dp))
            ) {
                OutlinedTextField(
                    value = testText,
                    onValueChange = { testText = it },
                    placeholder = { Text("Tap here and dictate using Cadence...", color = colors.textMuted, fontSize = 13.5.sp) },
                    trailingIcon = {
                        if (testText.isNotEmpty()) {
                            IconButton(
                                onClick = { testText = "" },
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics(mergeDescendants = true) { contentDescription = "Clear" }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(115.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/sidgonna/cadence/blob/main/PRIVACY.md"))
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Privacy policy", color = colors.accent, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(32.dp))
        }

        // =========================================================================
        // PROVIDER CONFIGURATION SETUP DIALOGS (Zero Exposed Keys on Main Screen)
        // =========================================================================
        if (activeConfigDialog != ProviderConfigType.NONE) {
            when (activeConfigDialog) {
                ProviderConfigType.GEMINI -> {
                    GeminiConfigDialog(
                        initialApiKey = apiKey,
                        initialModelName = modelName,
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
            dialogWindow.setDimAmount(0.32f)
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
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.textSecondary,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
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
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerLowest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (isDone) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
        }

        if (isDone) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "Active",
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
    @Suppress("UNUSED_PARAMETER")
    isReady: Boolean,
    onSelect: () -> Unit,
    onConfigure: () -> Unit
) {
    val colors = LocalCadenceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (isSelected) colors.accent else colors.textSecondary,
                modifier = Modifier.size(24.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = colors.textPrimary
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (colors.isDark) colors.accent.copy(alpha = 0.15f) else colors.selectedPillBackground)
                                .border(1.dp, if (colors.isDark) colors.accent.copy(alpha = 0.35f) else Color.Transparent, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Active",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (colors.isDark) colors.accent else Color.White
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        IconButton(
            onClick = onConfigure,
            modifier = Modifier
                .size(48.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Configure $title"
                }
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = null,
                tint = if (isSelected) (if (colors.isDark) colors.accent else colors.textPrimary) else colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun isKeyboardServiceEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    val enabledImes = imm.enabledInputMethodList
    val packageName = context.packageName
    return enabledImes.any { it.packageName == packageName }
}

private fun isKeyboardCurrentlySelected(context: Context): Boolean {
    val currentIme = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.DEFAULT_INPUT_METHOD
    ) ?: ""
    return currentIme.contains(context.packageName)
}

@Composable
private fun SecurityDetailCard(
    title: String,
    description: String,
    accentColor: Color
) {
    val colors = LocalCadenceColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceContainerLow)
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            fontSize = 11.5.sp,
            color = colors.textSecondary,
            lineHeight = 16.sp
        )
    }
}

// =============================================================================
// PROVIDER SETUP DIALOGS (Zero Plaintext Keys on Main Screen)
// =============================================================================

@Composable
private fun GeminiConfigDialog(
    initialApiKey: String,
    initialModelName: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current
    var tempKey by remember { mutableStateOf(initialApiKey) }
    var tempModel by remember {
        mutableStateOf(
            if (initialModelName == PreferencesManager.MODEL_FLASH_3_5)
                PreferencesManager.MODEL_FLASH_3_5
            else
                PreferencesManager.MODEL_TRANSCRIBE_3_5
        )
    }
    var isKeyVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, colors.cardBorder, RoundedCornerShape(28.dp)),
        title = {
            EnableDialogBlur()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(CadenceIcons.Gemini),
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = "Gemini",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "API key and model",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Model Selection",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.chipTrackBackground)
                        .border(1.dp, colors.cardBorder, CircleShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        PreferencesManager.MODEL_TRANSCRIBE_3_5 to "Transcribe",
                        PreferencesManager.MODEL_FLASH_3_5 to "Flash"
                    ).forEach { (modelId, label) ->
                        val isSelected = tempModel == modelId
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (isSelected) colors.selectedPillBackground else Color.Transparent)
                                .clickable { tempModel = modelId }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                color = if (isSelected) colors.selectedPillText else colors.unselectedPillText,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = tempKey,
                    onValueChange = { tempKey = it },
                    label = { Text("Gemini API Key", color = colors.textSecondary) },
                    placeholder = { Text("Paste Gemini API key", color = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.surfaceContainerHigh)
                                    .border(1.dp, colors.cardBorder, CircleShape)
                                    .clickable {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        val clip = clipboard?.primaryClip
                                        if (clip != null && clip.itemCount > 0) {
                                            val pasteText = clip.getItemAt(0).text?.toString()?.trim().orEmpty()
                                            if (pasteText.isNotBlank()) {
                                                tempKey = pasteText
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Paste", fontSize = 11.sp, color = colors.accent, fontWeight = FontWeight.SemiBold)
                            }
                            IconButton(
                                onClick = { isKeyVisible = !isKeyVisible },
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = if (isKeyVisible) "Hide key" else "Show key"
                                    }
                            ) {
                                Icon(
                                    painter = painterResource(if (isKeyVisible) R.drawable.ic_visibility else R.drawable.ic_visibility_off),
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.cardBorder,
                        focusedContainerColor = colors.chipTrackBackground,
                        unfocusedContainerColor = colors.chipTrackBackground
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "When this engine is on, each recording is sent to Google (Gemini API) to turn it into text, using your own key. Password fields never leave the phone.",
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                TextButton(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey")))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Get a key at Google AI Studio", color = colors.accent, fontSize = 13.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary, fontSize = 14.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(tempKey, tempModel)
                onDismiss()
            }) {
                Text("Save", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        containerColor = colors.surfaceContainerLowest,
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
private fun GroqConfigDialog(
    initialApiKey: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current
    var tempKey by remember { mutableStateOf(initialApiKey) }
    var isKeyVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, colors.cardBorder, RoundedCornerShape(28.dp)),
        title = {
            EnableDialogBlur()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(CadenceIcons.Groq),
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = "Groq",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "API key",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = tempKey,
                    onValueChange = { tempKey = it },
                    label = { Text("Groq Cloud API Key", color = colors.textSecondary) },
                    placeholder = { Text("Paste Groq API key", color = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.surfaceContainerHigh)
                                    .border(1.dp, colors.cardBorder, CircleShape)
                                    .clickable {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        val clip = clipboard?.primaryClip
                                        if (clip != null && clip.itemCount > 0) {
                                            val pasteText = clip.getItemAt(0).text?.toString()?.trim().orEmpty()
                                            if (pasteText.isNotBlank()) {
                                                tempKey = pasteText
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Paste", fontSize = 11.sp, color = colors.accent, fontWeight = FontWeight.SemiBold)
                            }
                            IconButton(
                                onClick = { isKeyVisible = !isKeyVisible },
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = if (isKeyVisible) "Hide key" else "Show key"
                                    }
                            ) {
                                Icon(
                                    painter = painterResource(if (isKeyVisible) R.drawable.ic_visibility else R.drawable.ic_visibility_off),
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.cardBorder,
                        focusedContainerColor = colors.chipTrackBackground,
                        unfocusedContainerColor = colors.chipTrackBackground
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "When this engine is on, each recording is sent to Groq to turn it into text, using your own key. Password fields never leave the phone.",
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                TextButton(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys")))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Get a key at Groq Console", color = colors.accent, fontSize = 13.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary, fontSize = 14.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(tempKey)
                onDismiss()
            }) {
                Text("Save", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        containerColor = colors.surfaceContainerLowest,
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
    var modelState by remember { mutableStateOf<OnDeviceSttManager.ModelState>(OnDeviceSttManager.ModelState.NotInstalled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, colors.cardBorder, RoundedCornerShape(28.dp)),
        title = {
            EnableDialogBlur()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(CadenceIcons.Local),
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = "On-device",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Vosk Kaldi Engine • 100% Offline",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Transcribes voice completely offline on your device without sending any audio over the internet.",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.chipTrackBackground)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offline English Model",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (currentInstalled) "Installed (~40 MB)" else "Not downloaded",
                            fontSize = 12.sp,
                            color = if (currentInstalled) colors.accent else colors.textMuted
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
                                .semantics(mergeDescendants = true) { contentDescription = "Delete model" }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = null,
                                tint = colors.accentCrimson,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.selectedPillBackground)
                                .border(1.dp, colors.cardBorder, CircleShape)
                                .clickable {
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
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_cloud_download),
                                    contentDescription = null,
                                    tint = colors.selectedPillText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download", color = colors.selectedPillText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (modelState is OnDeviceSttManager.ModelState.Downloading) {
                    val dl = modelState as OnDeviceSttManager.ModelState.Downloading
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { if (dl.progressPercent > 0) dl.progressPercent / 100f else 0.5f },
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accent,
                        trackColor = colors.chipTrackBackground
                    )
                    Text(
                        "${dl.progressPercent}% (${String.format("%.1f", dl.downloadedMb)} MB / ${String.format("%.1f", dl.totalMb)} MB)",
                        fontSize = 11.sp,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.chipTrackBackground)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lock),
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Audio stays on this phone.",
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        lineHeight = 14.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        containerColor = colors.surfaceContainerLowest,
        shape = RoundedCornerShape(28.dp)
    )
}
