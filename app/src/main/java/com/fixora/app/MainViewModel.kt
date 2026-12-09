package com.fixora.app
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fixora.app.core.*
import com.fixora.app.data.ScanEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.IOException
import android.database.sqlite.SQLiteException

sealed interface Load<out T> { data object Loading : Load<Nothing>; data object Failed : Load<Nothing>; data class Ready<T>(val value: T) : Load<T> }
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: android.app.Application) : AndroidViewModel(application) {
    private val app = application as FixoraApplication
    private val retry = MutableStateFlow(0)
    private val retryReports = MutableStateFlow(0)
    val preferences = retry.flatMapLatest { app.preferences.preferences.map<Preferences, Load<Preferences>> { Load.Ready(it) }.onStart { emit(Load.Loading) }.catch { e -> if (e is IOException) emit(Load.Failed) else throw e } }.stateIn(viewModelScope, SharingStarted.Eagerly, Load.Loading)
    val reports = retryReports.flatMapLatest { app.reports.observeReports().map<List<ScanEntity>, Load<List<ScanEntity>>> { Load.Ready(it) }.onStart { emit(Load.Loading) }.catch { e -> if (e is SQLiteException || e is IOException) emit(Load.Failed) else throw e } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Load.Loading)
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
