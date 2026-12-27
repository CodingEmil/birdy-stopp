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

    Sheet buttons(int quiet, int main, Runnable onMain) {
        findViewById(R.id.sheet_buttons).setVisibility(View.VISIBLE);
        set(R.id.sheet_quiet, quiet, () -> {});
        set(R.id.sheet_main, main, onMain);
        return this;
    }

    Sheet link(int text, Runnable onLink) {
        findViewById(R.id.sheet_link).setVisibility(View.VISIBLE);
        set(R.id.sheet_link, text, onLink);
        return this;
    }

    private void set(int id, int text, Runnable action) {
        ((Button) findViewById(id)).setText(text);
        onClick(id, action);
    }

    void onClick(int id, Runnable action) {
        findViewById(id).setOnClickListener(v -> {
            dismiss();
            action.run();
        });
    }
}
