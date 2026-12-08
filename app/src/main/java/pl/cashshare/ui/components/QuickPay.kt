package pl.cashshare.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.cashshare.R
import pl.cashshare.data.DebtWithRepayments
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.isSettled
import pl.cashshare.data.remaining
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Dialog for recording one transfer to/from a person. The amount is spread over that person's
 * open debts (earliest due first).
 */
@Composable
fun QuickPayDialog(
    personName: String,
    direction: Int,
    debts: List<DebtWithRepayments>,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onDetails: (() -> Unit)?,
    onConfirm: (currency: String, amount: Long, date: LocalDate, note: String) -> Unit,
) {
    val open = debts.filter { it.debt.direction == direction && !it.isSettled && it.remaining > 0 }
    val byCurrency = open.groupBy { it.debt.currency }.mapValues { (_, l) -> l.sumOf { it.remaining } }
    val currencies = byCurrency.keys.sortedWith(compareBy({ it != defaultCurrency }, { it }))
    var currency by remember { mutableStateOf(currencies.firstOrNull() ?: defaultCurrency) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var pickDate by remember { mutableStateOf(false) }
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val remaining = byCurrency[currency] ?: 0L
    val amount = Money.parse(amountText)
    val tooMuch = amount != null && amount > remaining
    val valid = amount != null && amount > 0 && !tooMuch

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Payments, null) },
        title = {
            Text(
                stringResource(
                    if (direction == Direction.I_OWE) R.string.quick_pay_i_owe else R.string.quick_pay_owed,
                    personName,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (currencies.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        currencies.forEach { c ->
                            FilterChip(
                                selected = c == currency,
                                onClick = { currency = c },
                                label = { Text(c) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.amount)) },
                    suffix = { Text(Money.symbol(currency)) },
                    isError = tooMuch,
                    supportingText = {
                        Text(
                            if (tooMuch) stringResource(R.string.amount_too_big)
                            else stringResource(R.string.remaining_value, Money.format(remaining, currency)),
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SuggestionChip(
                        onClick = { amountText = Money.toInput(remaining) },
                        label = { Text(stringResource(R.string.pay_all)) },
                    )
                    AssistChip(
                        onClick = { pickDate = true },
                        label = { Text(date.format(fmt)) },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, null) },
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.note_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (open.size > 1) {
                    Text(
                        stringResource(R.string.quick_pay_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onDetails != null) {
                    TextButton(onClick = onDetails) { Text(stringResource(R.string.show_details)) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(currency, amount!!, date, note.trim()) }) {
                Icon(Icons.Default.Check, null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (pickDate) {
        DatePickerModal(date, onDismiss = { pickDate = false }) {
            pickDate = false
            if (it != null) date = it
        }
    }
}
