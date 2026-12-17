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

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DeviceHardwareInfoTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun parseCpuInfoHardware_extractsQualcommSoc() {
        val sample = """
            processor	: 0
            BogoMIPS	: 38.40
            Hardware	: Qualcomm Technologies, Inc SDM660
        """.trimIndent()

        val parsed = DeviceHardwareInfo.parseCpuInfoHardware(sample)
        assertThat(parsed).isEqualTo("Qualcomm Technologies, Inc SDM660")
        assertThat(DeviceHardwareInfo.cleanSocLabel(parsed!!)).isEqualTo("Qualcomm SDM660")
    }

    @Test
    fun combineVendorAndModel_avoidsDuplicateVendorPrefix() {
        assertThat(DeviceHardwareInfo.combineVendorAndModel("Qualcomm", "Qualcomm SM8650"))
            .isEqualTo("Qualcomm SM8650")
        assertThat(DeviceHardwareInfo.combineVendorAndModel("mediatek", "MT6897"))
            .isEqualTo("Mediatek MT6897")
    }

    @Test
    fun estimatePhysicalRamGb_accountsForKernelCarveout() {
        val gib = 1024L * 1024L * 1024L
        assertThat(DeviceHardwareInfo.estimatePhysicalRamGb((3.68 * gib).toLong())).isEqualTo(4)
        assertThat(DeviceHardwareInfo.estimatePhysicalRamGb((5.55 * gib).toLong())).isEqualTo(6)
        assertThat(DeviceHardwareInfo.estimatePhysicalRamGb((7.42 * gib).toLong())).isEqualTo(8)
        assertThat(DeviceHardwareInfo.estimatePhysicalRamGb((11.20 * gib).toLong())).isEqualTo(12)
        assertThat(DeviceHardwareInfo.estimatePhysicalRamGb((15.10 * gib).toLong())).isEqualTo(16)
    }

    @Test
    fun formatFrequencyKhz_formatsGhzAndMhz() {
        assertThat(DeviceHardwareInfo.formatFrequencyKhz(2_200_000L)).isEqualTo("2.2 GHz")
        assertThat(DeviceHardwareInfo.formatFrequencyKhz(2_840_000L)).isEqualTo("2.84 GHz")
        assertThat(DeviceHardwareInfo.formatFrequencyKhz(2_000_000L)).isEqualTo("2 GHz")
        assertThat(DeviceHardwareInfo.formatFrequencyKhz(900_000L)).isEqualTo("900 MHz")
        assertThat(DeviceHardwareInfo.formatFrequencyKhz(0L)).isNull()
    }

    @Test
    fun normalizeBatteryCapacityMah_handlesMicroAmpHoursAndMilliAmpHours() {
        assertThat(DeviceHardwareInfo.normalizeBatteryCapacityMah(4_000_000L)).isEqualTo(4000)
        assertThat(DeviceHardwareInfo.normalizeBatteryCapacityMah(5_000L)).isEqualTo(5000)
        assertThat(DeviceHardwareInfo.normalizeBatteryCapacityMah(0L)).isEqualTo(0)
    }

    @Test
    fun heroFormatting_adaptsToDeviceIdentity() {
        val redmi = DeviceIdentity(
            deviceName = "Redmi Note 7",
            manufacturer = "Xiaomi",
            codename = "lavender",
            androidVersion = "17",
            romVersion = "24.0-20261214-UNOFFICIAL-lavender",
            buildDisplay = "CP2A.260605.016 dev-keys",
        )
        assertThat(FirmwareHeroPreference.formatDeviceHeader(redmi))
            .isEqualTo("Xiaomi \u00B7 Redmi Note 7")
        assertThat(FirmwareHeroPreference.formatSubtitle(context, redmi))
            .isEqualTo("LineageOS 24.0-20261214-UNOFFICIAL-lavender")

        val unknownRom = redmi.copy(romVersion = null)
        assertThat(FirmwareHeroPreference.formatSubtitle(context, unknownRom))
            .isEqualTo("CP2A.260605.016 dev-keys \u00B7 lavender")
    }
}
