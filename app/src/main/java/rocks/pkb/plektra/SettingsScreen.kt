package rocks.pkb.plektra

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Tune
import androidx.activity.ComponentActivity
import androidx.compose.animation.*
import androidx.compose.foundation.layout.imePadding
import rocks.pkb.plektra.R
import android.widget.Toast
import rocks.pkb.plektra.BuildConfig
import rocks.pkb.plektra.update.checkForUpdateNotices
import rocks.pkb.plektra.update.showReleaseNotice
import rocks.pkb.plektra.update.shouldUseGithubUpdateChecks
import kotlinx.coroutines.delay

/**
 * Sealed class per rappresentare lo stato della navigazione nelle settings.
 */
enum class SettingsDestination {
    Main,
    KeyboardsDevices,
    TextInput,
    SpeechRecognition,
    Accessibility,
    AutoCorrection,
    Customization,
    NavMode,
    Advanced,
    About,
    CustomInputStyles,
    AppLanguage,
    AppAppearance,
    DeviceSymLayerEditor,
    Modifiers,
    ModifierIndicators
}

/** The destination payload of one SettingsActivity, also used by deep links. */
data class SettingsPage(
    val destination: SettingsDestination,
    val customizationDestination: String? = null,
    val keyboardThemeTarget: String? = null,
    val keyboardThemeTab: String? = null,
    val navModeKeyCode: Int? = null,
    val keyboardsDevicesDestination: KeyboardsDevicesDestination = KeyboardsDevicesDestination.Main
)

internal fun SettingRoute.toSettingsPage() = SettingsPage(
    destination = destination,
    customizationDestination = customizationDestination,
    keyboardThemeTarget = keyboardThemeTarget?.name,
    keyboardThemeTab = keyboardThemeTab?.name,
    keyboardsDevicesDestination = keyboardsDevicesDestination
)

/**
 * App settings screen.
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    initialDestination: String? = null,
    initialCustomizationDestination: String? = null,
    initialKeyboardThemeTarget: String? = null,
    settingLinkRequest: SettingLinkRequest? = null,
    page: SettingsPage? = null,
    onOpenPage: ((SettingsPage) -> Unit)? = null,
    mainScrollState: ScrollState? = null,
    onExit: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity

    val currentEntry = page ?: remember { context.settingsActivity().intent.settingsPage() }
    val currentDestination = currentEntry.destination
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Keep the highlight local to this visit so reopening the category preserves the scroll position.
    var highlightSettingId by remember { mutableStateOf<String?>(null) }
    var linkSerial by remember { mutableStateOf(0L) }
    val request = settingLinkRequest ?: LocalDetailSettingLink.current?.takeIf { it.first == page }?.second
    var linkSheetEntry by remember { mutableStateOf<SettingEntry?>(null) }

    fun open(target: SettingsPage) {
        if (onOpenPage != null) onOpenPage(target) else openSettingsPage(context, target)
    }
    fun navigateTo(destination: SettingsDestination) {
        open(SettingsPage(destination))
    }
    fun navigateBack() { if (onExit != null) onExit() else context.settingsActivity().finish() }
    fun openCustomization(destination: String?, keyboardThemeTarget: String? = null, keyboardThemeTab: String? = null) {
        open(SettingsPage(SettingsDestination.Customization,
            destination, keyboardThemeTarget, keyboardThemeTab))
    }
    fun navigateToNavMode(keyCode: Int?) {
        open(SettingsPage(SettingsDestination.NavMode, navModeKeyCode = keyCode))
    }

    /**
     * Navigates to a settings entry (e.g. from search or a deep link) and asks
     * its row to flash and scroll into view. Never changes any value.
     */
    fun openSettingEntry(entry: SettingEntry) {
        linkSheetEntry = null
        // Release the shared window focus even when the detail pane handles the link.
        if (currentDestination == SettingsDestination.Main || request != null) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        val visibleEntry = SettingLinkRegistry.visibleTarget(context, entry)
        val route = visibleEntry.route
        if (route.symCustomization || route.languageModels || currentEntry != route.toSettingsPage() ||
            !context.settingsPageIntent().matchesSettingChildren(route)
        ) {
            openSettingEntryByLink(context, visibleEntry)
            return
        }
        highlightSettingId = visibleEntry.id
    }

    // Deep link (plektra://setting/<id>) arriving via intent or onNewIntent
    LaunchedEffect(request?.serial) {
        if (request == null || !request.consume()) return@LaunchedEffect
        linkSerial = request.serial
        highlightSettingId = null
        val entry = SettingLinkRegistry.byId(request.id)
        if (entry == null) {
            Toast.makeText(context, R.string.settings_link_unavailable_toast, Toast.LENGTH_SHORT)
                .show()
        } else {
            openSettingEntry(entry)
        }
    }
    LaunchedEffect(highlightSettingId, linkSerial) {
        if (highlightSettingId != null) {
            // Must outlast the blink sequence in settingRow (~1.65 s) so the
            // outline fades out gently after the last blink.
            delay(1800)
            highlightSettingId = null
        }
    }

    // Automatic update check on screen open (only once, respecting dismissed releases)
    if (currentDestination == SettingsDestination.Main && shouldUseGithubUpdateChecks(context)) {
        LaunchedEffect(Unit) {
            rocks.pkb.plektra.update.checkForUpdateNotices(
                context = context,
                releaseChannel = BuildConfig.RELEASE_CHANNEL,
                ignoreDismissedReleases = true
            ) { result ->
                if (result.hasAnnouncement && result.releaseTag != null && result.displayName != null) {
                    rocks.pkb.plektra.update.showReleaseNotice(context, result)
                }
            }
        }
    }


    CompositionLocalProvider(
        LocalSettingHighlightId provides highlightSettingId,
        LocalSettingLinkSerial provides linkSerial,
        LocalSettingLinkLongPress provides ({ id -> linkSheetEntry = SettingLinkRegistry.byId(id) }),
        LocalSettingEntryNavigator provides ::openSettingEntry
    ) {
    val entry = currentEntry
        when (entry.destination) {
            SettingsDestination.Main -> {
                SettingsMainScreen(
                    scrollState = mainScrollState ?: rememberScrollState(),
                    modifier = modifier,
                    context = context,
                    onOpenSettingEntry = ::openSettingEntry,
                    onModifiersClick = { navigateTo(SettingsDestination.Modifiers) },
                    onKeyboardsDevicesClick = { open(SettingsPage(SettingsDestination.KeyboardsDevices, keyboardsDevicesDestination = KeyboardsDevicesDestination.BuiltIn)) },
                    onTextInputClick = { navigateTo(SettingsDestination.TextInput) },
                    onSpeechRecognitionClick = { navigateTo(SettingsDestination.SpeechRecognition) },
                    onAccessibilityClick = { navigateTo(SettingsDestination.Accessibility) },
                    onAutoCorrectionClick = { navigateTo(SettingsDestination.AutoCorrection) },
                    onCustomizationClick = { openCustomization(null) },
                    onDisplayGeometryClick = { openCustomization("display_geometry") },
                    onStatusBarButtonsClick = {
                        openCustomization(SettingsActivity.CUSTOMIZATION_DESTINATION_STATUS_BAR_BUTTONS)
                    },
                    onKeyboardThemeClick = {
                        openCustomization(
                            SettingsActivity.CUSTOMIZATION_DESTINATION_KEYBOARD_THEME,
                            initialKeyboardThemeTarget
                        )
                    },
                    onQuickLauncherClick = {
                        openCustomization(SettingsActivity.CUSTOMIZATION_DESTINATION_LAUNCHER_SHORTCUTS)
                    },
                    onNavModeClick = {
                        navigateToNavMode(null)
                    },
                    onEnterBehaviorClick = {
                        openCustomization(SettingsActivity.CUSTOMIZATION_DESTINATION_APP_ENTER_BEHAVIOR)
                    },
                    onAdvancedClick = { navigateTo(SettingsDestination.Advanced) },
                    onAboutClick = { navigateTo(SettingsDestination.About) },
                    onCustomInputStylesClick = { navigateTo(SettingsDestination.CustomInputStyles) },
                    onAppLanguageClick = { navigateTo(SettingsDestination.AppLanguage) },
                    onAppAppearanceClick = { navigateTo(SettingsDestination.AppAppearance) }
                )
            }
            SettingsDestination.KeyboardsDevices -> {
                KeyboardsDevicesSettingsScreen(
                    modifier = modifier,
                    onBack = { navigateBack() },
                    onNavModeSettingsClick = { keyCode ->
                        navigateToNavMode(keyCode)
                    },
                    onOpenKeyboardTheme = {
                        openCustomization(
                            SettingsActivity.CUSTOMIZATION_DESTINATION_KEYBOARD_THEME,
                            SettingsActivity.KEYBOARD_THEME_TARGET_SOFTWARE
                        )
                    },
                    destination = entry.keyboardsDevicesDestination,
                    onDestinationChange = { destination ->
                        if (destination == KeyboardsDevicesDestination.Main) navigateBack()
                        else openSettingsPage(context, entry.copy(keyboardsDevicesDestination = destination))
                    }
                )
            }
            SettingsDestination.TextInput -> {
                TextInputSettingsScreen(
                    modifier = modifier,
                    onBack = { navigateBack() },
                    onNavModeSettingsClick = { navigateToNavMode(null) }
                )
            }
            SettingsDestination.SpeechRecognition -> {
                SpeechSettingsScreen(modifier = modifier, onBack = { navigateBack() })
            }
            SettingsDestination.Accessibility -> {
                AccessibilitySettingsScreen(
                    modifier = modifier,
                    onBack = { navigateBack() }
                )
            }
            SettingsDestination.AutoCorrection -> {
                AutoCorrectionCategoryScreen(
                    modifier = modifier,
                    onBack = { navigateBack() }
                )
            }
            SettingsDestination.Customization -> {
                CustomizationSettingsScreen(
                    modifier = modifier,
                    onBack = { navigateBack() },
                    initialDestination = entry.customizationDestination,
                    initialKeyboardThemeTarget = entry.keyboardThemeTarget,
                    initialKeyboardThemeTab = entry.keyboardThemeTab,
                    onOpenModifiers = { navigateTo(SettingsDestination.Modifiers) }
                )
            }
            SettingsDestination.NavMode -> {
                NavModeSettingsScreen(
                    modifier = modifier,
                    onBack = { navigateBack() },
                    initialKeyCode = entry.navModeKeyCode
                )
            }
            SettingsDestination.Advanced -> {
                AdvancedSettingsScreen(
                    modifier = modifier,
                    onBack = { navigateBack() }
                )
            }
            SettingsDestination.About -> {
                AboutScreen(
                    modifier = modifier,
                    onBack = { navigateBack() }
                )
            }
            SettingsDestination.CustomInputStyles -> {
                CustomInputStylesScreen(
                    modifier = modifier,
                    onBack = { navigateBack() }
                )
            }
            SettingsDestination.AppLanguage -> {
                AppLanguageSettingsScreen(modifier = modifier, onBack = { navigateBack() })
            }
            SettingsDestination.AppAppearance -> {
                AppAppearanceSettingsScreen(modifier = modifier, onBack = { navigateBack() })
            }
            SettingsDestination.DeviceSymLayerEditor -> {
                DeviceSymLayerEditorStubScreen(modifier = modifier, onBack = { navigateBack() })
            }
            SettingsDestination.ModifierIndicators -> {
                KeyboardBarSettingsScreen(modifier = modifier, onBack = { navigateBack() },
                    onCustomizeVariations = {}, page = KeyboardBarSettingsPage.Indicators)
            }
            SettingsDestination.Modifiers -> {
                ModifierSettingsScreen(
                    modifier = modifier,
                    onBack = { navigateBack() },
                    onOpenSymLayers = {
                        context.startActivity(
Intent(context, SymCustomizationActivity::class.java)
                        )
                    },
                    onOpenSymShortcuts = {
                        openCustomization(SettingsActivity.CUSTOMIZATION_DESTINATION_LAUNCHER_SHORTCUTS)
                    },
                    onOpenNavMode = {
                        navigateToNavMode(null)
                    }
                )
            }
        }
    }

    // Share/copy sheet for the settings entry currently being long-pressed
    linkSheetEntry?.let { entry ->
        SettingLinkSheet(entry = entry, onDismiss = { linkSheetEntry = null })
    }
}



@Composable
private fun SettingsMainScreen(
    scrollState: ScrollState,
    modifier: Modifier,
    context: Context,
    onModifiersClick: () -> Unit,
    onKeyboardsDevicesClick: () -> Unit,
    onTextInputClick: () -> Unit,
    onSpeechRecognitionClick: () -> Unit,
    onAccessibilityClick: () -> Unit,
    onAutoCorrectionClick: () -> Unit,
    onCustomizationClick: () -> Unit,
    onDisplayGeometryClick: () -> Unit,
    onStatusBarButtonsClick: () -> Unit,
    onKeyboardThemeClick: () -> Unit,
    onQuickLauncherClick: () -> Unit,
    onNavModeClick: () -> Unit,
    onEnterBehaviorClick: () -> Unit,
    onAdvancedClick: () -> Unit,
    onAboutClick: () -> Unit,
    onCustomInputStylesClick: () -> Unit,
    onAppLanguageClick: () -> Unit,
    onAppAppearanceClick: () -> Unit,
    onOpenSettingEntry: (SettingEntry) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val results = rememberSettingSearchResults(searchQuery).filter { entry ->
        entry.route.destination != SettingsDestination.KeyboardsDevices ||
            entry.route.keyboardsDevicesDestination == KeyboardsDevicesDestination.BuiltIn
    }
    val groups = listOf(
        TitanGroup(Icons.Filled.Keyboard, stringResource(R.string.t2_physical), stringResource(R.string.t2_physical_summary), listOf(
            stringResource(R.string.hardware_keyboards_title) to onKeyboardsDevicesClick,
            stringResource(R.string.modifiers_title) to onModifiersClick,
            stringResource(R.string.nav_mode_title) to onNavModeClick,
            stringResource(R.string.starter_launcher_shortcuts_title) to onQuickLauncherClick,
            stringResource(R.string.app_enter_behaviour_title) to onEnterBehaviorClick
        )),
        TitanGroup(Icons.Filled.Spellcheck, stringResource(R.string.t2_typing), stringResource(R.string.t2_typing_summary), listOf(
            stringResource(R.string.settings_category_text_input) to onTextInputClick,
            stringResource(R.string.settings_category_auto_correction) to onAutoCorrectionClick,
            stringResource(R.string.custom_input_styles_title) to onCustomInputStylesClick,
            stringResource(R.string.speech_settings_title) to onSpeechRecognitionClick
        )),
        TitanGroup(Icons.Filled.Palette, stringResource(R.string.t2_bar), stringResource(R.string.t2_bar_summary), listOf(
            stringResource(R.string.status_bar_buttons_title) to onStatusBarButtonsClick,
            stringResource(R.string.keyboard_theme_title) to onKeyboardThemeClick,
            stringResource(R.string.keyboard_bar_geometry) to onDisplayGeometryClick,
            stringResource(R.string.settings_category_customization) to onCustomizationClick
        )),
        TitanGroup(Icons.Filled.Tune, stringResource(R.string.t2_system), stringResource(R.string.t2_system_summary), listOf(
            stringResource(R.string.app_appearance_title) to onAppAppearanceClick,
            stringResource(R.string.app_language_title) to onAppLanguageClick,
            stringResource(R.string.settings_category_accessibility) to onAccessibilityClick,
            stringResource(R.string.settings_category_advanced) to onAdvancedClick,
            stringResource(R.string.t2_diagnostics) to {
                context.startActivity(Intent(context, MainActivity::class.java).putExtra("t2.diagnostics", true))
            },
            stringResource(R.string.about_title) to onAboutClick
        ))
    )
    var selectedGroup by rememberSaveable { mutableStateOf<Int?>(null) }
    val group = selectedGroup?.let(groups::getOrNull)
    androidx.activity.compose.BackHandler(group != null || searchQuery.isNotEmpty()) {
        if (searchQuery.isNotEmpty()) searchQuery = "" else selectedGroup = null
    }
    val fullscreen = rocks.pkb.plektra.ui.theme.LocalResolvedAppTheme.current.settingsFullscreen
    Column(modifier.fillMaxSize().then(if (fullscreen) Modifier else Modifier.statusBarsPadding())
        .navigationBarsPadding().imePadding().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            if (group != null) {
                IconButton(onClick = { selectedGroup = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.settings_back_content_description))
                }
            }
            Text(group?.title ?: stringResource(R.string.app_name), Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (group == null) TitanSetup()
        }
        if (group == null) {
            SettingsSearchField(searchQuery, { searchQuery = it }, Modifier.fillMaxWidth())
        }
        if (searchQuery.isNotBlank()) {
            SettingsSearchResultList(query = searchQuery, results = results, onOpen = onOpenSettingEntry,
                modifier = Modifier.fillMaxWidth())
        } else {
            Column(Modifier.verticalScroll(if (group == null) scrollState else rememberScrollState())
                .padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (group == null) {
                    groups.forEachIndexed { index, item ->
                        TitanRow(item.title, item.summary, item.icon) { selectedGroup = index }
                    }
                } else {
                    group.entries.forEach { (title, action) -> TitanRow(title, onClick = action) }
                }
            }
        }
    }
}

private data class TitanGroup(
    val icon: ImageVector,
    val title: String,
    val summary: String,
    val entries: List<Pair<String, () -> Unit>>
)

@Composable
private fun TitanRow(title: String, summary: String? = null, icon: ImageVector? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = colors.surfaceContainer) {
        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Surface(shape = MaterialTheme.shapes.medium, color = colors.primaryContainer) {
                    Icon(icon, null, Modifier.padding(10.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (summary != null) Text(summary, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun TitanSetup() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(false) }
    CheckImeStatusWhileStarted {
        checkKeyboardSetupStatus(context) { available, active ->
            enabled = available
            selected = active
        }
    }
    LaunchedEffect(selected) {
        if (selected && !SettingsManager.isTutorialCompleted(context)) SettingsManager.setTutorialCompleted(context)
    }
    if (selected) {
        Text(stringResource(R.string.t2_active), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    } else {
        FilledTonalButton(onClick = {
            if (enabled) {
                context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.showInputMethodPicker()
            } else {
                context.startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }) { Text(if (enabled) stringResource(R.string.t2_select) else stringResource(R.string.t2_enable)) }
    }
}
