package pl.cashshare.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupData(
    val app: String = "CashShare",
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val country: String? = null,
    val currency: String? = null,
    val people: List<Person>,
    val debts: List<Debt>,
    val repayments: List<Repayment>,
)

object BackupJson {
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(data: BackupData): String = json.encodeToString(BackupData.serializer(), data)

    fun decode(text: String): BackupData = json.decodeFromString(BackupData.serializer(), text)
}
