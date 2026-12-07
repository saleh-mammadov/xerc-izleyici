package app.xercizleyici.system.widget

import android.content.Context
import android.util.Log
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.xercizleyici.MainActivity
import app.xercizleyici.R
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.graph
import app.xercizleyici.ui.entry.QuickEntryActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** 4x2 home-screen widget (spec 7.12, Stitch 17): remaining budget of this month and "+ Nağd". */
class ExpenseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = loadRemaining(context)
        provideContent {
            // Collected inside the composition so a change while the session is alive shows at once.
            val remaining by remainingFlow(context).collectAsState(initial = initial)
            Content(context, remaining)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun remainingFlow(context: Context): Flow<Long?> {
        val graph = context.graph
        return graph.budget.observePeriodContaining(LocalDate.now()).flatMapLatest { period ->
            if (period == null) {
                flowOf(null)
            } else {
                val range = DateRange(
                    LocalDate.ofEpochDay(period.startEpochDay),
                    LocalDate.ofEpochDay(period.endEpochDayExclusive),
                )
                graph.expenses.observeSpent(range).map<Long, Long?> { period.budgetMinor - it }
            }
        }.catch { e ->
            Log.w("ExpenseWidget", "Widget flow failed", e)
            emit(null)
        }
    }

    private suspend fun loadRemaining(context: Context): Long? = try {
        val graph = context.graph
        val period = graph.budget.currentPeriod()
        if (period == null) null else {
            val range = DateRange(
                LocalDate.ofEpochDay(period.startEpochDay),
                LocalDate.ofEpochDay(period.endEpochDayExclusive),
            )
            period.budgetMinor - graph.expenses.observeSpent(range).first()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("ExpenseWidget", "Widget data not loaded", e)
        null
    }

    @androidx.compose.runtime.Composable
    private fun Content(context: Context, remaining: Long?) {
        val white = ColorProvider(Color(0xFFFFFFFF))
        val gray = ColorProvider(Color(0xFF9C9C9C))
        val amountColor = if (remaining != null && remaining < 0) Color(0xFFFF5C5C) else Color(0xFF3DDC84)
        Box(
            modifier = GlanceModifier.fillMaxSize()
                .background(ColorProvider(Color(0xFF121212)))
                .cornerRadius(16.dp)
                .padding(16.dp)
                .clickable(actionStartActivity(android.content.Intent(context, MainActivity::class.java))),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        context.getString(R.string.widget_this_month),
                        style = TextStyle(color = gray, fontSize = 12.sp),
                    )
                    Text(
                        remaining?.let { MoneyFormat.format(it) } ?: context.getString(R.string.widget_no_budget),
                        style = TextStyle(
                            color = ColorProvider(amountColor), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        context.getString(R.string.widget_remaining),
                        style = TextStyle(color = white, fontSize = 12.sp),
                    )
                }
                Spacer(GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .background(ColorProvider(Color(0xFF3DDC84)))
                        .cornerRadius(24.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .clickable(actionStartActivity(QuickEntryActivity.newIntent(context))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        context.getString(R.string.widget_add_cash),
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF000000)), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}
