package pl.cashshare.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import pl.cashshare.R
import pl.cashshare.data.DebtWithRepayments
import pl.cashshare.data.Direction
import pl.cashshare.data.Money
import pl.cashshare.data.isSettled
import pl.cashshare.data.remaining

object Remind {
    fun message(context: Context, name: String, debts: List<DebtWithRepayments>): String {
        val active = debts.filter { !it.isSettled && it.remaining > 0 && it.debt.direction == Direction.OWED_TO_ME }
        val lines = active.joinToString("\n") { "• ${it.debt.title}: ${Money.format(it.remaining, it.debt.currency)}" }
        val firstName = name.substringBefore(' ')
        return context.getString(R.string.remind_message, firstName, lines)
    }

    /** One message for a shared debt, listing what each person still owes. */
    fun groupMessage(context: Context, title: String, members: List<Pair<String, List<DebtWithRepayments>>>): String {
        val lines = members.mapNotNull { (name, debts) ->
            val open = debts.filter { !it.isSettled && it.remaining > 0 && it.debt.direction == Direction.OWED_TO_ME }
            if (open.isEmpty()) null
            else "• $name: " + open.groupBy { it.debt.currency }.entries
                .joinToString(" + ") { (c, l) -> Money.format(l.sumOf { it.remaining }, c) }
        }.joinToString("\n")
        return context.getString(R.string.remind_group_message, title, lines)
    }

    fun sms(context: Context, phone: String, text: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone)))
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
