package app.xercizleyici.ui.split

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xercizleyici.R
import app.xercizleyici.data.Expense
import app.xercizleyici.domain.AmountExpression
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.graph
import app.xercizleyici.ui.entry.FormField
import app.xercizleyici.ui.kit.AmountKeypad
import app.xercizleyici.ui.kit.KitColors
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.theme.XercColors
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private const val MAX_LENGTH = 12

/** Keypad input for the share field: digits and one ',' with at most 2 decimals; operators are ignored. */
internal fun splitKey(current: String, c: Char): String {
    if (current.length >= MAX_LENGTH) return current
    return when {
        c.isDigit() -> {
            val comma = current.indexOf(',')
            when {
                comma >= 0 && current.length - comma - 1 >= 2 -> current
                current == "0" -> c.toString()
                else -> current + c
            }
        }
        c == ',' || c == '.' -> when {
            current.contains(',') -> current
            current.isEmpty() -> "0,"
            else -> "$current,"
        }
        else -> current
    }
}

/**
 * "Ödənişi böl" sheet: one field, "Sənin payın neçədir?" (no split-by-count shortcuts). [showPerson]
 * adds the optional "who pays it back" name, only for a payment that is not split yet. [onCancelSplit]
 * (given for an already split payment) shows "Bölməni ləğv et".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitSheet(
    totalMinor: Long,
    initialShare: Long?,
    showPerson: Boolean,
    onSave: (shareMinor: Long, person: String?) -> Unit,
    onDismiss: () -> Unit,
    onCancelSplit: (() -> Unit)? = null,
) {
    var expression by rememberSaveable {
        mutableStateOf(initialShare?.let { MoneyFormat.formatPlain(it).filterNot { ch -> !ch.isDigit() && ch != ',' } } ?: "")
    }
    var person by rememberSaveable { mutableStateOf("") }
    val share = AmountExpression.evaluate(expression)
    val valid = share != null && share in 1..totalMinor

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SheetShape,
        containerColor = KitColors.SurfaceContainer,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.split_title),
                style = KitText.HeadlineMd.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp),
                color = XercColors.TextPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.split_my_share),
                style = KitText.LabelLg.copy(fontWeight = FontWeight.Normal),
                color = XercColors.TextSecondary,
            )
            val shown = share?.takeIf { it > 0 } ?: 0L
            Text(
                stringResource(R.string.split_amount_of_total, MoneyFormat.format(shown), MoneyFormat.format(totalMinor)),
                style = KitText.DisplayMd,
                color = if (expression.isNotEmpty() && !valid) XercColors.Spent else XercColors.TextPrimary,
            )
            if (showPerson) {
                FormField(
                    value = person,
                    onValueChange = { person = it },
                    placeholder = stringResource(R.string.split_person),
                )
            }
            AmountKeypad(
                onKey = { expression = splitKey(expression, it) },
                onBackspace = { expression = expression.dropLast(1) },
                onClear = { expression = "" },
                backspaceDescription = stringResource(R.string.entry_keypad_backspace),
                clearDescription = stringResource(R.string.entry_keypad_clear),
                plusDescription = stringResource(R.string.entry_keypad_plus),
                minusDescription = stringResource(R.string.entry_keypad_minus),
            )
            PrimaryButton(
                text = stringResource(R.string.split_action),
                onClick = { if (valid) onSave(share!!, person.trim().takeIf { showPerson && it.isNotEmpty() }) },
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
            )
            if (onCancelSplit != null) {
                TextButton(
                    onClick = onCancelSplit,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.split_cancel), style = KitText.TitleMd, color = XercColors.Spent)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Loads the expense, shows [SplitSheet] and stores the result through the repository. */
@Composable
fun SplitExpenseSheet(expenseId: Long, onDismiss: () -> Unit, onDone: () -> Unit = onDismiss) {
    val graph = LocalContext.current.graph
    val scope = rememberCoroutineScope()
    var expense by remember(expenseId) { mutableStateOf<Expense?>(null) }
    var missing by remember(expenseId) { mutableStateOf(false) }
    LaunchedEffect(expenseId) {
        val e = graph.db.expenseDao().getById(expenseId)
        if (e == null) missing = true else expense = e
    }
    LaunchedEffect(missing) { if (missing) onDismiss() }
    val e = expense ?: return
    SplitSheet(
        totalMinor = e.amountMinor,
        initialShare = e.myShareMinor,
        showPerson = e.myShareMinor == null,
        onSave = { share, person ->
            scope.launch {
                graph.expenses.split(expenseId, share, person)
                onDone()
            }
        },
        onDismiss = onDismiss,
        onCancelSplit = if (e.myShareMinor != null) {
            { scope.launch { graph.expenses.unsplit(expenseId); onDone() } }
        } else null,
    )
}
