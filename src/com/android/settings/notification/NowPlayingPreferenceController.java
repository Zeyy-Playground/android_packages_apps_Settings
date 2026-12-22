/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.settings.notification;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

public class NowPlayingPreferenceController extends BasePreferenceController {

    private static final String NOW_PLAYING_PACKAGE =
            "com.google.android.apps.pixel.nowplaying";
    private static final String NOW_PLAYING_ACTIVITY =
            "com.google.android.apps.pixel.nowplaying.mainscreen.NowPlayingMainActivity";

    public NowPlayingPreferenceController(@NonNull Context context, @NonNull String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean handlePreferenceTreeClick(Preference preference) {
        if (!TextUtils.equals(preference.getKey(), getPreferenceKey())) {
            return super.handlePreferenceTreeClick(preference);
        }
        final Intent intent = new Intent()
                .setClassName(NOW_PLAYING_PACKAGE, NOW_PLAYING_ACTIVITY);
        try {
            mContext.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            return super.handlePreferenceTreeClick(preference);
        }
    }

    @Override
    @NonNull
    public CharSequence getSummary() {
        final boolean enabled = Settings.Secure.getInt(
                mContext.getContentResolver(),
                Settings.Secure.NOW_PLAYING_ENABLED,
                1) == 1;
        return mContext.getText(enabled ? R.string.switch_on_text : R.string.switch_off_text);
    }
}
