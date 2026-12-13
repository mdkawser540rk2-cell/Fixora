package com.fixora.app.feature

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.Manifest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fixora.app.FixoraApplication
import com.fixora.app.Load
import com.fixora.app.R
import com.fixora.app.core.ui.*
import com.fixora.app.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class InspectionViewModel(application: android.app.Application):AndroidViewModel(application) {
    private val dao=(application as FixoraApplication).inspections
    val draft=dao.observeDraft().map<InspectionEntity?,Load<InspectionEntity?>>{Load.Ready(it)}
        .catch { if(it is CancellationException) throw it; emit(Load.Failed) }
        .stateIn(viewModelScope,SharingStarted.Eagerly,Load.Loading)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val steps=draft.flatMapLatest { state ->
        val id=(state as? Load.Ready)?.value?.id
        if(id==null) flowOf(emptyList()) else dao.observeSteps(id)
    }.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf(false); private set
    var completed by mutableStateOf(false); private set
    private fun write(action:suspend ()->Unit) {
        if(busy)return
        busy=true;error=false
        viewModelScope.launch {
            try { action() }
            catch(e:CancellationException){throw e}
            catch(_:Exception){error=true}
            finally{busy=false}
        }
    }
    fun start(alias:String)=write{completed=false;dao.start(alias)}
    fun record(id:String,step:String,status:String,note:String,onSaved:()->Unit)=write{dao.record(id,step,status,note);onSaved()}
    fun finish(id:String)=write{dao.finish(id);completed=true}
}

val inspectionLabels=mapOf<String,Int>(
    "display" to R.string.hw_display,"touch" to R.string.hw_touch,"front_camera" to R.string.hw_front_camera,
    "back_camera" to R.string.hw_back_camera,"flashlight" to R.string.hw_flashlight,"microphone" to R.string.hw_microphone,
    "speaker" to R.string.hw_speaker,"vibration" to R.string.hw_vibration,"accelerometer" to R.string.hw_accelerometer,
    "gyroscope" to R.string.hw_gyroscope,"light_sensor" to R.string.hw_light_sensor,"proximity" to R.string.hw_proximity,
    "magnetometer" to R.string.hw_magnetometer,"charging" to R.string.hw_charging,"wifi_presence" to R.string.hw_wifi,
    "bluetooth_presence" to R.string.hw_bluetooth,"nfc_presence" to R.string.hw_nfc,"biometric" to R.string.hw_biometric,
    "screen_lock_check" to R.string.hw_screen_lock,"account_lock_check" to R.string.hw_account_lock,
    "water_damage" to R.string.hw_water_damage,"ownership" to R.string.hw_ownership,"imei_check" to R.string.hw_imei,
    "gps_presence" to R.string.hw_gps
)
@Composable fun inspectionStatus(status:String):String=copy(when(status){
    "NORMAL"->R.string.inspection_pass
    "ISSUE"->R.string.inspection_issue
    "REVIEW"->R.string.inspection_review
    "UNAVAILABLE"->R.string.status_unavailable
    "DENIED"->R.string.status_denied
    "SKIPPED"->R.string.status_skipped
    "ERROR"->R.string.status_error
    else->R.string.inspection_pending
})
@Composable fun InspectionScreen(onBack:()->Unit,onReports:()->Unit,vm:InspectionViewModel=viewModel()){
    val draft by vm.draft.collectAsStateWithLifecycle()
    val steps by vm.steps.collectAsStateWithLifecycle()
    var alias by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<String?>(null) }
    var finish by remember { mutableStateOf(false) }
    val row=(draft as? Load.Ready)?.value
    val scroll=rememberScrollState()
    LaunchedEffect(selected){scroll.scrollTo(0)}
    BackHandler(selected!=null){if(!vm.busy)selected=null}
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        TextButton(onClick={if(selected!=null)selected=null else onBack()},enabled=!vm.busy,modifier=Modifier.heightIn(min=48.dp)){Text(copy(R.string.inspection_back))}
        Text(copy(R.string.inspection_title),style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.onBackground)
        Supporting(copy(R.string.inspection_intro))
        if(vm.error)Text(copy(R.string.save_error),color=MaterialTheme.colorScheme.error)
        when {
            draft==Load.Loading -> Supporting(copy(R.string.loading))
            draft==Load.Failed -> Supporting(copy(R.string.load_error))
            row==null -> {
                if(vm.completed) {
                    Supporting(copy(R.string.inspection_saved))
                    PrimaryAction(copy(R.string.more_reports),onClick=onReports)
                }
                OutlinedTextField(alias,{alias=it.take(60)},label={Text(copy(R.string.inspection_alias))},singleLine=true,modifier=Modifier.fillMaxWidth())
                PrimaryAction(copy(R.string.inspection_start),!vm.busy){vm.start(alias)}
            }
            selected!=null -> {
                val id=selected!!
                val existing=steps.firstOrNull{it.stepId==id}
                key(id) {
                    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
                    Text(copy(inspectionLabels.getValue(id)),style=MaterialTheme.typography.headlineSmall)
                    var testPermissionGranted by remember(id){mutableStateOf(false)}
                    HardwareStep(id,onPermissionChanged={testPermissionGranted=it})
                    Supporting(copy(R.string.inspection_manual))
                    OutlinedTextField(note,{note=it.take(300)},label={Text(copy(R.string.inspection_note))},modifier=Modifier.fillMaxWidth())
                    val context=LocalContext.current
                    val pm=context.packageManager
                    val absent=when(id){
                        "front_camera"->!pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)
                        "back_camera"->!pm.hasSystemFeature(PackageManager.FEATURE_CAMERA)
                        "flashlight"->!pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
                        "microphone"->!pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
                        "vibration"->!pm.hasSystemFeature("android.hardware.vibrator") && (context.getSystemService(android.os.Vibrator::class.java)?.hasVibrator()!=true)
                        "accelerometer","gyroscope","light_sensor","proximity","magnetometer"-> {
                            val type=when(id){"accelerometer"->Sensor.TYPE_ACCELEROMETER;"gyroscope"->Sensor.TYPE_GYROSCOPE;"light_sensor"->Sensor.TYPE_LIGHT;"proximity"->Sensor.TYPE_PROXIMITY;else->Sensor.TYPE_MAGNETIC_FIELD}
                            context.getSystemService(SensorManager::class.java)?.getDefaultSensor(type)==null
                        }
                        else->false
                    }
                    val required=when(id){"front_camera","back_camera","flashlight"->Manifest.permission.CAMERA;"microphone"->Manifest.permission.RECORD_AUDIO;else->null}
                    // Never infer pass from mere feature presence. Manual confirmation only.
                    val canConfirm=!absent && (required==null || testPermissionGranted) &&
                        id !in setOf("wifi_presence","bluetooth_presence","nfc_presence","gps_presence","biometric")
                    for(status in listOf("NORMAL","ISSUE","REVIEW","UNAVAILABLE","DENIED","SKIPPED","ERROR")){
                        OutlinedButton(onClick={vm.record(row.id,id,status,note){selected=null}},enabled=!vm.busy && (status!="NORMAL" || canConfirm),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("inspection_result_"+status)){Text(inspectionStatus(status))}
                    }
                }
            }
            else -> {
                row.alias?.let{Text(it,style=MaterialTheme.typography.titleMedium)}
                Supporting(copy(R.string.inspection_progress,steps.size,inspectionIds.size))
                Supporting(copy(R.string.inspection_resume))
                for(id in inspectionIds){
                    val result=steps.firstOrNull{it.stepId==id}
                    OutlinedButton(onClick={selected=id},enabled=!vm.busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("inspection_step_"+id)){
                        Column(Modifier.weight(1f)){Text(copy(inspectionLabels.getValue(id)));Text(inspectionStatus(result?.status?:""),style=MaterialTheme.typography.labelMedium)}
                    }
                }
                PrimaryAction(copy(R.string.inspection_finish),!vm.busy){finish=true}
            }
        }
    }
    if(finish&&row!=null)AlertDialog(onDismissRequest={finish=false},title={Text(copy(R.string.inspection_finish))},
        text={Text(copy(R.string.inspection_finish_confirm))},dismissButton={TextButton(onClick={finish=false}){Text(copy(R.string.file_cancel))}},
        confirmButton={TextButton(onClick={finish=false;vm.finish(row.id)}){Text(copy(R.string.inspection_finish))}})
}
