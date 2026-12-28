package com.lukagejak.horizon;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import com.tungsten.fclauncher.bridge.FCLBridge;
import com.tungsten.fclauncher.keycodes.LwjglGlfwKeycode;
import com.tungsten.fclauncher.keycodes.LwjglKeycodeMap;

import java.io.File;

/**
 * FCLBridge implementation for Horizon (Minecraft Rust Edition).
 * Routes all FCL GameMenu, TouchPad, ControlButton, ControlDirection, Gyroscope,
 * and TouchCharInput events directly into Horizon's Rust/winit input loop via JNI
 * without loading libfcl.so.
 */
public class HorizonFclBridge extends FCLBridge {
    private static final String TAG = "HorizonFclBridge";
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final long[] lastPressMs = new long[3];
    private float lastPointerX = -1f;
    private float lastPointerY = -1f;
    private int debugEventsLeft = 30;
    private static volatile int screenW = 1;
    private static volatile int screenH = 1;
    private static volatile float pointerScaleX = 1f;
    private static volatile float pointerScaleY = 1f;

    private static final HorizonSink HORIZON_SINK = new HorizonSink() {
        @Override
        public void onLookDelta(float dx, float dy) {
            HorizonActivity.nativeFclLookDelta(dx, dy);
        }

        @Override
        public int getFps() {
            return HorizonActivity.nativeFclGetFps();
        }

        @Override
        public void toggleKeyboard() {
            HorizonActivity.toggleKeyboardFromFcl();
        }

        @Override
        public void setWindowSize(int width, int height) {
            if (width > 0 && height > 0 && screenW > 0 && screenH > 0) {
                pointerScaleX = (float) width / (float) screenW;
                pointerScaleY = (float) height / (float) screenH;
                HorizonActivity.applyWindowResolution(width, height, screenW, screenH);
            }
        }
    };

    static {
        FCLBridge.disableNativeLoad();
        FCLBridge.horizonSink = HORIZON_SINK;
    }

    public HorizonFclBridge(Activity activity, String controllerId) {
        super();
        FCLBridge.horizonSink = HORIZON_SINK;
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        screenW = Math.max(1, dm.widthPixels);
        screenH = Math.max(1, dm.heightPixels);
        pointerScaleX = 1f;
        pointerScaleY = 1f;
        setScaleFactor(1.0);
        setGameDir(new File(activity.getFilesDir(), "game").getAbsolutePath());
        setController(controllerId != null && !controllerId.isEmpty() ? controllerId : "00000000");
        setHasTouchController(false);
    }

    @Override
    public void pushEventMouseButton(int button, boolean press) {
        if (button == Button4) {
            if (press) {
                HorizonActivity.nativeFclScroll(1.0f);
            }
            return;
        }
        if (button == Button5) {
            if (press) {
                HorizonActivity.nativeFclScroll(-1.0f);
            }
            return;
        }
        int btn = -1;
        if (button == Button1) {
            btn = 0;
        } else if (button == Button2) {
            btn = 1;
        } else if (button == Button3) {
            btn = 2;
        }
        if (btn < 0) {
            return;
        }
        final int fBtn = btn;
        if (lastPointerX >= 0f && lastPointerY >= 0f) {
            HorizonActivity.nativeFclCursorPos(lastPointerX, lastPointerY);
        }
        if (debugEventsLeft > 0) {
            debugEventsLeft--;
            Log.i(TAG, "mouse btn=" + fBtn + " press=" + press + " at=(" + lastPointerX + "," + lastPointerY + ")");
        }
        long now = SystemClock.uptimeMillis();
        if (press) {
            lastPressMs[fBtn] = now;
            HorizonActivity.nativeFclMouseButton(fBtn, true);
        } else {
            long elapsed = now - lastPressMs[fBtn];
            if (elapsed >= 0 && elapsed < 25) {
                mainHandler.postDelayed(() -> HorizonActivity.nativeFclMouseButton(fBtn, false), 25 - elapsed);
            } else {
                HorizonActivity.nativeFclMouseButton(fBtn, false);
            }
        }
    }

    @Override
    public void pushEventPointer(float x, float y) {
        float sx = x * pointerScaleX;
        float sy = y * pointerScaleY;
        lastPointerX = sx;
        lastPointerY = sy;
        HorizonActivity.nativeFclCursorPos(sx, sy);
    }

    @Override
    public void pushEventKey(int keyCode, int keyChar, boolean press) {
        int glfwCode = LwjglKeycodeMap.convertKeycode(keyCode);
        if (debugEventsLeft > 0) {
            debugEventsLeft--;
            Log.i(TAG, "key fcl=" + keyCode + " glfw=" + glfwCode + " press=" + press);
        }
        if (glfwCode != LwjglGlfwKeycode.KEY_UNKNOWN) {
            HorizonActivity.nativeFclKey(glfwCode, press);
        }
    }

    @Override
    public void pushEventChar(char keyChar) {
        HorizonActivity.nativeFclChar(keyChar);
    }

    @Override
    public void pushEventWindow(int width, int height) {
        if (width > 0 && height > 0 && screenW > 0 && screenH > 0) {
            pointerScaleX = (float) width / (float) screenW;
            pointerScaleY = (float) height / (float) screenH;
            HorizonActivity.applyWindowResolution(width, height, screenW, screenH);
        }
    }
}
