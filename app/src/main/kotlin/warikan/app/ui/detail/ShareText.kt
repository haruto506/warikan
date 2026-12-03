package warikan.app.ui.detail

import warikan.app.ui.nameOf
import warikan.app.ui.shortLabel
import warikan.app.ui.titleOrPlaceholder
import warikan.app.ui.yen
import warikan.domain.Event

/** 精算結果を共有するテキスト（screens.html「共有テキストの例」）。 */
fun shareText(event: Event): String = buildString {
    appendLine("【${event.name}】精算")
    appendLine("■ 送金（未済）")
    if (event.pendingTransfers.isEmpty()) {
        appendLine("なし")
    } else {
        event.pendingTransfers.forEach {
            appendLine("${event.nameOf(it.from)} → ${event.nameOf(it.to)} ${yen(it.amount)}")
        }
    }
    appendLine()
    appendLine("■ 立替の内訳")
    event.advances.sortedByDescending { it.date }.forEach { entry ->
        val advance = entry.advance
        val bearers = if (entry.splitAll) "全員" else advance.bearers.joinToString("、") { event.nameOf(it) }
        appendLine("${entry.date.shortLabel()} ${titleOrPlaceholder(entry.title)} ${yen(advance.amount)}")
        appendLine("  ${event.nameOf(advance.payer)}払い／$bearers")
    }
}.trimEnd()
