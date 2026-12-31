/*
 * Copyright (C) 2016 The CyanogenMod Project
 * Copyright (C) 2026 The LineageOS Project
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

package com.android.settings.custom.preference;

import android.content.Context;
import android.provider.Settings;

import androidx.preference.PreferenceDataStore;

/** Stores boolean preferences as 0/1 values in Settings.Secure. */
final class SecureSettingDataStore extends PreferenceDataStore {

    private final Context mContext;

    SecureSettingDataStore(Context context) {
        mContext = context;
    }

    @Override
    public boolean getBoolean(String key, boolean defValue) {
        return Settings.Secure.getInt(
                mContext.getContentResolver(), key, defValue ? 1 : 0) != 0;
    }

    @Override
    public void setBoolean(String key, boolean value) {
        Settings.Secure.putInt(mContext.getContentResolver(), key, value ? 1 : 0);
    }
}
