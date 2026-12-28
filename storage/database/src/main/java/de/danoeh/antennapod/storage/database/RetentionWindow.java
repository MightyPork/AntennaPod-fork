package de.danoeh.antennapod.storage.database;

import android.content.Context;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.model.feed.SortOrder;
import de.danoeh.antennapod.storage.preferences.FeedRetentionPreferences;
import de.danoeh.antennapod.storage.preferences.UserPreferences;

public abstract class RetentionWindow {

    public static boolean hasPassed(Context context, FeedItem item) {
        return hasPassed(context, item.getFeed().getDownloadUrl(), item.getPubDate());
    }

    public static boolean isManaged(Context context, Feed feed) {
        return feed.getState() == Feed.STATE_SUBSCRIBED
                && !feed.isLocalFeed()
                && feed.getPreferences().isAutoDownload(UserPreferences.isEnableAutodownloadGlobal())
                && FeedRetentionPreferences.getDays(context, feed.getDownloadUrl())
                        != FeedRetentionPreferences.UNLIMITED;
    }

    public static List<FeedItem> rearmEpisodes(Context context, Feed feed) {
        int limit = FeedRetentionPreferences.getFeedDownloadLimit(context);
        List<FeedItem> rearmed = new ArrayList<>();
        for (FeedItem item : DBReader.getFeedItemList(feed, FeedItemFilter.unfiltered(),
                SortOrder.DATE_NEW_OLD, 0, Integer.MAX_VALUE)) {
            if (limit != FeedRetentionPreferences.NO_FEED_DOWNLOAD_LIMIT && rearmed.size() >= limit) {
                break;
            }
            if (!item.isPlayed()
                    && item.hasMedia()
                    && !item.isDownloaded()
                    && !hasPassed(context, feed.getDownloadUrl(), item.getPubDate())
                    && feed.getPreferences().getFilter().shouldAutoDownload(item)) {
                item.setNew();
                item.enableAutoDownload();
                rearmed.add(item);
            }
        }
        return rearmed;
    }

    private static boolean hasPassed(Context context, String feedUrl, Date pubDate) {
        int days = FeedRetentionPreferences.getDays(context, feedUrl);
        if (days == FeedRetentionPreferences.UNLIMITED || pubDate == null) {
            return false;
        }
        return pubDate.getTime() < System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days);
    }
}
