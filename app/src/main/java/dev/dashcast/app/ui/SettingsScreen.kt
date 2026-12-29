package dev.dashcast.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.dashcast.app.R
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.CarCategorySlot
import dev.dashcast.app.data.ThemeMode
import dev.dashcast.app.data.WheelButtonMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    categorySlot: CarCategorySlot,
    mirrorBrightness: Float = AppPreferences.DEFAULT_MIRROR_BRIGHTNESS,
    wheelButtonMode: WheelButtonMode = WheelButtonMode.TRACK_SKIP,
    hasNotificationAccess: Boolean = false,
    themeMode: ThemeMode,
    currentLanguage: AppLanguage,
    debugLoggingEnabled: Boolean,
    onBack: () -> Unit,
    onCategorySlotSelected: (CarCategorySlot) -> Unit,
    onMirrorBrightnessChanged: (Float) -> Unit = {},
    onMirrorBrightnessChangeFinished: (Float) -> Unit = {},
    onWheelButtonModeSelected: (WheelButtonMode) -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit = {},
    onThemeModeSelected: (ThemeMode) -> Unit,
    onOpenLanguageSheet: () -> Unit,
    onOpenSetupHelp: () -> Unit,
    onOpenDebugLogsSheet: () -> Unit,
    onOpenAboutSheet: () -> Unit
) {
    val initialSlot = rememberSaveable { categorySlot }
    var hasSwitchedSlot by rememberSaveable { mutableStateOf(false) }
    var sliderBrightness by remember(mirrorBrightness) {
        mutableFloatStateOf(
            mirrorBrightness.coerceIn(
                AppPreferences.MIN_MIRROR_BRIGHTNESS,
                AppPreferences.MAX_MIRROR_BRIGHTNESS
            )
        )
    }

    val backLabel = stringResource(R.string.nav_back)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp)
    ) {
        // Header with Back arrow + Settings title
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = (-12).dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = backLabel,
                        onClick = onBack
                    )
                    .semantics { contentDescription = backLabel }
            ) {
                AutoMirroredArrowBackIcon(
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Place in the car
        Text(
            text = stringResource(R.string.settings_slot_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 2.dp)
        )
        Text(
            text = stringResource(R.string.settings_slot_subtitle),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SlotRadioCard(
                title = stringResource(R.string.settings_slot_weather_title),
                subtitle = stringResource(R.string.settings_slot_weather_sub),
                selected = categorySlot == CarCategorySlot.WEATHER,
                onClick = {
                    if (categorySlot != CarCategorySlot.WEATHER) {
                        hasSwitchedSlot = initialSlot != CarCategorySlot.WEATHER
                        onCategorySlotSelected(CarCategorySlot.WEATHER)
                    }
                }
            )
            SlotRadioCard(
                title = stringResource(R.string.settings_slot_navigation_title),
                subtitle = stringResource(R.string.settings_slot_navigation_sub),
                selected = categorySlot == CarCategorySlot.NAVIGATION,
                onClick = {
                    if (categorySlot != CarCategorySlot.NAVIGATION) {
                        hasSwitchedSlot = initialSlot != CarCategorySlot.NAVIGATION
                        onCategorySlotSelected(CarCategorySlot.NAVIGATION)
                    }
                }
            )
        }

        AnimatedVisibility(visible = hasSwitchedSlot) {
            Text(
                text = stringResource(R.string.settings_slot_reconnect),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp)
            )
        }

        // Phone brightness while mirroring
        Text(
            text = stringResource(R.string.settings_mirror_brightness_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 2.dp)
        )
        Text(
            text = stringResource(R.string.settings_mirror_brightness_subtitle),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp)
        )

        val brightnessPercent = (sliderBrightness * 100f).roundToInt().coerceIn(5, 100)
        val brightnessSliderDesc = stringResource(R.string.settings_mirror_brightness_title)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.settings_mirror_brightness_min),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.settings_mirror_brightness_percent, brightnessPercent),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.settings_mirror_brightness_max),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Slider(
                    value = sliderBrightness,
                    onValueChange = { value ->
                        val clamped = value.coerceIn(
                            AppPreferences.MIN_MIRROR_BRIGHTNESS,
                            AppPreferences.MAX_MIRROR_BRIGHTNESS
                        )
                        sliderBrightness = clamped
                        onMirrorBrightnessChanged(clamped)
                    },
                    onValueChangeFinished = {
                        onMirrorBrightnessChangeFinished(sliderBrightness)
                    },
                    valueRange = AppPreferences.MIN_MIRROR_BRIGHTNESS..AppPreferences.MAX_MIRROR_BRIGHTNESS,
                    steps = 18,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = brightnessSliderDesc }
                )
            }
        }

        // Steering wheel Next / Prev behavior
        Text(
            text = stringResource(R.string.settings_wheel_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 2.dp)
        )
        Text(
            text = stringResource(R.string.settings_wheel_subtitle),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SlotRadioCard(
                title = stringResource(R.string.settings_wheel_track_title),
                subtitle = stringResource(R.string.settings_wheel_track_sub),
                selected = wheelButtonMode == WheelButtonMode.TRACK_SKIP,
                onClick = {
                    if (wheelButtonMode != WheelButtonMode.TRACK_SKIP) {
                        onWheelButtonModeSelected(WheelButtonMode.TRACK_SKIP)
                    }
                }
            )
            SlotRadioCard(
                title = stringResource(R.string.settings_wheel_seek_title),
                subtitle = stringResource(R.string.settings_wheel_seek_sub),
                selected = wheelButtonMode == WheelButtonMode.SEEK_10S,
                onClick = {
                    if (wheelButtonMode != WheelButtonMode.SEEK_10S) {
                        onWheelButtonModeSelected(WheelButtonMode.SEEK_10S)
                    }
                }
            )
        }

        AnimatedVisibility(visible = wheelButtonMode == WheelButtonMode.SEEK_10S) {
            if (hasNotificationAccess) {
                Text(
                    text = stringResource(R.string.settings_wheel_perm_granted),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp)
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_wheel_perm_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_wheel_perm_body),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            onClick = onOpenNotificationAccessSettings,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_wheel_perm_button),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Theme selector
        Text(
            text = stringResource(R.string.theme_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 10.dp)
        )

        val themes = listOf(
            ThemeMode.SYSTEM to stringResource(R.string.theme_system),
            ThemeMode.LIGHT to stringResource(R.string.theme_light),
            ThemeMode.DARK to stringResource(R.string.theme_dark)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            themes.forEach { (mode, label) ->
                ThemeChoiceButton(
                    label = label,
                    selected = themeMode == mode,
                    onClick = { onThemeModeSelected(mode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Grouped navigation rows
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
                .clip(RoundedCornerShape(24.dp)),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SettingsNavRow(
                title = stringResource(R.string.language_label),
                value = currentLanguage.nativeLabel,
                onClick = onOpenLanguageSheet
            )
            SettingsNavRow(
                title = stringResource(R.string.settings_setup_help),
                value = "",
                onClick = onOpenSetupHelp
            )
            SettingsNavRow(
                title = stringResource(R.string.settings_debug_logs),
                value = stringResource(
                    if (debugLoggingEnabled) R.string.settings_debug_logs_on else R.string.settings_debug_logs_off
                ),
                onClick = onOpenDebugLogsSheet
            )
            SettingsNavRow(
                title = stringResource(R.string.settings_about),
                value = stringResource(R.string.settings_about_value),
                onClick = onOpenAboutSheet
            )
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))

        Text(
            text = stringResource(R.string.safety_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp)
        )
    }
}

@Composable
private fun SlotRadioCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val radius by animateDpAsState(if (selected) 32.dp else 18.dp, tween(280), label = "slot_r")
    val ringWidth by animateDpAsState(if (selected) 7.dp else 2.dp, tween(240), label = "slot_ring")
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(260),
        label = "slot_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(260),
        label = "slot_fg"
    )

    Surface(
        onClick = onClick,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(radius),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = fg
                )
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = fg,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(22.dp)
                    .border(width = ringWidth, color = fg, shape = CircleShape)
            )
        }
    }
}

@Composable
private fun ThemeChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val radius by animateDpAsState(if (selected) 26.dp else 12.dp, tween(260), label = "theme_r")
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(260),
        label = "theme_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(260),
        label = "theme_fg"
    )

    Surface(
        onClick = onClick,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(radius),
        modifier = modifier
            .height(52.dp)
            .semantics { this.selected = selected }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg
            )
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 62.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(560)),
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (value.isNotEmpty()) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AutoMirroredChevronForwardIcon(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
