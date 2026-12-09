package com.receiptsense.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.receiptsense.core.util.Money
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.CardShape
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.DollarAmountStyle
import com.receiptsense.ui.theme.LocalComfortableMode
import com.receiptsense.ui.theme.LocalDarkTheme
import com.receiptsense.ui.theme.LocalHighContrast
import com.receiptsense.ui.theme.OneUiCardRadius
import com.receiptsense.ui.theme.OneUiViewingTitleStyle
import com.receiptsense.ui.theme.extended

enum class PillTone { Success, Warning, Attention, Urgent, Expired, Neutral, Accent }

fun deadlineTone(daysLeft: Long): PillTone = when {
    daysLeft < 0 -> PillTone.Expired
    daysLeft <= 7 -> PillTone.Urgent
    daysLeft <= 14 -> PillTone.Attention
    daysLeft <= 60 -> PillTone.Warning
    else -> PillTone.Success
}

fun ScrollState.oneUiCollapseProgress(maxScrollPx: Float = 180f): Float =
    (value / maxScrollPx).coerceIn(0f, 1f)

fun LazyListState.oneUiCollapseProgress(maxScrollPx: Float = 180f): Float =
    if (firstVisibleItemIndex > 0) 1f else (firstVisibleItemScrollOffset / maxScrollPx).coerceIn(0f, 1f)

/**
 * Authentic Samsung One UI 9 Collapsing Viewing Header:
 * Expanded at rest with spacious top viewing room and bold 32sp Galaxy-style title;
 * smoothly collapses on scroll into a sleek pinned compact bar beside the action icons.
 */
@Composable
fun OneUiCollapsingHeader(
    title: String,
    subtitle: String? = null,
    collapseProgress: Float = 0f,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val progress = collapseProgress.coerceIn(0f, 1f)
    val viewingAreaHeight = lerp(74.dp, 0.dp, progress)
    val largeTitleAlpha = (1f - progress * 1.75f).coerceIn(0f, 1f)
    val compactTitleAlpha = ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (viewingAreaHeight > 0.5.dp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewingAreaHeight)
                    .padding(horizontal = Dimens.pageMargin)
                    .alpha(largeTitleAlpha),
                contentAlignment = Alignment.BottomStart,
            ) {
                Column(
                    modifier = Modifier.padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = OneUiViewingTitleStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = Dimens.pageMargin, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            ) {
                if (onBack != null) {
                    RoundIconButton(icon = AppIcons.back, label = "Back", onClick = onBack)
                }
                if (compactTitleAlpha > 0.02f) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(compactTitleAlpha),
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
                content = actions,
            )
        }

        if (progress > 0.4f) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = (progress - 0.4f) * 0.8f),
            )
        }
    }
}

/**
 * Samsung One UI 9 full-capsule status badge.
 */
@Composable
fun StatusPill(
    text: String,
    tone: PillTone = PillTone.Neutral,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.extended
    val container: Color
    val content: Color
    when (tone) {
        PillTone.Success -> {
            container = extended.successContainer
            content = extended.onSuccessContainer
        }
        PillTone.Warning -> {
            container = extended.warningContainer
            content = extended.onWarningContainer
        }
        PillTone.Attention -> {
            container = extended.attentionContainer
            content = extended.onAttentionContainer
        }
        PillTone.Urgent -> {
            container = extended.urgentContainer
            content = extended.onUrgentContainer
        }
        PillTone.Expired -> {
            container = scheme.error
            content = scheme.onError
        }
        PillTone.Accent -> {
            container = scheme.primaryContainer
            content = scheme.onPrimaryContainer
        }
        PillTone.Neutral -> {
            container = scheme.surfaceContainer
            content = scheme.onSurfaceVariant
        }
    }
    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 24.dp)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = maxLines,
                softWrap = maxLines > 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * One UI capsule FilterChip wrapper with guaranteed 48dp touch target.
 */
@Composable
fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shape = RoundedCornerShape(50),
        modifier = modifier,
    )
}

/**
 * Samsung One UI 9 continuous-corner (26dp) elevated card.
 * Borderless tonal hierarchy in standard Light/Dark; sharp 1.25dp outline in High-Contrast mode.
 */
@Composable
fun ElevatedCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(Dimens.gutterLg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(OneUiCardRadius)
    val highContrast = LocalHighContrast.current
    val border = if (highContrast) {
        BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            contentColor = contentColor,
            border = border,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            contentColor = contentColor,
            border = border,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/** Samsung One UI 9 grouped rounded-26dp list container. */
@Composable
fun InsetGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val highContrast = LocalHighContrast.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(OneUiCardRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = if (highContrast) {
            BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant)
        } else {
            null
        },
        shadowElevation = 0.dp,
    ) {
        Column { content() }
    }
}

@Composable
fun GroupDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = Dimens.gutterLg)
            .height(0.5.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp),
        ) {}
    }
}

/** Samsung Finder-style pill search bar with 48dp minimum height & clear button. */
@Composable
fun OemSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String = "oem_search_input",
    clearTestTag: String = "oem_search_clear",
    onSearch: (() -> Unit)? = null,
) {
    val isDark = LocalDarkTheme.current
    val highContrast = LocalHighContrast.current
    val container = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = if (highContrast) {
            BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant)
        } else {
            null
        },
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 18.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = AppIcons.search,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag(inputTestTag),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(clearTestTag),
                ) {
                    Icon(
                        imageVector = AppIcons.close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The text colour of a countdown, by its urgency tone: matching its bar, never colour alone. */
@Composable
fun countdownColor(tone: PillTone): Color = when (tone) {
    PillTone.Success -> MaterialTheme.extended.success
    PillTone.Warning -> MaterialTheme.extended.warning
    PillTone.Attention -> MaterialTheme.extended.attention
    PillTone.Urgent, PillTone.Expired -> MaterialTheme.colorScheme.error
    PillTone.Accent -> MaterialTheme.colorScheme.primary
    PillTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Visual countdown progress bar for return windows and warranties. */
@Composable
fun ProtectionProgressBar(
    progress: Float,
    tone: PillTone,
    modifier: Modifier = Modifier,
) {
    val extended = MaterialTheme.extended
    val scheme = MaterialTheme.colorScheme
    val barColor = when (tone) {
        PillTone.Success -> extended.success
        PillTone.Warning -> extended.warning
        PillTone.Attention -> extended.attention
        PillTone.Urgent, PillTone.Expired -> scheme.error
        PillTone.Accent -> scheme.primary
        PillTone.Neutral -> scheme.outline
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(barColor),
        )
    }
}

/** Samsung One UI squircle/circle icon badge used in Settings, Bento tiles, and lists. */
@Composable
fun OemIconBadge(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    isCircle: Boolean = false,
) {
    Surface(
        shape = if (isCircle) CircleShape else RoundedCornerShape(13.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(size * 0.54f))
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    onTrailingClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (trailing != null) {
            if (onTrailingClick != null) {
                androidx.compose.material3.TextButton(onClick = onTrailingClick) {
                    Text(
                        text = trailing,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Screen header used by destinations outside the top-level shell. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.pageMargin, vertical = Dimens.gutterSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                RoundIconButton(icon = AppIcons.back, label = "Back", onClick = onBack)
                Spacer(modifier = Modifier.size(Dimens.gutterSm))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
            content = actions,
        )
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
) {
    val highContrast = LocalHighContrast.current
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(size),
        shape = CircleShape,
        color = container,
        contentColor = tint,
        border = if (highContrast) {
            BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant)
        } else {
            null
        },
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    @DrawableRes illustrationRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.gutterXl, vertical = Dimens.section),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.gutterLg),
    ) {
        if (illustrationRes != null) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.size(width = 184.dp, height = 138.dp),
            ) {
                Image(
                    painter = painterResource(id = illustrationRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(76.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp))
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 320.dp),
            )
        }
        if (actionLabel != null && onAction != null) {
            PrimaryButton(label = actionLabel, onClick = onAction, icon = null)
        }
    }
}

/** Samsung One UI 9 full-capsule primary CTA button. */
@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val comfortable = LocalComfortableMode.current
    val buttonHeight = if (comfortable) 54.dp else Dimens.minTouchTarget
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(buttonHeight),
        shape = RoundedCornerShape(50),
        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.gutterXl),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm, Alignment.CenterHorizontally),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Samsung One UI 9 full-capsule secondary tonal button. */
@Composable
fun SecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val comfortable = LocalComfortableMode.current
    val buttonHeight = if (comfortable) 54.dp else Dimens.minTouchTarget
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(buttonHeight),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.gutterXl),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm, Alignment.CenterHorizontally),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Accessible 48dp circular completion button inspired by One UI Reminder. */
@Composable
fun CircularCheckButton(
    checked: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.extended
    Box(
        modifier = modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (checked) ext.successContainer else Color.Transparent,
            contentColor = if (checked) ext.onSuccessContainer else scheme.onSurfaceVariant,
            border = BorderStroke(
                width = 1.5.dp,
                color = if (checked) ext.success else scheme.outline.copy(alpha = 0.7f),
            ),
            modifier = Modifier.size(26.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (checked) {
                    Icon(
                        AppIcons.check,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

/** Amounts are always monospaced so columns line up when scanning a list. */
@Composable
fun AmountText(
    amountMinor: Long,
    currencyCode: String,
    modifier: Modifier = Modifier,
    style: TextStyle = DollarAmountStyle,
    color: Color = Color.Unspecified,
) {
    Text(
        text = Money.format(amountMinor, currencyCode),
        style = style,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun IconBubble(
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = content,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(size * 0.5f))
        }
    }
}

@Composable
fun Avatar(initials: String, seed: String, modifier: Modifier = Modifier) {
    val palette = listOf(
        Color(0xFF0376F2), Color(0xFF14B8A6), Color(0xFFF59E0B),
        Color(0xFF8B5CF6), Color(0xFF10B981), Color(0xFF6366F1),
    )
    val color = palette[(seed.hashCode() and 0x7FFFFFFF) % palette.size]
    Surface(
        modifier = modifier.size(Dimens.thumbSize),
        color = color.copy(alpha = 0.16f),
        contentColor = color,
        shape = RoundedCornerShape(16.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = initials, style = MaterialTheme.typography.titleSmall)
        }
    }
}

fun initialsOf(text: String): String {
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

@Composable
fun IconLabelRow(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.gutterSm),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = tint)
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = tint)
    }
}

@Composable
fun ToneIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = label)
    }
}

/**
 * Progressive-disclosure container matching Samsung One UI 9 expandable cards.
 */
@Composable
fun ExpandableSection(
    title: String,
    subtitle: String? = null,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(
        modifier = modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) {
        Surface(
            onClick = onToggle,
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = Dimens.gutterLg, vertical = Dimens.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) AppIcons.expandLess else AppIcons.expandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        androidx.compose.animation.AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Dimens.gutterLg, end = Dimens.gutterLg, bottom = Dimens.gutterLg),
                verticalArrangement = Arrangement.spacedBy(Dimens.gutterMd),
                content = content,
            )
        }
    }
}
