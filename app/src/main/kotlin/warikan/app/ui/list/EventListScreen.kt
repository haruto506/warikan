package warikan.app.ui.list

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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import warikan.app.data.EventSummary
import warikan.app.ui.yen

/**
 * イベント一覧（S1）。[archived] が true ならアーカイブ一覧（S7）として表示する。
 * [autoArchivedEventId] が渡されたら、自動アーカイブを知らせて「元に戻す」を出す（D4）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventListScreen(
    viewModel: EventListViewModel,
    archived: Boolean,
    autoArchivedEventId: Long?,
    onAutoArchivedShown: () -> Unit,
    onOpen: (Long) -> Unit,
    onCreate: () -> Unit,
    onOpenArchive: () -> Unit,
    onBack: () -> Unit,
) {
    val events by viewModel.events.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(autoArchivedEventId) {
        val id = autoArchivedEventId ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = "精算が完了したのでアーカイブしました",
            actionLabel = "元に戻す",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoAutoArchive(id)
        onAutoArchivedShown()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (archived) "アーカイブ" else "割り勘") },
                navigationIcon = {
                    if (archived) IconButton(onClick = onBack) { Text("←", style = MaterialTheme.typography.titleLarge) }
                },
                actions = {
                    if (!archived) TextButton(onClick = onOpenArchive) { Text("アーカイブ") }
                },
            )
        },
        floatingActionButton = {
            if (!archived) {
                ExtendedFloatingActionButton(
                    onClick = onCreate,
                    icon = { Text("＋") },
                    text = { Text("イベント") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (events.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (archived) "アーカイブしたイベントはありません" else "「＋ イベント」から作成しましょう",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(events, key = { it.id }) { summary ->
                    EventCard(summary, archived, onClick = { onOpen(summary.id) })
                }
            }
        }
    }
}

@Composable
private fun EventCard(summary: EventSummary, archived: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    summary.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                val badge = when {
                    summary.pendingCount > 0 -> "未済 ${summary.pendingCount}件"
                    archived -> "精算完了"
                    else -> "送金なし"
                }
                AssistChip(onClick = onClick, label = { Text(badge) })
            }
            Text(
                "参加者 ${summary.participantCount}人・立替 ${summary.advanceCount}件・合計 ${yen(summary.total)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
