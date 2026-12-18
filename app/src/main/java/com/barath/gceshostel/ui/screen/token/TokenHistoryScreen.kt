package com.barath.gceshostel.ui.screen.token

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.TokenHistoryMonth
import com.barath.gceshostel.data.repository.TokenRepository
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TokenHistoryUiState(
    val loading: Boolean = true,
    val months: List<TokenHistoryMonth> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class TokenHistoryViewModel @Inject constructor(
    private val tokenRepository: TokenRepository
) : ViewModel() {
    private val _state = MutableStateFlow(TokenHistoryUiState())
    val state: StateFlow<TokenHistoryUiState> = _state

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            tokenRepository.getMyTokenHistory(12)
                .onSuccess { _state.value = TokenHistoryUiState(loading = false, months = it) }
                .onFailure { _state.value = TokenHistoryUiState(loading = false, error = it.message ?: "Could not load your token history") }
        }
    }
}

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

private fun monthLabel(ym: String): String =
    runCatching { YearMonth.parse(ym).format(MONTH) }.getOrDefault(ym)

/** The student's tokens month by month, split by token type (last 12 months). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TokenHistoryRoute() {
    val viewModel: TokenHistoryViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tokens = LocalHostelTokens.current

    HostelSubScreenScaffold(title = "Token history", subtitle = "Your tokens each month", onNavBack = LocalOnBack.current) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                state.loading -> CircularProgressIndicator(color = tokens.brandPrimary, modifier = Modifier.padding(top = 48.dp))
                state.error != null -> Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(state.error ?: "", color = tokens.subtitleInk, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { viewModel.load() }) { Text("Try again") }
                }
                state.months.isEmpty() -> Text(
                    "No tokens in the last 12 months.",
                    color = tokens.subtitleInk,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 48.dp).testTag("token_history_empty")
                )
                else -> LazyColumn(
                    modifier = Modifier.widthIn(max = 760.dp).fillMaxSize().padding(horizontal = 20.dp).testTag("token_history_list"),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.months, key = { it.month }) { month -> MonthCard(month) }
                }
            }
        }
    }
}

@Composable
private fun MonthCard(month: TokenHistoryMonth) {
    val tokens = LocalHostelTokens.current
    Surface(
        color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f),
        shape = ShapeBentoTile,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    monthLabel(month.month),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${month.total} token${if (month.total == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.brandPrimary
                )
            }
            HorizontalDivider(color = tokens.subtitleInk.copy(alpha = 0.2f))
            month.tokens.forEach { t ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(t.name, style = MaterialTheme.typography.bodyMedium, color = tokens.headingInk, modifier = Modifier.weight(1f))
                    Text("${t.count}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                }
            }
        }
    }
}
