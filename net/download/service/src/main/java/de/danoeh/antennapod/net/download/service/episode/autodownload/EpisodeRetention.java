package de.danoeh.antennapod.net.download.service.episode.autodownload;

import android.content.Context;
import android.util.Log;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.model.feed.SortOrder;
import de.danoeh.antennapod.net.download.serviceinterface.DownloadServiceInterface;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.storage.database.RetentionWindow;
import de.danoeh.antennapod.storage.preferences.FeedRetentionPreferences;
import de.danoeh.antennapod.storage.preferences.PlaybackPreferences;
import de.danoeh.antennapod.storage.preferences.UserPreferences;

public class EpisodeRetention {
    private static final String TAG = "EpisodeRetention";
    private static final long UNFINISHED_DOWNLOAD_GRACE_MILLIS = TimeUnit.DAYS.toMillis(7);
    private static final AtomicBoolean RESET_RUNNING = new AtomicBoolean();

    public static boolean isTooOldToAutoDownload(Context context, FeedItem item) {
        return !item.isTagged(FeedItem.TAG_QUEUE) && RetentionWindow.hasPassed(context, item);
    }

    public static void noteAutoDownload(Context context, FeedItem item) {
        if (!item.isTagged(FeedItem.TAG_QUEUE)) {
            FeedRetentionPreferences.noteAutoDownloaded(context, item.getMedia().getDownloadUrl());
        }
    }

    public static void deleteExpired(Context context) {
        Map<String, Long> notedTimeByMediaUrl = FeedRetentionPreferences.getAutoDownloaded(context);
        if (notedTimeByMediaUrl.isEmpty()) {
            return;
        }
        List<FeedItem> downloadedItems = DBReader.getEpisodes(0, Integer.MAX_VALUE,
                new FeedItemFilter(FeedItemFilter.DOWNLOADED), SortOrder.DATE_NEW_OLD);
        Set<String> downloadedMediaUrls = new HashSet<>();
        for (FeedItem item : downloadedItems) {
            String mediaUrl = item.getMedia().getDownloadUrl();
            downloadedMediaUrls.add(mediaUrl);
            if (!notedTimeByMediaUrl.containsKey(mediaUrl)
                    || !RetentionWindow.hasPassed(context, item)
                    || item.isTagged(FeedItem.TAG_FAVORITE)
                    || item.getMedia().getId() == PlaybackPreferences.getCurrentlyPlayingFeedMediaId()) {
                continue;
            }
            try {
                DBWriter.deleteFeedMediaOfItem(context, item.getMedia()).get();
                if (item.isTagged(FeedItem.TAG_QUEUE) && !UserPreferences.shouldDeleteRemoveFromQueue()) {
                    DBWriter.removeQueueItem(context, false, item).get();
                }
            } catch (InterruptedException | ExecutionException e) {
                Log.e(TAG, Log.getStackTraceString(e));
            }
            FeedRetentionPreferences.forgetAutoDownloaded(context, mediaUrl);
            Log.i(TAG, "Deleted expired episode: " + item.getTitle());
        }
        long graceStart = System.currentTimeMillis() - UNFINISHED_DOWNLOAD_GRACE_MILLIS;
        for (Map.Entry<String, Long> note : notedTimeByMediaUrl.entrySet()) {
            if (!downloadedMediaUrls.contains(note.getKey()) && note.getValue() < graceStart) {
                FeedRetentionPreferences.forgetAutoDownloaded(context, note.getKey());
            }
        }
    }

    public static void resetAutomaticDownloads(Context context) {
        if (!RESET_RUNNING.compareAndSet(false, true)) {
            return;
        }
        try {
            DownloadServiceInterface.get().cancelAll(context);
            FeedRetentionPreferences.forgetAllAutoDownloaded(context);
            DBWriter.clearQueue().get();
            for (FeedItem item : DBReader.getEpisodes(0, Integer.MAX_VALUE,
                    new FeedItemFilter(FeedItemFilter.DOWNLOADED), SortOrder.DATE_NEW_OLD)) {
                if (!item.getFeed().isLocalFeed()) {
                    DBWriter.deleteFeedMediaOfItem(context, item.getMedia()).get();
                }
            }
            for (Feed feed : DBReader.getFeedList()) {
                if (RetentionWindow.isManaged(context, feed)) {
                    DBWriter.setItemList(RetentionWindow.rearmEpisodes(context, feed)).get();
                }
            }
        } catch (InterruptedException | ExecutionException e) {
            Log.e(TAG, Log.getStackTraceString(e));
        } finally {
            RESET_RUNNING.set(false);
        }
    }
}
