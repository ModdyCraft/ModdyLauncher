package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.LoaderVersionStability
import com.moddy.moddylauncher.domain.model.ModLoaderVersion
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.InstanceIconPicker
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdySegmentedChoice
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

private val SupportedModLoaders = listOf(
    ClientType.vanilla,
    ClientType.fabric,
    ClientType.forge,
    ClientType.neo_forge,
    ClientType.quilt,
)

private val EditorRamPresets = listOf(2, 4, 6, 8, 12, 16)

internal enum class InstanceEditorSection(
    val titleKey: String,
    val subtitleKey: String,
) {
    IDENTITY("editor.section_identity", "editor.section_identity_desc"),
    VERSION("editor.section_version", "editor.section_version_desc"),
    JAVA("editor.section_java", "editor.section_java_desc"),
}

@Composable
fun InstanceEditorPanel(
    instanceId: Int?,
    preset: InstanceCreatePreset? = null,
    onCancel: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InstanceEditorViewModel = koinViewModel(),
) {
    LaunchedEffect(instanceId, preset) {
        viewModel.load(instanceId, preset)
    }

    val uiState by viewModel.uiState.collectAsState()

    InstanceEditorPanelContent(
        uiState = uiState,
        onNameChange = viewModel::setInstanceName,
        onIconSelect = viewModel::setIconKey,
        onClientFilterChange = viewModel::setClientFilter,
        onLoaderVersionChange = viewModel::setLoaderVersion,
        onToggleUnstableLoaders = viewModel::toggleShowUnstableLoaders,
        onVersionFilterChange = viewModel::setVersionFilter,
        onVersionChange = viewModel::setVersion,
        onRamChange = viewModel::setRamGb,
        onJavaChange = viewModel::setJavaExecutable,
        onJvmArgsChange = viewModel::setJvmArgs,
        onWidthChange = viewModel::setWidth,
        onHeightChange = viewModel::setHeight,
        onToggleFullWindow = viewModel::toggleFullWindow,
        onCancel = onCancel,
        onSave = { viewModel.save(onSaved) },
        modifier = modifier,
    )
}

@Composable
fun InstanceEditorPanelContent(
    uiState: InstanceEditorUiState,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onClientFilterChange: (String) -> Unit,
    onLoaderVersionChange: (String) -> Unit,
    onToggleUnstableLoaders: (Boolean) -> Unit = {},
    onVersionFilterChange: (String) -> Unit,
    onVersionChange: (String) -> Unit,
    onRamChange: (Int) -> Unit = {},
    onJavaChange: (String) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(12.dp)
    val iconShape = RoundedCornerShape(12.dp)
    var showIconPicker by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }

    val effectiveName = uiState.instanceName.trim().ifBlank { uiState.instanceNamePlaceholder }
    val versionSummary = uiState.version.ifBlank { "..." }
    val loaderSummary = if (uiState.needsLoaderVersion && uiState.loaderVersion.isNotBlank()) {
        "${uiState.clientFilter.displayName} ${uiState.loaderVersion}"
    } else {
        uiState.clientFilter.displayName
    }

    val isVersionLocked = uiState.loading || uiState.loadingLoaderVersions
    val canSave = !isVersionLocked &&
        uiState.version.isNotBlank() &&
        (!uiState.needsLoaderVersion || uiState.loaderVersion.isNotBlank())

    Column(
        modifier = modifier
            .widthIn(max = 920.dp)
            .fillMaxSize(),
    ) {
        if (uiState.loading || uiState.loadingLoaderVersions) {
            LinearProgressIndicator(
                color = ModdyColors.Accent,
                trackColor = ModdyColors.SurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.height(10.dp))
        }

        // Scrollable single-page unified layout (no internal sidebar or tabs)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            if (!uiState.error.isNullOrBlank()) {
                EditorInlineErrorBanner(uiState.error)
            }

            // 1. Top Header: Clickable Instance Icon + Instance Name + Compact Live Summary
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ModdyColors.PanelBg)
                    .border(1.dp, ModdyColors.Border, cardShape)
                    .padding(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Clickable Instance Icon with subtle Change Icon badge
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(iconShape)
                            .border(
                                width = if (showIconPicker) 2.dp else 1.dp,
                                color = if (showIconPicker) ModdyColors.Accent else ModdyColors.BorderStrong,
                                shape = iconShape,
                            )
                            .clickable { showIconPicker = !showIconPicker }
                            .pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        InstanceIconImage(
                            iconKey = uiState.iconKey,
                            contentDescription = effectiveName,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.62f))
                                .padding(vertical = 2.dp),
                        ) {
                            Text(
                                text = tr("common.edit"),
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        ModdyTextField(
                            value = uiState.instanceName,
                            onValueChange = onNameChange,
                            label = tr("detail.instance_name"),
                            placeholder = uiState.instanceNamePlaceholder,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "$loaderSummary $versionSummary  \u2022  ${uiState.ramGb} GB",
                                color = ModdyColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                if (showIconPicker) {
                    HorizontalDivider(color = ModdyColors.Border, thickness = 1.dp)
                    InstanceIconPicker(
                        selectedKey = uiState.iconKey,
                        onSelect = { key ->
                            onIconSelect(key)
                            showIconPicker = false
                        },
                        previewSize = 54.dp,
                    )
                }
            }

            // 2. Section 1 — Version & Loader
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ModdyColors.PanelBg)
                    .border(1.dp, ModdyColors.Border, cardShape)
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("editor.section_version"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tr("editor.section_version_desc"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }

                // Horizontal Mod Loader Pill Bar (matching Instance Detail style)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SupportedModLoaders.forEach { loader ->
                        val active = uiState.clientFilter == loader
                        val pillShape = RoundedCornerShape(8.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(pillShape)
                                .background(
                                    if (active) ModdyColors.Accent.copy(alpha = 0.16f) else ModdyColors.InputBg,
                                )
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) ModdyColors.Accent else ModdyColors.Border,
                                    shape = pillShape,
                                )
                                .clickable(enabled = !isVersionLocked) { onClientFilterChange(loader.name) }
                                .pointerHoverIcon(if (isVersionLocked) PointerIcon.Default else PointerIcon.Hand)
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = loader.displayName,
                                color = if (active) ModdyColors.Accent else ModdyColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (uiState.availableVersionTypes.size > 1) {
                    ModdySegmentedChoice(
                        label = tr("detail.version_filter"),
                        options = uiState.availableVersionTypes.map { it.name to it.displayName },
                        selectedKey = uiState.versionFilter.name,
                        onSelect = { if (!isVersionLocked) onVersionFilterChange(it) },
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyDropdown(
                        label = tr("editor.mc_version"),
                        options = uiState.versions,
                        selectedOption = uiState.version,
                        onSelect = onVersionChange,
                        enabled = !isVersionLocked && uiState.versions.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                    if (uiState.needsLoaderVersion) {
                        LoaderVersionSelectorBlock(
                            loader = uiState.clientFilter,
                            entries = uiState.visibleLoaderEntries,
                            selectedVersion = uiState.loaderVersion,
                            showUnstable = uiState.showUnstableLoaders,
                            hasUnstableBuilds = uiState.hasUnstableLoaderBuilds,
                            loading = uiState.loadingLoaderVersions,
                            enabled = !isVersionLocked,
                            onSelectVersion = onLoaderVersionChange,
                            onToggleUnstable = onToggleUnstableLoaders,
                            modifier = Modifier.weight(1.15f),
                        )
                    }
                }
            }

            // 3. Section 2 — Memory & Java (RAM Slider visible + Collapsible Advanced)
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ModdyColors.PanelBg)
                    .border(1.dp, ModdyColors.Border, cardShape)
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("editor.section_java"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tr("editor.section_java_desc"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }

                com.moddy.moddylauncher.presentation.components.RamAllocationSlider(
                    selectedRamGb = uiState.ramGb,
                    onSelectRamGb = onRamChange,
                )

                HorizontalDivider(color = ModdyColors.Border, thickness = 1.dp)

                // Collapsible Advanced (Java Executable, JVM Args & Window)
                val advRowShape = RoundedCornerShape(8.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(advRowShape)
                        .background(ModdyColors.InputBg)
                        .clickable { showAdvanced = !showAdvanced }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Advanced (Java Executable / JVM Args / Window)",
                        color = ModdyColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = if (showAdvanced) ModdyIcons.ChevronUp else ModdyIcons.ChevronDown,
                        contentDescription = null,
                        tint = ModdyColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }

                if (showAdvanced) {
                    ModdyDropdown(
                        label = tr("detail.java_exec"),
                        options = uiState.jreList,
                        selectedOption = uiState.javaExecutable,
                        onSelect = onJavaChange,
                    )

                    ModdyTextField(
                        value = uiState.jvmArgs,
                        onValueChange = onJvmArgsChange,
                        label = tr("detail.jvm_args"),
                        monospace = true,
                    )

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ModdyTextField(
                            value = uiState.width,
                            onValueChange = onWidthChange,
                            label = "${tr("detail.resolution")} (W)",
                            placeholder = "Auto",
                            enabled = !uiState.fullWindow,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        ModdyTextField(
                            value = uiState.height,
                            onValueChange = onHeightChange,
                            label = "${tr("detail.resolution")} (H)",
                            placeholder = "Auto",
                            enabled = !uiState.fullWindow,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ModdyColors.InputBg)
                            .border(1.dp, ModdyColors.Border, RoundedCornerShape(8.dp))
                            .clickable { onToggleFullWindow(!uiState.fullWindow) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = tr("detail.fullscreen"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Switch(
                            checked = uiState.fullWindow,
                            onCheckedChange = onToggleFullWindow,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ModdyColors.TextPrimary,
                                checkedTrackColor = ModdyColors.Accent,
                                uncheckedThumbColor = ModdyColors.TextSecondary,
                                uncheckedTrackColor = ModdyColors.SurfaceElevated,
                                uncheckedBorderColor = ModdyColors.BorderStrong,
                            ),
                        )
                    }
                }
            }
        }

        // 4. Sticky Footer Bar
        val footerShape = RoundedCornerShape(12.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(footerShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.Border, footerShape)
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (canSave) ModdyColors.StatusReady else ModdyColors.Accent),
                )
                Text(
                    text = when {
                        isVersionLocked -> tr("common.loading")
                        !canSave -> tr("editor.validation_incomplete")
                        else -> "$effectiveName \u2022 MC $versionSummary \u2022 $loaderSummary \u2022 ${uiState.ramGb} GB"
                    },
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onCancel,
                )
                ModdyButton(
                    text = if (uiState.isEditing) tr("common.save_changes") else tr("editor.create_button"),
                    icon = ModdyIcons.Check,
                    variant = ModdyButtonVariant.Primary,
                    enabled = canSave,
                    onClick = onSave,
                )
            }
        }
    }
}

@Composable
internal fun InstanceSectionCard(
    title: String,
    description: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ModdyColors.SurfaceElevated.copy(alpha = 0.65f))
            .border(1.dp, ModdyColors.Border, shape)
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = ModdyColors.TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border.copy(alpha = 0.75f))
        content()
    }
}

@Composable
internal fun ModLoaderCardSelector(
    selectedLoader: ClientType,
    onSelect: (String) -> Unit,
    enabled: Boolean = true,
) {
    val cardShape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = tr("detail.modloader").uppercase(),
            color = ModdyColors.TextSecondary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SupportedModLoaders.forEach { loader ->
                val active = loader == selectedLoader
                val accent = loaderAccentColor(loader)
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(cardShape)
                        .background(
                            when {
                                active -> accent.copy(alpha = if (enabled) 0.16f else 0.08f)
                                hovered && enabled -> ModdyColors.SurfaceHover
                                else -> ModdyColors.InputBg
                            },
                        )
                        .border(
                            width = if (active) 1.5.dp else 1.dp,
                            color = when {
                                active -> if (enabled) accent else accent.copy(alpha = 0.45f)
                                hovered && enabled -> ModdyColors.BorderStrong
                                else -> ModdyColors.Border
                            },
                            shape = cardShape,
                        )
                        .hoverable(interaction)
                        .clickable(enabled = enabled) { onSelect(loader.name) }
                        .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (active) accent else accent.copy(alpha = 0.45f)),
                    )
                    Text(
                        text = loader.displayName,
                        color = if (active) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LoaderVersionSelectorBlock(
    loader: ClientType,
    entries: List<ModLoaderVersion>,
    selectedVersion: String,
    showUnstable: Boolean,
    hasUnstableBuilds: Boolean,
    loading: Boolean,
    enabled: Boolean,
    onSelectVersion: (String) -> Unit,
    onToggleUnstable: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val noBuilds = tr("editor.no_builds")
    val loadingLbl = tr("common.loading")
    val releaseTag = tr("loader.stability_release")
    val betaTag = tr("loader.stability_beta")
    val alphaTag = tr("loader.stability_alpha")

    fun formatEntry(entry: ModLoaderVersion): String {
        val tag = when (entry.stability) {
            LoaderVersionStability.RELEASE -> releaseTag
            LoaderVersionStability.BETA -> betaTag
            LoaderVersionStability.ALPHA -> alphaTag
        }
        return "${entry.version}  [$tag]"
    }

    val labeledToRaw = remember(entries, releaseTag, betaTag, alphaTag) {
        entries.associateBy { formatEntry(it) }
    }
    val selectedEntry = entries.firstOrNull { it.version == selectedVersion }
    val selectedDisplay = when {
        selectedEntry != null -> formatEntry(selectedEntry)
        selectedVersion.isNotBlank() -> selectedVersion
        loading -> loadingLbl
        else -> noBuilds
    }
    val dropdownOptions = if (entries.isNotEmpty()) {
        entries.map { formatEntry(it) }
    } else {
        listOf(if (loading) loadingLbl else noBuilds)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        ModdyDropdown(
            label = tr("editor.loader_version", loader.displayName),
            options = dropdownOptions,
            selectedOption = selectedDisplay,
            onSelect = { chosenLabel ->
                val raw = labeledToRaw[chosenLabel]?.version ?: chosenLabel.substringBefore("  [").trim()
                onSelectVersion(raw)
            },
            enabled = enabled && !loading && entries.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            selectedEntry?.let { entry ->
                val (badgeText, badgeColor) = when (entry.stability) {
                    LoaderVersionStability.RELEASE -> releaseTag to ModdyColors.StatusReady
                    LoaderVersionStability.BETA -> betaTag to ModdyColors.AccentBright
                    LoaderVersionStability.ALPHA -> alphaTag to ModdyColors.DangerBright
                }
                ModdyBadge(text = badgeText, accentColor = badgeColor)
            } ?: Spacer(Modifier.width(1.dp))

            if (hasUnstableBuilds || entries.any { it.stability != LoaderVersionStability.RELEASE }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = enabled) { onToggleUnstable(!showUnstable) }
                        .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (showUnstable) ModdyColors.AccentBright else ModdyColors.TextDim),
                    )
                    Text(
                        text = tr("loader.show_beta_toggle"),
                        color = if (showUnstable) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
internal fun VersionLockedBanner(
    reason: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ModdyColors.Accent.copy(alpha = 0.10f))
            .border(1.dp, ModdyColors.Accent.copy(alpha = 0.45f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = ModdyIcons.Warning,
                contentDescription = null,
                tint = ModdyColors.AccentBright,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = reason,
                color = ModdyColors.TextPrimary,
                fontSize = 11.5.sp,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(10.dp))
            ModdyButton(
                text = actionLabel,
                variant = ModdyButtonVariant.Secondary,
                onClick = onAction,
            )
        }
    }
}

@Composable
internal fun InstanceRamControl(
    ramGb: Int,
    onSelectRamGb: (Int) -> Unit,
) {
    val style = ModdyTheme.style
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val pillShape = RoundedCornerShape(style.badgeCornerRadiusDp.dp)
    val memProfile = remember { com.moddy.moddylauncher.core.system.SystemHardware.memoryProfile }
    val presets = remember(memProfile) { com.moddy.moddylauncher.core.system.SystemHardware.ramPresetsForHost(memProfile) }
    val minGb = memProfile.minAllocatableGb
    val maxGb = memProfile.maxAllocatableGb
    val clampedRam = com.moddy.moddylauncher.core.system.SystemHardware.clampRamGb(ramGb, memProfile)
    val isHighAllocation = clampedRam > memProfile.warningThresholdGb

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(boxShape)
            .background(ModdyColors.InputBg)
            .border(1.dp, if (isHighAllocation) ModdyColors.AccentBright.copy(alpha = 0.6f) else ModdyColors.Border, boxShape)
            .padding(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tr("epic.settings_ram_slider").uppercase(),
                    color = ModdyColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "Safe max: $maxGb GB of ${memProfile.totalPhysicalGb} GB total \u2022 Recommended: ${memProfile.recommendedGb} GB",
                    color = ModdyColors.TextDim,
                    fontSize = 11.sp,
                )
            }
            ModdyBadge(
                text = "$clampedRam GB",
                accentColor = if (isHighAllocation) ModdyColors.DangerBright else ModdyColors.Accent,
            )
        }
        Slider(
            value = clampedRam.toFloat(),
            onValueChange = { onSelectRamGb(it.roundToInt().coerceIn(minGb, maxGb)) },
            valueRange = minGb.toFloat()..maxGb.toFloat(),
            steps = (maxGb - minGb - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = ModdyColors.Accent,
                activeTrackColor = if (isHighAllocation) ModdyColors.DangerBright else ModdyColors.Accent,
                inactiveTrackColor = ModdyColors.Border,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (isHighAllocation) {
            Text(
                text = "Allocating more than ${memProfile.warningThresholdGb} GB on a ${memProfile.totalPhysicalGb} GB system may cause OS stuttering.",
                color = ModdyColors.AccentBright,
                fontSize = 11.sp,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            presets.forEach { gb ->
                val active = clampedRam == gb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(pillShape)
                        .background(if (active) ModdyColors.Accent.copy(alpha = 0.22f) else ModdyColors.SurfaceElevated)
                        .border(1.dp, if (active) ModdyColors.Accent else ModdyColors.Border, pillShape)
                        .clickable { onSelectRamGb(gb) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(vertical = 6.dp),
                ) {
                    Text(
                        text = "${gb}G",
                        color = if (active) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
internal fun EditorNavRailItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                when {
                    active -> ModdyColors.SurfaceElevated
                    hovered -> ModdyColors.SurfaceHover.copy(alpha = 0.65f)
                    else -> Color.Transparent
                },
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (active) ModdyColors.Accent else Color.Transparent),
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) ModdyColors.AccentBright else ModdyColors.TextSecondary,
            modifier = Modifier.size(16.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (active) ModdyColors.TextPrimary else ModdyColors.TextMenuIdle,
                fontSize = 12.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = ModdyColors.TextDim,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun EditorInlineErrorBanner(message: String) {
    val shape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ModdyColors.Danger.copy(alpha = 0.14f))
            .border(1.dp, ModdyColors.Danger.copy(alpha = 0.55f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = ModdyIcons.Warning,
            contentDescription = null,
            tint = ModdyColors.DangerBright,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = message,
            color = ModdyColors.DangerBright,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
