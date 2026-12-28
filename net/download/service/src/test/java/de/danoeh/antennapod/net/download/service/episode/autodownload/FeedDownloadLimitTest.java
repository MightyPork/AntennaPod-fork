package de.danoeh.antennapod.net.download.service.episode.autodownload;

import android.content.Context;

import androidx.preference.PreferenceManager;
import androidx.test.platform.app.InstrumentationRegistry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedMedia;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.storage.database.PodDBAdapter;
import de.danoeh.antennapod.storage.preferences.FeedRetentionPreferences;
import de.danoeh.antennapod.storage.preferences.UserPreferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
public class FeedDownloadLimitTest {
    private Context context;
    private Feed feed;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        PodDBAdapter.init(context);
        PodDBAdapter.deleteDatabase();
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.close();
        UserPreferences.init(context);

        feed = new Feed("url", null, "title");
        feed.setItems(new ArrayList<>());
    }

    @After
    public void tearDown() {
        DBWriter.tearDownTests();
        PodDBAdapter.tearDownTests();
    }

    @Test
    public void testKeepsNewestCandidatesUpToLimit() {
        addItem(5, true);
        addItem(4, true);
        final FeedItem newest = addItem(1, false);
        final FeedItem middle = addItem(2, false);
        final FeedItem oldest = addItem(3, false);
        saveFeed();
        setLimit(3);
        List<FeedItem> candidates = loadFromDb(newest, middle, oldest);

        FeedDownloadLimit.removeCandidatesOverLimit(context, candidates);

        assertEquals(Collections.singletonList(newest.getId()), idsOf(candidates));
    }

    @Test
    public void testKeepsAllCandidatesWithoutLimit() {
        addItem(5, true);
        final FeedItem newest = addItem(1, false);
        final FeedItem oldest = addItem(2, false);
        saveFeed();
        List<FeedItem> candidates = loadFromDb(newest, oldest);

        FeedDownloadLimit.removeCandidatesOverLimit(context, candidates);

        assertEquals(Arrays.asList(newest.getId(), oldest.getId()), idsOf(candidates));
    }

    @Test
    public void testKeepsQueuedCandidateOverLimit() {
        addItem(5, true);
        final FeedItem queued = addItem(1, false);
        final FeedItem fromInbox = addItem(2, false);
        saveFeed();
        setLimit(1);
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setQueue(Collections.singletonList(queued));
        adapter.close();
        List<FeedItem> candidates = loadFromDb(queued, fromInbox);

        FeedDownloadLimit.removeCandidatesOverLimit(context, candidates);

        assertEquals(Collections.singletonList(queued.getId()), idsOf(candidates));
    }

    private FeedItem addItem(int ageDays, boolean downloaded) {
        int index = feed.getItems().size();
        Date pubDate = new Date(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(ageDays));
        FeedItem item = new FeedItem(0, "title " + index, "id" + index, "link", pubDate, FeedItem.NEW, feed);
        item.setMedia(new FeedMedia(0, item, 1, 0, 1L, "m", downloaded ? "file" + index : null,
                "url" + index, downloaded ? System.currentTimeMillis() : 0, null, 0, 0));
        feed.getItems().add(item);
        return item;
    }

    private void saveFeed() {
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setCompleteFeed(feed);
        adapter.close();
    }

    private void setLimit(int limit) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(FeedRetentionPreferences.PREF_FEED_DOWNLOAD_LIMIT, "" + limit).commit();
    }

    private List<FeedItem> loadFromDb(FeedItem... items) {
        List<FeedItem> loaded = new ArrayList<>();
        for (FeedItem item : items) {
            loaded.add(DBReader.getFeedItem(item.getId()));
        }
        return loaded;
    }

    private List<Long> idsOf(List<FeedItem> items) {
        List<Long> ids = new ArrayList<>();
        for (FeedItem item : items) {
            ids.add(item.getId());
        }
        return ids;
    }
}
