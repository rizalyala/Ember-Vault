package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.storage.AppThemeMode
import com.example.ui.components.UtekuBrandLogo
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.launch

private enum class OnboardingVaultChoice {
    STARTER_OR_CURRENT,
    CREATE_NEW,
    IMPORT_FOLDER
}

private const val ONBOARDING_PAGE_COUNT = 3

@Composable
fun OnboardingScreen(
    currentThemeMode: AppThemeMode,
    activeVaultName: String,
    activeVaultNoteCount: Int,
    isReplayMode: Boolean,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onCompleteWithCurrentVault: () -> Unit,
    onCompleteWithNewVault: (name: String, includeStarterNotes: Boolean) -> Unit,
    onCompleteAndImportVault: () -> Unit,
    onSkipOrDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { ONBOARDING_PAGE_COUNT })

    var vaultChoice by remember { mutableStateOf(OnboardingVaultChoice.STARTER_OR_CURRENT) }
    var newVaultName by remember { mutableStateOf("") }
    var seedStarterNotes by remember { mutableStateOf(true) }

    BackHandler(enabled = true) {
        if (pagerState.currentPage > 0) {
            scope.launch {
                pagerState.animateScrollToPage(pagerState.currentPage - 1)
            }
        } else if (isReplayMode) {
            onSkipOrDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // Whisper-minimal top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (pagerState.currentPage > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UtekuBrandLogo(
                            shape = RoundedCornerShape(8.dp),
                            showBorder = false,
                            modifier = Modifier
                                .size(24.dp)
                                .testTag("onboarding_brand_logo")
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.inkPrimary
                        )
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                if (pagerState.currentPage < ONBOARDING_PAGE_COUNT - 1 || isReplayMode) {
                    TextButton(
                        onClick = onSkipOrDismiss,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(
                            text = if (isReplayMode && pagerState.currentPage == ONBOARDING_PAGE_COUNT - 1) {
                                stringResource(R.string.action_close)
                            } else {
                                stringResource(R.string.onboarding_skip)
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = palette.inkMuted
                        )
                    }
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }

            // Serene 3-step pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                when (pageIndex) {
                    0 -> MinimalWelcomeStep()
                    1 -> MinimalConnectStep()
                    else -> MinimalSetupStep(
                        currentThemeMode = currentThemeMode,
                        activeVaultName = activeVaultName,
                        activeVaultNoteCount = activeVaultNoteCount,
                        isReplayMode = isReplayMode,
                        vaultChoice = vaultChoice,
                        newVaultName = newVaultName,
                        seedStarterNotes = seedStarterNotes,
                        onSelectThemeMode = onSelectThemeMode,
                        onSelectVaultChoice = { vaultChoice = it },
                        onNewVaultNameChange = { newVaultName = it },
                        onSeedStarterChange = { seedStarterNotes = it }
                    )
                }
            }

            // Minimal bottom navigation footer
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp)
            ) {
                // Step dots
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(ONBOARDING_PAGE_COUNT) { index ->
                        val selected = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (selected) 20.dp else 6.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "minimal_dot_$index"
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (selected) palette.primary else palette.outlineStrong.copy(alpha = 0.45f)
                                )
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (pagerState.currentPage > 0) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                }
                            },
                            modifier = Modifier.testTag("onboarding_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.onboarding_back),
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val isLastPage = pagerState.currentPage == ONBOARDING_PAGE_COUNT - 1
                    val ctaLabel = when {
                        !isLastPage -> stringResource(R.string.onboarding_next)
                        vaultChoice == OnboardingVaultChoice.IMPORT_FOLDER -> "Choose folder"
                        vaultChoice == OnboardingVaultChoice.CREATE_NEW -> "Create & start"
                        else -> stringResource(R.string.onboarding_finish)
                    }

                    Button(
                        onClick = {
                            if (!isLastPage) {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            } else {
                                when (vaultChoice) {
                                    OnboardingVaultChoice.STARTER_OR_CURRENT -> onCompleteWithCurrentVault()
                                    OnboardingVaultChoice.CREATE_NEW -> onCompleteWithNewVault(
                                        newVaultName.trim().ifBlank { "My Sanctuary" },
                                        seedStarterNotes
                                    )
                                    OnboardingVaultChoice.IMPORT_FOLDER -> onCompleteAndImportVault()
                                }
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("onboarding_primary_button")
                    ) {
                        AnimatedContent(
                            targetState = ctaLabel,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "onboarding_primary_label"
                        ) { label ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Icon(
                                    imageVector = if (isLastPage) Icons.Filled.Check else Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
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
private fun MinimalWelcomeStep() {
    val palette = EmberTheme.palette

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(116.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            palette.primary.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            UtekuBrandLogo(
                shape = RoundedCornerShape(22.dp),
                showBorder = false,
                modifier = Modifier
                    .size(80.dp)
                    .testTag("onboarding_brand_logo")
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            ),
            color = palette.inkPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_slide_1_body),
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
            color = palette.inkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp)
        )

        Spacer(Modifier.height(36.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            MinimalPillarRow(
                icon = Icons.Filled.Code,
                text = stringResource(R.string.onboarding_pillar_markdown)
            )
            MinimalPillarRow(
                icon = Icons.Filled.Hub,
                text = stringResource(R.string.onboarding_pillar_links)
            )
            MinimalPillarRow(
                icon = Icons.Filled.Lock,
                text = stringResource(R.string.onboarding_pillar_private)
            )
        }
    }
}

@Composable
private fun MinimalPillarRow(
    icon: ImageVector,
    text: String
) {
    val palette = EmberTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkPrimary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinimalConnectStep() {
    val palette = EmberTheme.palette
    var showRendered by remember { mutableStateOf(true) }
    var sampleTaskChecked by remember { mutableStateOf(true) }

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp)
    ) {
        Text(
            text = stringResource(R.string.onboarding_slide_2_title),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                lineHeight = 34.sp
            ),
            color = palette.inkPrimary
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_slide_2_body),
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
            color = palette.inkSecondary
        )

        Spacer(Modifier.height(28.dp))

        // Whisper-clean interactive note snippet
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.sidebar.copy(alpha = 0.72f),
            border = BorderStroke(0.75.dp, palette.hairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "focus.md",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = palette.inkMuted
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.canvas)
                            .padding(2.dp)
                    ) {
                        MinimalTogglePill(
                            label = "Read",
                            icon = Icons.Filled.Visibility,
                            selected = showRendered,
                            testTag = "onboarding_preview_read",
                            onClick = { showRendered = true }
                        )
                        MinimalTogglePill(
                            label = "Markdown",
                            icon = Icons.Filled.Code,
                            selected = !showRendered,
                            testTag = "onboarding_preview_source",
                            onClick = { showRendered = false }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                AnimatedContent(
                    targetState = showRendered,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "onboarding_md_preview"
                ) { rendered ->
                    if (rendered) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Deep Work",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.inkPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { sampleTaskChecked = !sampleTaskChecked }
                                    .padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (sampleTaskChecked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                    contentDescription = "Toggle sample task",
                                    tint = if (sampleTaskChecked) palette.primary else palette.inkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Connect notes via [[Architecture]]",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "[[Architecture]]",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.primaryInk,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(palette.primaryContainer)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                                Text(
                                    text = "#focus",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(palette.secondaryContainer)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = buildString {
                                appendLine("# Deep Work")
                                appendLine()
                                val box = if (sampleTaskChecked) "x" else " "
                                appendLine("- [$box] Connect notes via [[Architecture]]")
                                append("#focus")
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                lineHeight = 21.sp
                            ),
                            color = palette.inkPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalTogglePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = EmberTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) palette.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.onPrimary else palette.inkSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) palette.onPrimary else palette.inkSecondary
        )
    }
}

@Composable
private fun MinimalSetupStep(
    currentThemeMode: AppThemeMode,
    activeVaultName: String,
    activeVaultNoteCount: Int,
    isReplayMode: Boolean,
    vaultChoice: OnboardingVaultChoice,
    newVaultName: String,
    seedStarterNotes: Boolean,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectVaultChoice: (OnboardingVaultChoice) -> Unit,
    onNewVaultNameChange: (String) -> Unit,
    onSeedStarterChange: (Boolean) -> Unit
) {
    val palette = EmberTheme.palette

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp)
    ) {
        Text(
            text = stringResource(R.string.onboarding_slide_4_title),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = palette.inkPrimary
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.onboarding_slide_4_body),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary
        )

        Spacer(Modifier.height(24.dp))

        // Minimal segmented theme selector
        Text(
            text = "Theme",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.inkMuted
        )
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.sidebar)
                .border(0.75.dp, palette.hairline, RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            val options = listOf(
                Triple(AppThemeMode.SYSTEM, "System", Icons.Filled.BrightnessAuto),
                Triple(AppThemeMode.LIGHT, "Light", Icons.Filled.LightMode),
                Triple(AppThemeMode.DARK, "Dark", Icons.Filled.DarkMode)
            )
            options.forEach { (mode, label, icon) ->
                val selected = currentThemeMode == mode
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) palette.elevated else Color.Transparent)
                        .clickable { onSelectThemeMode(mode) }
                        .padding(vertical = 10.dp, horizontal = 6.dp)
                        .testTag("onboarding_theme_${mode.name}")
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) palette.primary else palette.inkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) palette.inkPrimary else palette.inkSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Clean single-surface vault list
        Text(
            text = "Vault",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.inkMuted
        )
        Spacer(Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.sidebar,
            border = BorderStroke(0.75.dp, palette.hairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                MinimalVaultOptionRow(
                    selected = vaultChoice == OnboardingVaultChoice.STARTER_OR_CURRENT,
                    icon = Icons.Filled.Book,
                    title = if (isReplayMode) "Keep \"$activeVaultName\"" else "Start with \"$activeVaultName\"",
                    subtitle = if (activeVaultNoteCount > 0) {
                        "$activeVaultNoteCount starter notes included"
                    } else {
                        "Open your local vault immediately"
                    },
                    testTag = "onboarding_vault_starter",
                    onClick = { onSelectVaultChoice(OnboardingVaultChoice.STARTER_OR_CURRENT) }
                )

                HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))

                MinimalVaultOptionRow(
                    selected = vaultChoice == OnboardingVaultChoice.CREATE_NEW,
                    icon = Icons.Filled.AddCircleOutline,
                    title = "Create a new vault",
                    subtitle = "Start clean with a custom name",
                    testTag = "onboarding_vault_new",
                    onClick = { onSelectVaultChoice(OnboardingVaultChoice.CREATE_NEW) }
                ) {
                    AnimatedVisibility(visible = vaultChoice == OnboardingVaultChoice.CREATE_NEW) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 12.dp)
                        ) {
                            OutlinedTextField(
                                value = newVaultName,
                                onValueChange = onNewVaultNameChange,
                                singleLine = true,
                                label = { Text(stringResource(R.string.vault_name_label)) },
                                placeholder = { Text(stringResource(R.string.vault_name_placeholder)) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.primary,
                                    unfocusedBorderColor = palette.outlineStrong,
                                    focusedTextColor = palette.inkPrimary,
                                    unfocusedTextColor = palette.inkPrimary,
                                    focusedLabelColor = palette.primary,
                                    unfocusedLabelColor = palette.inkMuted
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_new_vault_input")
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSeedStarterChange(!seedStarterNotes) }
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_seed_starter_label),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = seedStarterNotes,
                                    onCheckedChange = onSeedStarterChange,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = palette.onPrimary,
                                        checkedTrackColor = palette.primary
                                    )
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))

                MinimalVaultOptionRow(
                    selected = vaultChoice == OnboardingVaultChoice.IMPORT_FOLDER,
                    icon = Icons.Filled.FolderOpen,
                    title = stringResource(R.string.vault_import_preview_title),
                    subtitle = "Choose an existing folder of .md notes",
                    testTag = "onboarding_vault_import",
                    onClick = { onSelectVaultChoice(OnboardingVaultChoice.IMPORT_FOLDER) }
                )
            }
        }
    }
}

@Composable
private fun MinimalVaultOptionRow(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    extraContent: @Composable () -> Unit = {}
) {
    val palette = EmberTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.primary else palette.inkMuted,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
            Icon(
                imageVector = if (selected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                contentDescription = if (selected) "Selected" else null,
                tint = if (selected) palette.primary else palette.outlineStrong,
                modifier = Modifier.size(20.dp)
            )
        }
        extraContent()
    }
}
