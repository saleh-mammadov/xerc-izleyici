package app.xercizleyici.ui.tag

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.kit.MoneyText
import app.xercizleyici.ui.subscriptions.CircleIconButton
import app.xercizleyici.ui.subscriptions.Dot
import app.xercizleyici.ui.subscriptions.ScreenHeader
import app.xercizleyici.ui.subscriptions.T10
import app.xercizleyici.ui.subscriptions.dayMonthLabel
import app.xercizleyici.ui.theme.XercColors
import java.time.LocalDate

private val TotalStyle = TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold)

@Composable
fun TagRoute(name: String, onBack: () -> Unit) {
    val vm: TagViewModel = viewModel(key = "tag-$name", factory = TagViewModel.factory(name))
    val state by vm.state.collectAsStateWithLifecycle()
    TagScreen(state, onBack)
}

/** Stitch `13-tag-travel`. */
@Composable
fun TagScreen(state: TagUiState, onBack: () -> Unit) {
    val months = stringArrayResource(R.array.months_genitive)
    Column(Modifier.fillMaxSize().background(XercColors.Background).statusBarsPadding()) {
        ScreenHeader(
            title = stringResource(R.string.tag_title, state.name),
            leading = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.t10_back), onBack) },
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().background(XercColors.Surface, T10.CardShape).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.tag_total), style = T10.Meta, color = XercColors.TextSecondary)
                        MoneyText(state.totalMinor, XercColors.TextPrimary, TotalStyle)
                    }
                    Text(stringResource(R.string.tag_count, state.count), style = T10.Meta, color = XercColors.TextSecondary)
                }
            }
            if (state.loaded && state.rows.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.tag_empty),
                        style = T10.Body,
                        color = XercColors.TextSecondary,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
            items(state.rows, key = { it.expenseId }) { row -> TagExpenseRow(row, months) }
        }
    }
}

@Composable
private fun TagExpenseRow(row: TagRow, months: Array<String>) {
    Row(
        Modifier.fillMaxWidth().background(XercColors.Surface, T10.CardShape).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Dot(XercColors.categoryColor(row.categoryId))
        Column(Modifier.weight(1f)) {
            Text(
                row.label ?: row.categoryName,
                style = T10.Item,
                color = XercColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${dayMonthLabel(row.date, months)} · ${row.categoryName}",
                style = T10.Meta,
                color = XercColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.currency == "AZN") {
            MoneyText(row.amountMinor, XercColors.TextPrimary, T10.Item)
        } else {
            Text("${MoneyFormat.formatPlain(row.amountMinor)} ${row.currency}", style = T10.Item, color = XercColors.TextSecondary)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 600)
@Composable
private fun TagPreview() {
    TagScreen(
        TagUiState(
            name = "səyahət",
            totalMinor = 21_430,
            count = 2,
            rows = listOf(
                TagRow(1, "AZAL Bilet", LocalDate.of(2026, 11, 28), 3, "Nəqliyyat", 14_500, "AZN"),
                TagRow(2, null, LocalDate.of(2026, 11, 29), 8, "Digər", 3_280, "AZN"),
            ),
            loaded = true,
        ),
        onBack = {},
    )
}
