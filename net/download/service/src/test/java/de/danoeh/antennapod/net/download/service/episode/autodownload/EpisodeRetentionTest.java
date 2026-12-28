package de.danoeh.antennapod.net.download.service.episode.autodownload;

import android.content.Context;

import androidx.preference.PreferenceManager;
import androidx.test.platform.app.InstrumentationRegistry;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedMedia;
import de.danoeh.antennapod.net.download.serviceinterface.AutoDownloadManager;
import de.danoeh.antennapod.net.download.serviceinterface.DownloadServiceInterface;
import de.danoeh.antennapod.net.download.serviceinterface.DownloadServiceInterfaceStub;
import de.danoeh.antennapod.net.download.serviceinterface.FeedUpdateManager;
import de.danoeh.antennapod.net.sync.serviceinterface.SynchronizationQueue;
import de.danoeh.antennapod.net.sync.serviceinterface.SynchronizationQueueStub;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.storage.database.PodDBAdapter;
import de.danoeh.antennapod.storage.preferences.FeedRetentionPreferences;
import de.danoeh.antennapod.storage.preferences.PlaybackPreferences;
import de.danoeh.antennapod.storage.preferences.SynchronizationSettings;
import de.danoeh.antennapod.storage.preferences.UserPreferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

@RunWith(RobolectricTestRunner.class)
public class EpisodeRetentionTest {
    private static final int RETENTION_DAYS = 5;
    private static final int EXPIRED_AGE_DAYS = 6;
    private static final int RECENT_AGE_DAYS = 1;

    private Context context;
    private File destFolder;
    private Feed feed;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        destFolder = new File(context.getCacheDir(), "EpisodeRetentionTest");
        assertTrue(destFolder.mkdir());

        PodDBAdapter.init(context);
        PodDBAdapter.deleteDatabase();
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.close();

        UserPreferences.init(context);
        PlaybackPreferences.init(context);
        SynchronizationSettings.init(context);
        AutoDownloadManager.setInstance(new AutoDownloadManagerImpl());
        SynchronizationQueue.setInstance(new SynchronizationQueueStub());
        DownloadServiceInterface.setImpl(new DownloadServiceInterfaceStub());

        feed = new Feed("url", null, "title");
        feed.setItems(new ArrayList<>());
    }

    @After
    public void tearDown() {
        DBWriter.tearDownTests();
        PodDBAdapter.tearDownTests();
    }

    @Test
    public void testDeletesExpiredAutoDownload() throws IOException {
        FeedItem item = addDownloadedItem(EXPIRED_AGE_DAYS);
        saveFeedWithRetention();
        FeedRetentionPreferences.noteAutoDownloaded(context, item.getMedia().getDownloadUrl());

        EpisodeRetention.deleteExpired(context);

        assertFalse(mediaFile(item).exists());
        assertTrue(FeedRetentionPreferences.getAutoDownloaded(context).isEmpty());
    }

    @Test
    public void testKeepsExpiredManualDownload() throws IOException {
        FeedItem autoDownloaded = addDownloadedItem(EXPIRED_AGE_DAYS);
        FeedItem manual = addDownloadedItem(EXPIRED_AGE_DAYS);
        saveFeedWithRetention();
        FeedRetentionPreferences.noteAutoDownloaded(context, autoDownloaded.getMedia().getDownloadUrl());

        EpisodeRetention.deleteExpired(context);

        assertFalse(mediaFile(autoDownloaded).exists());
        assertTrue(mediaFile(manual).exists());
    }

    @Test
    public void testKeepsRecentAutoDownload() throws IOException {
        FeedItem item = addDownloadedItem(RECENT_AGE_DAYS);
        saveFeedWithRetention();
        FeedRetentionPreferences.noteAutoDownloaded(context, item.getMedia().getDownloadUrl());

        EpisodeRetention.deleteExpired(context);

        assertTrue(mediaFile(item).exists());
        assertEquals(1, FeedRetentionPreferences.getAutoDownloaded(context).size());
    }

    @Test
    public void testKeepsExpiredFavorite() throws IOException {
        FeedItem item = addDownloadedItem(EXPIRED_AGE_DAYS);
        saveFeedWithRetention();
        FeedRetentionPreferences.noteAutoDownloaded(context, item.getMedia().getDownloadUrl());
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setFavorites(Collections.singletonList(item));
        adapter.close();

        EpisodeRetention.deleteExpired(context);

        assertTrue(mediaFile(item).exists());
    }

    @Test
    public void testKeepsEverythingWithUnlimitedRetention() throws IOException {
        FeedItem item = addDownloadedItem(EXPIRED_AGE_DAYS);
        saveFeed();
        FeedRetentionPreferences.noteAutoDownloaded(context, item.getMedia().getDownloadUrl());

        EpisodeRetention.deleteExpired(context);

        assertTrue(mediaFile(item).exists());
    }

    @Test
    public void testFeedWithoutOwnValueUsesGlobalRetention() throws IOException {
        FeedItem item = addDownloadedItem(EXPIRED_AGE_DAYS);
        saveFeed();
        setGlobalRetention();
        FeedRetentionPreferences.noteAutoDownloaded(context, item.getMedia().getDownloadUrl());

        EpisodeRetention.deleteExpired(context);

        assertFalse(mediaFile(item).exists());
    }

    @Test
    public void testUnlimitedFeedOverridesGlobalRetention() throws IOException {
        FeedItem item = addDownloadedItem(EXPIRED_AGE_DAYS);
        saveFeed();
        setGlobalRetention();
        FeedRetentionPreferences.setFeedDays(context, feed.getDownloadUrl(), FeedRetentionPreferences.UNLIMITED);
        FeedRetentionPreferences.noteAutoDownloaded(context, item.getMedia().getDownloadUrl());

        EpisodeRetention.deleteExpired(context);

        assertTrue(mediaFile(item).exists());
    }

    @Test
    public void testDeletedEpisodeLeavesQueue() throws IOException {
        FeedItem item = addDownloadedItem(EXPIRED_AGE_DAYS);
        saveFeedWithRetention();
        FeedRetentionPreferences.noteAutoDownloaded(context, item.getMedia().getDownloadUrl());
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setQueue(Collections.singletonList(item));
        adapter.close();

        EpisodeRetention.deleteExpired(context);

        assertFalse(mediaFile(item).exists());
        assertEquals(0, DBReader.getQueueIDList().size());
    }

    @Test
    public void testTooOldToAutoDownload() throws IOException {
        FeedItem expired = addDownloadedItem(EXPIRED_AGE_DAYS);
        FeedItem recent = addDownloadedItem(RECENT_AGE_DAYS);
        FeedItem expiredInQueue = addDownloadedItem(EXPIRED_AGE_DAYS);
        saveFeedWithRetention();
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setQueue(Collections.singletonList(expiredInQueue));
        adapter.close();

        assertTrue(EpisodeRetention.isTooOldToAutoDownload(context, DBReader.getFeedItem(expired.getId())));
        assertFalse(EpisodeRetention.isTooOldToAutoDownload(context, DBReader.getFeedItem(recent.getId())));
        assertFalse(EpisodeRetention.isTooOldToAutoDownload(context,
                DBReader.getFeedItem(expiredInQueue.getId())));
    }

    @Test
    public void testNotesOnlyEpisodesOutsideQueue() throws IOException {
        FeedItem fromInbox = addDownloadedItem(RECENT_AGE_DAYS);
        FeedItem fromQueue = addDownloadedItem(RECENT_AGE_DAYS);
        saveFeed();
        fromQueue.addTag(FeedItem.TAG_QUEUE);

        EpisodeRetention.noteAutoDownload(context, fromInbox);
        EpisodeRetention.noteAutoDownload(context, fromQueue);

        assertEquals(Collections.singleton(fromInbox.getMedia().getDownloadUrl()),
                FeedRetentionPreferences.getAutoDownloaded(context).keySet());
    }

    @Test
    public void testResetRearmsUnplayedEpisodesInsideRetention() throws IOException {
        FeedItem recent = addDownloadedItem(RECENT_AGE_DAYS);
        recent.disableAutoDownload();
        FeedItem expired = addDownloadedItem(EXPIRED_AGE_DAYS);
        FeedItem played = addDownloadedItem(RECENT_AGE_DAYS);
        played.setPlayed(true);
        saveFeedWithRetention();
        enableGlobalAutoDownload();
        FeedRetentionPreferences.noteAutoDownloaded(context, recent.getMedia().getDownloadUrl());
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setQueue(Collections.singletonList(recent));
        adapter.close();

        EpisodeRetention.resetAutomaticDownloads(context);

        assertFalse(mediaFile(recent).exists());
        assertFalse(mediaFile(expired).exists());
        assertFalse(mediaFile(played).exists());
        assertEquals(0, DBReader.getQueueIDList().size());
        assertTrue(FeedRetentionPreferences.getAutoDownloaded(context).isEmpty());
        FeedItem rearmed = DBReader.getFeedItem(recent.getId());
        assertTrue(rearmed.isNew());
        assertTrue(rearmed.isAutoDownloadEnabled());
        assertFalse(DBReader.getFeedItem(expired.getId()).isNew());
        assertTrue(DBReader.getFeedItem(played.getId()).isPlayed());
    }

    @Test
    public void testResetGivesNothingBackToUnlimitedPodcasts() throws IOException {
        FeedItem recent = addDownloadedItem(RECENT_AGE_DAYS);
        saveFeed();
        enableGlobalAutoDownload();

        EpisodeRetention.resetAutomaticDownloads(context);

        assertFalse(mediaFile(recent).exists());
        assertFalse(DBReader.getFeedItem(recent.getId()).isNew());
    }

    @Test
    public void testResetRearmsOnlyNewestEpisodesUpToFeedDownloadLimit() throws IOException {
        FeedItem newest = addDownloadedItem(1);
        FeedItem middle = addDownloadedItem(2);
        FeedItem oldest = addDownloadedItem(3);
        saveFeedWithRetention();
        enableGlobalAutoDownload();
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(FeedRetentionPreferences.PREF_FEED_DOWNLOAD_LIMIT, "2").commit();

        EpisodeRetention.resetAutomaticDownloads(context);

        assertTrue(DBReader.getFeedItem(newest.getId()).isNew());
        assertTrue(DBReader.getFeedItem(middle.getId()).isNew());
        assertFalse(DBReader.getFeedItem(oldest.getId()).isNew());
    }

    @Test
    public void testSubscribingRearmsEpisodesInsideRetention() throws Exception {
        FeedUpdateManager.setInstance(mock(FeedUpdateManager.class));
        FeedItem recent = addUndownloadedItem(RECENT_AGE_DAYS);
        recent.disableAutoDownload();
        FeedItem expired = addUndownloadedItem(EXPIRED_AGE_DAYS);
        feed.setState(Feed.STATE_NOT_SUBSCRIBED);
        saveFeedWithRetention();
        enableGlobalAutoDownload();

        DBWriter.setFeedState(context, DBReader.getFeed(feed.getId(), false, 0, 0), Feed.STATE_SUBSCRIBED).get();

        FeedItem rearmed = DBReader.getFeedItem(recent.getId());
        assertTrue(rearmed.isNew());
        assertTrue(rearmed.isAutoDownloadEnabled());
        assertFalse(DBReader.getFeedItem(expired.getId()).isNew());
    }

    private FeedItem addUndownloadedItem(int ageDays) {
        int index = feed.getItems().size();
        Date pubDate = new Date(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(ageDays));
        FeedItem item = new FeedItem(0, "title " + index, "id" + index, "link", pubDate, FeedItem.UNPLAYED, feed);
        item.setMedia(new FeedMedia(0, item, 1, 0, 1L, "m", null, "url" + index, 0, null, 0, 0));
        feed.getItems().add(item);
        return item;
    }

    private void enableGlobalAutoDownload() {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putBoolean(UserPreferences.PREF_AUTODL_GLOBAL, true).commit();
    }

    private FeedItem addDownloadedItem(int ageDays) throws IOException {
        int index = feed.getItems().size();
        Date pubDate = new Date(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(ageDays));
        FeedItem item = new FeedItem(0, "title " + index, "id" + index, "link", pubDate, FeedItem.UNPLAYED, feed);
        File file = new File(destFolder, "file " + index);
        assertTrue(file.createNewFile());
        item.setMedia(new FeedMedia(0, item, 1, 0, 1L, "m",
                file.getAbsolutePath(), "url" + index, System.currentTimeMillis(), null, 0, 0));
        feed.getItems().add(item);
        return item;
    }

    private void saveFeed() {
        PodDBAdapter adapter = PodDBAdapter.getInstance();
        adapter.open();
        adapter.setCompleteFeed(feed);
        adapter.close();
    }

    private void saveFeedWithRetention() {
        saveFeed();
        FeedRetentionPreferences.setFeedDays(context, feed.getDownloadUrl(), RETENTION_DAYS);
    }

    private void setGlobalRetention() {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(FeedRetentionPreferences.PREF_GLOBAL_DAYS, "" + RETENTION_DAYS).commit();
    }

    private File mediaFile(FeedItem item) {
        return new File(destFolder, "file " + feed.getItems().indexOf(item));
    }
}
