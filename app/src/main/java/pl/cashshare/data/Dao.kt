package pl.cashshare.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CashDao {
    @Transaction
    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE")
    fun peopleWithDebts(): Flow<List<PersonWithDebts>>

    @Transaction
    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE")
    suspend fun peopleWithDebtsOnce(): List<PersonWithDebts>

    @Transaction
    @Query("SELECT * FROM people WHERE id = :id")
    fun personWithDebts(id: Long): Flow<PersonWithDebts?>

    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE")
    fun people(): Flow<List<Person>>

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun person(id: Long): Person?

    @Transaction
    @Query("SELECT * FROM debts WHERE id = :id")
    fun debtFull(id: Long): Flow<DebtFull?>

    @Transaction
    @Query("SELECT * FROM debts")
    fun allDebtsFull(): Flow<List<DebtFull>>

    @Transaction
    @Query("SELECT * FROM debts")
    suspend fun allDebtsFullOnce(): List<DebtFull>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun debt(id: Long): Debt?

    @Query("SELECT * FROM debts WHERE groupId = :groupId ORDER BY id")
    suspend fun debtsInGroup(groupId: String): List<Debt>

    @Insert
    suspend fun insertPerson(person: Person): Long

    @Update
    suspend fun updatePerson(person: Person)

    @Delete
    suspend fun deletePerson(person: Person)

    @Insert
    suspend fun insertDebt(debt: Debt): Long

    @Update
    suspend fun updateDebt(debt: Debt)

    @Delete
    suspend fun deleteDebt(debt: Debt)

    @Insert
    suspend fun insertRepayment(repayment: Repayment): Long

    @Delete
    suspend fun deleteRepayment(repayment: Repayment)

    @Query("SELECT * FROM people")
    suspend fun allPeople(): List<Person>

    @Query("SELECT * FROM debts")
    suspend fun allDebts(): List<Debt>

    @Query("SELECT * FROM repayments")
    suspend fun allRepayments(): List<Repayment>

    @Insert
    suspend fun insertPeople(items: List<Person>)

    @Insert
    suspend fun insertDebts(items: List<Debt>)

    @Insert
    suspend fun insertRepayments(items: List<Repayment>)

    @Query("DELETE FROM people")
    suspend fun clearPeople()

    @Query("DELETE FROM debts")
    suspend fun clearDebts()

    @Query("DELETE FROM repayments")
    suspend fun clearRepayments()
}
