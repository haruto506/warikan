package warikan.app.ui.detail

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import warikan.app.ui.dayLabel
import warikan.app.ui.errorMessage
import warikan.app.ui.nameOf
import warikan.app.ui.titleOrPlaceholder
import warikan.app.ui.yen
import warikan.domain.AdvanceEntry
import warikan.domain.AdvanceId
import warikan.domain.Event
import warikan.domain.EventError
import warikan.domain.Participant

/** 詳細画面で開くダイアログ。 */
private sealed interface DetailDialog {
    data object RenameEvent : DetailDialog
    data object ConfirmArchive : DetailDialog
    data object ConfirmDelete : DetailDialog
    data class RenameParticipant(val participant: Participant) : DetailDialog
    data class JoinSplitAll(val name: String) : DetailDialog
}

/** イベント詳細画面（S3〜S5）。アーカイブ中は閲覧のみ（S8）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    viewModel: EventDetailViewModel,
    onBack: () -> Unit,
    onAddAdvance: () -> Unit,
    onEditAdvance: (AdvanceId) -> Unit,
    onAutoArchived: (Long) -> Unit,
    onDeleted: () -> Unit,
) {
    val event = viewModel.event.collectAsStateWithLifecycle().value
    val error by viewModel.error.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is EventDetailEffect.AutoArchived -> onAutoArchived(effect.eventId)
                EventDetailEffect.Deleted -> onDeleted()
            }
        }
    }

    if (event == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<DetailDialog?>(null) }
    val editable = !event.isArchived

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(event.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", style = MaterialTheme.typography.titleLarge) } },
                actions = {
                    TextButton(onClick = { share(context, shareText(event)) }) { Text("共有") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (editable) {
                                DropdownMenuItem(
                                    text = { Text("イベント名を変更") },
                                    onClick = { menuOpen = false; dialog = DetailDialog.RenameEvent },
                                )
                                DropdownMenuItem(
                                    text = { Text("アーカイブ") },
                                    onClick = {
                                        menuOpen = false
                                        if (event.pendingTransfers.isEmpty()) viewModel.archive() else dialog = DetailDialog.ConfirmArchive
                                    },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("アーカイブから戻す") },
                                    onClick = { menuOpen = false; viewModel.restore() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("削除") },
                                onClick = { menuOpen = false; dialog = DetailDialog.ConfirmDelete },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (tab == 0 && editable) {
                ExtendedFloatingActionButton(onClick = onAddAdvance, icon = { Text("＋") }, text = { Text("立替") })
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (!editable) ArchivedBanner(onRestore = viewModel::restore)
            PrimaryTabRow(selectedTabIndex = tab) {
                listOf("立替", "精算", "参加者").forEachIndexed { index, title ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
                }
            }
            when (tab) {
                0 -> AdvancesTab(event, onEdit = if (editable) onEditAdvance else null)
                1 -> SettlementTab(event, editable, viewModel)
                else -> ParticipantsTab(
                    event = event,
                    editable = editable,
                    onAdd = { name ->
                        if (event.advances.any { it.splitAll }) {
                            dialog = DetailDialog.JoinSplitAll(name)
                        } else {
                            viewModel.addParticipant(name, joinSplitAll = false)
                        }
                    },
                    onRename = { dialog = DetailDialog.RenameParticipant(it) },
                    onRemove = { viewModel.removeParticipant(it.id) },
                )
            }
        }
    }

    when (val current = dialog) {
        null -> Unit
        DetailDialog.RenameEvent -> TextInputDialog(
            title = "イベント名を変更",
            initial = event.name,
            onConfirm = { viewModel.rename(it); dialog = null },
            onDismiss = { dialog = null },
        )
        DetailDialog.ConfirmArchive -> ConfirmDialog(
            text = "未済の送金が${event.pendingTransfers.size}件ありますがアーカイブしますか？",
            confirmLabel = "アーカイブ",
            onConfirm = { viewModel.archive(); dialog = null },
            onDismiss = { dialog = null },
        )
        DetailDialog.ConfirmDelete -> ConfirmDialog(
            text = "「${event.name}」を削除しますか？元に戻せません。",
            confirmLabel = "削除",
            onConfirm = { viewModel.delete(); dialog = null },
            onDismiss = { dialog = null },
        )
        is DetailDialog.RenameParticipant -> TextInputDialog(
            title = "名前を変更",
            initial = current.participant.name,
            onConfirm = { viewModel.renameParticipant(current.participant.id, it); dialog = null },
            onDismiss = { dialog = null },
        )
        is DetailDialog.JoinSplitAll -> JoinSplitAllDialog(
            name = current.name,
            advances = event.advances.filter { it.splitAll },
            onAnswer = { join -> viewModel.addParticipant(current.name, joinSplitAll = join); dialog = null },
            onDismiss = { dialog = null },
        )
    }

    error?.let { ErrorDialog(event, it, onDismiss = viewModel::dismissError) }
}

@Composable
private fun ArchivedBanner(onRestore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "アーカイブ済み・閲覧のみ",
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRestore) { Text("戻す") }
    }
}

// ---- 立替タブ（S3） ----

@Composable
private fun AdvancesTab(event: Event, onEdit: ((AdvanceId) -> Unit)?) {
    if (event.advances.isEmpty()) {
        EmptyMessage("まだ立替がありません")
        return
    }
    val byDate = event.advances.withIndex()
        .sortedWith(compareByDescending<IndexedValue<AdvanceEntry>> { it.value.date }.thenByDescending { it.index })
        .map { it.value }
        .groupBy { it.date }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        byDate.forEach { (date, entries) ->
            item(key = "date-$date") {
                Text(date.dayLabel(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(entries, key = { it.id.value }) { entry ->
                AdvanceCard(event, entry, onClick = onEdit?.let { { it(entry.id) } })
            }
        }
        item(key = "total") {
            Text(
                "合計 ${yen(event.advances.sumOf { it.advance.amount })}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

@Composable
private fun AdvanceCard(event: Event, entry: AdvanceEntry, onClick: (() -> Unit)?) {
    val advance = entry.advance
    val bearers = if (entry.splitAll) "全員で割る" else advance.bearers.joinToString("、") { event.nameOf(it) } + "で割る"
    Card(Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    titleOrPlaceholder(entry.title),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(yen(advance.amount), fontWeight = FontWeight.Bold)
            }
            Text(
                "${event.nameOf(advance.payer)}が支払い・$bearers" + if (entry.receipt != null) " 📷" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---- 精算タブ（S4） ----

@Composable
private fun SettlementTab(event: Event, editable: Boolean, viewModel: EventDetailViewModel) {
    val pending = event.pendingTransfers
    val completed = event.completedTransfers
    if (pending.isEmpty() && completed.isEmpty()) {
        EmptyMessage("送金はありません")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { SectionLabel("未済（${pending.size}件）") }
        items(pending, key = { "p-${it.from.value}-${it.to.value}" }) { transfer ->
            TransferRow(
                text = "${event.nameOf(transfer.from)} → ${event.nameOf(transfer.to)}",
                amount = transfer.amount,
                checked = false,
                enabled = editable,
                onToggle = { viewModel.markCompleted(transfer) },
            )
        }
        if (completed.isNotEmpty()) {
            item { SectionLabel("済（${completed.size}件）") }
            items(completed, key = { "c-${it.id.value}" }) { done ->
                TransferRow(
                    text = "${event.nameOf(done.transfer.from)} → ${event.nameOf(done.transfer.to)}",
                    amount = done.transfer.amount,
                    checked = true,
                    enabled = editable,
                    onToggle = { viewModel.unmarkCompleted(done.id) },
                    modifier = Modifier.alpha(0.6f),
                )
            }
        }
        item {
            Text(
                "済の送金は「すでに払ったお金」として計算に残ります。立替を直すと未済の送金が計算し直されます。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TransferRow(
    text: String,
    amount: Int,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth()) {
        Row(Modifier.padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() }, enabled = enabled)
            Text(text, modifier = Modifier.weight(1f))
            Text(yen(amount), fontWeight = FontWeight.Bold)
        }
    }
}

// ---- 参加者タブ（S5） ----

@Composable
private fun ParticipantsTab(
    event: Event,
    editable: Boolean,
    onAdd: (String) -> Unit,
    onRename: (Participant) -> Unit,
    onRemove: (Participant) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val totals = event.totals
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(event.participants, key = { it.id.value }) { participant ->
            val total = totals.getValue(participant.id)
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                        Text(participant.name, fontWeight = FontWeight.Bold)
                        Text(
                            "支払 ${yen(total.paid)} ／ 負担 ${yen(total.burden)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (editable) {
                        TextButton(onClick = { onRename(participant) }) { Text("変更") }
                        TextButton(onClick = { onRemove(participant) }) { Text("削除") }
                    }
                }
            }
        }
        if (editable) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val submit = {
                        if (input.isNotBlank()) {
                            onAdd(input)
                            input = ""
                        }
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("名前を入力") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = submit, enabled = input.isNotBlank()) { Text("追加") }
                }
            }
        }
    }
}

// ---- ダイアログ ----

/** 参加者を追加したとき、「全員で割る」立替にも加えるかを聞く（D1）。 */
@Composable
private fun JoinSplitAllDialog(name: String, advances: List<AdvanceEntry>, onAnswer: (Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${name}さんを既存の立替にも加えますか？") },
        text = {
            Text(
                "「全員で割る」立替が ${advances.size}件あります。\n" +
                    advances.joinToString("\n") { "・${titleOrPlaceholder(it.title)} ${yen(it.advance.amount)}" } +
                    "\n\n加えない場合、これらの立替は「一部の人だけで割る」に変わります。",
            )
        },
        confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text("加える") } },
        dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text("加えない") } },
    )
}

/** 操作が拒否されたときの説明。参加者を削除できない場合は関わっている立替を示す（D2）。 */
@Composable
private fun ErrorDialog(event: Event, error: EventError, onDismiss: () -> Unit) {
    val detail = if (error is EventError.ParticipantInUse) {
        "\n\n" + event.advances.filter { it.id in error.advances }
            .joinToString("\n") { "・${titleOrPlaceholder(it.title)} ${yen(it.advance.amount)}" }
    } else {
        ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        text = { Text(errorMessage(error) + detail) },
    )
}

@Composable
private fun ConfirmDialog(text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

@Composable
private fun TextInputDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var value by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = value, onValueChange = { value = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) { Text("変更") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun EmptyMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Android の共有シートにテキストを渡す。 */
private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "精算結果を共有"))
}
