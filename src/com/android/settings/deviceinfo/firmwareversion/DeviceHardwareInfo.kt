/*
 * Copyright (C) 2025 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.deviceinfo.firmwareversion

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemProperties
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.format.Formatter
import android.view.Display
import android.view.WindowManager
import com.android.internal.os.PowerProfile
import com.android.settings.R
import java.io.File
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DeviceIdentity(
    val deviceName: String,
    val manufacturer: String,
    val codename: String,
    val androidVersion: String,
    val romVersion: String?,
    val buildDisplay: String,
)

data class DeviceHardwareSpecs(
    val identity: DeviceIdentity,
    val socName: String,
    val cpuDetail: String,
    val ramTotalGb: String,
    val ramUsableDetail: String,
    val storageTotalBytes: Long,
    val storageUsedBytes: Long,
    val storageFreeBytes: Long,
    val storageUsedPercent: Int,
    val batteryCapacityMah: Int,
    val batteryTechnology: String,
    val displayResolution: String,
    val displayMaxRefreshHz: Int,
)

object DeviceHardwareInfo {

    private val MARKET_NAME_PROPS = arrayOf(
        "ro.product.marketname",
        "ro.product.vendor.marketname",
        "ro.product.odm.marketname",
        "ro.product.system.marketname",
        "ro.config.marketing_name",
    )

    private val SOC_PROPS = arrayOf(
        "ro.soc.model",
        "ro.board.platform",
        "ro.mediatek.platform",
        "ro.hardware.chipname",
    )

    private val STANDARD_RAM_TIERS_GB = intArrayOf(1, 2, 3, 4, 6, 8, 10, 12, 16, 18, 24, 32)

    private const val BYTES_PER_GIB = 1024L * 1024L * 1024L
    private const val LINEAGE_VERSION_PROP = "ro.lineage.version"
    private const val CPU_INFO_PATH = "/proc/cpuinfo"
    private const val CPU_SYSFS_DIR = "/sys/devices/system/cpu"
    private val BATTERY_CAPACITY_PATHS = arrayOf(
        "/sys/class/power_supply/battery/charge_full_design",
        "/sys/class/power_supply/battery/charge_full",
    )

    fun readIdentity(context: Context? = null): DeviceIdentity {
        val marketName = MARKET_NAME_PROPS
            .asSequence()
            .map { SystemProperties.get(it, "").trim() }
            .firstOrNull { it.isNotEmpty() && !it.equals(Build.UNKNOWN, ignoreCase = true) }

        val settingsDeviceName = context?.let {
            runCatching {
                Settings.Global.getString(it.contentResolver, Settings.Global.DEVICE_NAME)
                    .orEmpty()
                    .trim()
            }.getOrNull()
        }?.takeIf { it.isNotEmpty() && !it.equals(Build.UNKNOWN, ignoreCase = true) }

        val deviceName = marketName
            ?: settingsDeviceName
            ?: Build.MODEL.orEmpty().trim().ifEmpty { Build.DEVICE.orEmpty() }
        val manufacturer = formatManufacturer(Build.MANUFACTURER.orEmpty())
        val codename = Build.DEVICE.orEmpty().trim()
        val romVersion = SystemProperties.get(LINEAGE_VERSION_PROP, "")
            .trim()
            .takeIf { it.isNotEmpty() && !it.equals(Build.UNKNOWN, ignoreCase = true) }

        return DeviceIdentity(
            deviceName = deviceName,
            manufacturer = manufacturer,
            codename = codename,
            androidVersion = Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY,
            romVersion = romVersion,
            buildDisplay = Build.DISPLAY.orEmpty(),
        )
    }

    fun read(context: Context): DeviceHardwareSpecs {
        val identity = readIdentity(context)
        val socName = readSocName(context)
        val cpuDetail = readCpuDetail(context)
        val (ramTotalGb, ramUsableDetail) = readMemory(context)
        val storage = readStorage(context)
        val batteryMah = readBatteryCapacityMah(context)
        val batteryTech = readBatteryTechnology(context)
        val (resolution, maxHz) = readDisplay(context)

        return DeviceHardwareSpecs(
            identity = identity,
            socName = socName,
            cpuDetail = cpuDetail,
            ramTotalGb = ramTotalGb,
            ramUsableDetail = ramUsableDetail,
            storageTotalBytes = storage.totalBytes,
            storageUsedBytes = storage.usedBytes,
            storageFreeBytes = storage.freeBytes,
            storageUsedPercent = storage.usedPercent,
            batteryCapacityMah = batteryMah,
            batteryTechnology = batteryTech,
            displayResolution = resolution,
            displayMaxRefreshHz = maxHz,
        )
    }

    private fun readSocName(context: Context): String {
        val socModel = Build.SOC_MODEL.orEmpty().trim()
        val socVendor = Build.SOC_MANUFACTURER.orEmpty().trim()
        if (isValidToken(socModel)) {
            return combineVendorAndModel(socVendor, socModel)
        }

        val cpuInfoHardware = runCatching {
            File(CPU_INFO_PATH).takeIf { it.canRead() }?.readText()?.let(::parseCpuInfoHardware)
        }.getOrNull()
        if (!cpuInfoHardware.isNullOrBlank()) {
            return cleanSocLabel(cpuInfoHardware)
        }

        val propSoc = SOC_PROPS
            .asSequence()
            .map { SystemProperties.get(it, "").trim() }
            .firstOrNull(::isValidToken)
        if (propSoc != null) {
            return combineVendorAndModel(socVendor, propSoc)
        }

        return Build.HARDWARE.orEmpty().trim()
            .takeIf(::isValidToken)
            ?: context.getString(R.string.unknown)
    }

    private fun readCpuDetail(context: Context): String {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val maxFreqKhz = readMaxCpuFreqKhz()
        val coreText = context.getString(R.string.firmware_spec_cpu_cores, cores)
        val freqText = formatFrequencyKhz(maxFreqKhz)
        return if (freqText != null) "$coreText \u00B7 $freqText" else coreText
    }

    private fun readMaxCpuFreqKhz(): Long {
        val cpuDir = File(CPU_SYSFS_DIR)
        val cpuFolders = runCatching {
            cpuDir.listFiles { file ->
                file.isDirectory && file.name.startsWith("cpu") &&
                    file.name.removePrefix("cpu").all(Char::isDigit)
            }
        }.getOrNull() ?: return 0L

        var maxKhz = 0L
        for (folder in cpuFolders) {
            val freq = runCatching {
                File(folder, "cpufreq/cpuinfo_max_freq")
                    .takeIf { it.canRead() }
                    ?.readText()
                    ?.trim()
                    ?.toLongOrNull() ?: 0L
            }.getOrDefault(0L)
            if (freq > maxKhz) maxKhz = freq
        }
        return maxKhz
    }

    private fun readMemory(context: Context): Pair<String, String> {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalBytes = memInfo.totalMem
        if (totalBytes <= 0L) {
            val unknown = context.getString(R.string.unknown)
            return unknown to ""
        }

        val physicalGb = estimatePhysicalRamGb(totalBytes)
        val totalLabel = context.getString(R.string.firmware_spec_ram_gb, physicalGb)
        val usableFormatted = Formatter.formatShortFileSize(context, totalBytes)
        val usableLabel = context.getString(R.string.firmware_spec_ram_usable, usableFormatted)
        return totalLabel to usableLabel
    }

    private data class StorageSnapshot(
        val totalBytes: Long,
        val usedBytes: Long,
        val freeBytes: Long,
        val usedPercent: Int,
    )

    private fun readStorage(context: Context): StorageSnapshot {
        // StorageStatsManager rounds totalBytes to physical flash capacity (e.g. 64 GB, 128 GB).
        val statsResult = runCatching {
            val stats = context.getSystemService(StorageStatsManager::class.java)
                ?: return@runCatching null
            val total = stats.getTotalBytes(StorageManager.UUID_DEFAULT)
            val free = stats.getFreeBytes(StorageManager.UUID_DEFAULT)
            if (total > 0L) total to free.coerceIn(0L, total) else null
        }.getOrNull()

        val (totalBytes, freeBytes) = statsResult ?: runCatching {
            val statFs = StatFs(Environment.getDataDirectory().path)
            val total = statFs.totalBytes
            val free = statFs.availableBytes.coerceIn(0L, total)
            total to free
        }.getOrDefault(0L to 0L)

        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)
        val usedPercent = computePercent(usedBytes, totalBytes)
        return StorageSnapshot(totalBytes, usedBytes, freeBytes, usedPercent)
    }

    private fun readBatteryCapacityMah(context: Context): Int {
        // PowerProfile avoids SELinux sysfs denials that vary across device trees.
        val profileMah = runCatching {
            PowerProfile(context).batteryCapacity.roundToInt()
        }.getOrDefault(0)
        if (profileMah >= 500) {
            return profileMah
        }

        for (path in BATTERY_CAPACITY_PATHS) {
            val raw = runCatching {
                File(path).takeIf { it.canRead() }?.readText()?.trim()?.toLongOrNull()
            }.getOrNull() ?: continue
            val mah = normalizeBatteryCapacityMah(raw)
            if (mah >= 500) return mah
        }
        return 0
    }

    private fun readBatteryTechnology(context: Context): String {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        return intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            .orEmpty()
            .trim()
            .takeIf(::isValidToken)
            .orEmpty()
    }

    private fun readDisplay(context: Context): Pair<String, Int> {
        val windowManager = context.getSystemService(WindowManager::class.java)
        val bounds = windowManager?.maximumWindowMetrics?.bounds
        val resolution = if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
            val shortEdge = min(bounds.width(), bounds.height())
            val longEdge = max(bounds.width(), bounds.height())
            "$shortEdge \u00D7 $longEdge"
        } else {
            context.getString(R.string.unknown)
        }

        val displayManager = context.getSystemService(DisplayManager::class.java)
        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val maxRefresh = defaultDisplay?.supportedModes
            ?.maxOfOrNull { it.refreshRate }
            ?: defaultDisplay?.refreshRate
            ?: 0f

        return resolution to maxRefresh.roundToInt()
    }

    internal fun parseCpuInfoHardware(cpuInfo: String): String? {
        for (line in cpuInfo.lineSequence()) {
            val sep = line.indexOf(':')
            if (sep <= 0) continue
            val key = line.substring(0, sep).trim()
            if (key.equals("Hardware", ignoreCase = true) ||
                key.equals("model name", ignoreCase = true)
            ) {
                val value = line.substring(sep + 1).trim()
                if (isValidToken(value)) return value
            }
        }
        return null
    }

    internal fun cleanSocLabel(raw: String): String {
        return raw
            .replace(Regex("^Qualcomm Technologies,\\s*Inc\\.?\\s*", RegexOption.IGNORE_CASE), "Qualcomm ")
            .replace(Regex("^MediaTek\\s+Inc\\.?\\s*", RegexOption.IGNORE_CASE), "MediaTek ")
            .trim()
    }

    internal fun combineVendorAndModel(vendor: String, model: String): String {
        val cleanedModel = cleanSocLabel(model)
        if (!isValidToken(vendor)) return cleanedModel
        if (cleanedModel.startsWith(vendor, ignoreCase = true)) return cleanedModel
        return "${formatManufacturer(vendor)} $cleanedModel"
    }

    internal fun estimatePhysicalRamGb(totalBytes: Long): Int {
        if (totalBytes <= 0L) return 0
        val gib = totalBytes.toDouble() / BYTES_PER_GIB.toDouble()
        // Kernel and modem carveouts reduce reported totalMem by ~5-18% below physical RAM.
        for (tier in STANDARD_RAM_TIERS_GB) {
            if (gib <= tier.toDouble() + 0.15) {
                return tier
            }
        }
        return ceil(gib).toInt()
    }

    internal fun formatFrequencyKhz(khz: Long): String? {
        if (khz <= 0L) return null
        return if (khz >= 1_000_000L) {
            val formatted = String.format(Locale.getDefault(), "%.2f", khz / 1_000_000.0)
                .trimEnd('0')
                .trimEnd('.', ',')
            "$formatted GHz"
        } else {
            "${khz / 1000L} MHz"
        }
    }

    internal fun normalizeBatteryCapacityMah(rawValue: Long): Int {
        if (rawValue <= 0L) return 0
        // Linux power_supply reports charge_full_design in uAh on most kernels, mAh on a few.
        return if (rawValue > 100_000L) (rawValue / 1000L).toInt() else rawValue.toInt()
    }

    internal fun computePercent(used: Long, total: Long): Int {
        if (total <= 0L || used <= 0L) return 0
        return ((used.toDouble() / total.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    }

    internal fun formatManufacturer(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.all { it.isLowerCase() || !it.isLetter() }) {
            trimmed.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        } else {
            trimmed
        }
    }

    private fun isValidToken(value: String): Boolean {
        return value.isNotBlank() &&
            !value.equals(Build.UNKNOWN, ignoreCase = true) &&
            !value.equals("0", ignoreCase = true)
    }
}
