package com.fixora.app
import com.fixora.app.core.*
import org.junit.Test
import org.junit.Assert.*
class ContractsTest {
    @Test fun defaultsAreBengaliAndSystemTheme() { assertEquals(Language.BN,Language.from(null)); assertEquals(ThemeMode.SYSTEM,ThemeMode.from("invalid")); assertFalse(Preferences().onboarded) }
    @Test fun unknownDoesNotCountAsNormal() { val facts=listOf(Fact("one",ResultStatus.NORMAL,Method.AUTOMATIC,1,"test",0,"bytes"),Fact("two",ResultStatus.SKIPPED,Method.MANUAL,1,"test",reasonCode="user_skip")); assertEquals(Coverage(1,0,0,1,2),coverage(facts)) }
    @Test(expected=IllegalArgumentException::class) fun unavailableCannotBeZero() { Fact("one",ResultStatus.UNAVAILABLE,Method.AUTOMATIC,1,"test",0,"bytes","unsupported") }
    @Test(expected=IllegalArgumentException::class) fun unknownNeedsReason() { Fact("one",ResultStatus.DENIED,Method.AUTOMATIC,1,"test") }
    @Test(expected=IllegalArgumentException::class) fun duplicateTestCannotInflateCoverage() { val f=Fact("one",ResultStatus.NORMAL,Method.AUTOMATIC,1,"test"); coverage(listOf(f,f)) }
    @Test fun noFactsHasZeroCoverage() { assertEquals(Coverage(0,0,0,0,0),coverage(emptyList())) }
}
