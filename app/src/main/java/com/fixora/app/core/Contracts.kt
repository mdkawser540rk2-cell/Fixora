package com.fixora.app.core

/** Stable storage/wire names, never enum ordinals. Running is not a saved result. */
enum class ResultStatus { NORMAL, REVIEW, ISSUE, UNAVAILABLE, DENIED, SKIPPED, ERROR }
enum class Method { AUTOMATIC, MANUAL }
enum class ScanState { RUNNING, COMPLETE, PARTIAL }
enum class Language(val tag: String) { BN("bn"), EN("en"); companion object { fun from(raw: String?) = entries.firstOrNull { it.tag == raw } ?: BN } }
enum class ThemeMode { SYSTEM, LIGHT, DARK; companion object { fun from(raw: String?) = entries.firstOrNull { it.name == raw } ?: SYSTEM } }
data class Preferences(val language: Language = Language.BN, val theme: ThemeMode = ThemeMode.SYSTEM, val onboarded: Boolean = false)
data class Fact(val testId: String, val status: ResultStatus, val method: Method, val observedAt: Long,
    val source: String, val rawValue: Long? = null, val unit: String? = null, val reasonCode: String? = null,
    val guideIds: List<String> = emptyList(), val detailsVersion: Int = 1, val textValue: String? = null) {
    init {
        require(testId.isNotBlank() && source.isNotBlank() && observedAt >= 0 && detailsVersion > 0)
        require((rawValue == null) == (unit == null))
        require(textValue == null || (rawValue == null && textValue.isNotBlank() && textValue.length <= 512))
        if (status in setOf(ResultStatus.UNAVAILABLE, ResultStatus.DENIED, ResultStatus.SKIPPED, ResultStatus.ERROR)) {
            require(rawValue == null && textValue == null && !reasonCode.isNullOrBlank())
        }
    }
}
data class Coverage(val normal: Int, val review: Int, val issue: Int, val unknown: Int, val total: Int)
fun coverage(facts: List<Fact>): Coverage {
    require(facts.map { it.testId }.distinct().size == facts.size)
    val n = facts.count { it.status == ResultStatus.NORMAL }; val r = facts.count { it.status == ResultStatus.REVIEW }; val i = facts.count { it.status == ResultStatus.ISSUE }
    return Coverage(n, r, i, facts.size - n - r - i, facts.size)
}
interface BatteryProvider { suspend fun read(): List<Fact> }
interface DeviceProvider { suspend fun read(): List<Fact> }
interface HardwareSession { suspend fun start(testId: String); suspend fun stop() }
interface NetworkProvider { suspend fun localFacts(): List<Fact> }
interface ApkInspector { suspend fun inspect(contentUri: String): List<Fact> }
interface RuleEngine { fun match(facts: List<Fact>, symptomId: String): List<String> }
interface BackupService { suspend fun validateAndPreview(contentUri: String): BackupPreview; suspend fun importConfirmed(preview: BackupPreview) }
data class BackupPreview(val stagingId: String, val recordCount: Int, val conflicts: Int)
