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

    // On from the start: whoever installs this app wants it. Nothing happens before the accessibility service is on.
    static boolean blocked(Context context, Feed feed) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(feed.pref, true);
    }

    static void setBlocked(Context context, Feed feed, boolean on) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(feed.pref, on).apply();
    }

    // Minutes a day the feed may play before the app leaves it; 0 leaves it right away. Any other time can be typed in.
    static final int MAX_MINUTES = 24 * 60;
    static final long MINUTE = 60_000;
    private static final String USED = "feeds_used"; // own file: written every second while a feed plays

    static int allowedMinutes(Context context, Feed feed) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(feed.pref + "Minutes", 0);
    }

    static void setAllowedMinutes(Context context, Feed feed, int minutes) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(feed.pref + "Minutes", minutes).apply();
    }

    // Time spent in the feed's player today; starts again at 0 each day.
    static long usedTodayMs(Context context, Feed feed) {
        SharedPreferences used = context.getSharedPreferences(USED, Context.MODE_PRIVATE);
        return used.getLong(feed.pref + "Day", -1) == LocalDate.now().toEpochDay() ? used.getLong(feed.pref + "Ms", 0) : 0;
    }

    static void addUsed(Context context, Feed feed, long ms) {
        context.getSharedPreferences(USED, Context.MODE_PRIVATE).edit()
                .putLong(feed.pref + "Day", LocalDate.now().toEpochDay())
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

    static String minutes(int n) { return n == 1 ? "1 Minute" : n + " Minuten"; }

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
