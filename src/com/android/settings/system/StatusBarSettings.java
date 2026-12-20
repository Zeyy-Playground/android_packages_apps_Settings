/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Compact media player toggle key adapted from Evolution-X's "Evolver: Bring in features from
 * rising [SQUASH]" by minaripenguin <minaripenguin@users.noreply.github.com>.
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

import android.app.settings.SettingsEnums;
import android.content.ContentResolver;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

@SearchIndexable
public class StatusBarSettings extends DashboardFragment {
    private static final String TAG = "StatusBarSettings";
    private static final String KEY_COMPACT_MEDIA_PLAYER = "qs_compact_media_player_mode";
    private static final int DEFAULT_SHOW_VOLUME_SLIDER = 1;
    private static final int DEFAULT_SHOW_RINGER_MODE = 1;

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.PAGE_UNKNOWN;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.status_bar_settings;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        super.onCreatePreferences(savedInstanceState, rootKey);
        bindSwitch(KEY_COMPACT_MEDIA_PLAYER);
        bindSwitch(Settings.System.QS_SHOW_VOLUME_SLIDER);
        bindSwitch(Settings.System.QS_SHOW_RINGER_MODE);
    }

    private void bindSwitch(String key) {
        ContentResolver cr = requireContext().getContentResolver();
        SwitchPreferenceCompat preference = findPreference(key);
        if (preference == null) return;
        preference.setPersistent(false);
        preference.setOnPreferenceChangeListener((p, value) -> {
            Settings.System.putIntForUser(
                    cr,
                    key,
                    Boolean.TRUE.equals(value) ? 1 : 0,
                    UserHandle.USER_CURRENT);
            return true;
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        bindChecked(KEY_COMPACT_MEDIA_PLAYER, 0);
        bindChecked(Settings.System.QS_SHOW_VOLUME_SLIDER, DEFAULT_SHOW_VOLUME_SLIDER);
        bindChecked(Settings.System.QS_SHOW_RINGER_MODE, DEFAULT_SHOW_RINGER_MODE);
    }

    private void bindChecked(String key, int defaultValue) {
        SwitchPreferenceCompat preference = findPreference(key);
        if (preference == null) return;
        preference.setChecked(
                Settings.System.getIntForUser(
                        requireContext().getContentResolver(),
                        key,
                        defaultValue,
                        UserHandle.USER_CURRENT) != 0);
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.status_bar_settings);
}
