package com.fixora.app.feature

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.*
import android.media.*
import android.os.*
import android.view.MotionEvent
import android.view.View
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.fixora.app.R
import com.fixora.app.core.ui.*
import kotlinx.coroutines.*
import kotlin.math.*

@Composable private fun foreground():Boolean{
    val owner=LocalLifecycleOwner.current
    var active by remember(owner){mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,_->active=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer)}
    }
    return active
}
@Composable private fun PermissionGate(permission:String, onPermissionChanged:(Boolean)->Unit, content:@Composable ()->Unit){
    val context=LocalContext.current
    val active=foreground()
    var granted by remember {mutableStateOf(ContextCompat.checkSelfPermission(context,permission)==PackageManager.PERMISSION_GRANTED)}
    var denied by remember {mutableStateOf(false)}
    LaunchedEffect(active){if(active)granted=ContextCompat.checkSelfPermission(context,permission)==PackageManager.PERMISSION_GRANTED}
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted=it;denied=!it}
    SideEffect { onPermissionChanged(granted && active) }
    if(!granted){
        Supporting(copy(if(denied)R.string.status_denied else R.string.hw_permission))
        PrimaryAction(copy(R.string.hw_allow),active){launcher.launch(permission)}
    }else if(active)content()
}
@Composable fun HardwareStep(id:String,onPermissionChanged:(Boolean)->Unit={}){
    val context=LocalContext.current
    val active=foreground()
    when(id){
        "display"->DisplayCheck()
        "touch"->TouchCheck()
        "front_camera","back_camera","flashlight"->{
            val feature=if(id=="front_camera")PackageManager.FEATURE_CAMERA_FRONT else if(id=="flashlight")PackageManager.FEATURE_CAMERA_FLASH else PackageManager.FEATURE_CAMERA
            if(!context.packageManager.hasSystemFeature(feature))Supporting(copy(R.string.status_unavailable))
            else PermissionGate(Manifest.permission.CAMERA,onPermissionChanged){CameraCheck(id)}
        }
        "microphone"->if(!context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE))Supporting(copy(R.string.status_unavailable))else PermissionGate(Manifest.permission.RECORD_AUDIO,onPermissionChanged){AudioCheck(true)}
        "speaker"->AudioCheck(false)
        "vibration"->{
            val vibrator=remember{if(Build.VERSION.SDK_INT>=31)context.getSystemService(VibratorManager::class.java)?.defaultVibrator else context.getSystemService(Vibrator::class.java)}
            DisposableEffect(active,vibrator){onDispose{vibrator?.cancel()}}
            var error by remember {mutableStateOf(false)}
            if(vibrator?.hasVibrator()!=true)Supporting(copy(R.string.status_unavailable))
            else PrimaryAction(copy(R.string.hw_try),active){try{vibrator.vibrate(VibrationEffect.createOneShot(350,VibrationEffect.DEFAULT_AMPLITUDE));error=false}catch(_:Exception){error=true}}
            if(error)Supporting(copy(R.string.status_error))
        }
        "accelerometer","gyroscope","light_sensor","proximity","magnetometer"->SensorCheck(id)
        "charging"->{
            val battery=remember(active){context.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))}
            val plug=battery?.takeIf{it.hasExtra(BatteryManager.EXTRA_PLUGGED)}?.getIntExtra(BatteryManager.EXTRA_PLUGGED,-1)
            Supporting(copy(if(plug==null||plug<0)R.string.status_unavailable else if(plug>0)R.string.hw_connected else R.string.hw_disconnected))
            Supporting(copy(R.string.hw_charging_help))
        }
        "wifi_presence","bluetooth_presence","nfc_presence","gps_presence"->{
            val feature=when(id){"wifi_presence"->PackageManager.FEATURE_WIFI;"bluetooth_presence"->PackageManager.FEATURE_BLUETOOTH;"nfc_presence"->PackageManager.FEATURE_NFC;else->PackageManager.FEATURE_LOCATION_GPS}
            Supporting(copy(if(context.packageManager.hasSystemFeature(feature))R.string.hw_present else R.string.status_unavailable))
            Supporting(copy(R.string.hw_presence_only))
        }
        "biometric"->{
            val status=remember{BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)}
            Supporting(copy(if(status==BiometricManager.BIOMETRIC_SUCCESS)R.string.hw_present else R.string.status_unavailable))
            Supporting(copy(R.string.hw_presence_only))
        }
        "screen_lock_check"->Supporting(copy(R.string.hw_lock_help))
        "account_lock_check"->Supporting(copy(R.string.hw_account_help))
        "water_damage"->Supporting(copy(R.string.hw_water_help))
        "ownership"->Supporting(copy(R.string.hw_owner_help))
        "imei_check"->Supporting(copy(R.string.hw_imei_help))
    }
}
@Composable private fun DisplayCheck(){
    val colors=listOf(Color.White,Color.Black,Color.Red,Color.Green,Color.Blue)
    var index by remember {mutableIntStateOf(-1)}
    val active=foreground()
    LaunchedEffect(active){if(!active)index=-1}
    Supporting(copy(R.string.hw_display_help))
    PrimaryAction(copy(R.string.hw_try),active){index=0}
    if(index>=0)Dialog(onDismissRequest={index=-1},properties=DialogProperties(usePlatformDefaultWidth=false)){
        Box(Modifier.fillMaxSize().background(colors[index]).clickable {index=if(index==colors.lastIndex)-1 else index+1})
    }
}
private class TouchGrid(context:Context,private val change:(Int,Int)->Unit):View(context){
    private val hit=BooleanArray(30)
    private var peak=0
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas:AndroidCanvas){
        super.onDraw(canvas)
        for(i in hit.indices){
            val x=i%5;val y=i/5
            paint.color=if(hit[i])0xff17634f.toInt() else 0xffd9e2dc.toInt()
            canvas.drawRect(x*width/5f+2,y*height/6f+2,(x+1)*width/5f-2,(y+1)*height/6f-2,paint)
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked==MotionEvent.ACTION_CANCEL){parent?.requestDisallowInterceptTouchEvent(false);return true}
        if(e.actionMasked==MotionEvent.ACTION_DOWN)parent?.requestDisallowInterceptTouchEvent(true)
        if(e.actionMasked==MotionEvent.ACTION_UP)parent?.requestDisallowInterceptTouchEvent(false)
        if(width<=0||height<=0)return true
        peak=max(peak,e.pointerCount)
        for(i in 0 until e.pointerCount){
            if(e.getX(i)<0||e.getX(i)>=width||e.getY(i)<0||e.getY(i)>=height)continue
            val x=(e.getX(i)/width*5).toInt();val y=(e.getY(i)/height*6).toInt()
            if(x in 0..4&&y in 0..5)hit[y*5+x]=true
        }
        change(hit.count{it},peak);invalidate();return true
    }
}
@Composable private fun TouchCheck(){
    var cells by remember{mutableIntStateOf(0)};var peak by remember{mutableIntStateOf(0)}
    var reset by remember{mutableIntStateOf(0)}
    Supporting(copy(R.string.hw_touch_help))
    key(reset){AndroidView(factory={TouchGrid(it){c,p->cells=c;peak=p}},modifier=Modifier.fillMaxWidth().height(300.dp))}
    Text(copy(R.string.hw_touch_count,cells,peak))
    TextButton(onClick={cells=0;peak=0;reset++}){Text(copy(R.string.hw_reset))}
}
@android.annotation.SuppressLint("MissingPermission")
@Composable private fun CameraCheck(id:String){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current
    var running by remember{mutableStateOf(false)}
    var state by remember{mutableStateOf<Int?>(null)}
    var torch by remember{mutableStateOf(false)}
    var camera by remember{mutableStateOf<androidx.camera.core.Camera?>(null)}
    val view=remember{PreviewView(context).apply{implementationMode=PreviewView.ImplementationMode.COMPATIBLE}}
    val active=foreground()
    LaunchedEffect(active){if(!active){running=false;torch=false}}
    Supporting(copy(R.string.hw_camera_help))
    PrimaryAction(copy(if(running)R.string.hw_stop else R.string.hw_try),active){running=!running}
    if(running){
        AndroidView(factory={view},modifier=Modifier.fillMaxWidth().height(220.dp))
        DisposableEffect(id,view,lifecycle){
            var disposed=false
            var provider:ProcessCameraProvider?=null
            var preview:Preview?=null
            val future=ProcessCameraProvider.getInstance(context)
            val executor=ContextCompat.getMainExecutor(context)
            state=R.string.loading
            future.addListener({
                if(!disposed)try{
                    val p=future.get();provider=p
                    val selector=if(id=="front_camera")CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    if(!p.hasCamera(selector))state=R.string.status_unavailable
                    else{
                        val use=Preview.Builder().build().also{it.setSurfaceProvider(view.surfaceProvider)};preview=use
                        camera=p.bindToLifecycle(lifecycle,selector,use)
                        state=R.string.hw_camera_bound
                    }
                }catch(_:Exception){state=R.string.status_error}
            },executor)
            onDispose{
                disposed=true
                try{camera?.cameraControl?.enableTorch(false)}catch(_:Exception){}
                try{preview?.let{provider?.unbind(it)}}catch(_:Exception){}
                camera=null;torch=false
            }
        }
        if(id=="flashlight"&&camera?.cameraInfo?.hasFlashUnit()==true){
            TextButton(onClick={val next=!torch;camera?.cameraControl?.enableTorch(next);torch=next}){Text(copy(if(torch)R.string.hw_stop else R.string.hw_torch))}
        }
        state?.let{Supporting(copy(it))}
    }
}
private const val RATE=16000
private fun speakerTone():ShortArray=ShortArray(RATE){i->(sin(2*PI*440*i/RATE)*2500).toInt().toShort()}
@android.annotation.SuppressLint("MissingPermission")
private suspend fun capture():ShortArray=withContext(Dispatchers.IO){
    val min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
    check(min>0)
    val recorder=AudioRecord(MediaRecorder.AudioSource.MIC,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,max(min,4096))
    val samples=ShortArray(RATE*3)
    var offset=0
    try{
        check(recorder.state==AudioRecord.STATE_INITIALIZED);recorder.startRecording()
        val deadline=SystemClock.elapsedRealtime()+4000
        while(offset<samples.size&&SystemClock.elapsedRealtime()<deadline){
            ensureActive()
            val n=recorder.read(samples,offset,samples.size-offset,AudioRecord.READ_NON_BLOCKING)
            check(n>=0);offset+=n;if(n==0)delay(15)
        }
        check(offset>0);samples.copyOf(offset)
    }finally{
        try{if(recorder.recordingState==AudioRecord.RECORDSTATE_RECORDING)recorder.stop()}catch(_:Exception){}
        recorder.release();samples.fill(0)
    }
}
private suspend fun playSamples(samples:ShortArray,volume:Float)=withContext(Dispatchers.IO){
    val track=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(samples.size*2).setTransferMode(AudioTrack.MODE_STATIC).build()
    try{
        check(track.state==AudioTrack.STATE_INITIALIZED)
        check(track.write(samples,0,samples.size)==samples.size)
        track.setVolume(volume.coerceIn(0f,0.6f));track.play()
        delay(samples.size*1000L/RATE+200)
    }finally{try{track.stop()}catch(_:Exception){};track.release()}
}
@Composable private fun AudioCheck(mic:Boolean){
    val active=foreground()
    val scope=rememberCoroutineScope()
    var job by remember{mutableStateOf<Job?>(null)}
    var samples by remember{mutableStateOf<ShortArray?>(null)}
    var status by remember{mutableStateOf<Int?>(null)}
    var busy by remember{mutableStateOf(false)}
    var volume by remember{mutableFloatStateOf(0.25f)}
    fun stop(){job?.cancel();samples?.fill(0);samples=null}
    DisposableEffect(Unit){onDispose{stop()}}
    LaunchedEffect(active){if(!active)stop()}
    Supporting(copy(if(mic)R.string.hw_mic_help else R.string.hw_speaker_help))
    if(mic)PrimaryAction(copy(R.string.hw_record),active&&!busy){
        stop();busy=true;status=R.string.hw_recording
        job=scope.launch{try{samples=capture();status=R.string.hw_recorded}catch(e:CancellationException){throw e}catch(_:Exception){status=R.string.status_error}finally{busy=false}}
    }
    Text(copy(R.string.hw_volume))
    Slider(value=volume,onValueChange={volume=it},valueRange=0f..0.6f,enabled=!busy)
    PrimaryAction(copy(R.string.hw_play),active&&!busy&&(!mic||samples!=null)){
        val data=if(mic)samples?:return@PrimaryAction else speakerTone()
        busy=true;job=scope.launch{try{playSamples(data,volume);status=R.string.hw_played}catch(e:CancellationException){throw e}catch(_:Exception){status=R.string.status_error}finally{busy=false}}
    }
    TextButton(onClick={stop();status=null}){Text(copy(R.string.hw_stop))}
    status?.let{Supporting(copy(it))}
}
@Composable private fun SensorCheck(id:String){
    val context=LocalContext.current
    val manager=remember{context.getSystemService(SensorManager::class.java)}
    val type=when(id){"accelerometer"->Sensor.TYPE_ACCELEROMETER;"gyroscope"->Sensor.TYPE_GYROSCOPE;"light_sensor"->Sensor.TYPE_LIGHT;"proximity"->Sensor.TYPE_PROXIMITY;else->Sensor.TYPE_MAGNETIC_FIELD}
    val sensor=remember(type){manager?.getDefaultSensor(type)}
    var running by remember{mutableStateOf(false)}
    var values by remember{mutableStateOf<List<Float>>(emptyList())}
    var failed by remember{mutableStateOf(false)}
    val active=foreground()
    LaunchedEffect(active){if(!active)running=false}
    if(sensor==null){Supporting(copy(R.string.status_unavailable));return}
    Supporting(copy(R.string.hw_sensor_help))
    PrimaryAction(copy(if(running)R.string.hw_stop else R.string.hw_try),active){running=!running}
    if(running&&active){
        DisposableEffect(sensor){
            val listener=object:SensorEventListener{
                override fun onAccuracyChanged(s:Sensor?,accuracy:Int){}
                override fun onSensorChanged(event:SensorEvent){values=event.values.take(3).toList()}
            }
            failed=manager?.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_NORMAL)!=true
            onDispose{manager?.unregisterListener(listener)}
        }
        LaunchedEffect(sensor){delay(15000);running=false}
    }
    if(failed)Supporting(copy(R.string.status_error))
    else if(values.isNotEmpty())Text(values.joinToString(" · "){String.format(java.util.Locale.ROOT,"%.2f",it)}+" "+when(type){Sensor.TYPE_ACCELEROMETER->"m/s²";Sensor.TYPE_GYROSCOPE->"rad/s";Sensor.TYPE_LIGHT->"lx";Sensor.TYPE_PROXIMITY->"cm";else->"µT"})
}
