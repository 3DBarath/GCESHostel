package com.barath.gceshostel.ui.screen.room

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.data.model.room.InboxItemDto
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeSmall
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val INBOX_TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)

private fun inboxTimeText(iso: String?): String = iso?.let {
    runCatching { OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault()).format(INBOX_TIME) }.getOrNull()
}.orEmpty()

private fun categoryLabel(category: String) = when (category) {
    "ROOM_UPDATE" -> "Room"
    "MESS_BILL" -> "Mess bill"
    "MESS_UPDATE" -> "Mess"
    "ADMINISTRATIVE" -> "Office"
    "MESS_REDUCTION" -> "Mess reduction"
    else -> "Notice"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    viewModel: InboxViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var expandedId by rememberSaveable { mutableStateOf<Long?>(null) }

    HostelSubScreenScaffold(
        title = "Notifications",
        onNavBack = onBack,
        backButtonTestTag = "inbox_back",
        actions = {
            if (state.unread > 0) {
                TextButton(onClick = viewModel::markAllRead) {
                    Text("Mark all read", color = tokens.brandPrimary)
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("inbox_screen")
        ) {
            when {
                state.loading && state.items.isEmpty() -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = tokens.brandPrimary
                    )
                }
                state.error != null && state.items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = state.error ?: "Could not load notifications.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.errorSoftInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("inbox_error")
                        )
                        OutlinedButton(
                            onClick = viewModel::refresh,
                            shape = ShapeSmall,
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) { Text("Retry") }
                    }
                }
                state.items.isEmpty() -> {
                    Text(
                        text = "No notifications",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.subtitleInk,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                            val isFirst = index == 0
                            val isLast = index == state.items.lastIndex
                            val shape = when {
                                isFirst && isLast -> RoundedCornerShape(20.dp)
                                isFirst -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                isLast -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
                                else -> RectangleShape
                            }
                            Surface(
                                shape = shape,
                                color = tokens.cardSurface,
                                border = BorderStroke(1.dp, tokens.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    InboxRow(
                                        item = item,
                                        expanded = expandedId == item.id,
                                        onClick = {
                                            expandedId = if (expandedId == item.id) null else item.id
                                            viewModel.markRead(item)
                                        },
                                        onOpenLink = onOpenLink
                                    )
                                    if (!isLast) {
                                        HorizontalDivider(
                                            color = tokens.dividerHairline,
                                            modifier = Modifier.padding(start = 34.dp, end = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (state.hasNext) {
                            item {
                                LaunchedEffect(state.items.size) { viewModel.loadMore() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = tokens.brandPrimary,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxRow(
    item: InboxItemDto,
    expanded: Boolean,
    onClick: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val unread = item.readAt == null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics { contentDescription = (if (unread) "Unread. " else "") + item.title }
            .testTag("inbox_item_${item.id}"),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .padding(top = 6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (unread) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(tokens.brandPrimary, CircleShape)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = categoryLabel(item.category),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = inboxTimeText(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                color = tokens.headingInk
            )
            Text(
                text = item.body,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.bodyInk,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
            val link = item.deepLink
            if (expanded && link != null && link != "notifications") {
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = ShapeSmall,
                    color = tokens.tonalWellFill,
                    modifier = Modifier.clickable { onOpenLink(link) }
                ) {
                    Text(
                        text = if (link == "room") "Open room" else "Open",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.brandPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
