package app.sigma.feature.library

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sigma.data.BookmarkEntry
import app.sigma.data.Collection
import app.sigma.data.CollectionItem
import app.sigma.data.CollectionRepository
import app.sigma.data.BookmarkRepository
import app.sigma.data.HistoryEntry
import app.sigma.data.HistoryRepository
import kotlinx.coroutines.launch

enum class LibraryTab { HISTORY, BOOKMARKS, COLLECTIONS }

@Composable
fun LibraryRoute(
    historyRepository: HistoryRepository,
    bookmarkRepository: BookmarkRepository,
    collectionRepository: CollectionRepository,
    initialTab: LibraryTab,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var selected by rememberSaveable(initialTab) { mutableStateOf(initialTab.name) }
    var query by rememberSaveable { mutableStateOf("") }
    var history by remember { mutableStateOf<List<HistoryEntry>>(emptyList()) }
    var bookmarks by remember { mutableStateOf<List<BookmarkEntry>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    var collections by remember { mutableStateOf<List<Collection>>(emptyList()) }
    var expandedCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var collectionItems by remember { mutableStateOf<List<CollectionItem>>(emptyList()) }

    val tab = LibraryTab.valueOf(selected)
    val scope = rememberCoroutineScope()
    val clearAction: (() -> Unit)? = if (tab == LibraryTab.COLLECTIONS) {
        null
    } else {
        val action = { confirmClear = true }
        action
    }

    LaunchedEffect(tab, query, reloadKey) {
        when (tab) {
            LibraryTab.HISTORY -> {
                history = if (query.isBlank()) {
                    historyRepository.recent()
                } else {
                    historyRepository.search(query)
                }
            }

            LibraryTab.BOOKMARKS -> {
                val all = bookmarkRepository.all()
                bookmarks = if (query.isBlank()) {
                    all
                } else {
                    all.filter {
                        it.title.contains(query, ignoreCase = true) ||
                            it.url.contains(query, ignoreCase = true)
                    }
                }
            }

            LibraryTab.COLLECTIONS -> {
                collections = collectionRepository.collections()
                collectionItems = expandedCollectionId
                    ?.let { id -> collectionRepository.items(id) }
                    .orEmpty()
            }
        }
    }

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding(),
        ) {
            LibraryTopBar(
                title = stringResource(
                    when (tab) {
                        LibraryTab.HISTORY -> R.string.library_history
                        LibraryTab.BOOKMARKS -> R.string.library_bookmarks
                        LibraryTab.COLLECTIONS -> R.string.library_collections
                    },
                ),
                onBack = onBack,
                onClear = clearAction,
            )

            TabRow(selectedTabIndex = LibraryTab.entries.indexOf(tab)) {
                Tab(
                    selected = tab == LibraryTab.HISTORY,
                    onClick = { selected = LibraryTab.HISTORY.name },
                    text = { Text(stringResource(R.string.library_history)) },
                )
                Tab(
                    selected = tab == LibraryTab.BOOKMARKS,
                    onClick = { selected = LibraryTab.BOOKMARKS.name },
                    text = { Text(stringResource(R.string.library_bookmarks)) },
                )
                Tab(
                    selected = tab == LibraryTab.COLLECTIONS,
                    onClick = { selected = LibraryTab.COLLECTIONS.name },
                    text = { Text(stringResource(R.string.library_collections)) },
                )
            }

            if (tab != LibraryTab.COLLECTIONS) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.library_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                )
            }

            when {
                tab == LibraryTab.HISTORY && history.isEmpty() ->
                    EmptyState(R.string.library_empty_history, Modifier.weight(1f).fillMaxWidth())
                tab == LibraryTab.BOOKMARKS && bookmarks.isEmpty() ->
                    EmptyState(R.string.library_empty_bookmarks, Modifier.weight(1f).fillMaxWidth())
                tab == LibraryTab.COLLECTIONS && collections.isEmpty() ->
                    EmptyState(R.string.library_empty_collections, Modifier.weight(1f).fillMaxWidth())
                tab == LibraryTab.COLLECTIONS -> CollectionsList(
                    collections = collections,
                    expandedId = expandedCollectionId,
                    collectionItems = collectionItems,
                    onToggle = { id ->
                        if (expandedCollectionId == id) {
                            expandedCollectionId = null
                            collectionItems = emptyList()
                        } else {
                            expandedCollectionId = id
                            scope.launch { collectionItems = collectionRepository.items(id) }
                        }
                    },
                    onDeleteCollection = { id ->
                        scope.launch {
                            collectionRepository.delete(id)
                            if (expandedCollectionId == id) expandedCollectionId = null
                            reloadKey++
                        }
                    },
                    onDeleteItem = { itemId ->
                        scope.launch {
                            collectionRepository.removeItem(itemId)
                            reloadKey++
                        }
                    },
                    onOpenUrl = onOpenUrl,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                tab == LibraryTab.HISTORY -> LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(history, key = { it.id }) { entry ->
                        LibraryRow(
                            title = entry.title,
                            subtitle = entry.url,
                            meta = DateUtils.getRelativeTimeSpanString(entry.visitedAt).toString(),
                            onOpen = { onOpenUrl(entry.url) },
                            onDelete = {
                                scope.launch {
                                    historyRepository.delete(entry.id)
                                    reloadKey++
                                }
                            },
                        )
                    }
                }
                else -> LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(bookmarks, key = { it.id }) { entry ->
                        LibraryRow(
                            title = entry.title.ifBlank { entry.url },
                            subtitle = entry.url,
                            meta = null,
                            onOpen = { onOpenUrl(entry.url) },
                            onDelete = {
                                scope.launch {
                                    bookmarkRepository.delete(entry.id)
                                    reloadKey++
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (confirmClear && tab != LibraryTab.COLLECTIONS) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.library_clear_title)) },
            text = {
                Text(
                    stringResource(
                        if (tab == LibraryTab.HISTORY) {
                            R.string.library_clear_history_message
                        } else {
                            R.string.library_clear_bookmarks_message
                        },
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        scope.launch {
                            if (tab == LibraryTab.HISTORY) {
                                historyRepository.clear()
                            } else {
                                bookmarkRepository.clear()
                            }
                            reloadKey++
                        }
                    },
                ) {
                    Text(stringResource(R.string.library_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.library_cancel))
                }
            },
        )
    }
}

@Composable
private fun LibraryTopBar(
    title: String,
    onBack: () -> Unit,
    onClear: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.library_back),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        if (onClear != null) {
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.library_clear),
                )
            }
        }
    }
}

@Composable
private fun CollectionsList(
    collections: List<Collection>,
    expandedId: String?,
    collectionItems: List<CollectionItem>,
    onToggle: (String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier) {
        collections.forEach { collection ->
            item(key = collection.id) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(collection.id) }
                        .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = collection.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                R.string.library_collection_count,
                                collection.itemCount,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onDeleteCollection(collection.id) }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            // Was library_clear: TalkBack said "Clear all" for a delete action.
                            contentDescription = stringResource(R.string.library_delete),
                        )
                    }
                }
            }

            if (collection.id == expandedId) {
                collectionItems.forEach { collectionItem ->
                    item(key = collectionItem.id) {
                        LibraryRow(
                            title = collectionItem.title.ifBlank { collectionItem.url },
                            subtitle = collectionItem.url,
                            meta = null,
                            onOpen = { onOpenUrl(collectionItem.url) },
                            onDelete = { onDeleteItem(collectionItem.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryRow(
    title: String,
    subtitle: String,
    meta: String?,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.ifBlank { subtitle },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta != null) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = stringResource(R.string.library_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyState(messageRes: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(messageRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.library_empty_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
