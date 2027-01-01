/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Compact media player toggle key adapted from Evolution-X's "Evolver: Bring in features from
 * rising [SQUASH]" by minaripenguin <minaripenguin@users.noreply.github.com>.
 *
 * Data usage reset cycle controls adapted from Lunaris-AOSP's "base/Settings: Add support for
 * daily and weekly data usage cycles" by Ido Ben-Hur <idoybh2@gmail.com>, Pranav Vashi
 * <neobuddy89@gmail.com> and Ghosuto <clash.raja10@gmail.com>.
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

import androidx.preference.ListPreference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

import lineageos.preference.LineageSecureSettingListPreference;
import lineageos.preference.LineageSecureSettingSwitchPreference;

@SearchIndexable
public class StatusBarSettings extends DashboardFragment {
    private static final String TAG = "StatusBarSettings";
    private static final String KEY_QS_SHOW_BRIGHTNESS_SLIDER = "qs_show_brightness_slider";
    private static final String KEY_QS_BRIGHTNESS_SLIDER_POSITION = "qs_brightness_slider_position";
    private static final String KEY_QS_SHOW_AUTO_BRIGHTNESS = "qs_show_auto_brightness";
    private static final String KEY_QS_MEDIA_PLAYER = "qs_media_player_mode";
    private static final String KEY_COMPACT_MEDIA_PLAYER = "qs_compact_media_player_mode";
    private static final String KEY_VOLUME_SLIDER_MODE = "qs_show_volume_slider";
    private static final String KEY_VOLUME_SLIDER_POSITION = "qs_volume_slider_position";
    private static final String KEY_SHOW_RINGER_MODE = "qs_show_ringer_mode";
    private static final String KEY_SHOW_DATA_USAGE = "qs_show_data_usage_tile";
    private static final String KEY_DATA_USAGE_CYCLE = "qs_data_usage_cycle";
    private static final int DEFAULT_VOLUME_SLIDER_MODE = 1;
    private static final int DEFAULT_VOLUME_SLIDER_POSITION = 0;
    private static final int DEFAULT_SHOW_RINGER_MODE = 1;
    private static final int DEFAULT_SHOW_DATA_USAGE = 1;
    private static final int DEFAULT_DATA_USAGE_CYCLE = 0;
    private static final int VOLUME_SLIDER_MODE_NEVER = 0;
    private static final int QS_BRIGHTNESS_SLIDER_HIDDEN = 0;

    private LineageSecureSettingListPreference mQsBrightnessSliderPosition;
    private LineageSecureSettingSwitchPreference mQsShowAutoBrightness;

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
        bindSwitch(KEY_QS_MEDIA_PLAYER);
        bindSwitch(KEY_COMPACT_MEDIA_PLAYER);
        bindList(KEY_VOLUME_SLIDER_MODE);
        bindList(KEY_VOLUME_SLIDER_POSITION);
        bindSwitch(KEY_SHOW_RINGER_MODE);
        bindSwitch(KEY_SHOW_DATA_USAGE);
        bindList(KEY_DATA_USAGE_CYCLE);

        mQsBrightnessSliderPosition = findPreference(KEY_QS_BRIGHTNESS_SLIDER_POSITION);
        mQsShowAutoBrightness = findPreference(KEY_QS_SHOW_AUTO_BRIGHTNESS);
        LineageSecureSettingListPreference showBrightnessSlider =
                findPreference(KEY_QS_SHOW_BRIGHTNESS_SLIDER);
        if (showBrightnessSlider != null) {
            showBrightnessSlider.setOnPreferenceChangeListener((preference, newValue) -> {
                enableQuickSettingsBrightnessSliderDependents(
                        Integer.parseInt((String) newValue));
                return true;
            });
            enableQuickSettingsBrightnessSliderDependents(showBrightnessSlider.getIntValue(1));
        }
    }

    private void bindSwitch(String key) {
        ContentResolver cr = requireContext().getContentResolver();
        SwitchPreferenceCompat preference = findPreference(key);
        if (preference == null) return;
        preference.setPersistent(false);
        preference.setOnPreferenceChangeListener((p, value) -> {
            boolean enabled = Boolean.TRUE.equals(value);
            Settings.System.putIntForUser(
                    cr,
                    key,
                    enabled ? 1 : 0,
                    UserHandle.USER_CURRENT);
            if (KEY_QS_MEDIA_PLAYER.equals(key) || KEY_COMPACT_MEDIA_PLAYER.equals(key)) {
                updateMediaPlayerMode(key, enabled);
            }
            if (KEY_SHOW_DATA_USAGE.equals(key)) {
                updateDataUsageCycleEnabled();
            }
            return true;
        });
    }

    private void updateMediaPlayerMode(String key, boolean enabled) {
        String otherKey = KEY_QS_MEDIA_PLAYER.equals(key)
                ? KEY_COMPACT_MEDIA_PLAYER
                : KEY_QS_MEDIA_PLAYER;
        if (enabled) {
            Settings.System.putIntForUser(
                    requireContext().getContentResolver(),
                    otherKey,
                    0,
                    UserHandle.USER_CURRENT);
            SwitchPreferenceCompat other = findPreference(otherKey);
            if (other != null) {
                other.setChecked(false);
            }
        }
    }

    private void bindList(String key) {
        ContentResolver cr = requireContext().getContentResolver();
        ListPreference preference = findPreference(key);
        if (preference == null) return;
        preference.setPersistent(false);
        preference.setOnPreferenceChangeListener((p, value) -> {
            String stringValue = String.valueOf(value);
            int intValue;
            try {
                intValue = Integer.parseInt(stringValue);
            } catch (NumberFormatException e) {
                return false;
            }
            Settings.System.putIntForUser(cr, key, intValue, UserHandle.USER_CURRENT);
            updateListSummary(preference, stringValue);
            if (KEY_VOLUME_SLIDER_MODE.equals(key)) {
                updateRingerEnabled(intValue);
            }
            return true;
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        boolean qsMediaPlayer = bindChecked(KEY_QS_MEDIA_PLAYER, 0);
        boolean compactMediaPlayer = bindChecked(KEY_COMPACT_MEDIA_PLAYER, 0);
        if (qsMediaPlayer && compactMediaPlayer) {
            Settings.System.putIntForUser(
                    requireContext().getContentResolver(),
                    KEY_COMPACT_MEDIA_PLAYER,
                    0,
                    UserHandle.USER_CURRENT);
            bindChecked(KEY_COMPACT_MEDIA_PLAYER, 0);
        }
        int volumeMode = bindListValue(KEY_VOLUME_SLIDER_MODE, DEFAULT_VOLUME_SLIDER_MODE);
        bindListValue(KEY_VOLUME_SLIDER_POSITION, DEFAULT_VOLUME_SLIDER_POSITION);
        bindChecked(KEY_SHOW_RINGER_MODE, DEFAULT_SHOW_RINGER_MODE);
        bindChecked(KEY_SHOW_DATA_USAGE, DEFAULT_SHOW_DATA_USAGE);
        bindListValue(KEY_DATA_USAGE_CYCLE, DEFAULT_DATA_USAGE_CYCLE);
        updateRingerEnabled(volumeMode);
        updateDataUsageCycleEnabled();
    }

    private boolean bindChecked(String key, int defaultValue) {
        SwitchPreferenceCompat preference = findPreference(key);
        boolean checked = Settings.System.getIntForUser(
                requireContext().getContentResolver(),
                key,
                defaultValue,
                UserHandle.USER_CURRENT) != 0;
        if (preference != null) {
            preference.setChecked(checked);
        }
        return checked;
    }

    private int bindListValue(String key, int defaultValue) {
        ListPreference preference = findPreference(key);
        int value = Settings.System.getIntForUser(
                requireContext().getContentResolver(),
                key,
                defaultValue,
                UserHandle.USER_CURRENT);
        if (preference != null) {
            preference.setValue(String.valueOf(value));
            updateListSummary(preference, String.valueOf(value));
        }
        return value;
    }

    private void updateListSummary(ListPreference preference, String value) {
        int index = preference.findIndexOfValue(value);
        if (index >= 0) {
            preference.setSummary(preference.getEntries()[index]);
        }
    }

    private void updateRingerEnabled(int volumeMode) {
        SwitchPreferenceCompat ringer = findPreference(KEY_SHOW_RINGER_MODE);
        if (ringer != null) {
            ringer.setEnabled(volumeMode != VOLUME_SLIDER_MODE_NEVER);
        }
    }

    private void updateDataUsageCycleEnabled() {
        ListPreference cycle = findPreference(KEY_DATA_USAGE_CYCLE);
        if (cycle == null) return;
        boolean showDataUsage = Settings.System.getIntForUser(
                requireContext().getContentResolver(),
                KEY_SHOW_DATA_USAGE,
                DEFAULT_SHOW_DATA_USAGE,
                UserHandle.USER_CURRENT) != 0;
        cycle.setEnabled(showDataUsage);
    }

    private void enableQuickSettingsBrightnessSliderDependents(int showBrightnessSlider) {
        boolean enabled = showBrightnessSlider != QS_BRIGHTNESS_SLIDER_HIDDEN;
        if (mQsBrightnessSliderPosition != null) {
            mQsBrightnessSliderPosition.setEnabled(enabled);
        }
        if (mQsShowAutoBrightness != null) {
            mQsShowAutoBrightness.setEnabled(enabled);
        }
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.status_bar_settings);
}
