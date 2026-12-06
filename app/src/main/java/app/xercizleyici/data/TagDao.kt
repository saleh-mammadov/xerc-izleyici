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
            "INNER JOIN tag ON tag.id = expense_tag.tagId WHERE tag.name = :name ORDER BY expense.occurredAt DESC",
    )
    fun observeExpensesForTag(name: String): Flow<List<Expense>>
}
