package com.example.util

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.icu.util.IslamicCalendar
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import java.util.Calendar
import java.util.Locale

data class DeviceHealthSnapshot(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val chargingSourceLabel: String,
    val batteryTempCelsius: Float,
    val batteryVoltageMv: Int,
    val ramAvailableGb: Double,
    val ramTotalGb: Double,
    val storageFreeGb: Double,
    val storageTotalGb: Double,
    val deviceName: String,
    val androidVersion: String,
    val cpuCores: Int,
    val uptimeLabel: String,
    val screenSpec: String
) {
    val ramUsageFraction: Float
        get() = if (ramTotalGb > 0.0) {
            ((ramTotalGb - ramAvailableGb) / ramTotalGb).toFloat().coerceIn(0f, 1f)
        } else 0f

    val storageUsedFraction: Float
        get() = if (storageTotalGb > 0.0) {
            ((storageTotalGb - storageFreeGb) / storageTotalGb).toFloat().coerceIn(0f, 1f)
        } else 0f
}

data class IraqiCalendarSnapshot(
    val greetingAr: String,
    val dayOfWeekAr: String,
    val gregorianDateAr: String,
    val hijriDateAr: String
)

data class IraqiEmergencyContact(
    val title: String,
    val subtitle: String,
    val number: String
)

val IraqiEmergencyContacts = listOf(
    IraqiEmergencyContact("الشرطة والنجدة", "الأمن والاستجابة الفورية", "911"),
    IraqiEmergencyContact("الإسعاف الفوري", "الطوارئ الصحية والحوادث", "911"),
    IraqiEmergencyContact("الدفاع المدني", "الإطفاء والإنقاذ", "911"),
    IraqiEmergencyContact("المرور والطرق", "حوادث السير والطرق", "911"),
    IraqiEmergencyContact("الأمن الوطني", "البلاغات الأمنية", "911"),
    IraqiEmergencyContact("الابتزاز والأسرة", "الخط الساخن للشكاوى", "911")
)

fun readDeviceHealth(context: Context): DeviceHealthSnapshot {
    val appContext = context.applicationContext
    val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 0

    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val chargingSourceLabel = when {
        !isCharging -> "على البطارية"
        plugged == BatteryManager.BATTERY_PLUGGED_AC -> "شاحن كهرباء مباشر"
        plugged == BatteryManager.BATTERY_PLUGGED_USB -> "كيبل USB"
        plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "شحن لاسلكي"
        else -> "قيد الشحن"
    }

    val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val batteryTempCelsius = rawTemp / 10f
    val batteryVoltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0

    val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memoryInfo = ActivityManager.MemoryInfo()
    activityManager?.getMemoryInfo(memoryInfo)
    val bytesPerGb = 1024.0 * 1024.0 * 1024.0
    val ramAvailableGb = memoryInfo.availMem / bytesPerGb
    val ramTotalGb = memoryInfo.totalMem / bytesPerGb

    val statFs = StatFs(Environment.getDataDirectory().path)
    val storageFreeGb = (statFs.availableBlocksLong * statFs.blockSizeLong) / bytesPerGb
    val storageTotalGb = (statFs.blockCountLong * statFs.blockSizeLong) / bytesPerGb

    val manufacturer = Build.MANUFACTURER.orEmpty()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    val model = Build.MODEL.orEmpty()
    val deviceName = if (model.startsWith(manufacturer, ignoreCase = true)) {
        model
    } else {
        "$manufacturer $model".trim()
    }

    val uptimeSec = (SystemClock.elapsedRealtime() / 1000L).coerceAtLeast(0L)
    val upHours = uptimeSec / 3600L
    val upMins = (uptimeSec % 3600L) / 60L
    val upRemSec = uptimeSec % 60L
    val uptimeLabel = String.format(Locale.US, "%02d:%02d:%02d", upHours, upMins, upRemSec)
    val metrics = appContext.resources.displayMetrics
    val screenSpec = "${metrics.widthPixels}×${metrics.heightPixels} (${metrics.densityDpi} dpi)"
    val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    return DeviceHealthSnapshot(
        batteryPercent = batteryPercent.coerceIn(0, 100),
        isCharging = isCharging,
        chargingSourceLabel = chargingSourceLabel,
        batteryTempCelsius = batteryTempCelsius,
        batteryVoltageMv = batteryVoltageMv,
        ramAvailableGb = ramAvailableGb,
        ramTotalGb = ramTotalGb,
        storageFreeGb = storageFreeGb,
        storageTotalGb = storageTotalGb,
        deviceName = deviceName,
        androidVersion = Build.VERSION.RELEASE ?: "Android",
        cpuCores = cpuCores,
        uptimeLabel = uptimeLabel,
        screenSpec = screenSpec
    )
}

fun readIraqiCalendarSnapshot(): IraqiCalendarSnapshot {
    val now = Calendar.getInstance()
    val hour = now.get(Calendar.HOUR_OF_DAY)
    val greetingAr = when (hour) {
        in 5..11 -> "صباح الخير والعافية"
        in 12..16 -> "مساء النشاط والبركة"
        in 17..21 -> "مساء الخير"
        else -> "تصبح على خير"
    }

    val dayOfWeekAr = when (now.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> "السبت"
        Calendar.SUNDAY -> "الأحد"
        Calendar.MONDAY -> "الاثنين"
        Calendar.TUESDAY -> "الثلاثاء"
        Calendar.WEDNESDAY -> "الأربعاء"
        Calendar.THURSDAY -> "الخميس"
        else -> "الجمعة"
    }

    val iraqiMonths = arrayOf(
        "كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران",
        "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول"
    )
    val gDay = now.get(Calendar.DAY_OF_MONTH)
    val gMonthIdx = now.get(Calendar.MONTH).coerceIn(0, 11)
    val gYear = now.get(Calendar.YEAR)
    val gregorianDateAr = "$gDay ${iraqiMonths[gMonthIdx]} $gYear م"

    val hijriMonths = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )
    val islamic = IslamicCalendar()
    val hDay = islamic.get(IslamicCalendar.DAY_OF_MONTH)
    val hMonthIdx = islamic.get(IslamicCalendar.MONTH).coerceIn(0, 11)
    val hYear = islamic.get(IslamicCalendar.YEAR)
    val hijriDateAr = "$hDay ${hijriMonths[hMonthIdx]} $hYear هـ"

    return IraqiCalendarSnapshot(
        greetingAr = greetingAr,
        dayOfWeekAr = dayOfWeekAr,
        gregorianDateAr = gregorianDateAr,
        hijriDateAr = hijriDateAr
    )
}

fun dialPhoneNumber(context: Context, number: String) {
    try {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "تعذر فتح تطبيق الاتصال.", Toast.LENGTH_SHORT).show()
    }
}

@Suppress("DEPRECATION")
fun triggerHapticPulse(context: Context, strong: Boolean = false) {
    try {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            val durationMs = if (strong) 180L else 28L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = if (strong) VibrationEffect.DEFAULT_AMPLITUDE else 90
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amp))
            } else {
                vibrator.vibrate(durationMs)
            }
        }
    } catch (_: Exception) {
        // Ignore on devices without vibrator hardware
    }
}

fun playTimerCompletionTone() {
    try {
        val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 420)
    } catch (_: Exception) {
        // Ignore audio errors when device sound is unavailable
    }
}
