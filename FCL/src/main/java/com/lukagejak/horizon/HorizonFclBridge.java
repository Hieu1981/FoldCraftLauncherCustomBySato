package com.lukagejak.horizon;

import android.app.Activity;

import com.tungsten.fclauncher.bridge.FCLBridge;

import java.io.File;

/**
 * FCLBridge implementation for Horizon (Minecraft Rust Edition).
 * Routes all FCL GameMenu, TouchPad, ControlButton, ControlDirection, Gyroscope,
 * and TouchCharInput events directly into Horizon's Rust/winit input loop via JNI
 * without loading libfcl.so.
 */
public class HorizonFclBridge extends FCLBridge {

    static {
        FCLBridge.disableNativeLoad();
        FCLBridge.horizonSink = new HorizonSink() {
            @Override
            public void onLookDelta(float dx, float dy) {
                HorizonActivity.nativeFclLookDelta(dx, dy);
            }

            @Override
            public int getFps() {
                return HorizonActivity.nativeFclGetFps();
            }
        };
    }

    public HorizonFclBridge(Activity activity, String controllerId) {
        super();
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
        if (btn >= 0) {
            HorizonActivity.nativeFclMouseButton(btn, press);
        }
    }

    @Override
    public void pushEventPointer(float x, float y) {
        HorizonActivity.nativeFclCursorPos(x, y);
    }

    @Override
    public void pushEventKey(int keyCode, int keyChar, boolean press) {
        HorizonActivity.nativeFclKey(keyCode, press);
    }

    @Override
    public void pushEventChar(char keyChar) {
        HorizonActivity.nativeFclChar(keyChar);
    }

    @Override
    public void pushEventWindow(int width, int height) {
        // Window sizing is handled directly by Android NativeActivity / winit.
    }
}
