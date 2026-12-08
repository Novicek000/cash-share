package pl.cashshare.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import pl.cashshare.widget.CashWidget
import java.io.File

class Repository(private val context: Context, private val db: AppDatabase, val settings: SettingsStore) {
    private val dao = db.dao()

    val peopleWithDebts: Flow<List<PersonWithDebts>> = dao.peopleWithDebts()
    val people: Flow<List<Person>> = dao.people()
    val allDebts: Flow<List<DebtFull>> = dao.allDebtsFull()

    fun person(id: Long): Flow<PersonWithDebts?> = dao.personWithDebts(id)
    fun debt(id: Long): Flow<DebtFull?> = dao.debtFull(id)
    suspend fun debtOnce(id: Long): Debt? = dao.debt(id)
    suspend fun personOnce(id: Long): Person? = dao.person(id)
    suspend fun allDebtsOnce(): List<DebtFull> = dao.allDebtsFullOnce()

    suspend fun addPerson(person: Person): Long = dao.insertPerson(person).also { refreshWidgets() }

    suspend fun updatePerson(person: Person) {
        dao.updatePerson(person)
        refreshWidgets()
    }

    suspend fun deletePerson(person: Person) {
        dao.deletePerson(person)
        person.avatarPath?.let { runCatching { File(it).delete() } }
        refreshWidgets()
    }

    suspend fun saveDebt(debt: Debt): Long {
        val id = if (debt.id == 0L) dao.insertDebt(debt) else debt.id.also { dao.updateDebt(debt) }
        refreshWidgets()
        return id
    }

    suspend fun deleteDebt(debt: Debt) {
        dao.deleteDebt(debt)
        refreshWidgets()
    }

    suspend fun addRepayment(repayment: Repayment): Long =
        dao.insertRepayment(repayment).also { refreshWidgets() }

    /**
     * Records one transfer of [amount] (in [currency]) against several debts of a person,
     * paying the oldest / earliest-due debts first. Returns the created repayments.
     */
    suspend fun payTowards(debts: List<DebtWithRepayments>, currency: String, amount: Long, date: Long, note: String): List<Repayment> {
        var left = amount
        val created = mutableListOf<Repayment>()
        val ordered = debts.filter { it.debt.currency == currency && it.remaining > 0 }
            .sortedWith(compareBy<DebtWithRepayments>({ it.debt.dueDate ?: Long.MAX_VALUE }, { it.debt.createdAt }))
        for ((i, d) in ordered.withIndex()) {
            if (left <= 0) break
            val part = if (i == ordered.lastIndex) left else minOf(left, d.remaining)
            val r = Repayment(debtId = d.debt.id, amountMinor = part, date = date, note = note)
            created += r.copy(id = dao.insertRepayment(r))
            left -= part
        }
        refreshWidgets()
        return created
    }

    suspend fun deleteRepayments(items: List<Repayment>) {
        items.forEach { dao.deleteRepayment(it) }
        refreshWidgets()
    }

    suspend fun deleteRepayment(repayment: Repayment) {
        dao.deleteRepayment(repayment)
        refreshWidgets()
    }

    suspend fun restoreRepayment(repayment: Repayment) {
        dao.insertRepayment(repayment)
        refreshWidgets()
    }

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val s = settings.current
        val data = BackupData(
            country = s.country,
            currency = s.currency,
            people = dao.allPeople(),
            debts = dao.allDebts(),
            repayments = dao.allRepayments(),
        )
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(BackupJson.encode(data).toByteArray(Charsets.UTF_8))
        } ?: error("Cannot open file")
    }

    /** Replaces all data with the backup. Returns number of imported debts. */
    suspend fun importFrom(uri: Uri): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("Cannot open file")
        val data = BackupJson.decode(text)
        db.withTransaction {
            dao.clearRepayments()
            dao.clearDebts()
            dao.clearPeople()
            dao.insertPeople(data.people.map { p -> p.copy(avatarPath = p.avatarPath?.takeIf { File(it).exists() }) })
            dao.insertDebts(data.debts)
            dao.insertRepayments(data.repayments)
        }
        if (data.country != null && data.currency != null) {
            settings.setCountry(data.country)
            settings.setCurrency(data.currency)
        }
        refreshWidgets()
        data.debts.size
    }

    suspend fun refreshWidgets() {
        runCatching { CashWidget.updateAll(context) }
    }
}
