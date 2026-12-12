package com.fixora.app
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fixora.app.core.*
import com.fixora.app.data.ScanEntity
import com.fixora.app.data.DiagnosticEntity
import com.fixora.app.core.platform.androidCoreScan
import com.fixora.app.domain.scan.ScanGate
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.IOException
import android.database.sqlite.SQLiteException

sealed interface Load<out T> { data object Loading : Load<Nothing>; data object Failed : Load<Nothing>; data class Ready<T>(val value: T) : Load<T> }
sealed interface ScanUi {
    data object Idle : ScanUi
    data class Running(val done: Int, val total: Int) : ScanUi
    data object Saving : ScanUi
    data class Saved(val partial: Boolean, val count: Int, val total: Int) : ScanUi
    data object Failed : ScanUi
}
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: android.app.Application) : AndroidViewModel(application) {
    private val app = application as FixoraApplication
    private val retry = MutableStateFlow(0)
    private val retryReports = MutableStateFlow(0)
    val preferences = retry.flatMapLatest { app.preferences.preferences.map<Preferences, Load<Preferences>> { Load.Ready(it) }.onStart { emit(Load.Loading) }.catch { e -> if (e is IOException) emit(Load.Failed) else throw e } }.stateIn(viewModelScope, SharingStarted.Eagerly, Load.Loading)
    val reports = retryReports.flatMapLatest { app.reports.observeReports().map<List<ScanEntity>, Load<List<ScanEntity>>> { Load.Ready(it) }.onStart { emit(Load.Loading) }.catch { e -> if (e is SQLiteException || e is IOException) emit(Load.Failed) else throw e } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Load.Loading)
    private val scanEngine = androidCoreScan(app)
    private val scanGate = ScanGate()
    private var scanJob: Job? = null
    private val _scan = MutableStateFlow<ScanUi>(ScanUi.Idle)
    val scan = _scan.asStateFlow()
    suspend fun details(id: String) = app.reports.results(id)
    fun startScan() {
        if (!scanGate.tryStart()) return
        val start = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        _scan.value = ScanUi.Running(0, scanEngine.ids.size)
        scanJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val outcome = scanEngine.run { done, total -> _scan.value = ScanUi.Running(done, total) }
                _scan.value = ScanUi.Saving
                withContext(NonCancellable) {
                    val facts = outcome.facts
                    val scan = ScanEntity(id, "core", start, maxOf(start, System.currentTimeMillis()),
                        if (outcome.partial) ScanState.PARTIAL.name else ScanState.COMPLETE.name,
                        BuildConfig.VERSION_NAME, facts.firstOrNull { it.testId == "model" }?.textValue, facts.size)
                    val records = facts.map { fact ->
                        DiagnosticEntity(UUID.randomUUID().toString(), id, fact.testId, fact.status.name,
                            fact.method.name, fact.observedAt, fact.rawValue, fact.unit, fact.source,
                            fact.reasonCode, "[]", fact.detailsVersion, fact.textValue)
                    }
                    app.reports.saveSnapshot(scan, records)
                    _scan.value = ScanUi.Saved(outcome.partial, coverage(facts).let { it.normal + it.review + it.issue }, facts.size)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { _scan.value = ScanUi.Failed }
            finally { scanGate.finish() }
        }
    }
    fun cancelScan() { if (_scan.value is ScanUi.Running) scanJob?.cancel() }
    private val _saveError = MutableStateFlow(false)
    val saveError = _saveError.asStateFlow()
    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()
    fun retryPreferences() { retry.update { it + 1 } }
    fun retryHistory() { retryReports.update { it + 1 } }
    private fun save(block: suspend () -> Unit) {
        if (_saving.value) return
        _saving.value = true; _saveError.value = false
        viewModelScope.launch { try { block() } catch (e: CancellationException) { throw e } catch (_: IOException) { _saveError.value = true } finally { _saving.value = false } }
    }
    fun language(value: Language) = save { app.preferences.setLanguage(value) }
    fun theme(value: ThemeMode) = save { app.preferences.setTheme(value) }
    fun finishOnboarding() = save { app.preferences.finishOnboarding() }
    fun dismissError() { _saveError.value = false }
}
