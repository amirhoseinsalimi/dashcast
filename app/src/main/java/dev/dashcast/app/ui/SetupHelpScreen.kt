package dev.dashcast.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.dashcast.app.R
import dev.dashcast.app.ui.theme.LocalDashCastColors

private data class SetupStepContent(
    val title: String,
    val summary: String,
    val body: String,
    val showSettingsButton: Boolean
)

private data class FaqItem(
    val question: String,
    val answer: String
)

@Composable
fun SetupHelpScreen(
    onBack: () -> Unit,
    onOpenAndroidAutoSettings: () -> Unit,
    onOpenInstallGuide: () -> Unit = {}
) {
    var activeStep by rememberSaveable { mutableIntStateOf(0) }
    var expandedFaq by rememberSaveable { mutableIntStateOf(-1) }

    val backLabel = stringResource(R.string.nav_back)

    val steps = listOf(
        SetupStepContent(
            title = stringResource(R.string.setup_step1_title),
            summary = stringResource(R.string.setup_step1_summary),
            body = stringResource(R.string.setup_step1_body),
            showSettingsButton = true
        ),
        SetupStepContent(
            title = stringResource(R.string.setup_step2_title),
            summary = stringResource(R.string.setup_step2_summary),
            body = stringResource(R.string.setup_step2_body),
            showSettingsButton = true
        ),
        SetupStepContent(
            title = stringResource(R.string.setup_step3_title),
            summary = stringResource(R.string.setup_step3_summary),
            body = stringResource(R.string.setup_step3_body),
            showSettingsButton = false
        )
    )

    val faqs = listOf(
        FaqItem(
            question = stringResource(R.string.setup_faq1_q),
            answer = stringResource(R.string.setup_faq1_a)
        ),
        FaqItem(
            question = stringResource(R.string.setup_faq2_q),
            answer = stringResource(R.string.setup_faq2_a)
        ),
        FaqItem(
            question = stringResource(R.string.setup_faq3_q),
            answer = stringResource(R.string.setup_faq3_a)
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
    ) {
        // Header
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
                text = stringResource(R.string.setup_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = stringResource(R.string.setup_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // 3 interactive setup step cards
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            steps.forEachIndexed { index, step ->
                SetupStepCard(
                    step = step,
                    isActive = activeStep == index,
                    isCompleted = index < activeStep,
                    onSelect = { activeStep = index },
                    onOpenAndroidAutoSettings = onOpenAndroidAutoSettings,
                    onMarkDone = {
                        activeStep = if (index < steps.lastIndex) index + 1 else steps.size
                    }
                )
            }
        }

        // Full installation guide (INSTALL.md) link card
        Surface(
            onClick = onOpenInstallGuide,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 68.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.setup_install_guide_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.setup_install_guide_subtitle),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                AutoMirroredChevronForwardIcon(
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Common questions accordion
        Text(
            text = stringResource(R.string.setup_faq_heading),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 22.dp, bottom = 8.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            faqs.forEachIndexed { index, item ->
                val isExpanded = expandedFaq == index
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .clickable(role = Role.Button) {
                                expandedFaq = if (isExpanded) -1 else index
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = item.question,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        ChevronDownIcon(
                            tint = MaterialTheme.colorScheme.onSurface,
                            rotated = isExpanded,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Text(
                            text = item.answer,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStepCard(
    step: SetupStepContent,
    isActive: Boolean,
    isCompleted: Boolean,
    onSelect: () -> Unit,
    onOpenAndroidAutoSettings: () -> Unit,
    onMarkDone: () -> Unit
) {
    val ext = LocalDashCastColors.current
    val radius by animateDpAsState(if (isActive) 32.dp else 22.dp, tween(280), label = "step_r")
    val bg by animateColorAsState(
        targetValue = if (isActive) ext.setupActiveCardBg else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(260),
        label = "step_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (isActive) ext.setupActiveCardFg else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(260),
        label = "step_fg"
    )

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(radius),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isActive, onClick = onSelect)
    ) {
        if (isActive) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = fg
                )
                Text(
                    text = step.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = fg
                )

                if (step.showSettingsButton) {
                    Surface(
                        onClick = onOpenAndroidAutoSettings,
                        color = ext.setupActiveButtonBg,
                        contentColor = ext.setupActiveButtonFg,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .height(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = stringResource(R.string.setup_open_aa_settings),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight(650)),
                                color = ext.setupActiveButtonFg
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(role = Role.Button, onClick = onMarkDone)
                ) {
                    Text(
                        text = stringResource(R.string.setup_step_done),
                        style = MaterialTheme.typography.labelLarge,
                        color = fg
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = fg
                    )
                    Text(
                        text = step.summary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                if (isCompleted) {
                    CheckStrokeIcon(
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
