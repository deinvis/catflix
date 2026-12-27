package com.catflix.ui.settings.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.catflix.data.preferences.GlassStyle
import com.catflix.data.stremio.StremioStoreAddon
import com.catflix.ui.components.EuthopiarGlassDialog
import com.catflix.ui.components.EuthopiarSheetDragHandle
import com.catflix.ui.settings.plugins.PluginsGlassToggle
import com.catflix.ui.settings.plugins.PluginsGlassTokens
import com.catflix.ui.settings.plugins.pluginsPressable
import com.catflix.ui.settings.plugins.pluginsRowGlass
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.ApplyWindowBlurEffect
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.EuthopiarGlassTokens
import com.catflix.ui.theme.LocalAmoledMode
import com.catflix.ui.theme.LocalGlassStyle
import com.catflix.ui.theme.LocalReduceMotion
import com.catflix.ui.theme.LocalUiBlurEnabled
import com.catflix.ui.theme.ShapeCard
import com.catflix.ui.theme.ShapeFull
import com.catflix.ui.theme.ShapeSheet
import com.catflix.ui.theme.adaptiveHorizontalSafePadding
import com.catflix.ui.theme.isLowEndHardware
import com.catflix.ui.theme.rememberIsSheetDismissing

/**
 * Detalhes de um addon da loja, com instalação e remoção.
 *
 * A remoção pede confirmação em diálogo de vidro e, quando a conta Stremio está
 * conectada, a mudança é propagada para a nuvem pelo [com.catflix.data.stremio.StremioSyncManager].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StremioAddonDetailSheet(
    addon: StremioStoreAddon,
    isInstalled: Boolean,
    isInstalling: Boolean,
    isDubbed: Boolean,
    canToggleDubbed: Boolean,
    onToggleDubbed: () -> Unit,
    onInstall: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val reduceMotion = LocalReduceMotion.current
    val isLowEnd = androidx.compose.ui.platform.LocalContext.current.isLowEndHardware()
    val effectiveBlur = uiBlurEnabled && !isLowEnd

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isDescriptionExpanded by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    val containerBg = EuthopiarGlassTokens.resolveSheetContainerColor(
        isLiquidGlass = isLiquidGlass,
        isAmoled = isAmoled,
        blurEnabled = effectiveBlur
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = Dimens.maxSheetWidth,
        shape = ShapeSheet,
        containerColor = containerBg,
        tonalElevation = 0.dp,
        scrimColor = if (isLiquidGlass) Color.Black.copy(alpha = 0.42f)
        else Color.Black.copy(alpha = EuthopiarGlassTokens.ScrimAlpha),
        dragHandle = {
            EuthopiarSheetDragHandle(isLiquidGlass = isLiquidGlass, isAmoled = isAmoled)
        }
    ) {
        val isDismissingSheet = rememberIsSheetDismissing(sheetState)
        ApplyWindowBlurEffect(enabled = effectiveBlur, dismissing = isDismissingSheet)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .adaptiveHorizontalSafePadding(
                    baseStart = Dimens.spacing20,
                    baseEnd = Dimens.spacing20,
                    includeRailClearance = false
                )
                .padding(vertical = Dimens.spacing8)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing16)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing16),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .pluginsRowGlass(shape = ShapeCard),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!addon.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = addon.logoUrl,
                                contentDescription = addon.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Extension,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(Dimens.iconL)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing2)
                    ) {
                        Text(
                            text = addon.name,
                            style = AppTypography.headlineSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${addon.category} · v${addon.version}",
                            style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite54)
                        )
                    }
                }

                // Status pill
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isInstalled) Color.White.copy(alpha = 0.10f)
                            else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            PluginsGlassTokens.HairlineWidth,
                            PluginsGlassTokens.HairlineBorder,
                            CircleShape
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (isInstalled) Color.White else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isInstalled) "Instalado no Catflix" else "Não instalado",
                        style = AppTypography.labelSmall.copy(color = Color.White.copy(alpha = 0.82f))
                    )
                }

                // Conteúdo dublado (PT-BR) — seção própria abaixo do status
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeCard)
                        .background(PluginsGlassTokens.GlassFill)
                        .border(
                            PluginsGlassTokens.HairlineWidth,
                            PluginsGlassTokens.HairlineBorder,
                            ShapeCard
                        )
                        .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing2)
                    ) {
                        Text(
                            text = "Fornece conteúdo dublado (PT-BR)",
                            style = AppTypography.bodyMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                !canToggleDubbed -> "Instale o addon para marcar"
                                isDubbed -> "Fontes deste addon têm prioridade dublada"
                                else -> "Fontes tratadas como legendadas"
                            },
                            style = AppTypography.labelSmall.copy(color = EuthopiarColors.TextWhite54),
                            maxLines = 2
                        )
                    }
                    PluginsGlassToggle(
                        checked = isDubbed,
                        enabled = canToggleDubbed,
                        onCheckedChange = { onToggleDubbed() }
                    )
                }

                // Description
                if (addon.description.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing4)) {
                        Text(
                            text = addon.description,
                            style = AppTypography.bodyMedium.copy(color = EuthopiarColors.TextWhite82),
                            maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (addon.description.length > 160) {
                            Text(
                                text = if (isDescriptionExpanded) "Ver menos" else "Ver mais",
                                style = AppTypography.labelSmall.copy(color = Color.White),
                                modifier = Modifier
                                    .pluginsPressable(scaleDown = 0.98f) {
                                        isDescriptionExpanded = !isDescriptionExpanded
                                    }
                                    .padding(vertical = Dimens.spacing4)
                            )
                        }
                    }
                }

                // Types
                if (addon.types.isNotEmpty()) {                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                        Text(
                            text = "TIPOS SUPORTADOS",
                            style = AppTypography.labelSmall.copy(color = PluginsGlassTokens.TextTertiary),
                            fontSize = 11.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScrollSafe(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            addon.types.take(6).forEach { type ->
                                Box(
                                    modifier = Modifier
                                        .height(Dimens.spacing32)
                                        .clip(CircleShape)
                                        .background(PluginsGlassTokens.GlassFill)
                                        .border(
                                            PluginsGlassTokens.HairlineWidth,
                                            PluginsGlassTokens.HairlineBorder,
                                            CircleShape
                                        )
                                        .padding(horizontal = Dimens.spacing12),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = type.replaceFirstChar { it.uppercase() },
                                        style = AppTypography.labelSmall.copy(color = Color.White),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Manifest URL
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                    Text(
                        text = "MANIFEST URL",
                        style = AppTypography.labelSmall.copy(color = PluginsGlassTokens.TextTertiary),
                        fontSize = 11.sp
                    )
                    Text(
                        text = addon.manifestUrl,
                        style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite54),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing16))

            // Actions
            if (isInstalled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .pluginsPressable(scaleDown = 0.97f) { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .clip(ShapeFull)
                                .background(PluginsGlassTokens.GlassFill)
                                .border(
                                    PluginsGlassTokens.HairlineWidth,
                                    PluginsGlassTokens.HairlineBorder,
                                    ShapeFull
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Fechar",
                                style = AppTypography.bodyMedium.copy(color = Color.White),
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .pluginsPressable(scaleDown = 0.97f) {
                                try {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } catch (_: Exception) {}
                                showRemoveConfirm = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .clip(ShapeFull)
                                .background(PluginsGlassTokens.GlassFill)
                                .border(
                                    PluginsGlassTokens.HairlineWidth,
                                    PluginsGlassTokens.HairlineBorder,
                                    ShapeFull
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(Dimens.iconS)
                                )
                                Text(
                                    text = "Remover",
                                    style = AppTypography.bodyMedium.copy(color = Color.White),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .pluginsPressable(
                            enabled = !isInstalling,
                            scaleDown = 0.97f,
                            onClick = {
                                try {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                } catch (_: Exception) {}
                                onInstall()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.buttonHeight)
                            .clip(ShapeFull)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            if (isInstalling) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(Dimens.iconS),
                                    color = PluginsGlassTokens.TextDark,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    tint = PluginsGlassTokens.TextDark,
                                    modifier = Modifier.size(Dimens.iconS)
                                )
                            }
                            Text(
                                text = if (isInstalling) "Instalando…" else "Instalar no Catflix",
                                style = AppTypography.bodyMedium.copy(
                                    color = PluginsGlassTokens.TextDark,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRemoveConfirm) {
        EuthopiarGlassDialog(
            title = "Remover ${addon.name}?",
            message = "O addon será removido do Catflix e, se sua conta Stremio estiver conectada, também da sua coleção no Stremio.",
            confirmText = "Remover",
            dismissText = "Cancelar",
            icon = Icons.Outlined.DeleteOutline,
            isDestructive = true,
            onConfirm = {
                showRemoveConfirm = false
                onUninstall()
                onDismiss()
            },
            onDismiss = { showRemoveConfirm = false }
        )
    }
}

@Composable
private fun Modifier.horizontalScrollSafe(): Modifier =
    this.then(Modifier.wrapContentWidth())

private fun Modifier.wrapContentWidth(): Modifier = this
