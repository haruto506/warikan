package warikan.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import warikan.app.AppContainer
import warikan.app.ui.advance.AdvanceEditScreen
import warikan.app.ui.advance.AdvanceEditViewModel
import warikan.app.ui.create.CreateEventScreen
import warikan.app.ui.create.CreateEventViewModel
import warikan.app.ui.detail.EventDetailScreen
import warikan.app.ui.detail.EventDetailViewModel
import warikan.app.ui.list.EventListScreen
import warikan.app.ui.list.EventListViewModel
import warikan.domain.AdvanceId
import java.time.LocalDate

private object Routes {
    const val EVENTS = "events"
    const val ARCHIVE = "archive"
    const val CREATE = "create"
    const val DETAIL = "event/{eventId}"
    const val ADVANCE = "event/{eventId}/advance?advanceId={advanceId}"

    fun detail(eventId: Long) = "event/$eventId"

    fun advance(eventId: Long, advanceId: AdvanceId? = null) =
        "event/$eventId/advance" + (advanceId?.let { "?advanceId=${it.value}" } ?: "")
}

/** 自動アーカイブしたイベントの ID を、詳細画面からイベント一覧へ渡すキー。 */
private const val AUTO_ARCHIVED_KEY = "autoArchived"

/** 画面遷移（screens.html の S1〜S8）。 */
@Composable
fun WarikanNavHost(container: AppContainer) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.EVENTS) {
        composable(Routes.EVENTS) { entry ->
            val viewModel = viewModel { EventListViewModel(container.repository) }
            val autoArchived by entry.savedStateHandle.getStateFlow<Long?>(AUTO_ARCHIVED_KEY, null)
                .collectAsStateWithLifecycle()
            EventListScreen(
                viewModel = viewModel,
                archived = false,
                autoArchivedEventId = autoArchived,
                onAutoArchivedShown = { entry.savedStateHandle[AUTO_ARCHIVED_KEY] = null },
                onOpen = { nav.navigate(Routes.detail(it)) },
                onCreate = { nav.navigate(Routes.CREATE) },
                onOpenArchive = { nav.navigate(Routes.ARCHIVE) },
                onBack = {},
            )
        }
        composable(Routes.ARCHIVE) {
            val viewModel = viewModel { EventListViewModel(container.repository, archived = true) }
            EventListScreen(
                viewModel = viewModel,
                archived = true,
                autoArchivedEventId = null,
                onAutoArchivedShown = {},
                onOpen = { nav.navigate(Routes.detail(it)) },
                onCreate = {},
                onOpenArchive = {},
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.CREATE) {
            val viewModel = viewModel { CreateEventViewModel(container.repository) }
            CreateEventScreen(
                viewModel = viewModel,
                onCreated = { id ->
                    nav.navigate(Routes.detail(id)) { popUpTo(Routes.CREATE) { inclusive = true } }
                },
                onClose = { nav.popBackStack() },
            )
        }
        composable(Routes.DETAIL, arguments = listOf(navArgument("eventId") { type = NavType.LongType })) { entry ->
            val eventId = requireNotNull(entry.arguments).getLong("eventId")
            val viewModel = viewModel { EventDetailViewModel(eventId, container.repository) }
            EventDetailScreen(
                viewModel = viewModel,
                onBack = { nav.popBackStack() },
                onAddAdvance = { nav.navigate(Routes.advance(eventId)) },
                onEditAdvance = { nav.navigate(Routes.advance(eventId, it)) },
                onAutoArchived = { id ->
                    nav.getBackStackEntry(Routes.EVENTS).savedStateHandle[AUTO_ARCHIVED_KEY] = id
                    nav.popBackStack(Routes.EVENTS, inclusive = false)
                },
                onDeleted = { nav.popBackStack() },
            )
        }
        composable(
            Routes.ADVANCE,
            arguments = listOf(
                navArgument("eventId") { type = NavType.LongType },
                navArgument("advanceId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            val arguments = requireNotNull(entry.arguments)
            val eventId = arguments.getLong("eventId")
            val advanceId = arguments.getString("advanceId")?.let(::AdvanceId)
            val viewModel = viewModel {
                AdvanceEditViewModel(eventId, advanceId, container.repository, today = LocalDate.now())
            }
            AdvanceEditScreen(viewModel, container.receipts, onClose = { nav.popBackStack() })
        }
    }
}
