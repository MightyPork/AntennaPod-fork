package de.danoeh.antennapod.storage.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;

import java.util.HashMap;
import java.util.Map;

public abstract class FeedRetentionPreferences {
    public static final int GLOBAL = -1;
    public static final int UNLIMITED = 0;
    public static final String PREF_GLOBAL_DAYS = "prefFeedRetentionDays";
    public static final int NO_FEED_DOWNLOAD_LIMIT = 0;
    public static final String PREF_FEED_DOWNLOAD_LIMIT = "prefFeedDownloadLimit";
    private static final String PREF_NAME = "FeedRetention";
    private static final String PREFIX_DAYS = "days_";
    private static final String PREFIX_AUTO_DOWNLOADED = "auto_";

    private static SharedPreferences getPrefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static int getDays(Context context, String feedUrl) {
        int feedDays = getFeedDays(context, feedUrl);
        return feedDays == GLOBAL ? getGlobalDays(context) : feedDays;
    }

    public static int getGlobalDays(Context context) {
        return Integer.parseInt(PreferenceManager.getDefaultSharedPreferences(context)
                .getString(PREF_GLOBAL_DAYS, "" + UNLIMITED));
    }

    public static int getFeedDownloadLimit(Context context) {
        return Integer.parseInt(PreferenceManager.getDefaultSharedPreferences(context)
                .getString(PREF_FEED_DOWNLOAD_LIMIT, "" + NO_FEED_DOWNLOAD_LIMIT));
    }

    public static int getFeedDays(Context context, String feedUrl) {
        return getPrefs(context).getInt(PREFIX_DAYS + feedUrl, GLOBAL);
    }

    public static void setFeedDays(Context context, String feedUrl, int days) {
        if (days == GLOBAL) {
            getPrefs(context).edit().remove(PREFIX_DAYS + feedUrl).apply();
        } else {
            getPrefs(context).edit().putInt(PREFIX_DAYS + feedUrl, days).apply();
        }
    }

    public static void noteAutoDownloaded(Context context, String mediaUrl) {
        getPrefs(context).edit().putLong(PREFIX_AUTO_DOWNLOADED + mediaUrl, System.currentTimeMillis()).apply();
    }

    public static void forgetAutoDownloaded(Context context, String mediaUrl) {
        getPrefs(context).edit().remove(PREFIX_AUTO_DOWNLOADED + mediaUrl).apply();
    }

    public static void forgetAllAutoDownloaded(Context context) {
        SharedPreferences.Editor editor = getPrefs(context).edit();
        for (String mediaUrl : getAutoDownloaded(context).keySet()) {
            editor.remove(PREFIX_AUTO_DOWNLOADED + mediaUrl);
        }
        editor.apply();
    }

    public static Map<String, Long> getAutoDownloaded(Context context) {
        Map<String, Long> notedTimeByMediaUrl = new HashMap<>();
        for (Map.Entry<String, ?> entry : getPrefs(context).getAll().entrySet()) {
            if (entry.getKey().startsWith(PREFIX_AUTO_DOWNLOADED)) {
                notedTimeByMediaUrl.put(entry.getKey().substring(PREFIX_AUTO_DOWNLOADED.length()),
                        (Long) entry.getValue());
            }
        }
        return notedTimeByMediaUrl;
    }
}
