package com.fixora.app.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.fixora.app.ScanUi
import com.fixora.app.data.DiagnosticEntity
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.fixora.app.BuildConfig
import com.fixora.app.Load
import com.fixora.app.R
import com.fixora.app.core.*
import com.fixora.app.core.ui.*
import com.fixora.app.data.ScanEntity
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private enum class Tab(val route: String, val label: Int, val icon: Int) {
    HOME("home", R.string.home, R.drawable.nav_home), TESTS("tests", R.string.tests, R.drawable.nav_tests), FIX("fix", R.string.fix, R.drawable.nav_fix), REPORTS("reports", R.string.reports, R.drawable.nav_reports), SETTINGS("settings", R.string.settings, R.drawable.nav_settings)
}
@Composable private fun Wordmark() { Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(10.dp)) {
    Surface(color=MaterialTheme.colorScheme.primary, shape=RoundedCornerShape(8.dp), modifier=Modifier.size(36.dp)) { Icon(painterResource(R.drawable.ic_mark),contentDescription=null,tint=MaterialTheme.colorScheme.onPrimary,modifier=Modifier.padding(2.dp)) }
    Text("Fixora",style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold)
} }
@Composable private fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment=Alignment.TopCenter) {
        val pad=if(maxWidth<360.dp) 16.dp else 20.dp
        Column(Modifier.widthIn(max=680.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=pad,vertical=20.dp),verticalArrangement=Arrangement.spacedBy(20.dp),content=content)
    }
}
@Composable private fun Heading(title: String, subtitle: String) { Column(verticalArrangement=Arrangement.spacedBy(4.dp)) { Text(title,style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.onBackground); Supporting(subtitle) } }
@Composable private fun Panel(content: @Composable ColumnScope.() -> Unit) { Surface(color=MaterialTheme.colorScheme.surface,shape=MaterialTheme.shapes.medium,modifier=Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content) } }
@Composable private fun Notice(text: String, action: String, onClick: () -> Unit) { Column(verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(text,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodyLarge); TextButton(onClick=onClick,modifier=Modifier.heightIn(min=48.dp)) { Text(action) } } }
@Composable fun LoadingScreen() { Surface(Modifier.fillMaxSize()) { Box(Modifier.safeDrawingPadding(),contentAlignment=Alignment.Center) { Text(copy(R.string.loading)) } } }
@Composable fun FailureScreen(retry: () -> Unit) { Surface(Modifier.fillMaxSize()) { Page(Modifier.safeDrawingPadding()) { Wordmark(); Notice(copy(R.string.load_error),copy(R.string.retry),retry) } } }
@Composable fun Onboarding(prefs: Preferences, saving: Boolean, error: Boolean, onLanguage: (Language)->Unit, finish: ()->Unit, dismiss: ()->Unit) {
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) { Page(Modifier.safeDrawingPadding()) {
        Wordmark(); Spacer(Modifier.height(12.dp)); Heading(copy(R.string.onboard_title),copy(R.string.onboard_body)); SectionHeader(copy(R.string.language)); LanguageChoices(prefs.language,saving,onLanguage)
        if(error) Notice(copy(R.string.save_error),copy(R.string.dismiss),dismiss)
        PrimaryAction(copy(R.string.start),!saving,finish); TextButton(onClick=finish,enabled=!saving,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(copy(R.string.skip)) }
    } }
}
@Composable fun FixoraShell(prefs: Preferences, reports: Load<List<ScanEntity>>, saving: Boolean, error: Boolean, onLanguage: (Language)->Unit, onTheme: (ThemeMode)->Unit, dismiss: ()->Unit, retryReports: ()->Unit, scan: ScanUi = ScanUi.Idle, startScan: ()->Unit = {}, cancelScan: ()->Unit = {}, loadDetails: suspend (String)->List<DiagnosticEntity> = { emptyList() }) {
    val nav=rememberNavController(); val entry by nav.currentBackStackEntryAsState(); val route=entry?.destination?.route ?: Tab.HOME.route
    fun go(tab: Tab) { if(route != tab.route) nav.navigate(tab.route) { popUpTo(nav.graph.findStartDestination().id) { saveState=true }; launchSingleTop=true; restoreState=true } }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        val wide=maxWidth>=600.dp
        Row(Modifier.fillMaxSize()) {
            if(wide) NavigationRail(containerColor=MaterialTheme.colorScheme.surface) { Tab.entries.forEach { tab -> NavigationRailItem(selected=route==tab.route,onClick={go(tab)},icon={Icon(painterResource(tab.icon),null,modifier=Modifier.size(24.dp))},label={Text(copy(tab.label))},modifier=Modifier.testTag("tab_${tab.route}")) } }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Surface(color=MaterialTheme.colorScheme.background) { Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) { Wordmark() } }
                Rule()
                NavHost(navController=nav,startDestination=Tab.HOME.route,modifier=Modifier.weight(1f)) {
                    composable(Tab.HOME.route) { Home(reports,{go(Tab.TESTS)},{go(Tab.REPORTS)},retryReports,scan,startScan,cancelScan) }
                    composable(Tab.TESTS.route) { Tests(scan,startScan,cancelScan,{go(Tab.REPORTS)},{nav.navigate("inspection"){launchSingleTop=true}}) }
                    composable("inspection") { InspectionScreen(onBack={nav.popBackStack()},onReports={go(Tab.REPORTS)}) }
                    composable(Tab.FIX.route) { FixCenter() }
                    composable(Tab.REPORTS.route) { Reports(reports,retryReports,prefs.language,loadDetails) }
                    composable(Tab.SETTINGS.route) { Settings(prefs,saving,error,onLanguage,onTheme,dismiss) }
                }
                if(!wide && LocalDensity.current.fontScale >= 1.5f) { Rule(); Surface(color=MaterialTheme.colorScheme.surface) { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup()) { Tab.entries.forEach { tab -> Column(Modifier.widthIn(min=100.dp).heightIn(min=64.dp).testTag("tab_${tab.route}").selectable(route==tab.route, role=Role.Tab, onClick={go(tab)}).padding(8.dp), horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(4.dp)) { val color=if(route==tab.route) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant; Icon(painterResource(tab.icon),null,tint=color,modifier=Modifier.size(24.dp)); Text(copy(tab.label),color=color,style=MaterialTheme.typography.labelMedium) } } } } }
                else if(!wide) { Rule(); NavigationBar(containerColor=MaterialTheme.colorScheme.surface, tonalElevation=0.dp, windowInsets=WindowInsets(0,0,0,0)) { Tab.entries.forEach { tab -> NavigationBarItem(selected=route==tab.route,onClick={go(tab)},icon={Icon(painterResource(tab.icon),null,modifier=Modifier.size(24.dp))},label={Text(copy(tab.label),style=MaterialTheme.typography.labelMedium)},modifier=Modifier.testTag("tab_${tab.route}"),colors=NavigationBarItemDefaults.colors(indicatorColor=MaterialTheme.colorScheme.primaryContainer,selectedIconColor=MaterialTheme.colorScheme.primary,selectedTextColor=MaterialTheme.colorScheme.primary,unselectedIconColor=MaterialTheme.colorScheme.onSurfaceVariant,unselectedTextColor=MaterialTheme.colorScheme.onSurfaceVariant)) } } }
            }
        }
    }
}
@Composable private fun Home(reports: Load<List<ScanEntity>>, openTests: ()->Unit, openReports: ()->Unit, retry: ()->Unit, scan: ScanUi, startScan: ()->Unit, cancelScan: ()->Unit) { Page {
    Heading(copy(R.string.home_title),copy(R.string.home_intro))
    Panel { Supporting(copy(R.string.last_check)); when(reports) {
        Load.Loading -> Supporting(copy(R.string.loading))
        Load.Failed -> Notice(copy(R.string.load_error),copy(R.string.retry),retry)
        is Load.Ready -> if(reports.value.isEmpty()) EmptyState(copy(R.string.no_check),copy(R.string.no_check_body)) else { Text(if(reports.value.size==1) copy(R.string.saved_count_one) else copy(R.string.saved_count,reports.value.size),style=MaterialTheme.typography.headlineSmall); Supporting(copy(R.string.scan_notice)) }
    }; ScanControls(scan,startScan,cancelScan,openReports); TextButton(onClick=openTests,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(copy(R.string.browse_tests)) } }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) { SectionHeader(copy(R.string.local_title)); Supporting(copy(R.string.local_body)) }
    Rule(); SectionHeader(copy(R.string.recent)); when(reports) { is Load.Ready -> if(reports.value.isEmpty()) Supporting(copy(R.string.empty_reports)) else TextButton(onClick=openReports) { Text(copy(R.string.more_reports)) }; Load.Loading -> Supporting(copy(R.string.loading)); Load.Failed -> Supporting(copy(R.string.load_error)) }
} }
@Composable private fun DiagnosticRow(title: Int, body: Int, available: Boolean = false) { Column(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) { Text(copy(title),style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.Medium); Supporting(copy(body)); Text(copy(if(available) R.string.scan_group_ready else R.string.not_available),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun Tests(scan: ScanUi, start: ()->Unit, cancel: ()->Unit, openReports: ()->Unit, openInspection: ()->Unit) { Page {
    Heading(copy(R.string.tests),copy(R.string.tests_intro))
    Panel { ScanControls(scan,start,cancel,openReports); Supporting(copy(R.string.scan_notice)) }
    SectionHeader(copy(R.string.core_checks))
    Column { DiagnosticRow(R.string.battery,R.string.battery_sub,true); Supporting(copy(R.string.scan_power_note)); Rule()
        DiagnosticRow(R.string.storage,R.string.storage_sub,true); Supporting(copy(R.string.scan_storage_note)); Rule()
        DiagnosticRow(R.string.device,R.string.device_sub,true); Supporting(copy(R.string.scan_display_note)) }
    Panel { SelectedFilesPanel() }
    SectionHeader(copy(R.string.guided)); Column { PrimaryAction(copy(R.string.inspection_title),onClick=openInspection); Supporting(copy(R.string.inspection_intro)); Rule(); DiagnosticRow(R.string.network_apk,R.string.network_sub) }
} }
@Composable private fun FixCenter() { Page { Heading(copy(R.string.fix),copy(R.string.fix_intro)); Panel { EmptyState(copy(R.string.fix_empty),copy(R.string.fix_body)) } } }
@Composable private fun Reports(reports: Load<List<ScanEntity>>, retry: ()->Unit, language: Language, loadDetails: suspend (String)->List<DiagnosticEntity>) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var detailRetry by remember { mutableIntStateOf(0) }
    val id = selected
    if(id != null) {
        val result by produceState<Load<List<DiagnosticEntity>>>(Load.Loading,id,detailRetry) {
            value = Load.Loading
            try { value = Load.Ready(loadDetails(id)) }
            catch(e: CancellationException) { throw e }
            catch(_: Exception) { value = Load.Failed }
        }
        Page {
            TextButton(onClick={selected=null},modifier=Modifier.heightIn(min=48.dp)) { Text(copy(R.string.report_back)) }
            Heading(copy(R.string.report_details),copy(R.string.scan_notice))
            when(val data=result) {
                Load.Loading -> Supporting(copy(R.string.loading))
                Load.Failed -> Notice(copy(R.string.load_error),copy(R.string.retry)){detailRetry++}
                is Load.Ready -> {
                    Supporting(copy(R.string.report_summary,data.value.count{it.status in setOf("NORMAL","REVIEW","ISSUE")},data.value.size))
                    Panel { data.value.forEach { FactRow(it,Locale.forLanguageTag(language.tag)) } }
                }
            }
        }
    } else Page { Heading(copy(R.string.reports),copy(R.string.reports_intro)); when(reports) {
        Load.Loading -> Supporting(copy(R.string.loading)); Load.Failed -> Notice(copy(R.string.load_error),copy(R.string.retry),retry)
        is Load.Ready -> if(reports.value.isEmpty()) Panel { EmptyState(copy(R.string.empty_reports),copy(R.string.empty_reports_body)) } else Column { reports.value.forEach { report -> Column(Modifier.padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) { Text(copy(if(report.kind=="inspection") R.string.inspection_title else if(report.state==ScanState.COMPLETE.name) R.string.complete else R.string.partial),style=MaterialTheme.typography.titleMedium); if(report.kind=="inspection"){Supporting(copy(if(report.state==ScanState.COMPLETE.name) R.string.complete else R.string.partial));report.deviceSummary?.let{Supporting(it)}}; Supporting(copy(R.string.report_date, DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT,Locale.forLanguageTag(language.tag)).format(Date(report.endedAt ?: report.startedAt)))); Supporting(copy(R.string.report_coverage,report.coverage)); TextButton(onClick={selected=report.id},modifier=Modifier.heightIn(min=48.dp).testTag("report_details")) { Text(copy(R.string.report_details)) } }; Rule() } }
    } }
}
@Composable private fun Choice(text: String, selected: Boolean, enabled: Boolean, tag: String, click: ()->Unit) { Row(Modifier.fillMaxWidth().heightIn(min=48.dp).testTag(tag).selectable(selected=selected,enabled=enabled,role=Role.RadioButton,onClick=click).padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) { RadioButton(selected=selected,onClick=null,enabled=enabled); Text(text,style=MaterialTheme.typography.bodyLarge) } }
@Composable private fun LanguageChoices(value: Language, saving: Boolean, onLanguage: (Language)->Unit) { Column(Modifier.selectableGroup()) { Choice(copy(R.string.bangla),value==Language.BN,!saving,"lang_bn"){onLanguage(Language.BN)}; Choice(copy(R.string.english),value==Language.EN,!saving,"lang_en"){onLanguage(Language.EN)} } }
@Composable private fun Settings(prefs: Preferences, saving: Boolean, error: Boolean, onLanguage: (Language)->Unit,onTheme: (ThemeMode)->Unit,dismiss: ()->Unit) { Page {
    Text(copy(R.string.settings),style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.onBackground); if(error) Notice(copy(R.string.save_error),copy(R.string.dismiss),dismiss)
    SectionHeader(copy(R.string.appearance)); Panel { Text(copy(R.string.language),style=MaterialTheme.typography.titleMedium); LanguageChoices(prefs.language,saving,onLanguage); Rule(); Text(copy(R.string.theme),style=MaterialTheme.typography.titleMedium); Column(Modifier.selectableGroup()) { listOf(ThemeMode.SYSTEM to R.string.system,ThemeMode.LIGHT to R.string.light,ThemeMode.DARK to R.string.dark).forEach { (mode,label)-> Choice(copy(label),prefs.theme==mode,!saving,"theme_${mode.name.lowercase()}"){onTheme(mode)} } } }
    SectionHeader(copy(R.string.privacy)); Supporting(copy(R.string.privacy_body)); Rule(); SectionHeader(copy(R.string.about)); Supporting(copy(R.string.version,BuildConfig.VERSION_NAME)); Supporting(copy(R.string.foundation)); Supporting(copy(R.string.no_cert))
} }
