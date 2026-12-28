package de.danoeh.antennapod.net.download.service.episode.autodownload;

import android.content.Context;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.preferences.FeedRetentionPreferences;

public class FeedDownloadLimit {

    public static void removeCandidatesOverLimit(Context context, List<FeedItem> candidates) {
        int limit = FeedRetentionPreferences.getFeedDownloadLimit(context);
        if (limit == FeedRetentionPreferences.NO_FEED_DOWNLOAD_LIMIT) {
            return;
        }
        Map<Long, Integer> episodesByFeedId = new HashMap<>();
        Iterator<FeedItem> it = candidates.iterator();
        while (it.hasNext()) {
            FeedItem item = it.next();
            if (item.isTagged(FeedItem.TAG_QUEUE)) {
                continue;
            }
            Integer episodes = episodesByFeedId.get(item.getFeedId());
            if (episodes == null) {
                episodes = DBReader.getFeedEpisodeCount(item.getFeedId(),
                        new FeedItemFilter(FeedItemFilter.DOWNLOADED));
            }
            if (episodes >= limit) {
                it.remove();
            } else {
                episodesByFeedId.put(item.getFeedId(), episodes + 1);
            }
        }
    }
}
