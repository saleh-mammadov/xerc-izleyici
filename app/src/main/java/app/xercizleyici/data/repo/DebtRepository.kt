package app.xercizleyici.data.repo

import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.Debt
import app.xercizleyici.data.DebtDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class DebtTotals(val lentOpen: Long, val borrowedOpen: Long)

/** Debts are not expenses: they never affect budget totals. */
class DebtRepository(
    private val db: AppDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao get() = db.debtDao()

    /** Debts of one [DebtDirection], newest first (settled ones included). */
    fun observe(direction: String): Flow<List<Debt>> =
        dao.observeAll().map { all -> all.filter { it.direction == direction } }

    fun observeTotals(): Flow<DebtTotals> = dao.observeOpenTotals().map { rows ->
        DebtTotals(
            lentOpen = rows.filter { it.direction == DebtDirection.LENT }.sumOf { it.totalMinor },
            borrowedOpen = rows.filter { it.direction == DebtDirection.BORROWED }.sumOf { it.totalMinor },
        )
    }

    suspend fun add(person: String, amountMinor: Long, direction: String, occurredAt: Long, note: String?) {
        dao.insert(
            Debt(
                person = person.trim(),
                amountMinor = amountMinor,
                direction = direction,
                occurredAt = occurredAt,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    /** Marks the debt as returned ("Qaytarıldı"); settling twice keeps the first time. */
    suspend fun settle(id: Long) = dao.settle(id, now())
}
