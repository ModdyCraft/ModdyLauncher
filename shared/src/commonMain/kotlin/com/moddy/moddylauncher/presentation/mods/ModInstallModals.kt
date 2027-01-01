package com.moddy.moddylauncher.presentation.mods

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ResourceCategoryOption
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.presentation.components.InstanceIconPicker
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyPanel
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.drawableForInstanceIcon
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun LoadingCompatibilityCard(
    resource: ModSearchItem,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(ModdyColors.PanelBg)
            .border(1.dp, ModdyColors.Accent.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RemoteResourceLogo(
                url = resource.iconUrl,
                fallbackLetter = resource.title,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resource.title,
                    color = ModdyColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (resource.resourceType == ResourceType.MODPACK) {
                        "Reading modpack metadata (version and loader)..."
                    } else {
                        "Checking compatible versions and mod loaders..."
                    },
                    color = ModdyColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        LinearProgressIndicator(
            color = ModdyColors.Accent,
            trackColor = ModdyColors.SurfaceElevated,
            modifier = Modifier.fillMaxWidth().height(3.dp),
        )
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            ModdyButton(text = tr("common.cancel"), variant = ModdyButtonVariant.Ghost, onClick = onCancel)
        }
    }
}

@Composable
internal fun SelectCompatibleInstanceModal(
    modal: InstallModalState.SelectInstance,
    onSelectInstance: (InstanceData) -> Unit,
    onCreateCompatible: () -> Unit,
    onDismiss: () -> Unit,
) {
    val compat = modal.compatibility
    val versionSummary = compat.supportedGameVersions
        .toList()
        .takeLast(4)
        .reversed()
        .joinToString(", ")
        .ifBlank { "Any version" }
    val loaderSummary = if (modal.resource.resourceType.requiresModLoader) {
        compat.supportedLoaders.joinToString(", ") { it.displayName }.ifBlank { "Fabric / Forge / NeoForge" }
    } else {
        "Vanilla or Modded"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(ModdyColors.PanelBg)
            .border(1.dp, ModdyColors.Accent.copy(alpha = 0.75f), RoundedCornerShape(3.dp))
            .padding(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                RemoteResourceLogo(
                    url = modal.resource.iconUrl,
                    fallbackLetter = modal.resource.title,
                    modifier = Modifier.size(42.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${tr("common.install").uppercase()} ${modal.resource.resourceType.displayName.uppercase()}",
                        color = ModdyColors.AccentBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp,
                    )
                    Text(
                        text = modal.resource.title,
                        color = ModdyColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = ModdyIcons.Close,
                contentDescription = tr("common.close"),
                tint = ModdyColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onDismiss)
                    .pointerHoverIcon(PointerIcon.Hand),
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Compatible with: $loaderSummary  \u2022  MC $versionSummary",
            color = ModdyColors.TextSecondary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)
        Spacer(Modifier.height(12.dp))

        if (modal.compatibleInstances.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Border, RoundedCornerShape(2.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = if (modal.totalInstanceCount == 0) {
                        "NO INSTANCES CREATED YET"
                    } else {
                        "NO COMPATIBLE INSTANCES"
                    },
                    color = ModdyColors.AccentBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "This resource requires $loaderSummary for Minecraft $versionSummary. Create a compatible instance to install it.",
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModdyButton(
                        text = tr("common.cancel"),
                        variant = ModdyButtonVariant.Secondary,
                        onClick = onDismiss,
                    )
                    ModdyButton(
                        text = tr("catalog.create_compatible"),
                        icon = ModdyIcons.Add,
                        variant = ModdyButtonVariant.Primary,
                        onClick = onCreateCompatible,
                    )
                }
            }
        } else {
            Text(
                text = "${tr("catalog.select_instance_title").uppercase()} (${modal.compatibleInstances.size})",
                color = ModdyColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
            )
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            ) {
                items(modal.compatibleInstances, key = { it.id }) { instance ->
                    val loaderLabel = ClientType.fromName(instance.clientFilter).displayName
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(ModdyColors.InputBg)
                            .border(1.dp, ModdyColors.Border, RoundedCornerShape(2.dp))
                            .clickable { onSelectInstance(instance) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Image(
                                painter = painterResource(drawableForInstanceIcon(instance.iconKey)),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(2.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = instance.instanceName,
                                    color = ModdyColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "MC ${instance.version}  \u2022  $loaderLabel",
                                    color = ModdyColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                        ModdyButton(
                            text = tr("common.install"),
                            icon = ModdyIcons.Download,
                            variant = ModdyButtonVariant.Primary,
                            onClick = { onSelectInstance(instance) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModdyButton(
                    text = "Create another instance",
                    icon = ModdyIcons.Add,
                    variant = ModdyButtonVariant.Ghost,
                    onClick = onCreateCompatible,
                )
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
internal fun CreateModpackInstanceModal(
    modal: InstallModalState.CreateModpackInstance,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onSelectMcVersion: (String) -> Unit,
    onSelectRelease: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val style = ModdyTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val loaderSummary = when {
        modal.loadingLoaderVersion -> "${modal.loader.displayName} (${tr("common.loading")})"
        modal.loaderVersion.isNotBlank() -> "${modal.loader.displayName} ${modal.loaderVersion}"
        else -> modal.loader.displayName
    }

    val mcOptions = modal.availableMcVersions.ifEmpty {
        listOf(modal.minecraftVersion.ifBlank { "1.21.4" })
    }
    val releaseLabels = modal.availableReleasesForMc.map { rel ->
        val sizePart = if (rel.sizeBytes > 0L) {
            " \u2022 ${com.moddy.moddylauncher.core.util.ByteFormatter.format(rel.sizeBytes)}"
        } else {
            ""
        }
        "${rel.versionName} (${rel.loader.displayName}$sizePart)"
    }
    val selectedReleaseIndex = modal.availableReleasesForMc
        .indexOfFirst { it.versionId == modal.selectedRelease?.versionId }
        .coerceAtLeast(0)
    val selectedReleaseLabel = releaseLabels.getOrNull(selectedReleaseIndex).orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(modalShape)
            .background(ModdyColors.PanelBg)
            .border(1.dp, ModdyColors.Accent.copy(alpha = 0.8f), modalShape)
            .padding(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                RemoteResourceLogo(
                    url = modal.modpack.iconUrl,
                    fallbackLetter = modal.modpack.title,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("modpack.modal_badge").uppercase(),
                        color = ModdyColors.AccentBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        text = modal.modpack.title,
                        color = ModdyColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = ModdyIcons.Close,
                contentDescription = tr("common.close"),
                tint = ModdyColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(enabled = !modal.creating, onClick = onDismiss)
                    .pointerHoverIcon(if (modal.creating) PointerIcon.Default else PointerIcon.Hand),
            )
        }

        Spacer(Modifier.height(14.dp))

        // Minecraft Version & Modpack Release Selectors
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ModdyDropdown(
                label = tr("modpack.mc_version_label"),
                options = mcOptions,
                selectedOption = modal.minecraftVersion.ifBlank { mcOptions.first() },
                onSelect = onSelectMcVersion,
                enabled = !modal.creating && mcOptions.size > 1,
                modifier = Modifier.weight(0.9f),
            )
            if (releaseLabels.isNotEmpty()) {
                ModdyDropdown(
                    label = tr("modpack.release_label"),
                    options = releaseLabels,
                    selectedOption = selectedReleaseLabel,
                    onSelect = { chosenLabel ->
                        val idx = releaseLabels.indexOf(chosenLabel)
                        modal.availableReleasesForMc.getOrNull(idx)?.let { rel ->
                            onSelectRelease(rel.versionId)
                        }
                    },
                    enabled = !modal.creating && releaseLabels.size > 1,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Resolved loader summary bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(boxShape)
                .background(ModdyColors.InputBg)
                .border(1.dp, ModdyColors.Border, boxShape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Text(
                text = tr("modpack.detected_loader"),
                color = ModdyColors.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = loaderSummary,
                color = ModdyColors.AccentBright,
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(12.dp))

        ModdyTextField(
            value = modal.instanceName,
            onValueChange = onNameChange,
            label = tr("modpack.instance_name_label"),
            placeholder = modal.modpack.title,
            enabled = !modal.creating,
        )

        Spacer(Modifier.height(10.dp))

        InstanceIconPicker(
            selectedKey = modal.iconKey,
            onSelect = { if (!modal.creating) onIconSelect(it) },
            previewSize = 52.dp,
            enabled = !modal.creating,
        )

        if (!modal.error.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = modal.error,
                color = ModdyColors.DangerBright,
                fontSize = 11.sp,
            )
        }

        if (modal.creating) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                color = ModdyColors.Accent,
                trackColor = ModdyColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr("modpack.creating_progress"),
                color = ModdyColors.TextSecondary,
                fontSize = 11.sp,
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            ModdyButton(
                text = tr("common.cancel"),
                variant = ModdyButtonVariant.Secondary,
                enabled = !modal.creating,
                onClick = onDismiss,
            )
            ModdyButton(
                text = if (modal.creating) tr("modpack.installing") else tr("modpack.create_install"),
                icon = ModdyIcons.Download,
                variant = ModdyButtonVariant.Primary,
                enabled = !modal.creating && !modal.loadingLoaderVersion,
                onClick = onConfirm,
            )
        }
    }
}
