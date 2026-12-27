package com.bondlink.core

data class DiagnosticEvent(
    val timestampEpochMs: Long,
    val category: String,
    val message: String,
)

/**
 * Bounded non-PII diagnostic event log for on-device debugging.
 * Never store packet payloads, keys, tokens, SSIDs, or user traffic.
 */
class BoundedEventLog(
    private val maxEntries: Int = 50,
) {
    private val entries = ArrayDeque<DiagnosticEvent>()

    @Synchronized
    fun record(category: String, message: String, timestampEpochMs: Long = System.currentTimeMillis()) {
        if (entries.size >= maxEntries) {
            entries.removeFirst()
        }
        entries.addLast(DiagnosticEvent(timestampEpochMs, category, message))
    }

    @Synchronized
    fun snapshotNewestFirst(): List<DiagnosticEvent> = entries.toList().asReversed()

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
