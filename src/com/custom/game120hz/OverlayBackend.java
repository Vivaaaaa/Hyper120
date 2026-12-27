package com.custom.game120hz;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/**
 * No Shizuku and no brand service: Android takes the screen's rate from the topmost visible window that
 * asks for one, so a one-pixel window above the game asks. It can't lift a limit on the game's own FPS.
 */
final class OverlayBackend extends FollowBackend {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private View dot;

    OverlayBackend() { super("overlay", "Android"); }

    @Override int need(Context c) { return Settings.canDrawOverlays(c) ? super.need(c) : NEED_OVERLAY; }

    @Override String pin(Context c, String pkg, int hz) {
        if (!Settings.canDrawOverlays(c)) return "no permission to draw over other apps";
        int mode = modeFor(c, hz);
        if (mode == 0) return "this screen has no " + hz + " Hz mode";
        onMain(() -> show(c, hz, mode));
        return null;
    }

    @Override boolean unpin(Context c) {
        onMain(() -> hide(c));
        return true;
    }

    /** The window dies with the process, so nothing is ever left behind. */
    @Override boolean dirty(Context c) { return false; }

    boolean shown() { return dot != null; }

    private static void onMain(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) r.run();
        else MAIN.post(r);
    }

    static int modeFor(Context c, int hz) {
        Display d = c.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        Display.Mode now = d.getMode();
        for (Display.Mode m : d.getSupportedModes()) {
            if (m.getPhysicalWidth() == now.getPhysicalWidth() && m.getPhysicalHeight() == now.getPhysicalHeight()
                && Math.round(m.getRefreshRate()) == hz) return m.getModeId();
        }
        return 0;
    }

    static WindowManager.LayoutParams params(int hz, int mode) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.alpha = 0.02f;   // still counts as visible, and lets touches through
        lp.preferredDisplayModeId = mode;
        lp.preferredRefreshRate = hz;
        lp.setTitle("Hyper120 rate");
        return lp;
    }

    private void show(Context c, int hz, int mode) {
        WindowManager wm = c.getSystemService(WindowManager.class);
        try {
            if (dot != null) {
                wm.updateViewLayout(dot, params(hz, mode));
                return;
            }
            View v = new View(c);
            v.setBackgroundColor(0xFF000000);
            wm.addView(v, params(hz, mode));
            dot = v;
        } catch (RuntimeException e) {
            FpsApplier.setSendRefusal(c, e.toString());
        }
    }

    private void hide(Context c) {
        if (dot == null) return;
        try {
            c.getSystemService(WindowManager.class).removeViewImmediate(dot);
        } catch (RuntimeException e) {
            Log.w("Hyper120", "overlay already gone: " + e);
        }
        dot = null;
    }

    static Intent permission(Context c) {
        return new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + c.getPackageName()));
    }
}
