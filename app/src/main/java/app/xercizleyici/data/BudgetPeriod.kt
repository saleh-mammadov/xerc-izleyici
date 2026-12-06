package app.xercizleyici.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "budget_period",
    indices = [Index(value = ["startEpochDay"], unique = true)],
)
data class BudgetPeriod(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startEpochDay: Long,
    val endEpochDayExclusive: Long,
    val budgetMinor: Long,
)
