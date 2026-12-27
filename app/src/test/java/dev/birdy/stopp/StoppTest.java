package dev.birdy.stopp;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class StoppTest {
    private static final String SERVICE = "birdy.stop/dev.birdy.stopp.FeedService";
    private static final String BIRDY = "birdy.minimal/dev.birdy.minimal.FeedService";
    private Context app;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        for (String file : new String[] {Feeds.PREFS, "feeds_used"}) {
            app.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().commit();
        }
        services(null);
    }

    private void services(String enabled) {
        Settings.Secure.putString(app.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, enabled);
    }

    private static MainActivity open() {
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    private static String text(MainActivity a, int id) {
        return ((TextView) a.findViewById(id)).getText().toString();
    }

    private static int visibility(MainActivity a, int id) {
        return a.findViewById(id).getVisibility();
    }

    // A screen 2400 px high with the given views (full view id → bounds).
    private static Feeds.Screen screen(Object... idsAndRects) {
        Map<String, List<Rect>> views = new HashMap<>();
        for (int i = 0; i < idsAndRects.length; i += 2) {
            views.computeIfAbsent((String) idsAndRects[i], k -> new ArrayList<>()).add((Rect) idsAndRects[i + 1]);
        }
        return new Feeds.Screen() {
            @Override public int height() { return 2400; }
            @Override public List<Rect> visible(String id) { return views.getOrDefault(id, new ArrayList<>()); }
        };
    }

    @Test
    public void fullScreenPlayerCountsAPreviewDoesNot() {
        Rect full = new Rect(0, 0, 1080, 2300), shelf = new Rect(0, 900, 1080, 1500);
        assertTrue(Feeds.showing(screen("com.google.android.youtube:id/reel_recycler", full), Feeds.Feed.SHORTS));
        assertFalse("the Shorts shelf on YouTube's home stays",
                Feeds.showing(screen("com.google.android.youtube:id/reel_recycler", shelf), Feeds.Feed.SHORTS));
        assertTrue(Feeds.showing(screen("com.instagram.android:id/clips_viewer_view_pager", full), Feeds.Feed.REELS));
        assertFalse("ids of the other app do not count",
                Feeds.showing(screen("com.google.android.youtube:id/reel_recycler", full), Feeds.Feed.REELS));
        assertFalse(Feeds.showing(screen(), Feeds.Feed.SHORTS));
    }

    @Test
    public void pictureInPictureIsDraggedFromItsMiddleToTheCloseTarget() {
        assertArrayEquals(new int[] {800, 1750, 540, 2100},
                Feeds.dismissDrag(new Rect(600, 1600, 1000, 1900), 1080, 2400, 3f));
    }

    @Test
    public void actsOnceThenWaitsForTheStepToSettle() {
        Feeds.Guard g = new Feeds.Guard();
        assertTrue("acts right away, even just after boot", g.settled(0));
        assertFalse("waits for the last step to take effect", g.settled(300));
        assertTrue(g.settled(700));
    }

    @Test
    public void anAllowanceLetsTheFeedPlayUntilTheDaysTimeIsSpent() {
        assertTrue("blocked right away without any setup", Feeds.usedUp(app, Feeds.Feed.SHORTS));
        Feeds.setAllowedMinutes(app, Feeds.Feed.SHORTS, 15);
        Feeds.addUsed(app, Feeds.Feed.SHORTS, 14 * Feeds.MINUTE);
        assertFalse(Feeds.usedUp(app, Feeds.Feed.SHORTS));
        Feeds.addUsed(app, Feeds.Feed.SHORTS, Feeds.MINUTE);
        assertTrue(Feeds.usedUp(app, Feeds.Feed.SHORTS));
        assertEquals("Reels count on their own", 0, Feeds.usedTodayMs(app, Feeds.Feed.REELS));
        Feeds.setBlocked(app, Feeds.Feed.SHORTS, false);
        assertFalse("switched off, nothing is blocked", Feeds.usedUp(app, Feeds.Feed.SHORTS));
    }

    @Test
    public void yesterdaysTimeDoesNotCount() {
        app.getSharedPreferences("feeds_used", Context.MODE_PRIVATE).edit()
                .putLong("blockReelsDay", LocalDate.now().minusDays(1).toEpochDay())
                .putLong("blockReelsMs", 180 * Feeds.MINUTE).commit();
        assertEquals(0, Feeds.usedTodayMs(app, Feeds.Feed.REELS));
        Feeds.addUsed(app, Feeds.Feed.REELS, 1_000);
        assertEquals(1_000, Feeds.usedTodayMs(app, Feeds.Feed.REELS));
    }

    private static View tile(MainActivity a, Feeds.Feed feed) {
        return a.findViewById(feed == Feeds.Feed.REELS ? R.id.reels : R.id.shorts);
    }

    private static boolean chosen(MainActivity a, Feeds.Feed feed, int id) {
        return ((RadioButton) tile(a, feed).findViewById(id)).isChecked();
    }

    private static String left(MainActivity a, Feeds.Feed feed) {
        return ((TextView) tile(a, feed).findViewById(R.id.feed_left)).getText().toString();
    }

    @Test
    public void aFreshInstallOnlyNeedsTheServiceAndExplainsItFirst() {
        MainActivity a = open();
        assertEquals(View.VISIBLE, visibility(a, R.id.setup));
        assertEquals(View.GONE, visibility(a, R.id.running));
        for (Feeds.Feed f : Feeds.Feed.values()) assertTrue("closed from the start", chosen(a, f, R.id.choice_0));

        a.findViewById(R.id.action).performClick();
        assertNull("nothing opens before the user agrees", shadowOf(a).getNextStartedActivity());
        Dialog d = ShadowDialog.getLatestDialog();
        assertEquals("Birdy Stop uses an accessibility service", ((TextView) d.findViewById(R.id.sheet_title)).getText().toString());
        d.findViewById(R.id.sheet_quiet).performClick();
        assertFalse(d.isShowing());
        assertNull("declined: nothing opens", shadowOf(a).getNextStartedActivity());

        a.findViewById(R.id.action).performClick();
        ShadowDialog.getLatestDialog().findViewById(R.id.sheet_main).performClick();
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, shadowOf(a).getNextStartedActivity().getAction());
    }

    @Test
    public void withTheServiceOnTheFigureTakesThePlaceOfTheSetup() {
        services("com.other/.Service:" + SERVICE);
        MainActivity a = open();
        assertEquals(View.GONE, visibility(a, R.id.setup));
        assertEquals("No", text(a, R.id.figure));
        assertEquals("Reels or Shorts", text(a, R.id.unit));
        assertEquals(View.GONE, visibility(a, R.id.birdy_too));
    }

    @Test
    public void theFigureIsTheTimeThatRunsOutFirst() {
        services(SERVICE);
        Feeds.setAllowedMinutes(app, Feeds.Feed.SHORTS, 30);
        Feeds.setAllowedMinutes(app, Feeds.Feed.REELS, 15);
        Feeds.addUsed(app, Feeds.Feed.REELS, 4 * Feeds.MINUTE);
        MainActivity a = open();
        assertEquals("11", text(a, R.id.figure));
        assertEquals("minutes of Reels left", text(a, R.id.unit));
        assertEquals("11 left", left(a, Feeds.Feed.REELS));
        assertEquals("30 left", left(a, Feeds.Feed.SHORTS));
        Feeds.addUsed(app, Feeds.Feed.REELS, 10 * Feeds.MINUTE + 1);
        a = open();
        assertEquals("a started minute still counts", "1", text(a, R.id.figure));
        assertEquals("minute of Reels left", text(a, R.id.unit));
        Feeds.addUsed(app, Feeds.Feed.REELS, Feeds.MINUTE);
        a = open();
        assertEquals("0", text(a, R.id.figure));
        assertEquals("used up", left(a, Feeds.Feed.REELS));
    }

    @Test
    @Config(qualifiers = "de")
    public void aGermanPhoneGetsGerman() {
        services(SERVICE);
        MainActivity a = open();
        assertEquals("Zu", text(a, R.id.figure));
        tile(a, Feeds.Feed.REELS).findViewById(R.id.choice_15).performClick();
        assertEquals("Minuten Reels übrig", text(a, R.id.unit));
        assertEquals("noch 15", left(a, Feeds.Feed.REELS));
    }

    @Test
    public void tappingAChoiceSetsItAndTheFigureFollows() {
        services(SERVICE);
        MainActivity a = open();
        tile(a, Feeds.Feed.SHORTS).findViewById(R.id.choice_30).performClick();
        assertEquals(30, Feeds.allowedMinutes(a, Feeds.Feed.SHORTS));
        assertEquals("30", text(a, R.id.figure));
        assertEquals("minutes of Shorts left", text(a, R.id.unit));
        assertEquals("Reels keep theirs", 0, Feeds.allowedMinutes(a, Feeds.Feed.REELS));
        tile(a, Feeds.Feed.SHORTS).findViewById(R.id.choice_0).performClick();
        assertEquals("No", text(a, R.id.figure));
        assertEquals("Shorts at all", text(a, R.id.unit));
    }

    @Test
    public void theLastChoiceTakesAnyTimeOrNoBlock() {
        services(SERVICE);
        MainActivity a = open();
        View own = tile(a, Feeds.Feed.REELS).findViewById(R.id.choice_own);
        own.performClick();
        assertTrue("nothing changes until it is saved", chosen(a, Feeds.Feed.REELS, R.id.choice_0));
        Dialog ask = ShadowDialog.getLatestDialog();
        EditText minutes = ask.findViewById(R.id.own_minutes);
        minutes.setText("42");
        ask.findViewById(R.id.minutes_less).performClick();
        assertEquals("steps to the next five", "40", minutes.getText().toString());
        ask.findViewById(R.id.minutes_more).performClick();
        assertEquals("45", minutes.getText().toString());
        ask.findViewById(R.id.sheet_main).performClick();
        assertEquals(45, Feeds.allowedMinutes(a, Feeds.Feed.REELS));
        assertTrue(chosen(a, Feeds.Feed.REELS, R.id.choice_own));
        assertEquals("45", ((TextView) own).getText().toString());

        own.performClick();
        ShadowDialog.getLatestDialog().findViewById(R.id.sheet_link).performClick();
        assertFalse(Feeds.blocked(a, Feeds.Feed.REELS));
        assertEquals("Free", text(a, R.id.figure));
        assertEquals("not blocked", left(a, Feeds.Feed.REELS));
        tile(a, Feeds.Feed.REELS).findViewById(R.id.choice_15).performClick();
        assertTrue("a time blocks again", Feeds.blocked(a, Feeds.Feed.REELS));
    }

    @Test
    public void saysWhenBirdyBlocksToo() {
        services(BIRDY + ":" + SERVICE);
        assertEquals(View.VISIBLE, visibility(open(), R.id.birdy_too));
        services(BIRDY);
        assertEquals("Birdy's service is not ours", View.VISIBLE, visibility(open(), R.id.setup));
    }

    @Test
    public void theGreyedOutSwitchIsExplainedOnlyOutsideThePlayStore() {
        assertEquals(View.VISIBLE, visibility(open(), R.id.restricted));
        app.getPackageManager().setInstallerPackageName(app.getPackageName(), "com.android.vending");
        assertEquals(View.GONE, visibility(open(), R.id.restricted));
    }

    @Test
    public void theBlockScreenSaysWhyAndLeadsHome() {
        Intent reels = new Intent().putExtra(BlockActivity.FEED, "REELS");
        BlockActivity b = Robolectric.buildActivity(BlockActivity.class, reels).setup().get();
        assertEquals("Reels stay shut.", ((TextView) b.findViewById(R.id.block_title)).getText().toString());
        Feeds.setAllowedMinutes(app, Feeds.Feed.REELS, 15);
        b = Robolectric.buildActivity(BlockActivity.class, reels).setup().get();
        assertEquals("Enough Reels for today.", ((TextView) b.findViewById(R.id.block_title)).getText().toString());
        assertEquals("Your 15 minutes are up. You get more tomorrow.",
                ((TextView) b.findViewById(R.id.block_text)).getText().toString());
        b.findViewById(R.id.block_ok).performClick();
        assertTrue(shadowOf(b).getNextStartedActivity().hasCategory(Intent.CATEGORY_HOME));
        assertTrue(b.isFinishing());
    }

    @Test
    public void theBarDrainsFromLeftToRight() {
        assertEquals(0, TimeBar.edge(1000, 60_000, 60_000));
        assertEquals(250, TimeBar.edge(1000, 45_000, 60_000));
        assertEquals(1000, TimeBar.edge(1000, -5, 60_000));
    }

    @Test
    public void theBarStaysWhileTheTimeRunsAndIsReplacedWhenItChanges() {
        FeedService service = Robolectric.setupService(FeedService.class);
        service.bar.show(100_000, 60_000);
        TimeBar first = service.bar.view;
        assertNotNull(first);
        service.bar.show(101_000, 60_000);
        assertSame("a second more or less is the same bar", first, service.bar.view);
        service.bar.show(200_000, 120_000);
        assertEquals("more time picked in the settings", 120_000, service.bar.view.allowed);
        service.bar.hide();
        assertNull(service.bar.view);
    }

    // The store listing and the privacy policy promise it.
    @Test
    public void theAppHasNoPermissions() throws Exception {
        PackageInfo info = app.getPackageManager().getPackageInfo(app.getPackageName(), PackageManager.GET_PERMISSIONS);
        assertTrue(info.requestedPermissions == null || info.requestedPermissions.length == 0);
    }
}
