package com.receiptsense.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.receiptsense.core.util.Dates
import com.receiptsense.ui.icons.AppIcons
import com.receiptsense.ui.theme.Dimens
import com.receiptsense.ui.theme.LocalDarkTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A read-only date picker trigger matching FormField geometry, with full Dark/Light DatePickerDialog styling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    date: LocalDate?,
    onDateChange: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Not set",
    clearable: Boolean = true,
) {
    var showPicker by remember { mutableStateOf(false) }
    val isDark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme

    val highContrast = com.receiptsense.ui.theme.LocalHighContrast.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            onClick = { showPicker = true },
            shape = RoundedCornerShape(18.dp),
            color = scheme.surfaceContainer,
            contentColor = scheme.onSurface,
            border = if (highContrast || isDark) {
                BorderStroke(
                    if (highContrast) 1.25.dp else 0.75.dp,
                    scheme.outlineVariant.copy(alpha = if (highContrast) 1f else 0.45f),
                )
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = Dimens.gutterMd, end = Dimens.gutterXs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.gutterXs),
            ) {
                Text(
                    text = date?.let { Dates.format(it) } ?: placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (date == null) scheme.outline else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (clearable && date != null) {
                    IconButton(
                        onClick = { onDateChange(null) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            AppIcons.close,
                            contentDescription = "Clear $label",
                            modifier = Modifier.size(16.dp),
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    AppIcons.calendar,
                    contentDescription = "Pick $label",
                    modifier = Modifier
                        .padding(end = Dimens.gutterSm)
                        .size(18.dp),
                    tint = scheme.primary,
                )
            }
        }
    }

    if (showPicker) {
        val initial = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            colors = DatePickerDefaults.colors(containerColor = scheme.surfaceContainerLowest),
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            onDateChange(
                                Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate(),
                            )
                        }
                        showPicker = false
                    },
                ) { Text("Set date") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(containerColor = scheme.surfaceContainerLowest),
            )
        }
    }
}

/** Currencies commonly found on physical and digital receipts; supports full ISO formats underneath. */
val CURRENCY_CHOICES = listOf(
    "USD", "EUR", "GBP", "PKR", "INR", "CAD", "AUD", "CHF", "AED", "SAR", "JPY", "SGD", "HKD", "NZD", "ZAR", "BRL", "MXN",
)

@Composable
fun LabelValueRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
