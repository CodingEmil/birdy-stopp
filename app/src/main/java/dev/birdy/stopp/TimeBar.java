package dev.birdy.stopp;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

// Today's time left in Shorts or Reels: peach is what remains, and it drains from left to right, deep green behind it so
// it shows on any video. Always drawn from the clock. No animator: those jump to the end when the system's animations are
// off. It redraws only when the edge reaches the next pixel.
final class TimeBar extends View {
    static final int BAR_DP = 3;
    static final long SAME = 2_000; // the end moves a little with each second counted; not worth a new bar

    private final Paint remaining = new Paint();
    final long end, allowed; // wall clock, and the whole day's time in ms

    TimeBar(Context context, long end, long allowed) {
        super(context);
        this.end = end;
        this.allowed = allowed;
        remaining.setColor(context.getColor(R.color.peach));
    }

    // First pixel of the peach part.
    static int edge(int width, long left, long allowed) {
        if (left >= allowed) return 0;
        if (left <= 0) return width;
        return (int) (width * (allowed - left) / allowed);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long left = end - System.currentTimeMillis();
        canvas.drawColor(getContext().getColor(R.color.deep));
        canvas.drawRect(edge(getWidth(), left, allowed), 0, getWidth(), getHeight(), remaining);
        if (left > 0) postInvalidateDelayed(Math.max(16, allowed / Math.max(1, getWidth())));
    }

    // The bar's window on top of the app in front. Not a touch target, touches go through to the app.
    static final class Overlay {
        private final AccessibilityService service;
        TimeBar view; // visible to tests

        Overlay(AccessibilityService service) { this.service = service; }

        // A bar for (nearly) the same time stays as it is.
        void show(long end, long allowed) {
            if (view != null && view.allowed == allowed && Math.abs(view.end - end) <= SAME) return;
            hide();
            view = new TimeBar(service, end, allowed);
            // No FLAG_LAYOUT_IN_SCREEN: the window stays below the status bar, and at the very top once an app hides it.
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, Math.round(BAR_DP * service.getResources().getDisplayMetrics().density),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.OPAQUE);
            params.gravity = Gravity.TOP;
            service.getSystemService(WindowManager.class).addView(view, params);
        }

        void hide() {
            if (view == null) return;
            service.getSystemService(WindowManager.class).removeView(view);
            view = null;
        }
    }
}
