package de.danoeh.antennapod.storage.database;

import android.content.Context;

import java.util.Date;
import java.util.concurrent.TimeUnit;

import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.storage.preferences.FeedRetentionPreferences;

public abstract class RetentionWindow {

    public static boolean hasPassed(Context context, FeedItem item) {
        return hasPassed(context, item.getFeed().getDownloadUrl(), item.getPubDate());
    }

    private static boolean hasPassed(Context context, String feedUrl, Date pubDate) {
        int days = FeedRetentionPreferences.getDays(context, feedUrl);
        if (days == FeedRetentionPreferences.UNLIMITED || pubDate == null) {
            return false;
        }
        return pubDate.getTime() < System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days);
    }
}
