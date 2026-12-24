package dev.carmirror.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.carmirror.app.R
import dev.carmirror.app.data.CarCategorySlot
import dev.carmirror.app.data.CarConnectionState
import dev.carmirror.app.data.ThemeMode

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    PERSIAN("fa")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MainScreen(
    connectionState: CarConnectionState,
    currentUrl: String,
    themeMode: ThemeMode,
    categorySlot: CarCategorySlot,
    currentLanguage: AppLanguage,
    onOpenUrlOnCar: (String) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onCategorySlotSelected: (CarCategorySlot) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    var urlInput by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StatusCard(
                connectionState = connectionState,
                currentUrl = currentUrl
            )

            CarBrowserCard(
                urlInput = urlInput,
                onUrlInputChange = { urlInput = it },
                onSubmitUrl = { url ->
                    onOpenUrlOnCar(url)
                    urlInput = ""
                }
            )

            AndroidAutoSlotCard(
                selectedSlot = categorySlot,
                onSlotSelected = onCategorySlotSelected
            )

            AppearanceAndLanguageCard(
                themeMode = themeMode,
                currentLanguage = currentLanguage,
                onThemeModeSelected = onThemeModeSelected,
                onLanguageSelected = onLanguageSelected
            )

            SetupGuideCard()

            Text(
                text = stringResource(R.string.safety_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun StatusCard(
    connectionState: CarConnectionState,
    currentUrl: String
) {
    val (statusText, containerColor, contentColor) = when (connectionState) {
        CarConnectionState.CONNECTED_ACTIVE -> Triple(
            stringResource(R.string.status_connected_unlocked),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )

        CarConnectionState.CONNECTED_LOCKED -> Triple(
            stringResource(R.string.status_connected_locked),
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )

        CarConnectionState.DISCONNECTED -> Triple(
            stringResource(R.string.status_disconnected),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.DirectionsCar,
                title = stringResource(R.string.status_section_title)
            )

            Surface(
                color = containerColor,
                contentColor = contentColor,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            if (connectionState == CarConnectionState.CONNECTED_ACTIVE) {
                Text(
                    text = stringResource(R.string.status_current_url, currentUrl),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CarBrowserCard(
    urlInput: String,
    onUrlInputChange: (String) -> Unit,
    onSubmitUrl: (String) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.Public,
                title = stringResource(R.string.browser_section_title)
            )

            OutlinedTextField(
                value = urlInput,
                onValueChange = onUrlInputChange,
                label = { Text(stringResource(R.string.browser_url_label)) },
                placeholder = { Text(stringResource(R.string.browser_url_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(
                    onGo = { if (urlInput.isNotBlank()) onSubmitUrl(urlInput) }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onSubmitUrl("https://m.youtube.com") },
                    label = { Text(stringResource(R.string.browser_preset_youtube)) }
                )
                AssistChip(
                    onClick = { onSubmitUrl("https://www.google.com") },
                    label = { Text(stringResource(R.string.browser_preset_google)) }
                )
                AssistChip(
                    onClick = { onSubmitUrl("https://www.wikipedia.org") },
                    label = { Text(stringResource(R.string.browser_preset_wikipedia)) }
                )
            }

            Button(
                onClick = { onSubmitUrl(urlInput.ifBlank { "https://m.youtube.com" }) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInBrowser,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.browser_open_button))
            }
        }
    }
}

@Composable
private fun AndroidAutoSlotCard(
    selectedSlot: CarCategorySlot,
    onSlotSelected: (CarCategorySlot) -> Unit
) {
    val slots = listOf(
        CarCategorySlot.WEATHER to stringResource(R.string.aa_slot_weather),
        CarCategorySlot.NAVIGATION to stringResource(R.string.aa_slot_navigation)
    )

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.DirectionsCar,
                title = stringResource(R.string.aa_section_title)
            )

            Text(
                text = stringResource(R.string.aa_slot_label),
                style = MaterialTheme.typography.labelLarge
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                slots.forEachIndexed { index, (slot, label) ->
                    SegmentedButton(
                        selected = selectedSlot == slot,
                        onClick = { onSlotSelected(slot) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = slots.size)
                    ) {
                        Text(label)
                    }
                }
            }

            Text(
                text = if (selectedSlot == CarCategorySlot.WEATHER) {
                    stringResource(R.string.aa_slot_weather_hint)
                } else {
                    stringResource(R.string.aa_slot_navigation_hint)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AppearanceAndLanguageCard(
    themeMode: ThemeMode,
    currentLanguage: AppLanguage,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val themes = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark)
    )

    val languages = listOf(
        AppLanguage.ENGLISH to stringResource(R.string.language_english),
        AppLanguage.PERSIAN to stringResource(R.string.language_persian)
    )

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.Palette,
                title = stringResource(R.string.appearance_section_title)
            )

            Text(
                text = stringResource(R.string.theme_label),
                style = MaterialTheme.typography.labelLarge
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                themes.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { onThemeModeSelected(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = themes.size)
                    ) {
                        Text(label)
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.language_label),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                languages.forEachIndexed { index, (language, label) ->
                    SegmentedButton(
                        selected = currentLanguage == language,
                        onClick = { onLanguageSelected(language) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = languages.size)
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupGuideCard() {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionHeader(
                icon = Icons.Outlined.VerifiedUser,
                title = stringResource(R.string.setup_section_title)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.setup_steps),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium
        )
    }
}
