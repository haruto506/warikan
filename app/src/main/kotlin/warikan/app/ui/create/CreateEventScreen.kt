package warikan.app.ui.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import warikan.app.ui.errorMessage

/** イベント作成画面（S2）。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateEventScreen(viewModel: CreateEventViewModel, onCreated: (Long) -> Unit, onClose: () -> Unit) {
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val created by viewModel.created.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    // 参加者名は区切り文字を含まない前提で改行区切りの文字列として保持する（画面回転で消えないように）
    var participantsText by rememberSaveable { mutableStateOf("") }
    var input by rememberSaveable { mutableStateOf("") }
    val participants = participantsText.lines().filter { it.isNotEmpty() }

    LaunchedEffect(created) { created?.let(onCreated) }

    fun addParticipant(value: String) {
        val trimmed = value.trim()
        if (trimmed.isNotEmpty() && trimmed !in participants) {
            participantsText = (participants + trimmed).joinToString("\n")
        }
        input = ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("イベントを作成") },
                navigationIcon = { IconButton(onClick = onClose) { Text("✕", style = MaterialTheme.typography.titleLarge) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("イベント名") },
                placeholder = { Text("例：沖縄旅行") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("参加者", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                participants.forEach { participant ->
                    InputChip(
                        selected = true,
                        onClick = { participantsText = (participants - participant).joinToString("\n") },
                        label = { Text(participant) },
                        trailingIcon = { Text("✕") },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("名前を入力") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addParticipant(input) }),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { addParticipant(input) }, enabled = input.isNotBlank()) { Text("追加") }
            }
            val candidates = suggestions
                .filter { it !in participants && it.startsWith(input.trim()) }
                .take(12)
            if (candidates.isNotEmpty()) {
                Text("候補", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    candidates.forEach { candidate ->
                        AssistChip(onClick = { addParticipant(candidate) }, label = { Text(candidate) })
                    }
                }
            }
            Button(
                onClick = { viewModel.create(name, participants) },
                enabled = name.isNotBlank() && participants.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("作成") }
        }
    }

    error?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            confirmButton = { TextButton(onClick = viewModel::dismissError) { Text("OK") } },
            text = { Text(errorMessage(it)) },
        )
    }
}
