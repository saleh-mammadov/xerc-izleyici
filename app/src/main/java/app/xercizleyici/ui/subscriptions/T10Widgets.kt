package app.xercizleyici.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xercizleyici.ui.theme.XercColors
import java.time.LocalDate

/** Shared look for the Task 10 screens (Stitch 05, 12–15). */
internal object T10 {
    val Container = Color(0xFF1A1A1A)
    val Highest = Color(0xFF2E2E2E)
    val Outline = Color(0xFF262626)
    val Screen = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    val Title = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val Item = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val Body = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
    val Meta = TextStyle(fontSize = 14.sp, lineHeight = 18.sp)
    val Label = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
    val FieldShape = RoundedCornerShape(16.dp)
    val CardShape = RoundedCornerShape(16.dp)
}

/** "6 dekabr" from a localized month-name array (index 0 = January). */
internal fun dayMonthLabel(date: LocalDate, months: Array<String>): String =
    "${date.dayOfMonth} ${months[date.monthValue - 1]}"

/** Round dark icon button used as back / close in screen headers. */
@Composable
internal fun CircleIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.iconButtonColors(containerColor = T10.Container, contentColor = XercColors.TextPrimary),
    ) {
        Icon(icon, contentDescription = description)
    }
}

/** Header row: optional round leading button, title, trailing content on the right. */
@Composable
internal fun ScreenHeader(
    title: String,
    leading: (@Composable () -> Unit)? = null,
    centerTitle: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            leading?.invoke()
            if (!centerTitle) {
                Text(
                    title,
                    style = T10.Title,
                    color = XercColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Box(Modifier.weight(1f))
            }
            trailing()
        }
        if (centerTitle) {
            Text(title, style = T10.Title, color = XercColors.TextPrimary, modifier = Modifier.align(Alignment.Center))
        }
    }
}

/** Labelled rounded text field (Stitch 14 / 12 form fields). */
@Composable
internal fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    isError: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (label != null) Text(label, style = T10.Label, color = XercColors.TextSecondary)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            isError = isError,
            textStyle = T10.Body.copy(fontSize = 18.sp),
            placeholder = placeholder?.let { { Text(it, style = T10.Body, color = XercColors.TextSecondary) } },
            keyboardOptions = keyboardOptions,
            shape = T10.FieldShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = T10.Container,
                unfocusedContainerColor = T10.Container,
                focusedBorderColor = XercColors.Remaining,
                unfocusedBorderColor = T10.Outline,
                errorBorderColor = XercColors.Spent,
                errorContainerColor = T10.Container,
                focusedTextColor = XercColors.TextPrimary,
                unfocusedTextColor = XercColors.TextPrimary,
                cursorColor = XercColors.Remaining,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Small colour dot used before category names. */
@Composable
internal fun Dot(color: Color, size: Int = 12) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}
