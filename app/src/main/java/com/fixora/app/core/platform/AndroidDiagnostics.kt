package com.fixora.app.core.platform

import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.*
import android.view.Display
import com.fixora.app.core.*
import com.fixora.app.domain.scan.*
import kotlinx.coroutines.CancellationException

private fun number(id: String, value: Long?, unit: String, source: String, status: ResultStatus = ResultStatus.NORMAL): Fact =
    if (value == null) unavailable(id, source) else Fact(id, status, Method.AUTOMATIC, System.currentTimeMillis(), source, value, unit)
private fun text(id: String, value: String?, source: String, status: ResultStatus = ResultStatus.NORMAL): Fact {
    val safe = value?.trim()?.takeUnless { it.isEmpty() || it.equals("unknown", true) || it.equals("null", true) || it.equals("n/a", true) }?.take(512)
    return if (safe == null) unavailable(id, source) else Fact(id, status, Method.AUTOMATIC, System.currentTimeMillis(), source, textValue = safe)
}
private fun safe(id: String, source: String, block: () -> Fact): Fact = try { block() }
catch (e: CancellationException) { throw e }
catch (_: SecurityException) { unavailable(id, source, "denied", ResultStatus.DENIED) }
catch (_: Exception) { unavailable(id, source, "read_error", ResultStatus.ERROR) }

class AndroidBatteryProvider(private val context: Context) : BatteryProvider {
    companion object {
        val ids = listOf("battery_percent","battery_status","battery_plug","battery_voltage","battery_temp","battery_health","battery_current","battery_counter","battery_cycles","battery_time","battery_power")
        const val source = "BatteryManager / ACTION_BATTERY_CHANGED"
    }
    override suspend fun read(): List<Fact> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val manager = context.getSystemService(BatteryManager::class.java)
        fun extra(key: String) = intent?.takeIf { it.hasExtra(key) }?.getIntExtra(key, Int.MIN_VALUE)?.takeUnless { it == Int.MIN_VALUE }
        val present = intent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) != false
        if (!present) return ids.map { unavailable(it, source) }
        fun prop(id: Int) = manager?.getIntProperty(id)?.let(::batteryProperty)
        val voltage = extra(BatteryManager.EXTRA_VOLTAGE)?.toLong()?.takeIf { it > 0 }
        val current = try { prop(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        return listOf(
            safe("battery_percent", source) { number("battery_percent", validBatteryPercent(extra(BatteryManager.EXTRA_LEVEL) ?: -1, extra(BatteryManager.EXTRA_SCALE) ?: -1), "%", source) },
            safe("battery_status", source) { text("battery_status", when(extra(BatteryManager.EXTRA_STATUS)) { BatteryManager.BATTERY_STATUS_CHARGING -> "charging"; BatteryManager.BATTERY_STATUS_DISCHARGING -> "discharging"; BatteryManager.BATTERY_STATUS_FULL -> "full"; BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "not_charging"; else -> null }, source) },
            safe("battery_plug", source) { text("battery_plug", when(extra(BatteryManager.EXTRA_PLUGGED)) { 0 -> "unplugged"; BatteryManager.BATTERY_PLUGGED_AC -> "ac"; BatteryManager.BATTERY_PLUGGED_USB -> "usb"; BatteryManager.BATTERY_PLUGGED_WIRELESS -> "wireless"; 8 -> "dock"; else -> null }, source) },
            number("battery_voltage", voltage, "mV", source),
            number("battery_temp", extra(BatteryManager.EXTRA_TEMPERATURE)?.toLong()?.takeIf { it in -1000..2000 }, "deciC", source),
            safe("battery_health", source) {
                val code = when(extra(BatteryManager.EXTRA_HEALTH)) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> "good"; BatteryManager.BATTERY_HEALTH_OVERHEAT -> "overheat"; BatteryManager.BATTERY_HEALTH_DEAD -> "dead"; BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "over_voltage"; BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "failure"; BatteryManager.BATTERY_HEALTH_COLD -> "cold"; else -> null
                }
                text("battery_health", code, source, if (code != null && code != "good") ResultStatus.REVIEW else ResultStatus.NORMAL)
            },
            number("battery_current", current, "µA", source),
            safe("battery_counter", source) { number("battery_counter", prop(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)?.takeIf { it >= 0 }, "µAh", source) },
            safe("battery_cycles", source) { number("battery_cycles", if (Build.VERSION.SDK_INT >= 34) extra(BatteryManager.EXTRA_CYCLE_COUNT)?.toLong()?.takeIf { it >= 0 } else null, "cycles", source) },
            safe("battery_time", source) { number("battery_time", if (Build.VERSION.SDK_INT >= 28) manager?.computeChargeTimeRemaining()?.takeIf { it >= 0 } else null, "ms", source) },
            number("battery_power", estimatedPowerMw(voltage, current), "mW", source)
        )
    }
}

class AndroidDeviceProvider(private val context: Context) : DeviceProvider {
    companion object {
        val memoryIds = listOf("ram_total","ram_available","ram_low","storage_total","storage_available","storage_used")
        val deviceIds = listOf("brand","manufacturer","model","android_version","api_level","security_patch","abis","cpu_cores","soc_model","soc_manufacturer","display_width","display_height","display_density","display_refresh","uptime","power_saver","thermal","screen_lock","camera_front","camera_back","sensor_types","connection","gpu","cpu_temp","cpu_frequency")
        const val memorySource = "ActivityManager / StatFs"
        const val deviceSource = "Android public APIs"
    }
    suspend fun readMemory(): List<Fact> {
        val info = ActivityManager.MemoryInfo()
        val memory = try {
            val am = context.getSystemService(ActivityManager::class.java)
            am?.getMemoryInfo(info); am != null
        } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
        val fs = try { StatFs(context.filesDir.absolutePath) } catch (_: IllegalArgumentException) { null }
        val total = fs?.totalBytes?.takeIf { it > 0 }
        val free = fs?.freeBytes?.takeIf { it >= 0 && total != null && it <= total }
        val available = fs?.availableBytes?.takeIf { it >= 0 && total != null && it <= total }
        return listOf(
            number("ram_total", info.totalMem.takeIf { memory && it > 0 }, "bytes", "ActivityManager.MemoryInfo"),
            number("ram_available", info.availMem.takeIf { memory && it >= 0 && info.totalMem >= it }, "bytes", "ActivityManager.MemoryInfo"),
            text("ram_low", if (memory) if (info.lowMemory) "yes" else "no" else null, "ActivityManager.MemoryInfo", if (memory && info.lowMemory) ResultStatus.REVIEW else ResultStatus.NORMAL),
            number("storage_total", total, "bytes", "StatFs / internal app volume"),
            number("storage_available", available, "bytes", "StatFs / availableBytes"),
            number("storage_used", if (total != null && free != null) total - free else null, "bytes", "StatFs / totalBytes - freeBytes")
        )
    }
    suspend fun readDevice(): List<Fact> {
        val source = "Build"
        val pm = context.getSystemService(PowerManager::class.java)
        val metrics = context.resources.displayMetrics
        val pkg = context.packageManager
        val sensorNames = try {
            context.getSystemService(SensorManager::class.java)?.getSensorList(Sensor.TYPE_ALL)
                ?.map { it.stringType }?.distinct()?.sorted()?.joinToString(", ")
        } catch (_: Exception) { null }
        return listOf(
            text("brand", Build.BRAND, source), text("manufacturer", Build.MANUFACTURER, source),
            text("model", Build.MODEL, source), text("android_version", Build.VERSION.RELEASE, source),
            number("api_level", Build.VERSION.SDK_INT.toLong(), "API", source),
            text("security_patch", Build.VERSION.SECURITY_PATCH, source),
            text("abis", Build.SUPPORTED_ABIS.joinToString(", "), source),
            number("cpu_cores", java.lang.Runtime.getRuntime().availableProcessors().toLong().takeIf { it > 0 }, "cores", "Runtime.availableProcessors"),
            text("soc_model", if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null, source),
            text("soc_manufacturer", if (Build.VERSION.SDK_INT >= 31) Build.SOC_MANUFACTURER else null, source),
            number("display_width", metrics.widthPixels.toLong().takeIf { it > 0 }, "px", "Resources.displayMetrics"),
            number("display_height", metrics.heightPixels.toLong().takeIf { it > 0 }, "px", "Resources.displayMetrics"),
            number("display_density", metrics.densityDpi.toLong().takeIf { it > 0 }, "dpi", "Resources.displayMetrics"),
            safe("display_refresh","DisplayManager") {
                val rate = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate
                number("display_refresh", rate?.takeIf { it.isFinite() && it > 0 }?.let { (it * 1000).toLong() }, "mHz", "DisplayManager / default display")
            },
            number("uptime", SystemClock.elapsedRealtime(), "ms", "SystemClock.elapsedRealtime"),
            text("power_saver", pm?.let { if (it.isPowerSaveMode) "yes" else "no" }, "PowerManager"),
            safe("thermal", "PowerManager") {
                val code = if (Build.VERSION.SDK_INT >= 29) pm?.currentThermalStatus else null
                val label = when(code) { 0 -> "none"; 1 -> "light"; 2 -> "moderate"; 3 -> "severe"; 4 -> "critical"; 5 -> "emergency"; 6 -> "shutdown"; else -> null }
                text("thermal", label, "PowerManager.currentThermalStatus", if (code != null && code >= 3) ResultStatus.REVIEW else ResultStatus.NORMAL)
            },
            safe("screen_lock","KeyguardManager") { text("screen_lock", context.getSystemService(KeyguardManager::class.java)?.let { if (it.isDeviceSecure) "yes" else "no" }, "KeyguardManager") },
            text("camera_front", if (pkg.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)) "yes" else "no", "PackageManager feature presence"),
            text("camera_back", if (pkg.hasSystemFeature(PackageManager.FEATURE_CAMERA)) "yes" else "no", "PackageManager feature presence"),
            text("sensor_types", sensorNames, "SensorManager"),
            unavailable("connection", "ConnectivityManager", "network_later"),
            unavailable("gpu", "GL renderer", "unsupported"),
            unavailable("cpu_temp", "CPU sensors", "unsupported"),
            unavailable("cpu_frequency", "CPU frequency", "unsupported")
        )
    }
    override suspend fun read() = readMemory() + readDevice()
}

fun androidCoreScan(context: Context): CoreScan {
    val battery = AndroidBatteryProvider(context.applicationContext)
    val device = AndroidDeviceProvider(context.applicationContext)
    return CoreScan(listOf(
        ProbeGroup(AndroidBatteryProvider.ids, AndroidBatteryProvider.source, battery::read),
        ProbeGroup(AndroidDeviceProvider.memoryIds, AndroidDeviceProvider.memorySource, device::readMemory),
        ProbeGroup(AndroidDeviceProvider.deviceIds, AndroidDeviceProvider.deviceSource, device::readDevice)
    ))
}
