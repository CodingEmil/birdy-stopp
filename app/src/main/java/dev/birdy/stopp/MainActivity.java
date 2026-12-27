package dev.birdy.stopp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.Locale;

// The whole app on one screen: today's time left as one big figure, below it a tile per feed to choose its minutes.
// Until the accessibility service is on, the figure's place says how to switch it on.
public class MainActivity extends Activity {
    static final String PRIVACY_URL = "https://github.com/CodingEmil/birdy-stopp/blob/main/PRIVACY.md";
    private static final int[] CHOICES = {R.id.choice_0, R.id.choice_15, R.id.choice_30, R.id.choice_60};
    private static final int[] MINUTES = {0, 15, 30, 60};
    private static final int STEP = 5, FIRST_OWN = 10; // a time of one's own
    static final int WAIT_SECONDS = 10; // before "just today": long enough to think, shorter than switching the service off

    private Feeds.Feed changed; // the feed changed last on this screen: the figure shows that one
    private Sheet sheet; // the last pop-up shown

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.main);
        for (Feeds.Feed feed : Feeds.Feed.values()) bind(feed);
        findViewById(R.id.action).setOnClickListener(v -> disclose());
        findViewById(R.id.restricted).setOnClickListener(v -> explainRestricted());
        findViewById(R.id.more).setOnClickListener(v -> showMenu());
    }

    // Re-checked on every return, e.g. from the accessibility settings; today's minutes move on too.
    @Override
    protected void onResume() {
        super.onResume();
        render();
        if (Feeds.serviceOn(this) && !Feeds.askedForNote(this) && (sheet == null || !sheet.isShowing())) askNote();
    }

    @Override
    protected void onDestroy() {
        if (sheet != null) sheet.dismiss();
        super.onDestroy();
    }

    private View tile(Feeds.Feed feed) {
        return findViewById(feed == Feeds.Feed.REELS ? R.id.reels : R.id.shorts);
    }

    private void bind(Feeds.Feed feed) {
        View tile = tile(feed);
        ((TextView) tile.findViewById(R.id.feed_name)).setText(getString(R.string.feed_name, feed.label));
        for (int i = 0; i < CHOICES.length; i++) {
            int minutes = MINUTES[i];
            RadioButton choice = tile.findViewById(CHOICES[i]);
            choice.setOnClickListener(v -> choose(feed, minutes));
            if (minutes == 0) continue; // has its word in the layout
            choice.setText(number(minutes));
            choice.setContentDescription(perDay(minutes));
        }
        tile.findViewById(R.id.choice_own).setOnClickListener(v -> {
            render(); // until something is picked in the dialog, the old choice stays
            askOwn(feed);
        });
    }

    private static String number(int n) { return String.format(Locale.getDefault(), "%d", n); }

    private String perDay(int minutes) { return getResources().getQuantityString(R.plurals.minutes_a_day, minutes, minutes); }

    // Less applies at once. More is asked about first, once the service runs and the limit is no longer brand new.
    private void choose(Feeds.Feed feed, int rule) {
        int now = Feeds.rule(this, feed);
        if (Feeds.raises(now, rule) && Feeds.serviceOn(this) && Feeds.settled(this, feed)) {
            render(); // the old choice stays until the answer
            askRaise(feed, now, rule);
            return;
        }
        if (rule == now) Feeds.keepUsual(this, feed); // tapped what is on already: no change tomorrow either
        else if (Feeds.settled(this, feed) && Feeds.raises(Feeds.usual(this, feed), rule)) Feeds.setRuleForToday(this, feed, rule); // less of an exception is still one
        else Feeds.setRule(this, feed, rule);
        changed(feed);
    }

    private void changed(Feeds.Feed feed) {
        changed = feed;
        render();
    }

    // The weak moment. Nothing is locked: the limit can go up from tomorrow, or for today after a short wait.
    private void askRaise(Feeds.Feed feed, int now, int rule) {
        Sheet ask = new Sheet(this, rule == Feeds.FREE ? getString(R.string.raise_title_free, feed.label)
                : getResources().getQuantityString(R.plurals.raise_title, rule, feed.label, rule), R.layout.sheet_raise);
        showNote(ask.findViewById(R.id.note_label), ask.findViewById(R.id.note));
        show(ask.main(now == 0 ? getString(R.string.raise_keep_shut) : getString(R.string.raise_keep, now), () -> {})
                .quiet(getString(R.string.raise_tomorrow), () -> {
                    Feeds.setRuleFromTomorrow(this, feed, rule);
                    changed(feed);
                })
                .linkAfter(WAIT_SECONDS, R.string.raise_today_wait, R.string.raise_today, () -> {
                    Feeds.setRuleForToday(this, feed, rule);
                    changed(feed);
                }));
    }

    static void showNote(TextView label, TextView view) {
        String note = Feeds.note(view.getContext());
        int visible = note.isEmpty() ? View.GONE : View.VISIBLE;
        label.setVisibility(visible);
        view.setVisibility(visible);
        view.setText(note);
    }

    // Asked once, after the service was switched on; later it is in the menu.
    private void askNote() {
        Sheet ask = new Sheet(this, getString(R.string.note_title), R.layout.sheet_note);
        ask.setOnCancelListener(d -> Feeds.setAskedForNote(this)); // only an answer counts, not a rotated screen
        EditText input = ask.findViewById(R.id.note_input);
        String old = Feeds.note(this);
        input.setText(old);
        input.setSelection(old.length());
        show(ask.quiet(getString(old.isEmpty() ? R.string.note_skip : R.string.cancel), () -> Feeds.setAskedForNote(this))
                .main(getString(R.string.save), () -> Feeds.setNote(this, input.getText().toString())));
    }

    private void render() {
        boolean on = Feeds.serviceOn(this);
        if (on) Feeds.start(this);
        boolean back = !on && Feeds.started(this); // it ran before: no first steps again, only the way back
        show(R.id.running, on);
        show(R.id.setup, !on);
        ((TextView) findViewById(R.id.setup_title)).setText(back ? R.string.off_title : R.string.setup_title);
        ((TextView) findViewById(R.id.setup_text)).setText(back ? R.string.off_text : R.string.setup_text);
        ((TextView) findViewById(R.id.action)).setText(back ? R.string.off_action : R.string.setup_action);
        show(R.id.restricted, !fromPlay());
        show(R.id.birdy_too, Feeds.birdyOn(this));
        renderFigure();
        for (Feeds.Feed feed : Feeds.Feed.values()) renderTile(feed);
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    // Which feed the figure is about: the one just changed here, else the one whose time runs out first.
    private Feeds.Feed featured() {
        if (changed != null) return changed;
        Feeds.Feed best = null;
        for (Feeds.Feed f : Feeds.Feed.values()) {
            if (!timed(f)) continue;
            if (best == null || Feeds.minutesLeft(this, f) < Feeds.minutesLeft(this, best)) best = f;
        }
        return best;
    }

    private boolean timed(Feeds.Feed feed) {
        return Feeds.blocked(this, feed) && Feeds.allowedMinutes(this, feed) > 0;
    }

    private void renderFigure() {
        Feeds.Feed feed = featured();
        String figure, unit;
        if (feed == null) { // no feed has a time: closed, or not blocked at all
            boolean reels = Feeds.blocked(this, Feeds.Feed.REELS), shorts = Feeds.blocked(this, Feeds.Feed.SHORTS);
            figure = getString(reels || shorts ? R.string.figure_none : R.string.figure_free);
            unit = reels && shorts ? getString(R.string.none_both) : !reels && !shorts ? getString(R.string.free_both)
                    : getString(R.string.none_one, (reels ? Feeds.Feed.REELS : Feeds.Feed.SHORTS).label);
        } else if (!Feeds.blocked(this, feed)) {
            figure = getString(R.string.figure_free);
            unit = getString(R.string.free_one, feed.label);
        } else if (!timed(feed)) {
            figure = getString(R.string.figure_none);
            unit = getString(R.string.none_one, feed.label);
        } else {
            int left = Feeds.minutesLeft(this, feed);
            figure = number(left);
            unit = getResources().getQuantityString(R.plurals.minutes_left, left, feed.label);
        }
        TextView view = findViewById(R.id.figure);
        view.setText(figure);
        ((TextView) findViewById(R.id.unit)).setText(unit);
    }

    private void renderTile(Feeds.Feed feed) {
        View tile = tile(feed);
        boolean blocked = Feeds.blocked(this, feed);
        int minutes = Feeds.allowedMinutes(this, feed);
        int checked = R.id.choice_own;
        for (int i = 0; i < MINUTES.length; i++) if (blocked && MINUTES[i] == minutes) checked = CHOICES[i];
        ((RadioGroup) tile.findViewById(R.id.feed_choices)).check(checked);

        RadioButton own = tile.findViewById(R.id.choice_own);
        boolean isOwn = checked == R.id.choice_own;
        own.setText(!isOwn ? "…" : blocked ? number(minutes) : getString(R.string.figure_free));
        own.setContentDescription(!isOwn ? getString(R.string.choice_other)
                : blocked ? getString(R.string.choice_own_description, perDay(minutes)) : getString(R.string.choice_free_description));

        int left = Feeds.minutesLeft(this, feed);
        ((TextView) tile.findViewById(R.id.feed_left)).setText(
                !blocked ? getString(R.string.feed_free) : minutes == 0 ? ""
                : left == 0 ? getString(R.string.feed_used_up) : getString(R.string.feed_left, left));

        int tomorrow = Feeds.tomorrow(this, feed);
        TextView next = tile.findViewById(R.id.feed_tomorrow);
        next.setVisibility(tomorrow == Feeds.rule(this, feed) ? View.GONE : View.VISIBLE);
        next.setText(tomorrow == Feeds.FREE ? getString(R.string.tomorrow_free)
                : tomorrow == 0 ? getString(R.string.tomorrow_none)
                : getResources().getQuantityString(R.plurals.tomorrow_minutes, tomorrow, tomorrow));
    }

    private void show(Sheet next) {
        sheet = next;
        sheet.show();
    }

    // The last chip: any number of minutes, or no block for this feed.
    private void askOwn(Feeds.Feed feed) {
        int current = Feeds.allowedMinutes(this, feed);
        Sheet ask = new Sheet(this, getString(R.string.own_title, feed.label), R.layout.sheet_minutes);
        EditText input = ask.findViewById(R.id.own_minutes);
        input.setText(number(current > 0 ? current : FIRST_OWN));
        // While typing, the keyboard needs the room on small screens.
        input.setOnFocusChangeListener((v, typing) -> ask.findViewById(R.id.sheet_link).setVisibility(typing ? View.GONE : View.VISIBLE));
        ask.findViewById(R.id.minutes_less).setOnClickListener(v -> step(input, -STEP));
        ask.findViewById(R.id.minutes_more).setOnClickListener(v -> step(input, STEP));
        show(ask.quiet(getString(R.string.cancel), () -> {}).main(getString(R.string.save), () -> {
            int minutes = typed(input);
            if (minutes >= 0) choose(feed, minutes); // empty: keep what was set
        }).link(getString(R.string.own_free), () -> choose(feed, Feeds.FREE)));
    }

    // The number in the field, -1 if there is none.
    private static int typed(EditText input) {
        try {
            return Math.min(Integer.parseInt(input.getText().toString().trim()), Feeds.MAX_MINUTES);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // To the next multiple of STEP, so 12 becomes 15 or 10.
    private static void step(EditText input, int by) {
        int now = Math.max(0, typed(input));
        int next = by > 0 ? (now / STEP + 1) * STEP : (now - 1) / STEP * STEP;
        input.setText(number(Math.max(0, Math.min(next, Feeds.MAX_MINUTES))));
        input.clearFocus();
    }

    private void showMenu() {
        Sheet menu = new Sheet(this, getString(R.string.more), R.layout.sheet_menu);
        boolean on = Feeds.serviceOn(this);
        ((TextView) menu.findViewById(R.id.menu_service_state)).setText(on ? R.string.service_on : R.string.service_off);
        ((TextView) menu.findViewById(R.id.menu_version)).setText(getString(R.string.version, versionName()));
        menu.onClick(R.id.menu_service, () -> {
            if (on) open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            else disclose();
        });
        menu.onClick(R.id.menu_note, this::askNote);
        menu.onClick(R.id.menu_privacy, this::openPrivacy);
        show(menu);
    }

    // Android greys the accessibility switch out for apps from outside a store, until the user allows it.
    @SuppressWarnings("deprecation") // its successor needs Android 11
    private boolean fromPlay() {
        return "com.android.vending".equals(getPackageManager().getInstallerPackageName(getPackageName()));
    }

    private void explainRestricted() {
        show(new Sheet(this, getString(R.string.restricted_title), R.layout.sheet_restricted)
                .quiet(getString(R.string.close), () -> {})
                .main(getString(R.string.restricted_open), () -> open(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)))));
    }

    // Shown every time before the user is sent to switch the accessibility service on: what the app does with it, what
    // it never does, and a choice. Google Play requires this "prominent disclosure" before the grant.
    private void disclose() {
        show(new Sheet(this, getString(R.string.disclosure_title), R.layout.sheet_disclosure)
                .quiet(getString(R.string.decline), () -> {})
                .main(getString(R.string.agree), () -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .link(getString(R.string.privacy), this::openPrivacy));
    }

    private void openPrivacy() {
        open(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)));
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) { // no browser, or an OEM build without that page
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }
}
