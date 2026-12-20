package com.moddy.moddylauncher.presentation.instance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.presentation.components.InstanceIconPicker
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DSegmentedChoice
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel

private val SupportedModLoaders = listOf(
    ClientType.vanilla,
    ClientType.fabric,
    ClientType.forge,
    ClientType.neo_forge,
    ClientType.quilt,
)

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
        onVersionFilterChange = viewModel::setVersionFilter,
        onVersionChange = viewModel::setVersion,
        onJavaChange = viewModel::setJavaExecutable,
        onJvmArgsChange = viewModel::setJvmArgs,
        onWidthChange = viewModel::setWidth,
        onHeightChange = viewModel::setHeight,
        onToggleFullWindow = viewModel::toggleFullWindow,
        onToggleAdvanced = viewModel::toggleAdvanced,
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
    onVersionFilterChange: (String) -> Unit,
    onVersionChange: (String) -> Unit,
    onJavaChange: (String) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onToggleAdvanced: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    L4DPanel(
        title = if (uiState.isEditing) tr("editor.edit_title") else tr("editor.new_title"),
        subtitle = tr("editor.subtitle"),
        modifier = modifier,
        headerAction = {
            Icon(
                imageVector = L4DIcons.Close,
                contentDescription = tr("common.close"),
                tint = L4DColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onCancel)
                    .pointerHoverIcon(PointerIcon.Hand),
            )
        },
    ) {
        if (uiState.loading || uiState.loadingLoaderVersions) {
            LinearProgressIndicator(
                color = L4DColors.Accent,
                trackColor = L4DColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Spacer(Modifier.height(10.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Instance Icon Picker
            InstanceIconPicker(
                selectedKey = uiState.iconKey,
                onSelect = onIconSelect,
            )

            // 2. Instance Name
            L4DTextField(
                value = uiState.instanceName,
                onValueChange = onNameChange,
                label = tr("detail.instance_name"),
                placeholder = uiState.instanceNamePlaceholder,
            )

            // 3. Modloader Selector (Vanilla / Fabric / Forge / NeoForge / Quilt)
            L4DSegmentedChoice(
                label = tr("detail.modloader"),
                options = SupportedModLoaders.map { it.name to it.displayName },
                selectedKey = uiState.clientFilter.name,
                onSelect = onClientFilterChange,
            )

            // 4. Version Type + Version (side-by-side / compact)
            L4DSegmentedChoice(
                label = tr("detail.version_filter"),
                options = uiState.availableVersionTypes.map { it.name to it.displayName },
                selectedKey = uiState.versionFilter.name,
                onSelect = onVersionFilterChange,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DDropdown(
                    label = "Version de Minecraft",
                    options = uiState.versions,
                    selectedOption = uiState.version,
                    onSelect = onVersionChange,
                    enabled = !uiState.loading && uiState.versions.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )

                if (uiState.needsLoaderVersion) {
                    L4DDropdown(
                        label = "Version ${uiState.clientFilter.displayName}",
                        options = uiState.loaderVersions.ifEmpty {
                            listOf(if (uiState.loadingLoaderVersions) "Cargando..." else "Sin builds")
                        },
                        selectedOption = uiState.loaderVersion.ifBlank {
                            if (uiState.loadingLoaderVersions) "Cargando..." else "Sin builds"
                        },
                        onSelect = onLoaderVersionChange,
                        enabled = !uiState.loadingLoaderVersions && uiState.loaderVersions.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!uiState.error.isNullOrBlank()) {
                Text(
                    text = uiState.error,
                    color = L4DColors.DangerBright,
                    fontSize = 12.sp,
                )
            }

            // Collapsible Advanced Settings
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(L4DColors.SurfaceElevated.copy(alpha = 0.65f))
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
                    .clickable(onClick = onToggleAdvanced)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "OPCIONES AVANZADAS (JAVA, RAM, VENTANA)",
                    color = L4DColors.TextMenuIdle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Icon(
                    imageVector = if (uiState.showAdvanced) L4DIcons.ChevronUp else L4DIcons.ChevronDown,
                    contentDescription = null,
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }

            AnimatedVisibility(visible = uiState.showAdvanced) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(2.dp))
                        .background(L4DColors.InputBg.copy(alpha = 0.55f))
                        .border(1.dp, L4DColors.Border.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
                        .padding(12.dp),
                ) {
                    L4DDropdown(
                        label = "Java Runtime (JRE)",
                        options = uiState.jreList,
                        selectedOption = uiState.javaExecutable,
                        onSelect = onJavaChange,
                    )

                    L4DTextField(
                        value = uiState.jvmArgs,
                        onValueChange = onJvmArgsChange,
                        label = "Argumentos JVM",
                        monospace = true,
                    )

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        L4DTextField(
                            value = uiState.width,
                            onValueChange = onWidthChange,
                            label = "Ancho",
                            placeholder = "Auto",
                            enabled = !uiState.fullWindow,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        L4DTextField(
                            value = uiState.height,
                            onValueChange = onHeightChange,
                            label = "Alto",
                            placeholder = "Auto",
                            enabled = !uiState.fullWindow,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onToggleFullWindow(!uiState.fullWindow) }
                            .pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Checkbox(
                            checked = uiState.fullWindow,
                            onCheckedChange = onToggleFullWindow,
                            colors = CheckboxDefaults.colors(
                                checkedColor = L4DColors.Accent,
                                uncheckedColor = L4DColors.BorderStrong,
                                checkmarkColor = L4DColors.Background,
                            ),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Iniciar en pantalla completa",
                            color = L4DColors.TextPrimary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        val canSave = !uiState.loading &&
            !uiState.loadingLoaderVersions &&
            uiState.version.isNotBlank() &&
            (!uiState.needsLoaderVersion || uiState.loaderVersion.isNotBlank())

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        ) {
            L4DButton(
                text = "Cancelar",
                variant = L4DButtonVariant.Secondary,
                onClick = onCancel,
            )
            L4DButton(
                text = if (uiState.isEditing) "Guardar cambios" else "Crear instancia",
                variant = L4DButtonVariant.Primary,
                enabled = canSave,
                onClick = onSave,
            )
        }
    }
}
