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
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.TextView;

import java.time.Duration;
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
        Feeds.setRule(app, Feeds.Feed.SHORTS, 15);
        Feeds.addUsed(app, Feeds.Feed.SHORTS, 14 * Feeds.MINUTE);
        assertFalse(Feeds.usedUp(app, Feeds.Feed.SHORTS));
        Feeds.addUsed(app, Feeds.Feed.SHORTS, Feeds.MINUTE);
        assertTrue(Feeds.usedUp(app, Feeds.Feed.SHORTS));
        assertEquals("Reels count on their own", 0, Feeds.usedTodayMs(app, Feeds.Feed.REELS));
        Feeds.setRule(app, Feeds.Feed.SHORTS, Feeds.FREE);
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
        Feeds.setRule(app, Feeds.Feed.SHORTS, 30);
        Feeds.setRule(app, Feeds.Feed.REELS, 15);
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

    // The service has been running for a while, so the limits are no longer brand new.
    private void settle() {
        services(SERVICE);
        SharedPreferences p = app.getSharedPreferences(Feeds.PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor e = p.edit().putBoolean("noteAsked", true)
                .putLong("startedAt", System.currentTimeMillis() - 2 * Feeds.TRYING);
        for (Feeds.Feed f : Feeds.Feed.values()) e.putLong(f.pref + "SetAt", System.currentTimeMillis() - 2 * Feeds.TRYING);
        e.commit();
    }

    // As if the days stored for a feed were set yesterday.
    private void nextDay(Feeds.Feed f) {
        SharedPreferences p = app.getSharedPreferences(Feeds.PREFS, Context.MODE_PRIVATE);
        for (String key : new String[] {"NextDay", "OnlyDay"}) {
            if (p.contains(f.pref + key)) p.edit().putLong(f.pref + key, p.getLong(f.pref + key, 0) - 1).commit();
        }
    }

    private static int tomorrowLine(MainActivity a, Feeds.Feed feed) {
        return tile(a, feed).findViewById(R.id.feed_tomorrow).getVisibility();
    }

    private static String tomorrowText(MainActivity a, Feeds.Feed feed) {
        return ((TextView) tile(a, feed).findViewById(R.id.feed_tomorrow)).getText().toString();
    }

    @Test
    public void lessAppliesAtOnceMoreFromTomorrow() {
        Feeds.Feed reels = Feeds.Feed.REELS;
        Feeds.setRule(app, reels, 15);
        settle();
        MainActivity a = open();
        tile(a, reels).findViewById(R.id.choice_30).performClick();
        assertEquals("nothing changes before the answer", 15, Feeds.rule(a, reels));
        assertTrue(chosen(a, reels, R.id.choice_15));
        Dialog ask = ShadowDialog.getLatestDialog();
        assertEquals("Raise Reels to 30 minutes?", ((TextView) ask.findViewById(R.id.sheet_title)).getText().toString());
        assertEquals("Keep 15", ((TextView) ask.findViewById(R.id.sheet_main)).getText().toString());
        ask.findViewById(R.id.sheet_quiet).performClick();
        assertEquals(15, Feeds.rule(a, reels));
        assertEquals("Tomorrow: 30 minutes", tomorrowText(a, reels));

        tile(a, reels).findViewById(R.id.choice_15).performClick();
        assertEquals("the chosen one again: stays tomorrow too", View.GONE, tomorrowLine(a, reels));
        Feeds.setRuleFromTomorrow(app, reels, 30);
        nextDay(reels);
        assertEquals(30, Feeds.rule(app, reels));
        assertEquals(View.GONE, tomorrowLine(open(), reels));

        a = open();
        tile(a, reels).findViewById(R.id.choice_0).performClick();
        assertEquals("less applies at once", 0, Feeds.rule(a, reels));
    }

    @Test
    public void moreJustForTodayTakesAShortWaitAndEndsByItself() {
        Feeds.Feed shorts = Feeds.Feed.SHORTS;
        settle(); // closed
        MainActivity a = open();
        tile(a, shorts).findViewById(R.id.choice_60).performClick();
        Dialog ask = ShadowDialog.getLatestDialog();
        TextView today = ask.findViewById(R.id.sheet_link);
        assertFalse(today.isEnabled());
        assertEquals("Just today, in 10 s", today.getText().toString());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(MainActivity.WAIT_SECONDS + 1));
        assertTrue(today.isEnabled());
        assertEquals("Just today", today.getText().toString());
        today.performClick();
        assertEquals(60, Feeds.rule(a, shorts));
        assertEquals("Shut again tomorrow", tomorrowText(a, shorts));

        tile(a, shorts).findViewById(R.id.choice_60).performClick();
        assertEquals("tapping it again does not make it the rule", 0, Feeds.tomorrow(a, shorts));
        tile(a, shorts).findViewById(R.id.choice_30).performClick();
        assertEquals(30, Feeds.rule(a, shorts));
        assertEquals("less of an exception is still one", 0, Feeds.tomorrow(a, shorts));
        nextDay(shorts);
        assertEquals(0, Feeds.rule(app, shorts));
    }

    @Test
    public void unblockingIsAskedAboutToo() {
        settle();
        MainActivity a = open();
        tile(a, Feeds.Feed.REELS).findViewById(R.id.choice_own).performClick();
        ShadowDialog.getLatestDialog().findViewById(R.id.sheet_link).performClick();
        Dialog ask = ShadowDialog.getLatestDialog();
        assertEquals("Stop blocking Reels?", ((TextView) ask.findViewById(R.id.sheet_title)).getText().toString());
        ask.findViewById(R.id.sheet_main).performClick();
        assertTrue(Feeds.blocked(a, Feeds.Feed.REELS));
        Feeds.setRuleFromTomorrow(app, Feeds.Feed.REELS, Feeds.FREE);
        assertTrue(Feeds.blocked(app, Feeds.Feed.REELS));
        assertEquals("Not blocked from tomorrow", tomorrowText(open(), Feeds.Feed.REELS));
        nextDay(Feeds.Feed.REELS);
        assertFalse(Feeds.blocked(app, Feeds.Feed.REELS));
    }

    @Test
    public void theOwnWordsAreAskedForOnceAndShownWhenItIsHard() {
        services(SERVICE);
        MainActivity a = open();
        Dialog ask = ShadowDialog.getLatestDialog();
        assertEquals("What do you want the time for?", ((TextView) ask.findViewById(R.id.sheet_title)).getText().toString());
        ((EditText) ask.findViewById(R.id.note_input)).setText(" Asleep\nbefore midnight ");
        ask.findViewById(R.id.sheet_main).performClick();
        assertEquals("Asleep before midnight", Feeds.note(a));
        ShadowDialog.reset();
        settle();
        a = open();
        assertNull("asked once", ShadowDialog.getLatestDialog());

        tile(a, Feeds.Feed.REELS).findViewById(R.id.choice_15).performClick();
        assertEquals("Asleep before midnight",
                ((TextView) ShadowDialog.getLatestDialog().findViewById(R.id.note)).getText().toString());
        Intent reels = new Intent().putExtra(BlockActivity.FEED, "REELS");
        BlockActivity b = Robolectric.buildActivity(BlockActivity.class, reels).setup().get();
        assertEquals("Asleep before midnight", ((TextView) b.findViewById(R.id.note)).getText().toString());
        Feeds.setNote(app, "");
        b = Robolectric.buildActivity(BlockActivity.class, reels).setup().get();
        assertEquals(View.GONE, b.findViewById(R.id.note).getVisibility());
        assertEquals(View.GONE, b.findViewById(R.id.note_label).getVisibility());
    }

    @Test
    public void whoeverSwitchedItOffIsWelcomedBack() {
        assertEquals("Switch it on once, then enjoy the quiet.", text(open(), R.id.setup_title));
        settle();
        services(null);
        assertEquals("Off for now.", text(open(), R.id.setup_title));
    }

    @Test
    public void theLastMinuteIsAnnouncedOnceItStarts() {
        assertTrue(Feeds.lastMinuteStarts(Feeds.MINUTE - 500, 15 * Feeds.MINUTE));
        assertFalse(Feeds.lastMinuteStarts(Feeds.MINUTE + 500, 15 * Feeds.MINUTE));
        assertFalse("back with 30 seconds left: that would be wrong", Feeds.lastMinuteStarts(30_000, 15 * Feeds.MINUTE));
        assertFalse("not for a tiny allowance", Feeds.lastMinuteStarts(Feeds.MINUTE - 500, 2 * Feeds.MINUTE));
    }

    // Beta 4 and older stored only a switch and the minutes.
    @Test
    public void olderSettingsStay() {
        app.getSharedPreferences(Feeds.PREFS, Context.MODE_PRIVATE).edit().putBoolean("blockReels", false)
                .putInt("blockShortsMinutes", 45).commit();
        assertEquals(Feeds.FREE, Feeds.rule(app, Feeds.Feed.REELS));
        assertEquals(45, Feeds.rule(app, Feeds.Feed.SHORTS));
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
        Feeds.setRule(app, Feeds.Feed.REELS, 15);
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
