package com.fixora.app

import com.fixora.app.core.*
import com.fixora.app.domain.scan.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class CoreScanTest {
    @Test fun batteryUnitsAndSentinel() {
        assertEquals(50L, validBatteryPercent(40,80))
        assertNull(validBatteryPercent(-1,100))
        assertNull(validBatteryPercent(101,100))
        assertNull(validBatteryPercent(0,0))
        assertNull(batteryProperty(Int.MIN_VALUE))
        assertEquals(-200000L,batteryProperty(-200000))
        assertEquals(800L,estimatedPowerMw(4000,200000))
        assertEquals(-800L,estimatedPowerMw(4000,-200000))
        assertNull(estimatedPowerMw(null,100))
        assertNull(estimatedPowerMw(0,100))
    }
    @Test fun duplicateGate() {
        val gate=ScanGate()
        assertTrue(gate.tryStart())
        assertFalse(gate.tryStart())
        gate.finish()
        assertTrue(gate.tryStart())
    }
    @Test fun unavailableAndDeniedDoNotBecomeNormal() = runBlocking {
        val outcome=CoreScan(listOf(
            ProbeGroup(listOf("missing"),"fixture"){ emptyList() },
            ProbeGroup(listOf("denied"),"fixture"){ throw SecurityException() },
            ProbeGroup(listOf("error"),"fixture"){ throw IllegalStateException() }
        )).run()
        assertFalse(outcome.partial)
        assertEquals(listOf(ResultStatus.UNAVAILABLE,ResultStatus.DENIED,ResultStatus.ERROR),outcome.facts.map{it.status})
        assertTrue(outcome.facts.all{it.rawValue==null && it.textValue==null})
    }
    @Test fun timeoutMarkedError() = runBlocking {
        val outcome=CoreScan(listOf(ProbeGroup(listOf("slow"),"fixture"){delay(1000); emptyList()}),deadlineMs=20).run()
        assertEquals("timeout",outcome.facts.single().reasonCode)
        assertEquals(ResultStatus.ERROR,outcome.facts.single().status)
    }
    @Test fun cancellationPreservesCompletedReadings() = runBlocking {
        val progress=CompletableDeferred<Unit>()
        val completed=CompletableDeferred<ScanOutcome>()
        val engine=CoreScan(listOf(
            ProbeGroup(listOf("first"),"fixture"){listOf(Fact("first",ResultStatus.NORMAL,Method.AUTOMATIC,1,"fixture",1,"unit"))},
            ProbeGroup(listOf("later"),"fixture"){awaitCancellation()}
        ))
        val job=launch { completed.complete(engine.run { count,_ -> if(count==1) progress.complete(Unit) }) }
        withTimeout(5000){ progress.await() }
        job.cancelAndJoin()
        val outcome=withTimeout(5000){completed.await()}
        assertTrue(outcome.partial)
        assertEquals(ResultStatus.NORMAL,outcome.facts.first().status)
        assertEquals(ResultStatus.SKIPPED,outcome.facts.last().status)
        assertNull(outcome.facts.last().rawValue)
    }
    @Test fun textAndNumericMutuallyExclusive() {
        val fact=Fact("model",ResultStatus.NORMAL,Method.AUTOMATIC,1,"Build",textValue="Real device")
        assertEquals("Real device",fact.textValue)
        try { fact.copy(rawValue=1,unit="API"); fail("Text and numeric values cannot coexist") } catch (_: IllegalArgumentException) {}
        try { fact.copy(status=ResultStatus.UNAVAILABLE,reasonCode="unsupported"); fail("Unavailable cannot include value") } catch (_: IllegalArgumentException) {}
    }
}
