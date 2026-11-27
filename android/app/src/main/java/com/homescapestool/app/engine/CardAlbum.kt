package com.homescapestool.app.engine

/**
 * Cards — the album under `SpecialEvents.CardsCollection.*`.
 * Port of `src/engine/cards.ts`.
 *
 *   OwnedCards[] {"t":"ds","v":{"cardId":"card_09","generatedCount":1,
 *                                "inStockCount":1,"isNew":false}}
 *   OwnedSets[]  {"t":"ds","v":{"setId":"set_01","lastSeenProgress":2,…}}
 *
 * Catalog (measured on the live event): 150 cards, 15 sets of 10; `card_NN`
 * belongs to `floor((N-1)/10)+1`. `inStockCount` is capped at 4 in-game —
 * beyond that the event converts the copy to trade tokens, so writing 99 would
 * desync the UI. `lastSeenProgress` is DERIVED and re-derived here.
 */
object Cards {

    const val PER_SET = 10
    const val COUNT = 150
    const val SET_COUNT = COUNT / PER_SET
    const val STOCK_CAP = 4
    const val BATCH_MAX = 100

    const val ALBUM = "SpecialEvents.CardsCollection.v.Core.v.OwnedCards"
    const val SETS = "SpecialEvents.CardsCollection.v.Core.v.OwnedSets"

    fun cardIdOf(num: Int): String = "card_" + num.toString().padStart(2, '0')
    fun setOfCard(num: Int): Int = (num - 1) / PER_SET + 1
    fun parseSetId(id: String): Int? =
        Regex("^set_(\\d{2})$").find(id)?.groupValues?.get(1)?.toIntOrNull()

    data class Owned(
        val index: Int,
        val num: Int,
        val cardId: String,
        val set: Int,
        val generated: Long,
        val stock: Long,
    )

    data class AlbumState(
        val byNum: Map<Int, Owned>,
        val ownedPerSet: Map<Int, Int>,
        val setRows: List<Triple<Int, Int, Long>>, // index, set, lastSeenProgress
        val uniqueOwned: Int,
        val totalCopies: Long,
        val present: Boolean,
    )

    fun read(save: SaveGame): AlbumState {
        val byNum = LinkedHashMap<Int, Owned>()
        val perSet = LinkedHashMap<Int, Int>()
        for (s in 1..SET_COUNT) perSet[s] = 0
        val present = save.has(ALBUM)
        var copies = 0L

        if (present) {
            val n = save.arrayCount(ALBUM)
            for (i in 0 until n) {
                val idPath = "$ALBUM[$i].v.cardId"
                if (!save.has(idPath)) continue
                val cardId = save.string(idPath)
                val num = Regex("(\\d+)").find(cardId)?.groupValues?.get(1)?.toIntOrNull() ?: continue
                if (num !in 1..COUNT) continue
                val genPath = "$ALBUM[$i].v.generatedCount"
                val stockPath = "$ALBUM[$i].v.inStockCount"
                val row = Owned(
                    index = i,
                    num = num,
                    cardId = cardId,
                    set = setOfCard(num),
                    generated = if (save.has(genPath)) save.number(genPath) else 0L,
                    stock = if (save.has(stockPath)) save.number(stockPath) else 0L,
                )
                byNum[num] = row
                perSet[row.set] = (perSet[row.set] ?: 0) + 1
                copies += row.stock
            }
        }

        val setRows = ArrayList<Triple<Int, Int, Long>>()
        if (save.has(SETS)) {
            val n = save.arrayCount(SETS)
            for (i in 0 until n) {
                val idPath = "$SETS[$i].v.setId"
                if (!save.has(idPath)) continue
                val set = parseSetId(save.string(idPath)) ?: continue
                val lp = "$SETS[$i].v.lastSeenProgress"
                setRows.add(Triple(i, set, if (save.has(lp)) save.number(lp) else 0L))
            }
        }

        return AlbumState(byNum, perSet, setRows, byNum.size, copies, present)
    }

    data class Plan(
        val ops: List<Op>,
        val bumps: List<Triple<Int, Long, Long>>,
        val added: List<Int>,
        val capped: List<Int>,
    )

    /**
     * Plan a grant of `copies` of each selected card. Owned rows are bumped in
     * place (keeping `generatedCount` above `inStockCount`); new rows are
     * appended whole; every touched set's derived progress is re-derived.
     */
    fun planGrants(save: SaveGame, nums: Collection<Int>, copies: Int): Plan {
        val ops = ArrayList<Op>()
        val bumps = ArrayList<Triple<Int, Long, Long>>()
        val added = ArrayList<Int>()
        val capped = ArrayList<Int>()
        val want = copies.coerceAtLeast(1)
        val st = read(save)
        val touched = HashSet<Int>()

        for (num in nums.sorted()) {
            if (num !in 1..COUNT) continue
            val row = st.byNum[num]
            if (row != null) {
                val target = minOf(STOCK_CAP.toLong(), row.stock + want)
                if (target <= row.stock) { capped.add(num); continue }
                ops.add(Op("$ALBUM[${row.index}].v.inStockCount", target))
                if (row.generated < target) {
                    ops.add(Op("$ALBUM[${row.index}].v.generatedCount", target))
                }
                bumps.add(Triple(num, row.stock, target))
                touched.add(row.set)
                continue
            }
            val clamped = minOf(STOCK_CAP, want).toLong()
            ops.add(
                Op(
                    ALBUM,
                    mapOf(
                        "t" to "ds",
                        "v" to mapOf(
                            "cardId" to cardIdOf(num),
                            "generatedCount" to clamped,
                            "inStockCount" to clamped,
                            "isNew" to false,
                        ),
                    ),
                    append = true,
                )
            )
            added.add(num)
            touched.add(setOfCard(num))
        }

        val ownedAfter = HashMap(st.ownedPerSet)
        for (num in added) {
            val s = setOfCard(num)
            ownedAfter[s] = (ownedAfter[s] ?: 0) + 1
        }
        for ((index, set, lastSeen) in st.setRows) {
            if (set !in touched) continue
            val next = minOf(PER_SET, ownedAfter[set] ?: 0).toLong()
            if (next == lastSeen) continue
            ops.add(Op("$SETS[$index].v.lastSeenProgress", next))
        }
        return Plan(ops, bumps, added, capped)
    }
}
