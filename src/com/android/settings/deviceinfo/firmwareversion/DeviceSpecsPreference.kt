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

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.Formatter
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settingslib.metadata.PreferenceMetadata
import com.android.settingslib.metadata.UI_ONLY_PREFERENCE
import com.android.settingslib.preference.PreferenceBinding
import com.android.settingslib.utils.ThreadUtils
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.google.android.material.progressindicator.LinearProgressIndicator

class DeviceSpecsPreference : PreferenceMetadata, PreferenceBinding {

    override val key: String
        get() = KEY

    override val purpose: Int
        get() = R.string.firmware_hardware_specs_purpose

    override val indexable: Boolean
        get() = false

    override fun tags(context: Context) = arrayOf(UI_ONLY_PREFERENCE)

    override fun createWidget(context: Context): Preference = SpecsPreference(context)

    private class SpecsPreference(context: Context) :
        Preference(context), GroupSectionDividerMixin {

        @Volatile
        private var cachedSpecs: DeviceHardwareSpecs? = null
        private var isLoading = false

        init {
            layoutResource = R.layout.firmware_version_specs
            isSelectable = false
            isPersistent = false
        }

        override fun onBindViewHolder(holder: PreferenceViewHolder) {
            super.onBindViewHolder(holder)

            val specs = cachedSpecs
            if (specs != null) {
                bindSpecs(holder, specs)
                return
            }

            if (!isLoading) {
                isLoading = true
                val appContext = context.applicationContext
                ThreadUtils.postOnBackgroundThread {
                    val loaded = DeviceHardwareInfo.read(appContext)
                    ThreadUtils.postOnMainThread {
                        cachedSpecs = loaded
                        isLoading = false
                        notifyChanged()
                    }
                }
            }
        }

        private fun bindSpecs(holder: PreferenceViewHolder, specs: DeviceHardwareSpecs) {
            bindStorage(holder, specs)
            bindProcessor(holder, specs)
            bindMemory(holder, specs)
            bindBattery(holder, specs)
            bindDisplay(holder, specs)
        }

        private fun bindStorage(holder: PreferenceViewHolder, specs: DeviceHardwareSpecs) {
            val card = holder.findViewById(R.id.spec_storage_card)
            val totalView = holder.findViewById(R.id.spec_storage_total) as? TextView
            val progressView =
                holder.findViewById(R.id.spec_storage_progress) as? LinearProgressIndicator
            val usedView = holder.findViewById(R.id.spec_storage_used) as? TextView
            val freeView = holder.findViewById(R.id.spec_storage_free) as? TextView

            if (specs.storageTotalBytes > 0L) {
                val totalStr = Formatter.formatShortFileSize(context, specs.storageTotalBytes)
                val usedStr = Formatter.formatShortFileSize(context, specs.storageUsedBytes)
                val freeStr = Formatter.formatShortFileSize(context, specs.storageFreeBytes)
                totalView?.text = totalStr
                usedView?.text = context.getString(R.string.firmware_spec_storage_used, usedStr)
                freeView?.text = context.getString(R.string.firmware_spec_storage_free, freeStr)
                progressView?.setProgress(specs.storageUsedPercent, false)
                progressView?.visibility = View.VISIBLE
            } else {
                totalView?.text = context.getString(R.string.unknown)
                usedView?.text = ""
                freeView?.text = ""
                progressView?.visibility = View.GONE
            }

            card?.setOnClickListener {
                val internalStorage = Intent("android.settings.INTERNAL_STORAGE_SETTINGS")
                    .setPackage(context.packageName)
                if (!tryLaunch(internalStorage)) {
                    tryLaunch(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                }
            }
        }

        private fun bindProcessor(holder: PreferenceViewHolder, specs: DeviceHardwareSpecs) {
            val card = holder.findViewById(R.id.spec_cpu_card)
            val valueView = holder.findViewById(R.id.spec_cpu_value) as? TextView
            val detailView = holder.findViewById(R.id.spec_cpu_detail) as? TextView

            valueView?.text = specs.socName
            detailView?.text = specs.cpuDetail
            detailView?.visibility = if (specs.cpuDetail.isNotEmpty()) View.VISIBLE else View.GONE

            card?.setOnClickListener {
                val clipValue = if (specs.cpuDetail.isNotEmpty()) {
                    "${specs.socName} (${specs.cpuDetail})"
                } else {
                    specs.socName
                }
                copyToClipboard(context.getString(R.string.firmware_spec_cpu_title), clipValue)
            }
        }

        private fun bindMemory(holder: PreferenceViewHolder, specs: DeviceHardwareSpecs) {
            val card = holder.findViewById(R.id.spec_ram_card)
            val valueView = holder.findViewById(R.id.spec_ram_value) as? TextView
            val detailView = holder.findViewById(R.id.spec_ram_detail) as? TextView

            valueView?.text = specs.ramTotalGb
            detailView?.text = specs.ramUsableDetail
            detailView?.visibility =
                if (specs.ramUsableDetail.isNotEmpty()) View.VISIBLE else View.GONE

            card?.setOnClickListener {
                val clipValue = if (specs.ramUsableDetail.isNotEmpty()) {
                    "${specs.ramTotalGb} (${specs.ramUsableDetail})"
                } else {
                    specs.ramTotalGb
                }
                copyToClipboard(context.getString(R.string.firmware_spec_ram_title), clipValue)
            }
        }

        private fun bindBattery(holder: PreferenceViewHolder, specs: DeviceHardwareSpecs) {
            val card = holder.findViewById(R.id.spec_battery_card)
            val valueView = holder.findViewById(R.id.spec_battery_value) as? TextView
            val detailView = holder.findViewById(R.id.spec_battery_detail) as? TextView

            if (specs.batteryCapacityMah > 0) {
                valueView?.text =
                    context.getString(R.string.firmware_spec_battery_mah, specs.batteryCapacityMah)
                detailView?.text = specs.batteryTechnology.ifEmpty {
                    context.getString(R.string.firmware_spec_battery_design_capacity)
                }
                detailView?.visibility = View.VISIBLE
            } else {
                valueView?.text = context.getString(R.string.unknown)
                detailView?.visibility = View.GONE
            }

            card?.setOnClickListener {
                tryLaunch(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
            }
        }

        private fun bindDisplay(holder: PreferenceViewHolder, specs: DeviceHardwareSpecs) {
            val card = holder.findViewById(R.id.spec_display_card)
            val valueView = holder.findViewById(R.id.spec_display_value) as? TextView
            val detailView = holder.findViewById(R.id.spec_display_detail) as? TextView

            valueView?.text = specs.displayResolution
            if (specs.displayMaxRefreshHz > 0) {
                detailView?.text = context.getString(
                    R.string.firmware_spec_display_refresh_hz,
                    specs.displayMaxRefreshHz,
                )
                detailView?.visibility = View.VISIBLE
            } else {
                detailView?.visibility = View.GONE
            }

            card?.setOnClickListener {
                tryLaunch(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            }
        }

        private fun tryLaunch(intent: Intent): Boolean {
            return try {
                if (context.packageManager.resolveActivity(intent, 0) != null) {
                    context.startActivity(intent)
                    true
                } else {
                    false
                }
            } catch (_: ActivityNotFoundException) {
                false
            }
        }

        private fun copyToClipboard(label: String, value: String) {
            val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
            clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
            Toast.makeText(
                context,
                context.getString(R.string.firmware_spec_copied, label),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    companion object {
        const val KEY = "firmware_device_specs"
    }
}
