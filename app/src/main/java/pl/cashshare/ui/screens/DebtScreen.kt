package pl.cashshare.ui.screens

import kotlinx.coroutines.Dispatchers
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import pl.cashshare.ui.theme.animatedAmount
import pl.cashshare.ui.theme.popIn
import pl.cashshare.ui.theme.pressBounce
import pl.cashshare.util.Receipts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.cashshare.R
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.Repayment
import pl.cashshare.data.isSettled
import pl.cashshare.data.currentPayDeadline
import pl.cashshare.data.hasEnded
import pl.cashshare.data.hasPayWindow
import pl.cashshare.data.isOverdue
import pl.cashshare.data.nextInstalment
import pl.cashshare.data.paid
import pl.cashshare.data.periods
import pl.cashshare.data.progress
import pl.cashshare.data.remaining
import pl.cashshare.data.toDwr
import pl.cashshare.data.toEpochMillis
import pl.cashshare.data.toLocalDate
import pl.cashshare.data.total
import pl.cashshare.repository
import pl.cashshare.ui.components.Avatar
import pl.cashshare.ui.components.Confetti
import pl.cashshare.ui.components.DatePickerModal
import pl.cashshare.ui.components.DebtProgress
import pl.cashshare.ui.components.LabeledValue
import pl.cashshare.ui.components.SectionTitle
import pl.cashshare.util.Remind
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun DebtScreen(debtId: Long, onBack: () -> Unit, onEdit: () -> Unit, onOpenPerson: (Long) -> Unit) {
    val context = LocalContext.current
    val repo = context.repository
    val full by repo.debt(debtId).collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showPay by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confetti by remember { mutableIntStateOf(0) }
    var confirmForgive by remember { mutableStateOf(false) }
    var viewReceipt by remember { mutableStateOf(false) }
    var pendingPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }

    val f = full
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = pendingPhoto ?: return@rememberLauncherForActivityResult
        pendingPhoto = null
        val debt = f?.debt ?: return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.Main.immediate) {
            val saved = if (ok) Receipts.shrink(context, java.io.File(path)) else null
            if (saved != null) repo.setReceipt(debt, saved) else java.io.File(path).delete()
        }
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val debt = f?.debt ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch(Dispatchers.Main.immediate) { Receipts.import(context, uri)?.let { repo.setReceipt(debt, it) } }
    }
    fun capture() {
        val (file, uri) = Receipts.newCaptureTarget(context)
        pendingPhoto = file.absolutePath
        runCatching { takePhoto.launch(uri) }.onFailure { pendingPhoto = null; file.delete() }
    }
    fun pick() = pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = { Text(f?.debt?.title.orEmpty()) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                    },
                    actions = {
                        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, stringResource(R.string.edit)) }
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
                    },
                )
            },
            floatingActionButton = {
                val canPay = f != null && (f.toDwr().remaining > 0 || (f.debt.monthly && !f.debt.hasEnded()))
                if (canPay) {
                    ExtendedFloatingActionButton(
                        onClick = { showPay = true },
                        icon = { Icon(Icons.Default.Payments, null) },
                        text = { Text(stringResource(R.string.add_repayment)) },
                        modifier = Modifier.pressBounce(0.9f),
                    )
                }
            },
        ) { padding ->
            if (f == null) return@Scaffold
            val d = f.toDwr()
            val debt = f.debt
            val owe = debt.direction == Direction.I_OWE
            LazyColumn(
                contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (owe) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                        ),
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth().padding(16.dp).popIn(),
                    ) {
                        Column(Modifier.padding(24.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { onOpenPerson(f.person.id) },
                            ) {
                                Avatar(f.person.name, f.person.avatarPath, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    stringResource(if (owe) R.string.i_owe_person else R.string.person_owes_me, f.person.name),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.remaining), style = MaterialTheme.typography.labelLarge)
                            Text(
                                Money.format(animatedAmount(d.remaining), debt.currency),
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(16.dp))
                            DebtProgress(d.progress, thick = true)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.paid_value, Money.format(d.paid, debt.currency)), style = MaterialTheme.typography.bodyMedium)
                                Text("${(d.progress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            if (d.isSettled) {
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Celebration, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.fully_paid), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    ) {
                        LabeledValue(stringResource(R.string.total), Money.format(d.total, debt.currency))
                        if (debt.monthly) {
                            LabeledValue(stringResource(R.string.per_month), Money.format(debt.amountMinor, debt.currency))
                            LabeledValue(stringResource(R.string.months_charged), debt.periods().toString())
                            debt.nextInstalment()?.let { LabeledValue(stringResource(R.string.next_instalment), it.format(fmt)) }
                            debt.endDate?.let { LabeledValue(stringResource(R.string.last_instalment_label), it.toLocalDate().format(fmt)) }
                            if (debt.hasPayWindow) {
                                LabeledValue(stringResource(R.string.pay_window_label), stringResource(R.string.pay_window_value, debt.payFromDay!!, debt.payToDay!!))
                                debt.currentPayDeadline()?.let {
                                    LabeledValue(
                                        stringResource(R.string.pay_by),
                                        it.format(fmt),
                                        color = if (d.isOverdue) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified,
                                    )
                                }
                            }
                        }
                        debt.dueDate?.let { LabeledValue(stringResource(R.string.due_date), it.toLocalDate().format(fmt)) }
                        LabeledValue(stringResource(R.string.created), debt.createdAt.toLocalDate().format(fmt))
                    }
                }
                if (debt.note.isNotBlank()) {
                    item {
                        Text(
                            debt.note,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                }
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (!owe && d.remaining > 0) {
                            FilledTonalButton(onClick = {
                                val text = Remind.message(context, listOf(d))
                                val phone = f.person.phone
                                if (!phone.isNullOrBlank()) Remind.sms(context, phone, text) else Remind.share(context, text)
                            }) {
                                Icon(Icons.AutoMirrored.Filled.Message, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.remind))
                            }
                        }
                        if (d.remaining > 0) {
                            OutlinedButton(onClick = { confirmForgive = true }, modifier = Modifier.testTag("forgive")) {
                                Icon(Icons.Default.VolunteerActivism, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.forgive))
                            }
                        }
                        if (debt.monthly) {
                            OutlinedButton(onClick = {
                                scope.launch(Dispatchers.Main.immediate) {
                                    repo.saveDebt(debt.copy(endDate = if (!debt.hasEnded()) System.currentTimeMillis() else null))
                                }
                            }) {
                                Icon(if (!debt.hasEnded()) Icons.Default.EventBusy else Icons.Default.EventRepeat, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(if (!debt.hasEnded()) R.string.end_subscription else R.string.resume_subscription))
                            }
                        }
                    }
                }
                item { SectionTitle(stringResource(R.string.receipt)) }
                item {
                    val path = debt.receiptPath
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (path != null) {
                            ReceiptImage(
                                path = path,
                                maxSize = 900,
                                modifier = Modifier.fillMaxWidth().height(200.dp).clip(MaterialTheme.shapes.large)
                                    .clickable { viewReceipt = true }.popIn(),
                                crop = true,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { capture() }) {
                                Icon(Icons.Default.PhotoCamera, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(if (path == null) R.string.receipt_take else R.string.receipt_retake))
                            }
                            OutlinedButton(onClick = { pick() }) {
                                Icon(Icons.Default.PhotoLibrary, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.receipt_pick))
                            }
                            if (path != null) {
                                TextButton(onClick = { scope.launch(Dispatchers.Main.immediate) { repo.setReceipt(debt, null) } }) {
                                    Icon(Icons.Default.Delete, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.receipt_remove))
                                }
                            }
                        }
                    }
                }
                item { SectionTitle(stringResource(R.string.history)) }
                if (f.repayments.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.no_repayments),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                items(f.repayments.sortedByDescending { it.date }, key = { it.id }) { r ->
                    ListItem(
                        modifier = Modifier.animateItem(),
                        headlineContent = {
                            Text(
                                if (r.forgiven) stringResource(R.string.forgiven_value, Money.format(r.amountMinor, debt.currency))
                                else Money.format(r.amountMinor, debt.currency),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        supportingContent = {
                            Text(listOf(r.date.toLocalDate().format(fmt), r.note).filter { it.isNotBlank() }.joinToString(" · "))
                        },
                        leadingContent = {
                            Icon(
                                if (r.forgiven) Icons.Default.VolunteerActivism else Icons.Default.Payments, null,
                                tint = if (r.forgiven) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = {
                                scope.launch(Dispatchers.Main.immediate) {
                                    repo.deleteRepayment(r)
                                    val res = snackbar.showSnackbar(
                                        message = context.getString(R.string.repayment_removed),
                                        actionLabel = context.getString(R.string.undo),
                                        duration = SnackbarDuration.Short,
                                    )
                                    if (res == SnackbarResult.ActionPerformed) repo.restoreRepayment(r)
                                }
                            }) { Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.undo_repayment)) }
                        },
                    )
                }
            }
        }
        Confetti(confetti)
    }

    if (showPay && f != null) {
        val d = f.toDwr()
        PaymentDialog(
            remaining = d.remaining,
            currency = f.debt.currency,
            capAtRemaining = !f.debt.monthly,
            onDismiss = { showPay = false },
            onConfirm = { amount, date, note ->
                showPay = false
                scope.launch(Dispatchers.Main.immediate) {
                    val id = repo.addRepayment(Repayment(debtId = f.debt.id, amountMinor = amount, date = date.toEpochMillis(), note = note))
                    if (amount >= d.remaining && d.remaining > 0) confetti++
                    val res = snackbar.showSnackbar(
                        message = context.getString(R.string.repayment_added, Money.format(amount, f.debt.currency)),
                        actionLabel = context.getString(R.string.undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        repo.deleteRepayment(Repayment(id = id, debtId = f.debt.id, amountMinor = amount, date = date.toEpochMillis(), note = note))
                    }
                }
            },
        )
    }

    if (confirmForgive && f != null) {
        val d = f.toDwr()
        AlertDialog(
            onDismissRequest = { confirmForgive = false },
            icon = { Icon(Icons.Default.VolunteerActivism, null) },
            title = { Text(stringResource(R.string.forgive_title)) },
            text = { Text(stringResource(R.string.forgive_confirm, Money.format(d.remaining, f.debt.currency), f.person.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmForgive = false
                    scope.launch(Dispatchers.Main.immediate) {
                        val r = repo.forgive(d) ?: return@launch
                        confetti++
                        val res = snackbar.showSnackbar(
                            message = context.getString(R.string.forgiven_done),
                            actionLabel = context.getString(R.string.undo),
                            duration = SnackbarDuration.Short,
                        )
                        if (res == SnackbarResult.ActionPerformed) repo.deleteRepayment(r)
                    }
                }, modifier = Modifier.testTag("confirm_forgive")) { Text(stringResource(R.string.forgive)) }
            },
            dismissButton = { TextButton(onClick = { confirmForgive = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (viewReceipt && f?.debt?.receiptPath != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { viewReceipt = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize().clickable { viewReceipt = false }, contentAlignment = Alignment.Center) {
                ReceiptImage(path = f.debt.receiptPath, maxSize = 2000, modifier = Modifier.fillMaxSize().padding(8.dp), crop = false)
            }
        }
    }

    if (confirmDelete && f != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Default.Delete, null) },
            title = { Text(stringResource(R.string.delete_debt)) },
            text = { Text(stringResource(R.string.delete_debt_confirm, f.debt.title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch(Dispatchers.Main.immediate) {
                        repo.deleteDebt(f.debt)
                        onBack()
                    }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ReceiptImage(path: String, maxSize: Int, modifier: Modifier, crop: Boolean) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, path, maxSize) {
        value = Receipts.load(path, maxSize)?.asImageBitmap()
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = stringResource(R.string.receipt),
            contentScale = if (crop) ContentScale.Crop else ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh))
    }
}

@Composable
private fun PaymentDialog(
    remaining: Long,
    currency: String,
    capAtRemaining: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, LocalDate, String) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var pickDate by remember { mutableStateOf(false) }
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val amount = Money.parse(amountText)
    val tooMuch = capAtRemaining && amount != null && amount > remaining
    val valid = amount != null && amount > 0 && !tooMuch

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Payments, null) },
        title = { Text(stringResource(R.string.add_repayment)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                if (remaining > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SuggestionChip(
                            onClick = { amountText = Money.toInput(remaining) },
                            label = { Text(stringResource(R.string.pay_all)) },
                        )
                        if (remaining >= 200) {
                            SuggestionChip(
                                onClick = { amountText = Money.toInput(remaining / 2) },
                                label = { Text(stringResource(R.string.pay_half)) },
                            )
                        }
                    }
                }
                AssistChip(
                    onClick = { pickDate = true },
                    label = { Text(date.format(fmt)) },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, null) },
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.note_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(amount!!, date, note.trim()) }) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.save))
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
