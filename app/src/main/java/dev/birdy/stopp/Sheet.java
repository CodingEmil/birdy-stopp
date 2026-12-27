package dev.birdy.stopp;

import android.app.Activity;
import android.app.Dialog;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

// Every pop-up of the app, in its own look instead of Android's dialogs: a sheet from the bottom edge with a heading, a
// body and up to three buttons. Each button closes it. Back or a tap beside it closes it too and changes nothing.
final class Sheet extends Dialog {
    private static final int MAX_WIDTH_DP = 560; // landscape and tablets

    Sheet(Activity activity, CharSequence title, int body) {
        super(activity, R.style.Stopp_Sheet);
        setContentView(R.layout.sheet);
        ((TextView) findViewById(R.id.sheet_title)).setText(title);
        getLayoutInflater().inflate(body, findViewById(R.id.sheet_body));

        Window window = getWindow();
        int screen = activity.getResources().getDisplayMetrics().widthPixels;
        int max = Math.round(MAX_WIDTH_DP * activity.getResources().getDisplayMetrics().density);
        window.setLayout(Math.min(screen, max), WindowManager.LayoutParams.WRAP_CONTENT);
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        reachUnderTheBar(window);
    }

    // The green goes down to the edge of the screen, the content stays above the navigation bar; a keyboard lifts all.
    private void reachUnderTheBar(Window window) {
        if (Build.VERSION.SDK_INT < 30) return;
        WindowManager.LayoutParams params = window.getAttributes();
        params.setFitInsetsTypes(WindowInsets.Type.statusBars() | WindowInsets.Type.ime());
        window.setAttributes(params);
        window.setDecorFitsSystemWindows(false);
        View sheet = findViewById(R.id.sheet);
        int bottom = sheet.getPaddingBottom();
        sheet.setOnApplyWindowInsetsListener((v, insets) -> {
            int bar = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bottom + bar);
            return insets;
        });
    }

    Sheet quiet(CharSequence text, Runnable action) { return set(R.id.sheet_quiet, text, action); }

    Sheet main(CharSequence text, Runnable action) { return set(R.id.sheet_main, text, action); }

    Sheet link(CharSequence text, Runnable action) { return set(R.id.sheet_link, text, action); }

    // Like link(), but it can be tapped only after some seconds, and counts them down.
    Sheet linkAfter(int seconds, int waiting, int ready, Runnable action) {
        link("", action);
        countDown(findViewById(R.id.sheet_link), seconds, waiting, ready);
        return this;
    }

    private void countDown(Button link, int seconds, int waiting, int ready) {
        boolean done = seconds <= 0;
        link.setEnabled(done);
        link.setText(done ? getContext().getString(ready) : getContext().getString(waiting, seconds));
        if (!done) link.postDelayed(() -> countDown(link, seconds - 1, waiting, ready), 1_000);
    }

    private Sheet set(int id, CharSequence text, Runnable action) {
        Button button = findViewById(id);
        button.setText(text);
        button.setVisibility(View.VISIBLE);
        if (id != R.id.sheet_link) findViewById(R.id.sheet_buttons).setVisibility(View.VISIBLE);
        onClick(id, action);
        return this;
    }

    void onClick(int id, Runnable action) {
        findViewById(id).setOnClickListener(v -> {
            dismiss();
            action.run();
        });
    }
}
