package pl.cashshare.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable

/** Direction of a debt. */
object Direction {
    /** I owe money to the person. */
    const val I_OWE = 0

    /** The person owes money to me. */
    const val OWED_TO_ME = 1
}

@Serializable
@Entity(tableName = "people")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String? = null,
    val avatarPath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("personId")],
)
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val direction: Int,
    val title: String,
    /** Amount in minor units (1/100). For monthly debts this is the amount per month. */
    val amountMinor: Long,
    val currency: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** For monthly debts: the date of the first instalment. */
    val startDate: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val note: String = "",
    val monthly: Boolean = false,
    /** For monthly debts: when the subscription stopped (no further instalments). */
    val endDate: Long? = null,
    /** Debts saved together for several people share a group id and are shown as one entry. */
    val groupId: String? = null,
    /** Photo of the receipt, stored in the app's private files. */
    val receiptPath: String? = null,
    /**
     * For monthly debts: the payment window in each month (days of month, 1..31). The
     * instalment is charged on [payFromDay] and is due by [payToDay].
     */
    val payFromDay: Int? = null,
    val payToDay: Int? = null,
)

@Serializable
@Entity(
    tableName = "repayments",
    foreignKeys = [
        ForeignKey(
            entity = Debt::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("debtId")],
)
data class Repayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amountMinor: Long,
    val date: Long = System.currentTimeMillis(),
    val note: String = "",
    /** True when the rest of the debt was forgiven instead of paid back. */
    val forgiven: Boolean = false,
)

data class DebtWithRepayments(
    @Embedded val debt: Debt,
    @Relation(parentColumn = "id", entityColumn = "debtId")
    val repayments: List<Repayment>,
)

data class DebtFull(
    @Embedded val debt: Debt,
    @Relation(parentColumn = "id", entityColumn = "debtId")
    val repayments: List<Repayment>,
    @Relation(parentColumn = "personId", entityColumn = "id")
    val person: Person,
)

data class PersonWithDebts(
    @Embedded val person: Person,
    @Relation(entity = Debt::class, parentColumn = "id", entityColumn = "personId")
    val debts: List<DebtWithRepayments>,
)
