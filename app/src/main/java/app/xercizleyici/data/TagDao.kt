package app.xercizleyici.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    /** Returns the new id, or -1 if a tag with that name already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(tag: Tag): Long

    @Query("SELECT * FROM tag WHERE name = :name")
    suspend fun getByName(name: String): Tag?

    @Query("SELECT * FROM tag ORDER BY name")
    fun observeAll(): Flow<List<Tag>>

    @Query(
        "SELECT tag.* FROM tag INNER JOIN expense_tag ON expense_tag.tagId = tag.id " +
            "WHERE expense_tag.expenseId = :expenseId ORDER BY tag.name",
    )
    suspend fun tagsForExpense(expenseId: Long): List<Tag>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(link: ExpenseTag)

    @Query("DELETE FROM expense_tag WHERE expenseId = :expenseId")
    suspend fun unlinkAll(expenseId: Long)

    @Query(
        "SELECT expense.* FROM expense INNER JOIN expense_tag ON expense_tag.expenseId = expense.id " +
            "INNER JOIN tag ON tag.id = expense_tag.tagId WHERE tag.name = :name AND expense.kind = 'EXPENSE' ORDER BY expense.occurredAt DESC",
    )
    fun observeExpensesForTag(name: String): Flow<List<Expense>>

    /** Tag names of every expense in [from, to) (epoch millis); re-emits on expense or tag changes. */
    @Query(
        "SELECT expense_tag.expenseId AS expenseId, tag.name AS name FROM expense_tag " +
            "INNER JOIN tag ON tag.id = expense_tag.tagId " +
            "INNER JOIN expense ON expense.id = expense_tag.expenseId " +
            "WHERE expense.occurredAt >= :from AND expense.occurredAt < :to ORDER BY tag.name",
    )
    fun observeTagNamesBetween(from: Long, to: Long): Flow<List<ExpenseTagName>>
}
