package com.catflix.ui.settings.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.catflix.R
import com.catflix.data.live.GuideFormat
import com.catflix.data.live.LiveSourceKind
import com.catflix.data.live.LiveStatus
import com.catflix.data.local.LiveSourceEntity
import com.catflix.ui.components.EuthopiarGlassDialog
import com.catflix.ui.settings.components.OpenSettingsSectionHeader
import com.catflix.ui.settings.components.SettingsMetadataChip
import com.catflix.ui.settings.components.SettingsPillButton
import com.catflix.ui.settings.components.SettingsScaffold
import com.catflix.ui.settings.components.SettingsTokens
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import java.text.DateFormat
import java.util.Date

/**
 * Editor das fontes de canais.
 *
 * A página é só a lista; cada fonte abre num dialog de vidro, porque o cadastro
 * é curto (nome, tipo e até três URLs) e editar no meio da lista deixaria a
 * tela comprida demais com muitas fontes.
 */
@Composable
fun LiveSourcesSettingsPage(
    onBack: () -> Unit,
    viewModel: LiveSourcesViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val probe by viewModel.probe.collectAsStateWithLifecycle()

    var editing by remember { mutableStateOf<LiveSourceDraft?>(null) }
    var deleting by remember { mutableStateOf<LiveSourceEntity?>(null) }

    SettingsScaffold(
        title = stringResource(R.string.settings_page_live_sources_title),
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // Resumo da última importação: é aqui que o efeito de mexer nas fontes aparece.
        ImportStatusCard(status = status, onRefresh = {
            try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            viewModel.refreshNow()
        })

        OpenSettingsSectionHeader(title = "Fontes")

        if (sources.isEmpty()) {
            Text(
                text = "Nenhuma fonte cadastrada. Sem playlist ou catálogo, a aba TV ao vivo fica vazia.",
                style = AppTypography.bodyMedium.copy(color = EuthopiarColors.TextWhite54),
                modifier = Modifier.padding(vertical = Dimens.spacing12)
            )
        } else {
            sources.forEachIndexed { index, source ->
                SourceRow(
                    source = source,
                    isFirst = index == 0,
                    isLast = index == sources.lastIndex,
                    onEdit = {
                        viewModel.resetProbe()
                        editing = LiveSourceDraft.from(source)
                    },
                    onToggle = { enabled -> viewModel.setEnabled(source.id, enabled) },
                    onMoveUp = { viewModel.move(source.id, up = true) },
                    onMoveDown = { viewModel.move(source.id, up = false) },
                    onDelete = { deleting = source }
                )
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))

        SettingsPillButton(
            text = "Adicionar fonte",
            onClick = {
                viewModel.resetProbe()
                editing = LiveSourceDraft()
            },
            fillMaxWidth = true,
            hazeState = hazeState
        )

        Spacer(modifier = Modifier.height(Dimens.spacing24))
    }

    editing?.let { initial ->
        SourceEditorDialog(
            initial = initial,
            probe = probe,
            onTest = { current -> viewModel.test(current) },
            onDismiss = {
                viewModel.resetProbe()
                editing = null
            },
            onSave = { current ->
                viewModel.save(current) {
                    viewModel.resetProbe()
                    editing = null
                }
            }
        )
    }

    deleting?.let { source ->
        EuthopiarGlassDialog(
            title = "Apagar \"${source.name}\"?",
            message = "Os canais e a grade que vieram só desta fonte saem da lista na próxima atualização.",
            confirmText = "Apagar",
            dismissText = "Cancelar",
            icon = Icons.Outlined.Delete,
            isDestructive = true,
            onConfirm = {
                viewModel.delete(source.id)
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}

/** Resumo do que a última importação encontrou. */
@Composable
private fun ImportStatusCard(status: LiveStatus, onRefresh: () -> Unit) {
    val shape = RoundedCornerShape(SettingsTokens.RadiusPreviewCard)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.spacing24, bottom = Dimens.spacing8)
            .clip(shape)
            .background(SettingsTokens.GlassFillLcd, shape)
            .border(SettingsTokens.HairlineWidth, SettingsTokens.HairlineBorder, shape)
            .padding(Dimens.spacing16)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.LiveTv,
                contentDescription = null,
                tint = EuthopiarColors.TextWhite82,
                modifier = Modifier.size(Dimens.iconS)
            )
            Spacer(modifier = Modifier.width(Dimens.spacing8))
            Text(
                text = when (status) {
                    is LiveStatus.Idle -> "Aguardando a primeira importação"
                    is LiveStatus.Loading -> "Atualizando ${status.step}…"
                    is LiveStatus.Ready -> "${status.channels} canais · ${status.withGuide} com guia"
                    is LiveStatus.Failed -> "Falhou: ${status.message}"
                },
                style = AppTypography.bodyMedium.copy(color = EuthopiarColors.TextWhite96),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (status is LiveStatus.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.iconS),
                    strokeWidth = 2.dp,
                    color = EuthopiarColors.TextWhite82
                )
            } else {
                IconButton(onClick = onRefresh, modifier = Modifier.size(Dimens.minTouchTarget)) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Atualizar agora",
                        tint = EuthopiarColors.TextWhite82,
                        modifier = Modifier.size(Dimens.iconS)
                    )
                }
            }
        }

        val detail = when (status) {
            is LiveStatus.Ready -> buildString {
                append("${status.programs} programas")
                if (status.updatedAtMillis > 0L) {
                    append(" · ")
                    append(
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(status.updatedAtMillis))
                    )
                }
                status.failures.firstOrNull()?.let { append(" · falha: $it") }
            }
            is LiveStatus.Failed -> "Confira as URLs e teste cada fonte antes de salvar."
            else -> "Os canais aparecem na aba TV ao vivo."
        }
        Text(
            text = detail,
            style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite54),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Dimens.spacing4)
        )
    }
}

@Composable
private fun SourceRow(
    source: LiveSourceEntity,
    isFirst: Boolean,
    isLast: Boolean,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val kind = LiveSourceKind.fromStorage(source.kind)
    val shape = RoundedCornerShape(SettingsTokens.RadiusPreviewCard)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.spacing4)
            .clip(shape)
            .background(SettingsTokens.GlassFillLcd, shape)
            .border(SettingsTokens.HairlineWidth, SettingsTokens.HairlineBorder, shape)
            .padding(Dimens.spacing12)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClick = onEdit)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = source.name,
                        style = AppTypography.bodyLarge.copy(
                            color = if (source.enabled) EuthopiarColors.TextWhite96
                            else EuthopiarColors.TextWhite54,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(Dimens.spacing8))
                    SettingsMetadataChip(text = kindLabel(kind))
                }
                Text(
                    text = sourceSummary(source, kind),
                    style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite45),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                source.lastError?.takeIf { it.isNotBlank() }?.let { error ->
                    Text(
                        text = error,
                        style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite54),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = { onToggle(!source.enabled) },
                modifier = Modifier.size(Dimens.minTouchTarget)
            ) {
                EnabledBadge(enabled = source.enabled)
            }
        }

        Row(
            modifier = Modifier.padding(top = Dimens.spacing4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
        ) {
            RowAction(
                icon = Icons.Outlined.ArrowUpward,
                label = "Mover para cima",
                enabled = !isFirst,
                onClick = onMoveUp
            )
            RowAction(
                icon = Icons.Outlined.ArrowDownward,
                label = "Mover para baixo",
                enabled = !isLast,
                onClick = onMoveDown
            )
            RowAction(
                icon = Icons.Outlined.Edit,
                label = "Editar",
                enabled = true,
                onClick = onEdit
            )
            Spacer(modifier = Modifier.weight(1f))
            RowAction(
                icon = Icons.Outlined.Delete,
                label = "Apagar",
                enabled = true,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun EnabledBadge(enabled: Boolean) {
    val tint = if (enabled) EuthopiarColors.TextWhite96 else EuthopiarColors.TextWhite38
    Box(
        modifier = Modifier
            .size(Dimens.spacing24)
            .clip(CircleShape)
            .background(
                if (enabled) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                CircleShape
            )
            .border(
                SettingsTokens.HairlineWidth,
                if (enabled) SettingsTokens.HairlineBorderBright else SettingsTokens.HairlineBorder,
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (enabled) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Ativa",
                tint = tint,
                modifier = Modifier.size(Dimens.iconS)
            )
        }
    }
}

@Composable
private fun RowAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val tint = if (enabled) EuthopiarColors.TextWhite82 else EuthopiarColors.TextWhite38
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(Dimens.minTouchTarget)) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(Dimens.iconS)
        )
    }
}

private fun kindLabel(kind: LiveSourceKind?): String = when (kind) {
    LiveSourceKind.SAIMO -> "Saimo"
    LiveSourceKind.M3U -> "M3U"
    LiveSourceKind.GUIDE -> "Guia"
    null -> "?"
}

private fun sourceSummary(source: LiveSourceEntity, kind: LiveSourceKind?): String {
    val url = when (kind) {
        LiveSourceKind.SAIMO -> source.catalogUrl
        LiveSourceKind.M3U -> source.playlistUrl
        LiveSourceKind.GUIDE -> source.guideUrl
        null -> null
    }
    val hasGuide = kind != LiveSourceKind.GUIDE && !source.guideUrl.isNullOrBlank()
    return buildString {
        append(url?.substringAfter("://")?.take(48) ?: "sem endereço")
        if (hasGuide) append(" · com guia")
    }
}

/**
 * Dialog do editor.
 *
 * O teste nunca grava: ele só preenche o bloco de resultado, e o usuário decide
 * salvar. Sem isso, colar uma URL errada viraria uma fonte morta no banco, que
 * só se percebe quando a TV ao vivo atualiza.
 */
@Composable
private fun SourceEditorDialog(
    initial: LiveSourceDraft,
    probe: SourceProbeState,
    onTest: (LiveSourceDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: (LiveSourceDraft) -> Unit
) {
    var draft by remember(initial.id) { mutableStateOf(initial) }

    EuthopiarGlassDialog(
        title = if (draft.isNew) "Nova fonte" else "Editar fonte",
        message = "Uma fonte pode trazer canais (playlist M3U ou catálogo Saimo) e/ou o guia (XMLTV ou JSON).",
        confirmText = "Salvar",
        dismissText = "Cancelar",
        icon = Icons.Outlined.LiveTv,
        // O dialog já rola o próprio conteúdo, então o editor entra como prévia do item.
        itemPreview = {
            Column(modifier = Modifier.fillMaxWidth()) {
                EditorField(
                    label = "Nome",
                    value = draft.name,
                    placeholder = "IPTV Brasil",
                    hint = "Só aparece aqui, nas Configurações.",
                    onValueChange = { draft = draft.copy(name = it) }
                )

                KindSelector(
                    selected = draft.kind,
                    onSelect = { draft = draft.copy(kind = it) }
                )

                when (draft.kind) {
                    LiveSourceKind.SAIMO -> {
                        EditorField(
                            label = "Catálogo",
                            value = draft.catalogUrl,
                            placeholder = "https://…/catalogo.txt",
                            hint = "Lista de canais com logo e categoria.",
                            keyboard = KeyboardType.Uri,
                            onValueChange = { draft = draft.copy(catalogUrl = it) }
                        )
                        EditorField(
                            label = "Tabela de nomes",
                            value = draft.tablesUrl,
                            placeholder = "https://…/guia.txt",
                            hint = "Liga o nome do canal à chave da grade.",
                            keyboard = KeyboardType.Uri,
                            onValueChange = { draft = draft.copy(tablesUrl = it) }
                        )
                    }
                    LiveSourceKind.M3U -> {
                        EditorField(
                            label = "Playlist",
                            value = draft.playlistUrl,
                            placeholder = "https://…/lista.m3u",
                            hint = "Aceita M3U e M3U8 com #EXTINF.",
                            keyboard = KeyboardType.Uri,
                            onValueChange = { draft = draft.copy(playlistUrl = it) }
                        )
                    }
                    LiveSourceKind.GUIDE -> Unit
                }

                // Campo de guia só aparece quando o tipo é GUIDE.
                if (draft.kind == LiveSourceKind.GUIDE) {
                    EditorField(
                        label = "Guia",
                        value = draft.guideUrl,
                        placeholder = "https://…/epg.xml.gz",
                        hint = "Sem guia, os canais aparecem como \"sem guia\".",
                        keyboard = KeyboardType.Uri,
                        onValueChange = { value ->
                            draft = draft.copy(
                                guideUrl = value,
                                guideFormat = if (draft.guideUrl.isBlank() && value.isNotBlank()) {
                                    GuideFormat.infer(value)
                                } else {
                                    draft.guideFormat
                                }
                            )
                        }
                    )
                }

                if (draft.kind == LiveSourceKind.GUIDE || draft.guideUrl.isNotBlank()) {
                    FormatSelector(
                        selected = draft.guideFormat,
                        onSelect = { draft = draft.copy(guideFormat = it) }
                    )
                }

                Spacer(modifier = Modifier.height(Dimens.spacing16))

                SettingsPillButton(
                    text = if (probe is SourceProbeState.Running) "Testando…" else "Testar conexão",
                    onClick = { onTest(draft) },
                    isLoading = probe is SourceProbeState.Running,
                    enabled = draft.canSave,
                    fillMaxWidth = true
                )

                AnimatedVisibility(
                    visible = probe != SourceProbeState.Idle,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(snap()) + shrinkVertically(snap())
                ) {
                    ProbeResult(probe = probe)
                }
            }
        },
        onConfirm = { if (draft.canSave) onSave(draft) },
        onDismiss = onDismiss
    )
}

@Composable
private fun ProbeResult(probe: SourceProbeState) {
    val icon: ImageVector
    val text: String
    when (probe) {
        is SourceProbeState.Running -> {
            icon = Icons.Outlined.Refresh
            text = "Baixando a fonte…"
        }
        is SourceProbeState.Done -> {
            val found = probe.probe
            if (found.isEmpty) {
                icon = Icons.Outlined.ErrorOutline
                text = "Nada encontrado: confira o endereço antes de salvar."
            } else {
                icon = Icons.Outlined.Check
                text = buildString {
                    if (found.channels > 0) append("${found.channels} canais")
                    if (found.channels > 0 && found.programs > 0) append(" · ")
                    if (found.programs > 0) append("${found.programs} programas")
                    found.notes.firstOrNull()?.let { append("\n$it") }
                }
            }
        }
        is SourceProbeState.Failed -> {
            icon = Icons.Outlined.ErrorOutline
            text = probe.message
        }
        SourceProbeState.Idle -> return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.spacing8),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = EuthopiarColors.TextWhite72,
            modifier = Modifier.size(Dimens.iconS)
        )
        Spacer(modifier = Modifier.width(Dimens.spacing8))
        Text(
            text = text,
            style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite72)
        )
    }
}

@Composable
private fun KindSelector(selected: LiveSourceKind, onSelect: (LiveSourceKind) -> Unit) {
    EditorLabel(text = "Tipo")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
    ) {
        Segment(
            text = "Saimo",
            selected = selected == LiveSourceKind.SAIMO,
            onClick = { onSelect(LiveSourceKind.SAIMO) },
            modifier = Modifier.weight(1f)
        )
        Segment(
            text = "M3U",
            selected = selected == LiveSourceKind.M3U,
            onClick = { onSelect(LiveSourceKind.M3U) },
            modifier = Modifier.weight(1f)
        )
        Segment(
            text = "Só guia",
            selected = selected == LiveSourceKind.GUIDE,
            onClick = { onSelect(LiveSourceKind.GUIDE) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FormatSelector(selected: GuideFormat, onSelect: (GuideFormat) -> Unit) {
    EditorLabel(text = "Formato do guia")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
    ) {
        Segment(
            text = "XMLTV",
            selected = selected == GuideFormat.XMLTV,
            onClick = { onSelect(GuideFormat.XMLTV) },
            modifier = Modifier.weight(1f)
        )
        Segment(
            text = "JSON",
            selected = selected == GuideFormat.JSON,
            onClick = { onSelect(GuideFormat.JSON) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun Segment(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(SettingsTokens.RadiusControl)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                shape
            )
            .border(
                SettingsTokens.HairlineWidth,
                if (selected) SettingsTokens.HairlineBorderBright else SettingsTokens.HairlineBorder,
                shape
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = Dimens.spacing8),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = AppTypography.bodyMedium.copy(
                color = if (selected) EuthopiarColors.TextWhite96 else EuthopiarColors.TextWhite54,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun EditorLabel(text: String) {
    Text(
        text = text,
        style = AppTypography.labelSmall.copy(color = EuthopiarColors.TextWhite45),
        modifier = Modifier.padding(top = Dimens.spacing12, bottom = Dimens.spacing4)
    )
}

@Composable
private fun EditorField(
    label: String,
    value: String,
    placeholder: String,
    hint: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    onValueChange: (String) -> Unit
) {
    EditorLabel(text = label)
    val shape = RoundedCornerShape(SettingsTokens.RadiusControl)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f), shape)
            .border(SettingsTokens.HairlineWidth, SettingsTokens.HairlineBorder, shape)
            .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8)
    ) {
        if (value.isBlank()) {
            Text(
                text = placeholder,
                style = AppTypography.bodyMedium.copy(color = EuthopiarColors.TextWhite38),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = AppTypography.bodyMedium.copy(color = EuthopiarColors.TextWhite96),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
    }
    hint?.let {
        Text(
            text = it,
            style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite45),
            modifier = Modifier.padding(top = Dimens.spacing4)
        )
    }
}
