package dev.birdy.stopp;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.provider.Settings;
import android.text.TextUtils;

import java.time.LocalDate;
import java.util.List;

// Endless short-video feeds inside apps: YouTube Shorts and Instagram Reels. FeedService looks at the view ids of
// the app in front and, when the full-screen player of a blocked feed shows, leaves it.
// The ids are the apps' own and may change with their updates; then add the new one here, and in Birdy (the launcher),
// which has the same block built in: Feeds.java in birdy-minimal.
final class Feeds {
    static final String PREFS = "stopp";
    static final String YOUTUBE = "com.google.android.youtube", INSTAGRAM = "com.instagram.android";

    enum Feed {
        SHORTS(YOUTUBE, "blockShorts", "Shorts", "YouTube",
                "reel_recycler", "reel_player_page_container", "reel_watch_player"),
        REELS(INSTAGRAM, "blockReels", "Reels", "Instagram",
                "clips_viewer_view_pager", "clips_viewer_container", "clips_video_container");

        final String pkg, pref, label, app;
        final String[] ids;

        Feed(String pkg, String pref, String label, String app, String... ids) {
            this.pkg = pkg;
            this.pref = pref;
            this.label = label;
            this.app = app;
            this.ids = ids;
        }
    }

    // What FeedService sees of the app in front; a fake in tests.
    interface Screen {
        int height();

        List<Rect> visible(String fullViewId); // on-screen bounds of the visible views with that id
    }

    private Feeds() {}

    static Feed forPackage(String pkg) {
        for (Feed f : Feed.values()) if (f.pkg.equals(pkg)) return f;
        return null;
    }

    // A feed's rule is one number: the minutes a day it may play, 0 leaves it right away, FREE does not block it.
    // Three of them can be stored: the usual one, one that replaces it from a later day on, and an exception for one day.
    // Closed from the start: whoever installs this app wants it. Nothing happens before the accessibility service is on.
    static final int FREE = -1;
    static final int MAX_MINUTES = 24 * 60;
    static final long MINUTE = 60_000;
    private static final String USED = "feeds_used"; // own file: written every second while a feed plays

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static long today() { return LocalDate.now().toEpochDay(); }

    // What counts today.
    static int rule(Context context, Feed feed) {
        SharedPreferences p = prefs(context);
        return p.getLong(feed.pref + "OnlyDay", -1) == today() ? p.getInt(feed.pref + "OnlyRule", 0) : usual(context, feed);
    }

    // What counts on a day without an exception.
    static int usual(Context context, Feed feed) {
        SharedPreferences p = prefs(context);
        if (today() >= p.getLong(feed.pref + "NextDay", Long.MAX_VALUE)) return p.getInt(feed.pref + "NextRule", 0);
        return p.getBoolean(feed.pref, true) ? p.getInt(feed.pref + "Minutes", 0) : FREE;
    }

    static int tomorrow(Context context, Feed feed) {
        SharedPreferences p = prefs(context);
        return p.contains(feed.pref + "NextDay") ? p.getInt(feed.pref + "NextRule", 0) : usual(context, feed);
    }

    // From now on, every day. Drops an exception and a change that was still to come.
    static void setRule(Context context, Feed feed, int rule) {
        store(prefs(context).edit(), feed, rule).remove(feed.pref + "OnlyDay").remove(feed.pref + "OnlyRule")
                .putLong(feed.pref + "SetAt", System.currentTimeMillis()).apply();
    }

    static void setRuleFromTomorrow(Context context, Feed feed, int rule) {
        store(prefs(context).edit(), feed, usual(context, feed))
                .putLong(feed.pref + "NextDay", today() + 1).putInt(feed.pref + "NextRule", rule).apply();
    }

    // Drops a change that was still to come.
    static void keepUsual(Context context, Feed feed) {
        store(prefs(context).edit(), feed, usual(context, feed)).apply();
    }

    static void setRuleForToday(Context context, Feed feed, int rule) {
        prefs(context).edit().putLong(feed.pref + "OnlyDay", today()).putInt(feed.pref + "OnlyRule", rule).apply();
    }

    private static SharedPreferences.Editor store(SharedPreferences.Editor editor, Feed feed, int rule) {
        return editor.putBoolean(feed.pref, rule != FREE).putInt(feed.pref + "Minutes", Math.max(0, rule))
                .remove(feed.pref + "NextDay").remove(feed.pref + "NextRule");
    }

    static boolean raises(int from, int to) {
        return from != FREE && (to == FREE || to > from);
    }

    // Someone still trying things out changes the minutes freely: right after switching the service on for the first
    // time and right after setting them.
    static final long TRYING = 10 * MINUTE;

    static boolean settled(Context context, Feed feed) {
        long since = Math.max(prefs(context).getLong(STARTED, Long.MAX_VALUE), prefs(context).getLong(feed.pref + "SetAt", 0));
        long now = System.currentTimeMillis();
        return since != Long.MAX_VALUE && (now - since >= TRYING || now < since);
    }

    // The service has run on this phone, now or earlier.
    private static final String STARTED = "startedAt";

    static boolean started(Context context) { return prefs(context).contains(STARTED); }

    static void start(Context context) {
        if (!started(context)) prefs(context).edit().putLong(STARTED, System.currentTimeMillis()).apply();
    }

    // What the user wants the time for, in their own words; empty if they did not say.
    static String note(Context context) { return prefs(context).getString("note", ""); }

    static void setNote(Context context, String note) {
        prefs(context).edit().putString("note", note.trim().replaceAll("\\s+", " ")).putBoolean("noteAsked", true).apply();
    }

    static boolean askedForNote(Context context) { return prefs(context).getBoolean("noteAsked", false); }

    static void setAskedForNote(Context context) { prefs(context).edit().putBoolean("noteAsked", true).apply(); }

    static boolean blocked(Context context, Feed feed) { return rule(context, feed) != FREE; }

    static int allowedMinutes(Context context, Feed feed) { return Math.max(0, rule(context, feed)); }

    // Time spent in the feed's player today; starts again at 0 each day.
    static long usedTodayMs(Context context, Feed feed) {
        SharedPreferences used = context.getSharedPreferences(USED, Context.MODE_PRIVATE);
        return used.getLong(feed.pref + "Day", -1) == today() ? used.getLong(feed.pref + "Ms", 0) : 0;
    }

    static void addUsed(Context context, Feed feed, long ms) {
        context.getSharedPreferences(USED, Context.MODE_PRIVATE).edit()
                .putLong(feed.pref + "Day", today())
                .putLong(feed.pref + "Ms", usedTodayMs(context, feed) + ms)
                .apply();
    }

    // Blocked and today's allowance spent: time to leave the feed.
    static boolean usedUp(Context context, Feed feed) {
        return blocked(context, feed) && usedTodayMs(context, feed) >= allowedMinutes(context, feed) * MINUTE;
    }

    // Whole minutes left today, rounded up: 0 only once the block is there.
    static int minutesLeft(Context context, Feed feed) {
        long left = allowedMinutes(context, feed) * MINUTE - usedTodayMs(context, feed);
        return (int) Math.max(0, (left + MINUTE - 1) / MINUTE);
    }

    // The moment to say that the last minute runs. Only then: whoever comes back with less left sees it on the bar. Short
    // allowances go without.
    static boolean lastMinuteStarts(long left, long allowed) {
        return allowed >= 5 * MINUTE && left <= MINUTE && left > MINUTE - 10_000;
    }

    // The player fills most of the screen; a small preview of the feed (e.g. the Shorts shelf on YouTube's home)
    // does not count.
    static boolean showing(Screen screen, Feed feed) {
        int min = screen.height() / 2;
        for (String id : feed.ids) {
            for (Rect r : screen.visible(feed.pkg + ":id/" + id)) if (r.height() >= min) return true;
        }
        return false;
    }

    static final long DRAG_MS = 450;

    // Start and end of the drag that closes a picture-in-picture window: from its middle down to the close target
    // Android shows at the bottom centre while a PiP window is dragged (about 100 dp above the bottom edge).
    static int[] dismissDrag(Rect pip, int screenWidth, int screenHeight, float density) {
        return new int[] {pip.centerX(), pip.centerY(), screenWidth / 2, screenHeight - Math.round(100 * density)};
    }

    static boolean serviceOn(Context context) {
        return serviceOn(context, new ComponentName(context, FeedService.class));
    }

    // Birdy, the launcher, has the same block built in. With both on, each would press Back.
    static boolean birdyOn(Context context) {
        return serviceOn(context, new ComponentName("birdy.minimal", "dev.birdy.minimal.FeedService"));
    }

    private static boolean serviceOn(Context context, ComponentName service) {
        String enabled = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) return false;
        for (String s : enabled.split(":")) if (service.equals(ComponentName.unflattenFromString(s))) return true;
        return false;
    }

    // A short wait lets the last step out of a blocked feed take effect before acting again.
    static final class Guard {
        static final long SETTLE = 700;
        private long last = -SETTLE;

        boolean settled(long now) {
            if (now - last < SETTLE) return false;
            last = now;
            return true;
        }
    }
}
