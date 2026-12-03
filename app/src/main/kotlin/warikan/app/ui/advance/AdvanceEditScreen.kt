package warikan.app.ui.advance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import warikan.app.data.ReceiptStore
import warikan.app.ui.errorMessage
import warikan.app.ui.fullLabel
import warikan.app.ui.nameOf
import warikan.app.ui.yen
import warikan.domain.Advance
import warikan.domain.AdvanceInput
import warikan.domain.AdvanceResult
import warikan.domain.Bearers
import warikan.domain.Event
import warikan.domain.ParticipantId
import java.time.LocalDate

private const val MILLIS_PER_DAY = 86_400_000L

/** 立替の入力・編集画面（S6）。 */
@Composable
fun AdvanceEditScreen(viewModel: AdvanceEditViewModel, receipts: ReceiptStore, onClose: () -> Unit) {
    val event = viewModel.event.collectAsStateWithLifecycle().value
    val closed by viewModel.closed.collectAsStateWithLifecycle()
    LaunchedEffect(closed) { if (closed) onClose() }
    if (event == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    AdvanceForm(event, viewModel, receipts, onClose)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AdvanceForm(event: Event, viewModel: AdvanceEditViewModel, receipts: ReceiptStore, onClose: () -> Unit) {
    val entry = remember { viewModel.entryOf(event) }
    val error by viewModel.error.collectAsStateWithLifecycle()
    val allIds = event.participants.map { it.id }

    // 画面回転でも消えないよう、保存できる形（文字列・数値）で持つ
    var amountText by rememberSaveable { mutableStateOf(entry?.advance?.amount?.toString() ?: "") }
    var title by rememberSaveable { mutableStateOf(entry?.title ?: "") }
    var payerId by rememberSaveable {
        mutableStateOf(entry?.advance?.payer?.value ?: allIds.singleOrNull()?.value)
    }
    var bearerIds by rememberSaveable {
        mutableStateOf((entry?.advance?.bearers ?: allIds.toSet()).joinToString(",") { it.value })
    }
    var epochDay by rememberSaveable { mutableLongStateOf((entry?.date ?: viewModel.today).toEpochDay()) }
    var receipt by rememberSaveable { mutableStateOf(entry?.receipt) }
    var pendingCapture by rememberSaveable { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showReceipt by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val bearers = bearerIds.split(",").filter { it.isNotEmpty() }.map(::ParticipantId).toSet()
    val amount = amountText.toIntOrNull()
    val payer = payerId?.let(::ParticipantId)
    val canSave = amount != null && payer != null && bearers.isNotEmpty()

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val captured = pendingCapture ?: return@rememberLauncherForActivityResult
        if (success) receipt = captured else receipts.delete(captured)
        pendingCapture = null
    }

    fun save() {
        if (amount == null || payer == null) return
        viewModel.save(
            AdvanceInput(
                amount = amount,
                payer = payer,
                bearers = if (bearers == allIds.toSet()) Bearers.All else Bearers.Only(bearers),
                date = LocalDate.ofEpochDay(epochDay),
                title = title.trim(),
                receipt = receipt,
            ),
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (entry == null) "立替を追加" else "立替を編集") },
                navigationIcon = { IconButton(onClick = onClose) { Text("✕", style = MaterialTheme.typography.titleLarge) } },
                actions = { TextButton(onClick = ::save, enabled = canSave) { Text("保存") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { text -> amountText = text.filter(Char::isDigit).take(7) },
                label = { Text("金額（円）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.End),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("名目") },
                placeholder = { Text("例：1日目夕食") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Label("支払者（1人）")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                event.participants.forEach { p ->
                    FilterChip(selected = payerId == p.id.value, onClick = { payerId = p.id.value }, label = { Text(p.name) })
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("負担者")
                FilterChip(
                    selected = bearers == allIds.toSet(),
                    onClick = {
                        bearerIds = if (bearers == allIds.toSet()) "" else allIds.joinToString(",") { it.value }
                    },
                    label = { Text("全員") },
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                event.participants.forEach { p ->
                    FilterChip(
                        selected = p.id in bearers,
                        onClick = {
                            val next = if (p.id in bearers) bearers - p.id else bearers + p.id
                            // 参加者の並び順を保つ
                            bearerIds = allIds.filter { it in next }.joinToString(",") { it.value }
                        },
                        label = { Text(p.name) },
                    )
                }
            }
            if (amount != null && payer != null && bearers.isNotEmpty()) {
                Breakdown(event, amount, payer, bearers)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { showDatePicker = true }) { Text("📅 ${LocalDate.ofEpochDay(epochDay).fullLabel()}") }
                OutlinedButton(onClick = {
                    val (path, uri) = receipts.newCapture()
                    pendingCapture = path
                    camera.launch(uri)
                }) { Text(if (receipt == null) "📷 レシートを撮る" else "📷 撮り直す") }
            }
            receipt?.let { path ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReceiptImage(receipts, path, maxSize = 300, modifier = Modifier.size(96.dp).clickable { showReceipt = true })
                    TextButton(onClick = { receipt = null }) { Text("レシートを外す") }
                }
            }

            if (entry != null) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text("この立替を削除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = epochDay * MILLIS_PER_DAY)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { epochDay = it / MILLIS_PER_DAY }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("キャンセル") } },
        ) { DatePicker(state) }
    }

    if (showReceipt) {
        receipt?.let { path ->
            Dialog(onDismissRequest = { showReceipt = false }) {
                ReceiptImage(receipts, path, maxSize = 2000, modifier = Modifier.fillMaxWidth().clickable { showReceipt = false })
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text("この立替を削除しますか？") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.delete() }) { Text("削除") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("キャンセル") } },
        )
    }

    error?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            confirmButton = { TextButton(onClick = viewModel::dismissError) { Text("OK") } },
            text = { Text(errorMessage(it)) },
        )
    }
}

/** 入力中の立替で、誰がいくら負担するかを示す。 */
@Composable
private fun Breakdown(event: Event, amount: Int, payer: ParticipantId, bearers: Set<ParticipantId>) {
    val advance = (Advance.of(amount, payer, bearers) as? AdvanceResult.Created)?.advance ?: return
    val shares = advance.shares
    val others = shares.filterKeys { it != payer }
    val lines = buildList {
        if (others.isNotEmpty()) {
            add(others.entries.joinToString("・") { (id, share) -> "${event.nameOf(id)} ${yen(share)}" } + " → ${event.nameOf(payer)}へ")
        }
        shares[payer]?.let { add("${event.nameOf(payer)}の負担 ${yen(it)}（端数を含む）") }
        val remainder = amount - shares.values.sum()
        if (remainder > 0) add("端数 ${yen(remainder)} は${event.nameOf(payer)}の受け取りから差し引き")
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun ReceiptImage(receipts: ReceiptStore, path: String, maxSize: Int, modifier: Modifier = Modifier) {
    val image by produceState<ImageBitmap?>(initialValue = null, path, maxSize) { value = receipts.load(path, maxSize) }
    val bitmap = image
    if (bitmap == null) {
        Box(modifier.height(96.dp), contentAlignment = Alignment.Center) { Text("読み込み中…") }
    } else {
        Image(bitmap, contentDescription = "レシート", contentScale = ContentScale.Fit, modifier = modifier)
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
}
