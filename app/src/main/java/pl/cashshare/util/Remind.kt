package pl.cashshare.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import pl.cashshare.R
import pl.cashshare.data.DebtWithRepayments
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.isSettled
import pl.cashshare.data.remaining

object Remind {
    private fun open(debts: List<DebtWithRepayments>) =
        debts.filter { !it.isSettled && it.remaining > 0 && it.debt.direction == Direction.OWED_TO_ME }

    /** "Siema, przypominam o Internet 20 zł, Prąd 50 zł" – no name in the greeting. */
    fun message(context: Context, debts: List<DebtWithRepayments>): String =
        context.getString(R.string.remind_message, items(open(debts)))

    /** "Internet 20 zł, Prąd 50 zł" */
    fun items(debts: List<DebtWithRepayments>): String =
        debts.joinToString(", ") { "${it.debt.title} ${Money.format(it.remaining, it.debt.currency)}" }

    /**
     * One message for a shared debt. When everybody owes the same, it reads
     * "Siema, przypominam o Internet 20 zł"; only when amounts differ are the
     * people listed so each knows their share.
     */
    fun groupMessage(context: Context, title: String, members: List<Pair<String, List<DebtWithRepayments>>>): String =
        context.getString(R.string.remind_group_message, groupBody(title, members))

    fun groupBody(title: String, members: List<Pair<String, List<DebtWithRepayments>>>): String {
        val amounts = members.mapNotNull { (name, debts) ->
            val o = open(debts)
            if (o.isEmpty()) null
            else name to o.groupBy { it.debt.currency }.entries
                .joinToString(" + ") { (c, l) -> Money.format(l.sumOf { it.remaining }, c) }
        }
        val distinct = amounts.map { it.second }.distinct()
        return if (distinct.size <= 1) "$title ${distinct.firstOrNull().orEmpty()}".trim()
        else "$title (" + amounts.joinToString(", ") { (n, a) -> "${n.substringBefore(' ')} $a" } + ")"
    }

    fun sms(context: Context, phone: String, text: String) = smsGroup(context, listOf(phone), text)

    /** Opens the SMS app with all numbers as recipients (a group conversation). */
    fun smsGroup(context: Context, phones: List<String>, text: String) {
        val sep = if (Build.MANUFACTURER.equals("samsung", ignoreCase = true)) "," else ";"
        val to = phones.map { it.filter { c -> c.isDigit() || c == '+' } }.filter { it.isNotEmpty() }.distinct()
        if (to.isEmpty()) return share(context, text)
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + to.joinToString(sep)))
            .putExtra("sms_body", text)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            share(context, text)
        }
    }

    fun share(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.remind_share_title)))
    }
}
