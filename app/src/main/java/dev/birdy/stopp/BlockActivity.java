package dev.birdy.stopp;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

// Covers YouTube or Instagram once a feed is closed, and says why. Every way out leads to the home screen.
public class BlockActivity extends Activity {
    static final String FEED = "feed";

    static void show(Context context, Feeds.Feed feed) {
        context.startActivity(new Intent(context, BlockActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(FEED, feed.name()));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.block);
        findViewById(R.id.block_ok).setOnClickListener(v -> goHome());
        // Android 16 no longer calls onBackPressed(); without a callback Back would show the app behind.
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goHome);
        }
        bind(getIntent());
        View title = findViewById(R.id.block_title);
        title.setTranslationY(16 * getResources().getDisplayMetrics().density);
        title.animate().translationY(0).setDuration(320).setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        bind(intent);
    }

    private void bind(Intent intent) {
        Feeds.Feed feed = Feeds.Feed.valueOf(intent.getStringExtra(FEED));
        int minutes = Feeds.allowedMinutes(this, feed);
        ((TextView) findViewById(R.id.block_title)).setText(
                minutes == 0 ? feed.label + " bleiben zu." : "Genug " + feed.label + " für heute.");
        ((TextView) findViewById(R.id.block_text)).setText(
                minutes == 0 ? "Du hast sie gesperrt, du Hund! Der Rest von " + feed.app + " bleibt offen."
                : minutes == 1 ? "Deine Minute ist um. Morgen hast du wieder eine."
                : "Deine " + minutes + " Minuten sind um. Morgen hast du wieder welche.");
    }

    private void goHome() {
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }

    @SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() { // Android 12 and older; later ones use the callback above
        goHome();
    }
}
