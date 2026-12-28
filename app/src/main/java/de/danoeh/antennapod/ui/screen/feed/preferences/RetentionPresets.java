package de.danoeh.antennapod.ui.screen.feed.preferences;

import android.content.Context;
import androidx.preference.ListPreference;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.storage.preferences.FeedRetentionPreferences;

public abstract class RetentionPresets {
    private static final int[] GLOBAL_PRESETS = {FeedRetentionPreferences.UNLIMITED, 1, 2, 3, 5, 7, 14, 30, 60};
    private static final int[] FEED_PRESETS = {FeedRetentionPreferences.GLOBAL,
        FeedRetentionPreferences.UNLIMITED, 1, 2, 3, 5, 7, 14, 30, 60};

    public static void showGlobalPresets(ListPreference preference) {
        showPresets(preference, GLOBAL_PRESETS);
    }

    public static void showFeedPresets(ListPreference preference) {
        showPresets(preference, FEED_PRESETS);
    }

    public static String getLabel(Context context, int days) {
        if (days == FeedRetentionPreferences.GLOBAL) {
            return context.getString(R.string.global_default);
        } else if (days == FeedRetentionPreferences.UNLIMITED) {
            return context.getString(R.string.pref_episode_cache_unlimited);
        }
        return context.getResources().getQuantityString(R.plurals.time_days_quantified, days, days);
    }

    private static void showPresets(ListPreference preference, int[] presets) {
        String[] entries = new String[presets.length];
        String[] values = new String[presets.length];
        for (int i = 0; i < presets.length; i++) {
            entries[i] = getLabel(preference.getContext(), presets[i]);
            values[i] = "" + presets[i];
        }
        preference.setEntries(entries);
        preference.setEntryValues(values);
    }
}
