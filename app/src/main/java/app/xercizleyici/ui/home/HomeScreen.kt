package app.xercizleyici.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xercizleyici.R
import app.xercizleyici.data.repo.DebtTotals
import app.xercizleyici.data.repo.ExcludedRow
import app.xercizleyici.data.repo.ExcludedType
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.kit.Banner
import app.xercizleyici.ui.kit.DonutChart
import app.xercizleyici.ui.kit.DonutSlice
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.MoneyText
import app.xercizleyici.ui.kit.MonthSwitcher
import app.xercizleyici.ui.kit.Period
import app.xercizleyici.ui.kit.PeriodChips
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.kit.SectionCard
import app.xercizleyici.ui.split.SplitExpenseSheet
import app.xercizleyici.ui.theme.XercColors
import app.xercizleyici.ui.theme.XercTheme
import java.time.LocalDate
import kotlin.math.abs

/** Navigation and actions the home screen triggers; wired in [homeGraph]. */
class HomeActions(
    val onSettings: () -> Unit = {},
    val onDebts: () -> Unit = {},
    val onFixListener: () -> Unit = {},
    val onReview: () -> Unit = {},
    val onSetup: (Int) -> Unit = {},
    val onBackup: () -> Unit = {},
    val onCategory: (Long) -> Unit = {},
    val onAddExpense: () -> Unit = {},
    val onPeriod: (Period) -> Unit = {},
    val onSliceTap: (Long?) -> Unit = {},
    val onMarkExpense: (Long) -> Unit = {},
    val onPrevMonth: () -> Unit = {},
    val onNextMonth: () -> Unit = {},
)

private val PageMargin = 16.dp
private val RowShape = RoundedCornerShape(16.dp)
private val DebtShape = RoundedCornerShape(12.dp)
private val Tnum = TextStyle(fontFeatureSettings = "tnum")

/** Stitch `02-home`. The bottom bar comes from the app scaffold. */
@Composable
fun HomeScreen(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    var detail by remember { mutableStateOf<ExcludedRow?>(null) }
    Box(modifier.fillMaxSize().background(XercColors.Background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = PageMargin, end = PageMargin, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") { TitleRow(actions.onSettings) }
            state.debts?.let { debts -> item(key = "debts") { DebtsLine(debts, actions.onDebts) } }
            item(key = "summary") { SummaryCard(state) }
            item(key = "switcher") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    MonthSwitcher(
                        label = monthLabel(state.monthStart),
                        onPrev = actions.onPrevMonth,
                        onNext = actions.onNextMonth,
                        nextEnabled = state.canGoNext,
                        prevDescription = stringResource(R.string.home_prev_month),
                        nextDescription = stringResource(R.string.home_next_month),
                    )
                    PeriodChips(
                        selected = state.period,
                        onSelect = actions.onPeriod,
                        labels = mapOf(
                            Period.WEEK to stringResource(R.string.home_period_week),
                            Period.MONTH to stringResource(R.string.home_period_month),
                            Period.ALL to stringResource(R.string.home_period_all),
                        ),
                    )
                }
            }
            item(key = "donut") {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    HomeDonut(state, actions.onSliceTap)
                }
            }
            if (state.reviewCount > 0) {
                item(key = "review") {
                    Banner(
                        text = stringResource(R.string.home_banner_review, state.reviewCount),
                        color = XercColors.Remaining,
                        onClick = actions.onReview,
                        icon = Icons.AutoMirrored.Outlined.FactCheck,
                    )
                }
            }
            if (state.listenerOff) {
                item(key = "listener") {
                    Banner(
                        text = stringResource(R.string.home_banner_listener),
                        color = XercColors.Subscriptions,
                        onClick = actions.onFixListener,
                        icon = Icons.Outlined.NotificationsOff,
                    )
                }
            }
            if (state.listenerDisconnected) {
                item(key = "listener-stopped") {
                    Banner(
                        text = stringResource(R.string.home_listener_stopped),
                        color = XercColors.Subscriptions,
                        onClick = actions.onFixListener,
                        icon = Icons.Outlined.NotificationsOff,
                    )
                }
            }
            val setupStep = state.setupSkippedStep
            if (setupStep != null && !state.listenerDisconnected) {
                item(key = "setup-incomplete") {
                    Banner(
                        text = stringResource(
                            if (setupStep == 4) R.string.home_setup_incomplete_bg else R.string.home_setup_incomplete,
                        ),
                        color = XercColors.Subscriptions,
                        onClick = { actions.onSetup(setupStep) },
                        icon = Icons.Outlined.NotificationsOff,
                    )
                }
            }
            if (state.backupFailed) {
                item(key = "backup") {
                    Banner(
                        text = stringResource(R.string.home_banner_backup),
                        color = XercColors.Spent,
                        onClick = actions.onBackup,
                        icon = Icons.Outlined.CloudOff,
                    )
                }
            }
            items(state.categories, key = { "cat-${it.id}" }) { row ->
                CategoryRowItem(row, onClick = { actions.onCategory(row.id) })
            }
            if (state.excluded.isNotEmpty()) {
                item(key = "excluded") { ExcludedBlock(state.excluded, onRow = { detail = it }) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = actions.onAddExpense,
            containerColor = XercColors.PrimaryButton,
            contentColor = XercColors.OnPrimaryButton,
            shape = CircleShape,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.home_fab), style = KitText.LabelLg) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(PageMargin),
        )
    }
    detail?.let { row ->
        if (row.type == ExcludedType.SPLIT_OTHERS) {
            // The split sheet already offers editing and "Bölməni ləğv et".
            SplitExpenseSheet(expenseId = row.expenseId, onDismiss = { detail = null })
        } else {
            ExcludedDetailSheet(
                row = row,
                onIsExpense = {
                    actions.onMarkExpense(row.expenseId)
                    detail = null
                },
                onDismiss = { detail = null },
            )
        }
    }
}

@Composable
private fun ExcludedBlock(rows: List<ExcludedRow>, onRow: (ExcludedRow) -> Unit) {
    SectionCard(contentPadding = 14.dp) {
        Text(stringResource(R.string.excluded_title), style = KitText.TitleMd, color = XercColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        rows.forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(DebtShape)
                    .clickable { onRow(row) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        row.title,
                        style = KitText.TitleMd.copy(fontWeight = FontWeight.Normal),
                        color = XercColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(excludedTypeLabel(row.type), style = KitText.LabelMd, color = XercColors.TextSecondary, maxLines = 1)
                }
                Spacer(Modifier.size(8.dp))
                MoneyText(row.amountMinor, XercColors.TextSecondary, KitText.TitleMd)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.excluded_note), style = KitText.LabelMd, color = XercColors.TextSecondary)
    }
}

@Composable
private fun excludedTypeLabel(type: ExcludedType): String = stringResource(
    when (type) {
        ExcludedType.TRANSFER -> R.string.excluded_transfer
        ExcludedType.CASH -> R.string.excluded_cash
        ExcludedType.NOT_EXPENSE -> R.string.excluded_not_expense
        ExcludedType.SPLIT_OTHERS -> R.string.excluded_split
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExcludedDetailSheet(row: ExcludedRow, onIsExpense: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = XercColors.Surface,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = PageMargin).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(row.title, style = KitText.HeadlineMd.copy(fontWeight = FontWeight.Bold), color = XercColors.TextPrimary)
            Text(excludedTypeLabel(row.type), style = KitText.LabelLg.copy(fontWeight = FontWeight.Normal), color = XercColors.TextSecondary)
            MoneyText(row.amountMinor, XercColors.TextPrimary, KitText.DisplayMd.copy(fontSize = 32.sp, lineHeight = 40.sp))
            if (row.canMarkExpense) PrimaryButton(stringResource(R.string.excluded_is_expense), onClick = onIsExpense)
        }
    }
}

@Composable
private fun TitleRow(onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.app_name),
            style = KitText.HeadlineMd.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            color = XercColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onSettings,
            colors = IconButtonDefaults.iconButtonColors(containerColor = XercColors.Surface, contentColor = XercColors.TextPrimary),
        ) {
            Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.home_settings))
        }
    }
}

@Composable
private fun DebtsLine(debts: DebtTotals, onClick: () -> Unit) {
    val lent = stringResource(R.string.home_debts_lent)
    val borrowed = stringResource(R.string.home_debts_borrowed)
    val text = buildAnnotatedString {
        append("$lent ")
        withStyle(SpanStyle(color = XercColors.Remaining)) { append(MoneyFormat.format(debts.lentOpen)) }
        append(" · $borrowed ")
        withStyle(SpanStyle(color = XercColors.TextPrimary)) { append(MoneyFormat.format(debts.borrowedOpen)) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(DebtShape)
            .background(XercColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = KitText.LabelMd.merge(Tnum),
            color = XercColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = XercColors.TextSecondary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SummaryCard(state: HomeUiState) {
    SectionCard(contentPadding = 14.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCell(R.string.home_budget, state.budgetMinor, XercColors.TextPrimary, Alignment.Start, Modifier.weight(1f))
            SummaryCell(R.string.home_spent, state.spentMinor, XercColors.Spent, Alignment.CenterHorizontally, Modifier.weight(1f))
            SummaryCell(
                R.string.home_remaining,
                state.remainingMinor,
                if (state.remainingNegative) XercColors.Spent else XercColors.Remaining,
                Alignment.End,
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryCell(label: Int, minor: Long, color: Color, align: Alignment.Horizontal, modifier: Modifier) {
    Column(modifier, horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(label), style = KitText.LabelMd, color = XercColors.TextSecondary, maxLines = 1)
        Text(MoneyFormat.formatPlain(minor), style = KitText.TitleLg.merge(Tnum), color = color, maxLines = 1)
    }
}

@Composable
private fun HomeDonut(state: HomeUiState, onSliceTap: (Long?) -> Unit) {
    val top: String
    val main: String
    var mainColor = XercColors.TextPrimary
    var bottom = ""
    var bottomColor = XercColors.TextSecondary
    when (val c = state.center) {
        is DonutCenter.Remaining -> {
            top = stringResource(R.string.home_remaining)
            main = MoneyFormat.format(c.amountMinor)
            bottom = stringResource(R.string.home_remaining_percent, c.percentOfBudget)
            if (c.negative) mainColor = XercColors.Spent
            bottomColor = if (c.negative) XercColors.Spent else XercColors.Remaining
        }
        is DonutCenter.Total -> {
            top = stringResource(R.string.home_total)
            main = MoneyFormat.format(c.amountMinor)
        }
        is DonutCenter.Selected -> {
            top = c.name
            main = MoneyFormat.format(c.amountMinor)
            bottom = stringResource(R.string.home_selected_percent, c.percentOfSpent)
        }
    }
    DonutChart(
        slices = state.slices,
        centerTop = top,
        centerMain = main,
        centerMainColor = mainColor,
        centerBottom = bottom,
        centerBottomColor = bottomColor,
        selectedKey = state.selectedKey,
        onSliceTap = onSliceTap,
        modifier = Modifier.size(224.dp),
    )
}

@Composable
private fun CategoryRowItem(row: CategoryRow, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(XercColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).background(row.color, CircleShape))
        Spacer(Modifier.size(12.dp))
        Text(
            row.name,
            style = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            color = XercColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        row.changePercent?.let { change ->
            val (text, color) = when {
                change > 0 -> stringResource(R.string.home_change_up, change) to XercColors.Spent
                change < 0 -> stringResource(R.string.home_change_down, abs(change)) to XercColors.Remaining
                else -> stringResource(R.string.home_change_zero, 0) to XercColors.TextSecondary
            }
            Text(text, style = KitText.LabelMd.merge(Tnum), color = color, maxLines = 1)
            Spacer(Modifier.size(8.dp))
        }
        MoneyText(row.amountMinor, XercColors.TextPrimary, KitText.TitleMd)
    }
}

@Composable
private fun monthLabel(start: LocalDate?): String {
    if (start == null) return ""
    val months = stringArrayResource(R.array.months_nominative)
    return stringResource(R.string.home_month_label, months[start.monthValue - 1], start.year)
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 1100)
@Composable
private fun HomeScreenPreview() {
    val rows = listOf(
        CategoryRow(1, "Ərzaq", XercColors.categoryColor(1), 6230, 15),
        CategoryRow(4, "Abunəliklər", XercColors.categoryColor(4), 3190, 0),
        CategoryRow(2, "Kafe və restoran", XercColors.categoryColor(2), 3000, -8),
        CategoryRow(9, "Kateqoriyasız", XercColors.categoryColor(9), 1840, null),
    )
    XercTheme {
        HomeScreen(
            state = HomeUiState(
                loading = false,
                budgetMinor = 80000,
                spentMinor = 18760,
                remainingMinor = 61240,
                monthStart = LocalDate.of(2026, 12, 1),
                slices = listOf(DonutSlice(HomeViewModel.REMAINING_KEY, XercColors.DonutRemaining, 61240)) +
                    rows.map { DonutSlice(it.id, it.color, it.amountMinor) },
                center = DonutCenter.Remaining(61240, 77, negative = false),
                categories = rows,
                debts = DebtTotals(2000, 0),
                listenerOff = true,
                reviewCount = 2,
            ),
            actions = HomeActions(),
        )
    }
}
