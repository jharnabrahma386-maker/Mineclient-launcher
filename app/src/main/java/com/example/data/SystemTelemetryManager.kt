package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.example.domain.model.SystemTelemetrySnapshot
import com.example.domain.model.ThermalLevel

class SystemTelemetryManager(private val context: Context) {

    fun captureSnapshot(
        measuredFps: Int,
        displayMaxHz: Int,
        thermalGuardEnabled: Boolean
    ): SystemTelemetrySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)

        val runtime = Runtime.getRuntime()
        val appHeapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).coerceAtLeast(0L)

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTempC = tempTenths / 10f

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val batteryPct = ((level * 100f) / scale).toInt().coerceIn(0, 100)

        val thermalLevel = detectThermalLevel(batteryTempC)
        val throttleEngaged = thermalGuardEnabled &&
            (thermalLevel.shouldThrottle || batteryTempC >= 40.5f || memInfo.lowMemory)

        return SystemTelemetrySnapshot(
            measuredFps = measuredFps.coerceAtLeast(1),
            displayMaxHz = displayMaxHz.coerceAtLeast(60),
            usedRamMb = usedMb,
            availableRamMb = availMb,
            totalRamMb = totalMb,
            appHeapUsedMb = appHeapUsedMb,
            isLowMemory = memInfo.lowMemory,
            batteryTempC = batteryTempC,
            batteryPercent = batteryPct,
            thermalLevel = thermalLevel,
            thermalThrottleEngaged = throttleEngaged,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun detectThermalLevel(batteryTempC: Float): ThermalLevel {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val status = runCatching { pm?.currentThermalStatus }.getOrNull()
            if (status != null) {
                return when (status) {
                    PowerManager.THERMAL_STATUS_NONE -> {
                        if (batteryTempC >= 40.5f) ThermalLevel.MODERATE
                        else if (batteryTempC >= 37.5f) ThermalLevel.LIGHT
                        else ThermalLevel.COOL
                    }
                    PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
                    PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
                    PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
                    else -> ThermalLevel.CRITICAL
                }
            }
        }
        return when {
            batteryTempC >= 45f -> ThermalLevel.CRITICAL
            batteryTempC >= 42.5f -> ThermalLevel.SEVERE
            batteryTempC >= 40f -> ThermalLevel.MODERATE
            batteryTempC >= 37f -> ThermalLevel.LIGHT
            else -> ThermalLevel.COOL
        }
    }
}
