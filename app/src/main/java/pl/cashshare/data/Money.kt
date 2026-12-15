package pl.cashshare.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun LocalDate.toEpochMillis(): Long = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun today(): LocalDate = LocalDate.now()

private val NON_MONEY = setOf(
    "XTS", "XXX", "XAU", "XAG", "XPD", "XPT", "XBA", "XBB", "XBC", "XBD", "XSU", "XUA", "XFO", "XFU",
    "BOV", "CHE", "CHW", "CLF", "COU", "MXV", "USN", "USS", "UYI", "UYW",
)

object Money {
    fun format(minor: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String {
        val value = BigDecimal.valueOf(minor).movePointLeft(2)
        return try {
            val currency = Currency.getInstance(currencyCode)
            val fmt = NumberFormat.getCurrencyInstance(locale)
            fmt.currency = currency
            val digits = currency.defaultFractionDigits.coerceIn(0, 2)
            fmt.minimumFractionDigits = if (minor % 100 == 0L) 0 else digits
            fmt.maximumFractionDigits = 2
            fmt.format(value)
        } catch (_: Exception) {
            "${value.stripTrailingZeros().toPlainString()} $currencyCode"
        }
    }

    /** Parses user input such as "12,50" or "1 200.5" into minor units. Returns null if invalid. */
    fun parse(input: String): Long? {
        val cleaned = input.trim().replace(" ", "").replace(" ", "").replace(',', '.')
        if (cleaned.isEmpty()) return null
        val bd = cleaned.toBigDecimalOrNull() ?: return null
        if (bd.signum() < 0) return null
        return try {
            bd.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun toInput(minor: Long): String = BigDecimal.valueOf(minor).movePointLeft(2).stripTrailingZeros().toPlainString()

    fun symbol(code: String): String = try {
        Currency.getInstance(code).getSymbol(Locale.getDefault())
    } catch (_: Exception) {
        code
    }

    fun displayName(code: String): String = try {
        Currency.getInstance(code).getDisplayName(Locale.getDefault())
    } catch (_: Exception) {
        code
    }

    fun allCurrencies(): List<Currency> = Currency.getAvailableCurrencies()
        .filter { it.currencyCode !in NON_MONEY }
        .sortedBy { it.currencyCode }

    fun currencyForCountry(countryCode: String): String? = try {
        Currency.getInstance(Locale.Builder().setRegion(countryCode).build())?.currencyCode
    } catch (_: Exception) {
        null
    }
}

private fun LocalDate.atDay(day: Int): LocalDate = withDayOfMonth(day.coerceIn(1, lengthOfMonth()))

/** True when a monthly payment window (e.g. 1st–10th) is set. */
val Debt.hasPayWindow: Boolean get() = monthly && payFromDay != null && payToDay != null

/**
 * Date of the first monthly charge. With a payment window the instalment is charged on the
 * window's first day, starting in the month of [Debt.startDate].
 */
fun Debt.firstCharge(): LocalDate {
    val start = startDate.toLocalDate()
    return if (hasPayWindow) start.atDay(payFromDay!!) else start
}

/** Number of monthly instalments charged so far (inclusive of the first one). */
fun Debt.periods(now: LocalDate = today()): Long {
    if (!monthly) return 1
    val start = firstCharge()
    val end = endDate?.toLocalDate()?.let { if (it.isBefore(now)) it else now } ?: now
    if (end.isBefore(start)) return 0
    return ChronoUnit.MONTHS.between(start, end) + 1
}

fun Debt.nextInstalment(now: LocalDate = today()): LocalDate? {
    if (!monthly) return null
    val start = firstCharge()
    val next = if (now.isBefore(start)) start else start.plusMonths(periods(now))
    val end = endDate?.toLocalDate()
    return if (end != null && next.isAfter(end)) null else next
}

/**
 * A monthly debt has ended when no further instalment will be charged: either it was
 * stopped, or its planned last instalment (endDate) has already been charged.
 */
fun Debt.hasEnded(now: LocalDate = today()): Boolean = monthly && endDate != null && nextInstalment(now) == null

val DebtWithRepayments.total: Long get() = debt.amountMinor * debt.periods()
val DebtWithRepayments.paid: Long get() = repayments.sumOf { it.amountMinor }
val DebtWithRepayments.remaining: Long get() = (total - paid).coerceAtLeast(0)
val DebtWithRepayments.progress: Float get() = if (total <= 0) 1f else (paid.toFloat() / total).coerceIn(0f, 1f)

/** A debt is settled (archived) when fully repaid and, for monthly debts, the subscription has ended. */
val DebtWithRepayments.isSettled: Boolean get() = remaining <= 0 && (!debt.monthly || debt.hasEnded())
/** For a monthly debt with a payment window: the last day to pay the latest charged instalment. */
fun Debt.currentPayDeadline(now: LocalDate = today()): LocalDate? {
    if (!hasPayWindow) return null
    val p = periods(now)
    if (p <= 0) return null
    val charge = firstCharge().plusMonths(p - 1)
    val from = payFromDay!!
    val to = payToDay!!
    return if (to >= from) charge.atDay(to) else charge.plusMonths(1).atDay(to)
}

val DebtWithRepayments.isOverdue: Boolean
    get() {
        if (isSettled || remaining <= 0) return false
        if (debt.dueDate != null && debt.dueDate.toLocalDate().isBefore(today())) return true
        val deadline = debt.currentPayDeadline() ?: return false
        // Late if this month's window has passed, or older instalments are still unpaid.
        return deadline.isBefore(today()) || remaining > debt.amountMinor
    }

fun DebtFull.toDwr() = DebtWithRepayments(debt, repayments)

/** Sum of remaining amounts per currency. */
fun List<DebtWithRepayments>.remainingByCurrency(): Map<String, Long> =
    filter { !it.isSettled }.groupBy { it.debt.currency }
        .mapValues { (_, list) -> list.sumOf { it.remaining } }
        .filterValues { it > 0 }

fun Map<String, Long>.formatJoined(defaultCurrency: String): String {
    if (isEmpty()) return Money.format(0, defaultCurrency)
    return entries.sortedByDescending { if (it.key == defaultCurrency) Long.MAX_VALUE else it.value }
        .joinToString(" + ") { Money.format(it.value, it.key) }
}

fun List<DebtWithRepayments>.overallProgress(): Float {
    val active = filter { !it.isSettled }
    if (active.isEmpty()) return 1f
    val total = active.sumOf { it.total }
    val paid = active.sumOf { it.paid.coerceAtMost(it.total) }
    return if (total <= 0) 1f else (paid.toFloat() / total).coerceIn(0f, 1f)
}
