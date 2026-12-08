package pl.cashshare.data

/** One row on the main list: either a single person or a debt shared by several people. */
sealed interface Entry {
    val key: String
    val debts: List<DebtWithRepayments>

    data class PersonEntry(val person: Person, override val debts: List<DebtWithRepayments>) : Entry {
        override val key: String get() = "p${person.id}"
    }

    data class GroupEntry(
        val groupId: String,
        val title: String,
        val members: List<Pair<Person, List<DebtWithRepayments>>>,
    ) : Entry {
        override val key: String get() = "g$groupId"
        override val debts: List<DebtWithRepayments> get() = members.flatMap { it.second }
    }
}

/** Ids of groups that contain debts of at least two different people. */
fun List<PersonWithDebts>.multiPersonGroups(): Set<String> =
    flatMap { p -> p.debts.mapNotNull { d -> d.debt.groupId?.let { it to p.person.id } } }
        .groupBy({ it.first }, { it.second })
        .filterValues { it.distinct().size >= 2 }
        .keys

fun groupTitle(debts: List<DebtWithRepayments>): String =
    debts.sortedBy { it.debt.id }.map { it.debt.title }.distinct().joinToString(", ")

/** Builds the main-list entries for one direction, showing only entries with something left to pay. */
fun List<PersonWithDebts>.entries(direction: Int): List<Entry> {
    val groups = multiPersonGroups()
    val result = mutableListOf<Entry>()
    for (p in this) {
        val own = p.debts.filter { it.debt.direction == direction && !it.isSettled && it.debt.groupId !in groups }
        if (own.isNotEmpty()) result += Entry.PersonEntry(p.person, own)
    }
    val inGroups = flatMap { p -> p.debts.filter { it.debt.direction == direction && it.debt.groupId in groups }.map { p.person to it } }
    inGroups.groupBy { it.second.debt.groupId!! }.forEach { (gid, list) ->
        val all = list.map { it.second }
        if (all.any { !it.isSettled }) {
            val members = list.groupBy { it.first.id }.map { (_, l) -> l.first().first to l.map { it.second } }
                .sortedBy { it.first.name.lowercase() }
            result += Entry.GroupEntry(gid, groupTitle(all), members)
        }
    }
    return result.sortedByDescending { e -> e.debts.remainingByCurrency().values.sum() }
}

/** All debts (any state) of a group, with their people. */
fun List<PersonWithDebts>.group(groupId: String): Entry.GroupEntry? {
    val list = flatMap { p -> p.debts.filter { it.debt.groupId == groupId }.map { p.person to it } }
    if (list.isEmpty()) return null
    val members = list.groupBy { it.first.id }.map { (_, l) -> l.first().first to l.map { it.second } }
        .sortedBy { it.first.name.lowercase() }
    return Entry.GroupEntry(groupId, groupTitle(list.map { it.second }), members)
}
