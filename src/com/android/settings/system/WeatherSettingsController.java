/*
 * Copyright (C) 2026 Zeyy-Playground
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

package com.android.settings.system;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.text.TextUtils;

import androidx.preference.Preference;

import com.android.settings.core.BasePreferenceController;

public class WeatherSettingsController extends BasePreferenceController {

    private static final String WEATHER_PACKAGE = "org.omnirom.omnijaws";
    private static final String WEATHER_SETTINGS_CLASS =
            "org.omnirom.omnijaws.SettingsActivity";

    public WeatherSettingsController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    private Intent settingsIntent() {
        return new Intent(Intent.ACTION_MAIN).setClassName(
                WEATHER_PACKAGE, WEATHER_SETTINGS_CLASS);
    }

    @Override
    public int getAvailabilityStatus() {
        return mContext.getPackageManager().resolveActivity(settingsIntent(),
                PackageManager.MATCH_DEFAULT_ONLY) != null
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public boolean handlePreferenceTreeClick(Preference preference) {
        if (!TextUtils.equals(preference.getKey(), getPreferenceKey())) {
            return false;
        }

        mContext.startActivity(settingsIntent());
        return true;
    }
}
