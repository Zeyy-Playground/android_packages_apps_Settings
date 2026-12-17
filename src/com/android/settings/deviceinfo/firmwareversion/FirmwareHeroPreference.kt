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
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.view.View
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.internal.app.PlatLogoActivity
import com.android.settings.R
import com.android.settings.Utils
import com.android.settingslib.RestrictedLockUtils
import com.android.settingslib.RestrictedLockUtilsInternal
import com.android.settingslib.metadata.PreferenceMetadata
import com.android.settingslib.metadata.UI_ONLY_PREFERENCE
import com.android.settingslib.preference.PreferenceBinding
import com.android.settingslib.widget.GroupSectionDividerMixin

class FirmwareHeroPreference : PreferenceMetadata, PreferenceBinding {

    override val key: String
        get() = KEY

    override val purpose: Int
        get() = R.string.firmware_hero_purpose

    override val indexable: Boolean
        get() = false

    override fun tags(context: Context) = arrayOf(UI_ONLY_PREFERENCE)

    override fun createWidget(context: Context): Preference = HeroPreference(context)

    private class HeroPreference(context: Context) :
        Preference(context), GroupSectionDividerMixin {

        private val hits = LongArray(FirmwareVersionDetailPreference.ACTIVITY_TRIGGER_COUNT)
        private val identity = DeviceHardwareInfo.readIdentity(context)

        init {
            layoutResource = R.layout.firmware_version_hero
            isSelectable = false
            isPersistent = false
        }

        override fun onBindViewHolder(holder: PreferenceViewHolder) {
            super.onBindViewHolder(holder)

            val card = holder.findViewById(R.id.firmware_hero_card)
            val deviceView = holder.findViewById(R.id.firmware_hero_device) as? TextView
            val androidView = holder.findViewById(R.id.firmware_hero_android) as? TextView
            val subtitleView = holder.findViewById(R.id.firmware_hero_subtitle) as? TextView

            val deviceHeader = formatDeviceHeader(identity)
            if (deviceHeader.isNotEmpty()) {
                deviceView?.text = deviceHeader
                deviceView?.visibility = View.VISIBLE
            } else {
                deviceView?.visibility = View.GONE
            }

            androidView?.text =
                context.getString(R.string.firmware_hero_android_title, identity.androidVersion)

            val subtitle = formatSubtitle(context, identity)
            if (subtitle.isNotEmpty()) {
                subtitleView?.text = subtitle
                subtitleView?.visibility = View.VISIBLE
            } else {
                subtitleView?.visibility = View.GONE
            }

            card?.setOnClickListener { handleEasterEggTap() }
        }

        private fun handleEasterEggTap() {
            if (Utils.isMonkeyRunning()) return

            val triggerCount = FirmwareVersionDetailPreference.ACTIVITY_TRIGGER_COUNT
            for (index in 1..<triggerCount) hits[index - 1] = hits[index]
            hits[triggerCount - 1] = SystemClock.uptimeMillis()
            if (hits[triggerCount - 1] - hits[0] >
                FirmwareVersionDetailPreference.DELAY_TIMER_MILLIS
            ) {
                return
            }

            val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
            if (userManager?.hasUserRestriction(UserManager.DISALLOW_FUN) == true) {
                val myUserId = UserHandle.myUserId()
                val enforcedAdmin = RestrictedLockUtilsInternal.checkIfRestrictionEnforced(
                    context,
                    UserManager.DISALLOW_FUN,
                    myUserId,
                ) ?: return
                val disallowedBySystem = RestrictedLockUtilsInternal.hasBaseUserRestriction(
                    context,
                    UserManager.DISALLOW_FUN,
                    myUserId,
                )
                if (!disallowedBySystem) {
                    RestrictedLockUtils.sendShowAdminSupportDetailsIntent(context, enforcedAdmin)
                }
                return
            }

            val intent = Intent(Intent.ACTION_MAIN)
                .setClassName("android", PlatLogoActivity::class.java.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                // Ignore on builds where PlatLogoActivity is stripped.
            }
        }
    }

    companion object {
        const val KEY = "firmware_version_hero"

        internal fun formatDeviceHeader(identity: DeviceIdentity): String {
            val brand = identity.manufacturer
            val name = identity.deviceName
            if (name.isEmpty()) return brand
            if (brand.isEmpty() || name.startsWith(brand, ignoreCase = true)) return name
            return "$brand \u00B7 $name"
        }

        internal fun formatSubtitle(context: Context, identity: DeviceIdentity): String {
            val primary = if (identity.romVersion != null) {
                context.getString(R.string.firmware_hero_lineage_version, identity.romVersion)
            } else {
                identity.buildDisplay
            }
            val codename = identity.codename
            val includeCodename = codename.isNotEmpty() &&
                !identity.deviceName.contains(codename, ignoreCase = true) &&
                !primary.contains(codename, ignoreCase = true)
            return when {
                primary.isNotEmpty() && includeCodename -> "$primary \u00B7 $codename"
                primary.isNotEmpty() -> primary
                includeCodename -> codename
                else -> ""
            }
        }
    }
}
