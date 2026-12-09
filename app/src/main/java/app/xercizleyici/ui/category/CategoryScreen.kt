package app.xercizleyici.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xercizleyici.R
import app.xercizleyici.data.Category
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.repo.ExpenseWithTags
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.entry.QuickEntryActivity
import app.xercizleyici.ui.entry.expenseTimeLabel
import app.xercizleyici.ui.entry.localDateLabel
import app.xercizleyici.ui.kit.KitColors
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.MoneyText
import app.xercizleyici.ui.kit.SectionCard
import app.xercizleyici.ui.kit.SwipeToActionRow
import app.xercizleyici.ui.theme.XercColors
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull

private const val UNDO_WINDOW_MS = 5_000L
private val RowShape = RoundedCornerShape(16.dp)

/**
 * Category detail (Stitch `03-category-detail`): expenses of the current period. Swipe left deletes
 * with a 5 s "Geri al" snackbar, swipe right opens the category picker, tap opens the edit sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(vm: CategoryViewModel, onBack: () -> Unit, onOpenTag: (String) -> Unit = {}) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val deletedText = stringResource(R.string.category_deleted)
    val undoText = stringResource(R.string.category_undo)
    val changedText = stringResource(R.string.category_changed)
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var recategorizingId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(vm) {
        vm.events.collectLatest { event ->
            val message = when (event) {
                is CategoryEvent.Deleted -> deletedText
                is CategoryEvent.Recategorized -> changedText
            }
            snackbar.currentSnackbarData?.dismiss()
            // Exactly 5 s (spec 7.12d.8): M3 durations are 4 s / 10 s, so time it ourselves.
            val result = withTimeoutOrNull(UNDO_WINDOW_MS) {
                snackbar.showSnackbar(message, actionLabel = undoText, duration = SnackbarDuration.Indefinite)
            }
            if (result == null) snackbar.currentSnackbarData?.dismiss()
            if (result == SnackbarResult.ActionPerformed) {
                when (event) {
                    is CategoryEvent.Deleted -> vm.undo(event.deleted)
                    is CategoryEvent.Recategorized -> vm.undoCategory(event.change)
                }
            }
        }
    }

    Scaffold(
        containerColor = XercColors.Background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(snackbar, Modifier.navigationBarsPadding()) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RowShape,
                    containerColor = KitColors.SurfaceHighest,
                    contentColor = XercColors.TextPrimary,
                    actionColor = XercColors.Remaining,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "header") {
                Header(
                    category = state.category,
                    onBack = onBack,
                    onAdd = { context.startActivity(QuickEntryActivity.newIntent(context)) },
                )
            }
            item(key = "summary") {
                Summary(
                    label = state.range?.takeIf { state.customRange }?.let { r ->
                        stringResource(R.string.category_spent_range, localDateLabel(r.start), localDateLabel(r.endExclusive.minusDays(1)))
                    } ?: stringResource(R.string.category_spent_period),
                    totalMinor = state.totalMinor,
                    count = state.items.size,
                )
                Spacer(Modifier.size(8.dp))
            }
            if (!state.loading && state.items.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.category_empty),
                        style = KitText.LabelLg,
                        color = XercColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    )
                }
            }
            items(state.items, key = { it.expense.id }) { item ->
                SwipeToActionRow(
                    onSwipeLeft = { vm.delete(item.expense.id) },
                    onSwipeRight = { recategorizingId = item.expense.id },
                    deleteLabel = stringResource(R.string.category_swipe_delete),
                    categoryLabel = stringResource(R.string.category_swipe_category),
                    modifier = Modifier.animateItem(),
                ) {
                    ExpenseRow(item, fallbackTitle = state.category?.name.orEmpty(), onClick = { editingId = item.expense.id }, onTag = onOpenTag)
                }
            }
        }
    }

    editingId?.let { id ->
        EditExpenseSheet(
            expenseId = id,
            onDismiss = { editingId = null },
            onDelete = { vm.delete(it) },
            onCategoryChanged = vm::offerCategoryUndo,
            onOpenTag = onOpenTag,
        )
    }

    recategorizingId?.let { id ->
        val current = state.items.firstOrNull { it.expense.id == id }?.expense?.categoryId
        CategoryPickerSheet(
            categories = state.allCategories,
            currentId = current,
            onPick = { categoryId ->
                if (categoryId != current) vm.setCategory(id, categoryId)
                recategorizingId = null
            },
            onDismiss = { recategorizingId = null },
        )
    }
}

@Composable
private fun Header(category: Category?, onBack: () -> Unit, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.category_back), onBack)
        Spacer(Modifier.width(16.dp))
        if (category != null) {
            Box(Modifier.size(12.dp).background(XercColors.categoryColor(category.id), CircleShape))
            Spacer(Modifier.width(12.dp))
        }
        Text(
            category?.name.orEmpty(),
            style = KitText.HeadlineMd.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
            color = XercColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        RoundButton(Icons.Filled.Add, stringResource(R.string.category_add), onAdd)
    }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = XercColors.Surface, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = XercColors.TextPrimary)
        }
    }
}

@Composable
private fun Summary(label: String, totalMinor: Long, count: Int) {
    SectionCard(contentPadding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = KitText.LabelLg.copy(fontWeight = FontWeight.Normal), color = XercColors.TextSecondary)
                MoneyText(totalMinor, XercColors.TextPrimary, KitText.DisplayMd.copy(fontSize = 32.sp, lineHeight = 40.sp))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(pluralStringResource(R.plurals.category_count, count, count), style = KitText.LabelLg.copy(fontWeight = FontWeight.Normal), color = XercColors.TextSecondary)
                Text(stringResource(R.string.category_tap_to_edit), style = KitText.LabelLg.copy(fontWeight = FontWeight.Normal), color = XercColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun ExpenseRow(item: ExpenseWithTags, fallbackTitle: String, onClick: () -> Unit, onTag: (String) -> Unit) {
    val e = item.expense
    val (icon, sourceLabel) = when (e.source) {
        ExpenseSource.WALLET -> Icons.Outlined.AccountBalanceWallet to stringResource(R.string.category_source_wallet)
        ExpenseSource.BANK -> Icons.Outlined.AccountBalance to stringResource(R.string.category_source_bank)
        ExpenseSource.SUBSCRIPTION -> Icons.Outlined.Autorenew to stringResource(R.string.category_source_subscription)
        else -> Icons.Outlined.Payments to stringResource(R.string.category_source_cash)
    }
    val title = e.merchant?.takeIf { it.isNotBlank() } ?: e.note?.takeIf { it.isNotBlank() } ?: fallbackTitle
    Row(
        Modifier
            .fillMaxWidth()
            .background(XercColors.Surface, RowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(40.dp).background(KitColors.SurfaceContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = XercColors.TextSecondary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = KitText.TitleMd, color = XercColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.category_row_subtitle, expenseTimeLabel(e.occurredAt), sourceLabel),
                style = KitText.LabelLg.copy(fontWeight = FontWeight.Normal),
                color = XercColors.TextSecondary,
                maxLines = 1,
            )
            if (item.tags.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item.tags.forEach { tag ->
                        val description = stringResource(R.string.entry_tag_open, "#$tag")
                        Text(
                            "#$tag",
                            style = KitText.LabelLg.copy(fontWeight = FontWeight.Normal),
                            color = XercColors.Remaining,
                            maxLines = 1,
                            modifier = Modifier
                                .clickable { onTag(tag) }
                                .semantics { contentDescription = description }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                        )
                    }
                }
            }
        }
        val share = e.myShareMinor
        if (e.currency == "AZN" && share != null) {
            Text(
                stringResource(R.string.split_amount_of_total, MoneyFormat.format(share), MoneyFormat.format(e.amountMinor)),
                style = KitText.TitleMd,
                color = XercColors.TextPrimary,
                maxLines = 1,
            )
        } else if (e.currency == "AZN") {
            MoneyText(e.amountMinor, XercColors.TextPrimary, KitText.TitleMd)
        } else {
            Text("${MoneyFormat.formatPlain(e.amountMinor)} ${e.currency}", style = KitText.TitleMd, color = XercColors.TextSecondary, maxLines = 1)
        }
    }
}

/** Swipe right: "Kateqoriya seç" sheet; the pick also teaches the merchant rule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPickerSheet(categories: List<Category>, currentId: Long?, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = KitColors.SurfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.category_pick_title),
                style = KitText.HeadlineMd.copy(fontWeight = FontWeight.Bold),
                color = XercColors.TextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            )
            categories.forEach { c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPick(c.id) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(Modifier.size(12.dp).background(XercColors.categoryColor(c.id), CircleShape))
                    Text(c.name, style = KitText.TitleMd, color = XercColors.TextPrimary, modifier = Modifier.weight(1f))
                    if (c.id == currentId) Icon(Icons.Filled.Check, contentDescription = null, tint = XercColors.Remaining)
                }
            }
        }
    }
}
