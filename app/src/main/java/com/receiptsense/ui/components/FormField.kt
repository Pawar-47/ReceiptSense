package com.receiptsense.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.LocalDarkTheme

/**
 * Clean OEM inset text field with animated focus highlight, balanced light/dark contrast,
 * optional trailing accessory, and guaranteed 48dp touch height.
 */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    supportingText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    readOnly: Boolean = false,
    maxLines: Int = 1,
    inputTestTag: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val isDark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme

    val highContrast = com.receiptsense.ui.theme.LocalHighContrast.current
    val containerColor = if (focused) {
        scheme.surfaceContainerLowest
    } else if (isDark) {
        scheme.surfaceContainer
    } else {
        scheme.surfaceContainer
    }
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> scheme.primary
            highContrast -> scheme.outlineVariant
            isDark -> scheme.outlineVariant.copy(alpha = 0.4f)
            else -> androidx.compose.ui.graphics.Color.Transparent
        },
        animationSpec = tween(160),
        label = "formFieldBorder",
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (focused) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = containerColor,
            contentColor = scheme.onSurface,
            border = if (focused || highContrast || isDark) {
                BorderStroke(if (focused) 1.5.dp else 0.75.dp, borderColor)
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    readOnly = readOnly,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .onFocusChanged { focused = it.isFocused }
                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                        .padding(
                            start = Dimens.gutterMd,
                            end = if (trailing == null) Dimens.gutterMd else Dimens.gutterXs,
                            top = 13.dp,
                            bottom = 13.dp,
                        ),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = scheme.onSurface,
                    ),
                    singleLine = maxLines == 1,
                    maxLines = maxLines,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = if (maxLines > 1) ImeAction.Default else imeAction,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onImeAction?.invoke() },
                        onNext = { onImeAction?.invoke() },
                        onSearch = { onImeAction?.invoke() },
                    ),
                    cursorBrush = SolidColor(scheme.primary),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty() && placeholder.isNotEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.outline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                if (trailing != null) {
                    Box(modifier = Modifier.padding(end = 4.dp)) {
                        trailing()
                    }
                }
            }
        }
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}
