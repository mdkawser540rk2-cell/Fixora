import com.fixora.app.core.*
fun main() {
    fun rejects(block: ()->Unit) { check(runCatching(block).exceptionOrNull() is IllegalArgumentException) }
    val normal=Fact("n",ResultStatus.NORMAL,Method.AUTOMATIC,1,"fixture",0,"bytes")
    val skipped=Fact("s",ResultStatus.SKIPPED,Method.MANUAL,1,"fixture",reasonCode="skip")
    val denied=Fact("d",ResultStatus.DENIED,Method.AUTOMATIC,1,"fixture",reasonCode="permission")
    val cases=listOf<Pair<String,()->Unit>>(
        "default BN" to {check(Language.from(null)==Language.BN)},
        "invalid theme fallback" to {check(ThemeMode.from("x")==ThemeMode.SYSTEM)},
        "EN round trip" to {check(Language.from("en")==Language.EN)},
        "unknown excluded from normal" to {check(coverage(listOf(normal,skipped,denied))==Coverage(1,0,0,2,3))},
        "empty coverage" to {check(coverage(emptyList())==Coverage(0,0,0,0,0))},
        "duplicate rejected" to {rejects{coverage(listOf(normal,normal))}},
        "unavailable zero rejected" to {rejects{Fact("u",ResultStatus.UNAVAILABLE,Method.AUTOMATIC,1,"fixture",0,"bytes","unsupported")}},
        "denied reason required" to {rejects{Fact("d",ResultStatus.DENIED,Method.AUTOMATIC,1,"fixture")}},
        "value requires unit" to {rejects{Fact("v",ResultStatus.NORMAL,Method.AUTOMATIC,1,"fixture",1)}},
        "negative timestamp rejected" to {rejects{Fact("t",ResultStatus.NORMAL,Method.AUTOMATIC,-1,"fixture")}}
    )
    for((label,run) in cases) { run(); println("PASS $label") }; println("${cases.size}/${cases.size} checks passed (standalone JVM; not Android Gradle tests)")
}
