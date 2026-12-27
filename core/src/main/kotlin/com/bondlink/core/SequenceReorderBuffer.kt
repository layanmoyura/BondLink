package com.bondlink.core

/**
 * Bounded sequence/reorder buffer foundation for future Stage 5 multipath transport.
 * NOT wired into live packet forwarding yet.
 */
class BoundedReorderBuffer<T>(
    private val maxWindowSize: Int = 64,
) {
    init {
        require(maxWindowSize > 0) { "maxWindowSize must be > 0" }
    }

    private var nextExpectedSeq: Long = 0L
    private val buffered = sortedMapOf<Long, T>()
    var droppedOldCount: Long = 0L
        private set
    var droppedDuplicateCount: Long = 0L
        private set
    var gapSkipCount: Long = 0L
        private set

    fun insert(seq: Long, item: T): List<T> {
        if (seq < nextExpectedSeq) {
            droppedOldCount++
            return emptyList()
        }
        if (seq == nextExpectedSeq) {
            val released = mutableListOf(item)
            nextExpectedSeq++
            drainInOrder(released)
            return released
        }
        if (buffered.containsKey(seq)) {
            droppedDuplicateCount++
            return emptyList()
        }

        // If the gap exceeds maxWindowSize, advance window to remain strictly bounded.
        val overflow = (seq - nextExpectedSeq) >= maxWindowSize
        if (overflow) {
            val targetExpected = seq - maxWindowSize + 1
            val iter = buffered.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                if (entry.key < targetExpected) {
                    iter.remove()
                }
            }
            nextExpectedSeq = targetExpected
            gapSkipCount++
        }

        buffered[seq] = item
        val released = mutableListOf<T>()
        drainInOrder(released)
        return released
    }

    private fun drainInOrder(out: MutableList<T>) {
        while (true) {
            val next = buffered.remove(nextExpectedSeq) ?: break
            out.add(next)
            nextExpectedSeq++
        }
    }

    fun bufferedCount(): Int = buffered.size
    fun expectedSequence(): Long = nextExpectedSeq

    fun reset(startSeq: Long = 0L) {
        nextExpectedSeq = startSeq
        buffered.clear()
        droppedOldCount = 0L
        droppedDuplicateCount = 0L
        gapSkipCount = 0L
    }
}
