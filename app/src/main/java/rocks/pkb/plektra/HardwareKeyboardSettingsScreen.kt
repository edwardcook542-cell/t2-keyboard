package rocks.pkb.plektra

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import rocks.pkb.plektra.backlight.KeyboardBacklightFeature
import rocks.pkb.plektra.inputmethod.DeviceSpecific

private val hardwareKeyboardProfiles = listOf(
    "auto" to R.string.keyboard_profile_option_auto,
    "key2" to R.string.keyboard_profile_option_key2,
    "Q25" to R.string.keyboard_profile_option_q25,
    "titan" to R.string.keyboard_profile_option_titan,
    "titan2" to R.string.keyboard_profile_option_titan2,
    "titan2elite_qwerty" to R.string.keyboard_profile_option_titan2elite_qwerty,
    "mp01" to R.string.keyboard_profile_option_mp01,
    "clicks_razr" to R.string.keyboard_profile_option_clicks_razr,
    "clicks_pixel" to R.string.keyboard_profile_option_clicks_pixel,
    "clicks_power" to R.string.keyboard_profile_option_clicks_power_converted
)

@Composable
internal fun detectedHardwareKeyboardLabels(): String {
    val detectedProfiles = remember { DeviceSpecific.detectedInputProfiles() }
    val detectedProfileLabels = detectedProfiles
        .map { it.profileId }
        .ifEmpty { listOf(DeviceSpecific.physicalKeyboardName()) }
        .map { profileId ->
            hardwareKeyboardProfiles
                .firstOrNull { it.first.equals(profileId, ignoreCase = true) }
                ?.let { stringResource(it.second) }
                ?: profileId
        }
    return detectedProfileLabels.joinToString(", ")
}

@Composable
fun HardwareKeyboardSettingsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    var destination by rememberSaveable { mutableStateOf(HardwareKeyboardDestination.Main) }

    val settingHighlight = LocalSettingHighlightId.current
    androidx.compose.runtime.LaunchedEffect(settingHighlight) {
        if (settingHighlight != null) destination = HardwareKeyboardDestination.Main
    }

    when (destination) {
        HardwareKeyboardDestination.Main -> HardwareKeyboardListScreen(
            modifier = modifier,
            onBack = onBack,
            onDeviceSymLayerEditor = { destination = HardwareKeyboardDestination.DeviceSymLayerEditor }
        )
        // A subpage keeps its Back even when this screen is the root of a detail pane.
        HardwareKeyboardDestination.DeviceSymLayerEditor -> CompositionLocalProvider(LocalSettingsDetailRoot provides false) {
            DeviceSymLayerEditorStubScreen(
                modifier = modifier,
                onBack = { destination = HardwareKeyboardDestination.Main }
            )
        }
    }
}

private enum class HardwareKeyboardDestination {
    Main,
    DeviceSymLayerEditor
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HardwareKeyboardListScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onDeviceSymLayerEditor: () -> Unit
) {
    val context = LocalContext.current
    var titan2LayoutEnabled by remember {
        mutableStateOf(SettingsManager.isTitan2LayoutEnabled(context))
    }

    Scaffold(
        topBar = {
            PlektraSettingsHeader(title = stringResource(R.string.hardware_keyboards_title), onBack = onBack)
        }
    ) { paddingValues ->
        SettingsSectionScrollColumn(
            modifier = modifier
                .fillMaxWidth()
                .padding(paddingValues)
        ) {
            HardwareKeyboardNavigationRow(
                title = stringResource(R.string.alt_key_editor_title),
                linkId = "hardware.alt_editor",
                description = stringResource(R.string.alt_key_editor_summary),
                icon = Icons.Filled.Edit,
                status = FeatureStatus.Construction,
                onClick = onDeviceSymLayerEditor
            )


            // Mircea Horea IONICĂ (mionica), pastiera 3a43af1132; selected device profile.
            val profile = SettingsManager.getPhysicalKeyboardProfileOverride(context)
            if (DeviceSpecific.hasUnihertzKeyboard(profile)) {
                HardwareKeyboardSwitchRow(
                    title = stringResource(R.string.titan2_layout_title),
                    linkId = "hardware.titan2_layout",
                    description = stringResource(R.string.titan2_layout_description),
                    checked = titan2LayoutEnabled,
                    onCheckedChange = { enabled ->
                        titan2LayoutEnabled = enabled
                        SettingsManager.setTitan2LayoutEnabled(context, enabled)
                    }
                )

            }
            // Bound to verified firmware, not to the selected keyboard profile.
            val keyboardBacklightOffered = remember { KeyboardBacklightFeature.isOffered(context) }
            if (keyboardBacklightOffered) {
                SettingsSectionDivider(stringResource(R.string.keyboard_backlight_section_title))
                KeyboardBacklightSection()
            }
        }
    }
}


@Composable
private fun HardwareKeyboardNavigationRow(
    title: String,
    linkId: String? = null,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    status: FeatureStatus? = null,
    onClick: () -> Unit
) {
    SettingsNavigationRow(title = title, description = description, icon = icon, linkId = linkId,
        onClick = onClick, trailing = status?.let { { FeatureStatusIcon(it) } })
}

@Composable
private fun HardwareKeyboardSwitchRow(
    title: String,
    linkId: String? = null,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingsToggleRow(title = title, description = description, checked = checked,
        onCheckedChange = onCheckedChange, linkId = linkId)
}
