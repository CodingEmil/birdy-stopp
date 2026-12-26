package dev.birdy.stopp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.PopupMenu;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

// The whole app on one screen: today's time left as one big figure, below it a tile per feed to choose its minutes.
// Until the accessibility service is on, the figure's place says how to switch it on.
public class MainActivity extends Activity {
    static final String PRIVACY_URL = "https://github.com/CodingEmil/birdy-stopp/blob/main/PRIVACY.md";
    private static final int[] CHOICES = {R.id.choice_0, R.id.choice_15, R.id.choice_30, R.id.choice_60};
    private static final int[] MINUTES = {0, 15, 30, 60};

    private Feeds.Feed changed; // the feed changed last on this screen: the figure shows that one

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.main);
        for (Feeds.Feed feed : Feeds.Feed.values()) bind(feed);
        findViewById(R.id.action).setOnClickListener(v -> disclose());
        findViewById(R.id.restricted).setOnClickListener(v -> explainRestricted());
        findViewById(R.id.more).setOnClickListener(this::showMenu);
    }

    // Re-checked on every return, e.g. from the accessibility settings; today's minutes move on too.
    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private View tile(Feeds.Feed feed) {
        return findViewById(feed == Feeds.Feed.REELS ? R.id.reels : R.id.shorts);
    }

    private void bind(Feeds.Feed feed) {
        View tile = tile(feed);
        ((TextView) tile.findViewById(R.id.feed_name)).setText(feed.label + ", Minuten am Tag");
        for (int i = 0; i < CHOICES.length; i++) {
            int minutes = MINUTES[i];
            tile.findViewById(CHOICES[i]).setOnClickListener(v -> choose(feed, true, minutes));
        }
        tile.findViewById(R.id.choice_own).setOnClickListener(v -> {
            render(); // until something is picked in the dialog, the old choice stays
            askOwn(feed);
        });
    }

    private void choose(Feeds.Feed feed, boolean blocked, int minutes) {
        Feeds.setBlocked(this, feed, blocked);
        if (blocked) Feeds.setAllowedMinutes(this, feed, minutes);
        changed = feed;
        render();
    }

    private void render() {
        boolean on = Feeds.serviceOn(this);
        show(R.id.running, on);
        show(R.id.setup, !on);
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
            figure = reels || shorts ? "Zu" : "Frei";
            unit = reels == shorts ? "Reels und Shorts" : reels ? "Reels bleiben zu" : "Shorts bleiben zu";
        } else if (!Feeds.blocked(this, feed)) {
            figure = "Frei";
            unit = feed.label + " ohne Sperre";
        } else if (!timed(feed)) {
            figure = "Zu";
            unit = feed.label + " bleiben zu";
        } else {
            int left = Feeds.minutesLeft(this, feed);
            figure = String.valueOf(left);
            unit = (left == 1 ? "Minute " : "Minuten ") + feed.label + " übrig";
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
        own.setText(!isOwn ? "…" : blocked ? String.valueOf(minutes) : "Frei");
        own.setContentDescription(!isOwn ? "Andere Zeit" : blocked ? Feeds.minutes(minutes) + " am Tag, ändern" : "Nicht gesperrt, ändern");

        int left = Feeds.minutesLeft(this, feed);
        ((TextView) tile.findViewById(R.id.feed_left)).setText(
                !blocked ? "ohne Sperre" : minutes == 0 ? "" : left == 0 ? "heute um" : "noch " + left);
    }

    // The last chip: any number of minutes, or no block for this feed.
    private void askOwn(Feeds.Feed feed) {
        float dp = getResources().getDisplayMetrics().density;
        int current = Feeds.allowedMinutes(this, feed);
        EditText input = new EditText(this);
        input.setId(R.id.own_minutes);
        input.setHint("Minuten");
        if (current > 0) {
            input.setText(String.valueOf(current));
            input.setSelection(input.length());
        }
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setTextColor(getColor(R.color.card_ink));
        input.setHintTextColor(getColor(R.color.card_muted));
        input.setBackgroundTintList(getColorStateList(R.color.card_ink));
        FrameLayout box = new FrameLayout(this);
        int pad = Math.round(24 * dp);
        box.setPaddingRelative(pad, Math.round(8 * dp), pad, 0);
        box.addView(input);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Wie viele Minuten " + feed.label + " am Tag?")
                .setView(box)
                .setNegativeButton("Abbrechen", null)
                .setNeutralButton("Nicht sperren", (d, which) -> choose(feed, false, 0))
                .setPositiveButton("Speichern", (d, which) -> {
                    int minutes;
                    try {
                        minutes = Integer.parseInt(input.getText().toString().trim());
                    } catch (NumberFormatException e) { // empty or too long: keep what was set
                        return;
                    }
                    choose(feed, true, Math.max(0, Math.min(minutes, Feeds.MAX_MINUTES)));
                })
                .create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
    }

    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor, Gravity.END);
        Menu menu = popup.getMenu();
        menu.add("Bedienungshilfe").setOnMenuItemClickListener(i -> {
            if (Feeds.serviceOn(this)) open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            else disclose();
            return true;
        });
        menu.add("Datenschutz").setOnMenuItemClickListener(i -> {
            openPrivacy();
            return true;
        });
        menu.add("Version " + versionName()).setEnabled(false);
        popup.show();
    }

    // Android greys the accessibility switch out for apps from outside a store, until the user allows it.
    @SuppressWarnings("deprecation") // its successor needs Android 11
    private boolean fromPlay() {
        return "com.android.vending".equals(getPackageManager().getInstallerPackageName(getPackageName()));
    }

    private void explainRestricted() {
        Dialogs.show(new AlertDialog.Builder(this)
                .setTitle("So wird er frei")
                .setMessage("Android sperrt den Schalter bei Apps, die nicht aus dem Play Store kommen.\n\n"
                        + "Öffne die App-Info, tippe oben rechts auf ⋮ und wähle „Eingeschränkte Einstellungen zulassen“. "
                        + "Danach lässt er sich einschalten.")
                .setNegativeButton("Schließen", null)
                .setPositiveButton("App-Info öffnen", (d, w) -> open(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)))));
    }

    // Shown every time before the user is sent to switch the accessibility service on: what the app does with it, what
    // it never does, and a choice. Google Play requires this "prominent disclosure" before the grant.
    private void disclose() {
        Dialogs.show(new AlertDialog.Builder(this)
                .setTitle("Birdy Stopp nutzt eine Bedienungshilfe")
                .setMessage("Birdy Stopp nutzt die Android-Bedienungshilfe (AccessibilityService), um Shorts und Reels zu "
                        + "erkennen und zu verlassen. Sie ist nur in YouTube und Instagram aktiv und prüft dort nur, ob der "
                        + "Shorts- bzw. Reels-Player offen ist, auch im kleinen Bild-im-Bild-Fenster. Ist er gesperrt, "
                        + "drückt Birdy Stopp für dich „Zurück“, bei Bedarf auch „Home“, und zeigt seine Sperrseite. Ein "
                        + "Bild-im-Bild-Fenster zieht es auf „Schließen“.\n\n"
                        + "Birdy Stopp liest keine Texte, Kommentare, Nachrichten oder Eingaben und schaut in keine anderen "
                        + "Apps. Gespeichert wird nur, wie lange Shorts und Reels heute liefen, und nur auf diesem Gerät. "
                        + "Übertragen wird nichts.\n\n"
                        + "Du kannst sie jederzeit in den Bedienungshilfen wieder ausschalten.")
                .setNegativeButton("Ablehnen", null)
                .setNeutralButton("Datenschutz", (d, w) -> openPrivacy())
                .setPositiveButton("Zustimmen", (d, w) -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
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
