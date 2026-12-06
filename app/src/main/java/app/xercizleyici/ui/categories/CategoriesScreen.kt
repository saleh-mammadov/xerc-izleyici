package app.xercizleyici.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.data.Category
import app.xercizleyici.data.CategorySeeds
import app.xercizleyici.ui.subscriptions.CircleIconButton
import app.xercizleyici.ui.subscriptions.Dot
import app.xercizleyici.ui.subscriptions.FormField
import app.xercizleyici.ui.subscriptions.ScreenHeader
import app.xercizleyici.ui.subscriptions.T10
import app.xercizleyici.ui.theme.XercColors

private const val MAX_NAME = 40

@Composable
fun CategoriesRoute(onBack: () -> Unit) {
    val vm: CategoriesViewModel = viewModel(factory = CategoriesViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    CategoriesScreen(state, onBack, vm::rename)
}

/** Stitch `15-categories`: rename only, no add/remove (spec 7.3). */
@Composable
fun CategoriesScreen(state: CategoriesUiState, onBack: () -> Unit, onRename: (Long, String) -> Unit) {
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(Modifier.fillMaxSize().background(XercColors.Background).statusBarsPadding()) {
        ScreenHeader(
            title = stringResource(R.string.cat_title),
            leading = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.t10_back), onBack) },
            trailing = {
                if (state.loaded) {
                    Text(stringResource(R.string.cat_count, state.categories.size), style = T10.Meta, color = XercColors.TextSecondary)
                }
            },
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(state.categories, key = { it.id }) { c -> CategoryRow(c) { editingId = c.id } }
        }
    }
    val editing = state.categories.firstOrNull { it.id == editingId }
    if (editing != null) {
        RenameDialog(
            category = editing,
            onDismiss = { editingId = null },
            onConfirm = { name ->
                onRename(editing.id, name)
                editingId = null
            },
        )
    }
}

@Composable
private fun CategoryRow(category: Category, onEdit: () -> Unit) {
    val label = stringResource(R.string.cat_rename, category.name)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(XercColors.Surface, T10.CardShape)
            .clickable(onClickLabel = label, onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Dot(XercColors.categoryColor(category.id), size = 14)
        Text(
            category.name,
            style = T10.Body.copy(fontSize = 17.sp),
            color = XercColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Outlined.Edit, contentDescription = null, tint = XercColors.TextSecondary)
    }
}

@Composable
private fun RenameDialog(category: Category, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable(category.id) { mutableStateOf(category.name) }
    val valid = text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XercColors.Surface,
        title = { Text(stringResource(R.string.cat_rename_title), color = XercColors.TextPrimary) },
        text = {
            FormField(
                value = text,
                onValueChange = { text = it.take(MAX_NAME) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = valid) {
                Text(stringResource(R.string.t10_save), color = if (valid) XercColors.Remaining else XercColors.TextSecondary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.t10_cancel), color = XercColors.TextPrimary) }
        },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 800)
@Composable
private fun CategoriesPreview() {
    CategoriesScreen(CategoriesUiState(CategorySeeds, loaded = true), onBack = {}, onRename = { _, _ -> })
}
