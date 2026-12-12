package com.fixora.app.domain.scan

import com.fixora.app.core.*
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean

data class ProbeGroup(val ids: List<String>, val source: String, val read: suspend () -> List<Fact>)
data class ScanOutcome(val facts: List<Fact>, val partial: Boolean)
class ScanGate {
    private val active = AtomicBoolean(false)
    fun tryStart() = active.compareAndSet(false, true)
    fun finish() { active.set(false) }
}
fun unavailable(id: String, source: String, reason: String = "unsupported", status: ResultStatus = ResultStatus.UNAVAILABLE) =
    Fact(id, status, Method.AUTOMATIC, System.currentTimeMillis(), source, reasonCode = reason)
fun validBatteryPercent(level: Int, scale: Int): Long? =
    if (scale > 0 && level in 0..scale) level.toLong() * 100 / scale else null
fun batteryProperty(value: Int): Long? = value.takeUnless { it == Int.MIN_VALUE }?.toLong()
fun estimatedPowerMw(millivolts: Long?, microamps: Long?): Long? =
    if (millivolts == null || millivolts !in 1..20000 || microamps == null || microamps !in -100000000L..100000000L) null
    else millivolts * microamps / 1_000_000L

/** Groups run concurrently, but each is bounded; only immutable facts leave this use case.
 * A cancelled scan returns collected facts and marks the rest SKIPPED, never NORMAL. */
class CoreScan(private val groups: List<ProbeGroup>, private val deadlineMs: Long = 8000) {
    val ids = groups.flatMap { it.ids }
    init { require(ids.isNotEmpty() && ids.distinct().size == ids.size && deadlineMs > 0) }
    suspend fun run(progress: (Int, Int) -> Unit = { _, _ -> }): ScanOutcome {
        val completed = linkedMapOf<String, Fact>()
        var partial = false
        try {
            coroutineScope {
                groups.forEach { group ->
                    launch {
                        val facts = try {
                            withTimeoutOrNull(deadlineMs) { withContext(Dispatchers.IO) { group.read() } }
                                ?: group.ids.map { unavailable(it, group.source, "timeout", ResultStatus.ERROR) }
                        } catch (e: CancellationException) { throw e }
                        catch (_: SecurityException) {
                            group.ids.map { unavailable(it, group.source, "denied", ResultStatus.DENIED) }
                        } catch (_: Exception) {
                            group.ids.map { unavailable(it, group.source, "read_error", ResultStatus.ERROR) }
                        }
                        val byId = facts.associateBy { it.testId }
                        synchronized(completed) {
                            group.ids.forEach { id ->
                                completed[id] = byId[id] ?: unavailable(id, group.source, "unsupported")
                            }
                            progress(completed.size, ids.size)
                        }
                    }
                }
            }
        } catch (_: CancellationException) { partial = true }
        val all = groups.flatMap { group ->
            group.ids.map { id -> completed[id] ?: unavailable(id, group.source, "cancelled", ResultStatus.SKIPPED) }
        }
        return ScanOutcome(all, partial || all.any { it.status == ResultStatus.SKIPPED })
    }
}
