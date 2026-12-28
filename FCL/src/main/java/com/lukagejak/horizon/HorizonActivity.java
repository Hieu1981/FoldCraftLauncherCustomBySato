package com.lukagejak.horizon;

import android.app.ActivityManager;
import android.app.NativeActivity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.DisplayCutout;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

/**
 * Horizon (Minecraft Rust Edition) NativeActivity host embedded in FCL.
 * Runs in an isolated process (:horizon) and bridges Android APIs to libhorizon.so.
 */
public class HorizonActivity extends NativeActivity {
    static {
        try {
            android.system.Os.setenv("RUST_MIN_STACK", "16777216", true);
        } catch (Throwable ignored) {
        }
    }

    private String activeMcVersion = "26.3";
    private String activePluginSo = null;
    private ClassLoader pluginClassLoader = null;

    static native void nativeText(String text);
    static native void nativeKey(int key);
    static native void nativeKeyboard(boolean shown);
    static native void nativePicked(String name, String text);
    static native void nativeGyro(float x, float y);
    static native void nativeFclKey(int glfwKeyCode, boolean pressed);
    static native void nativeFclMouseButton(int button, boolean pressed);
    static native void nativeFclScroll(float lines);
    static native void nativeFclCursorPos(float x, float y);
    static native void nativeFclLookDelta(float dx, float dy);
    static native void nativeFclChar(char ch);
    static native int nativeFclGetFps();

    private static final int SAVE_DOCUMENT = 1;
    private static final int OPEN_DOCUMENTS = 2;

    private TextSink sink;
    private com.tungsten.fcl.control.GameMenu gameMenu;
    private HorizonFclBridge horizonBridge;
    private boolean overlayAttached;
    private View splashOverlay;
    private android.os.Handler splashHandler;
    private long launchStartMs;
    private String toSave;
    private boolean keyboardShown;
    private SensorEventListener gyroscope;
    private android.media.AudioTrack audioTrack;
    private final Object audioLock = new Object();

    private static volatile HorizonActivity activeInstance;
    private boolean fclKeyboardForced;
    private volatile boolean logTailRunning;

    public static void applyWindowResolution(int width, int height, int screenW, int screenH) {
        HorizonActivity act = activeInstance;
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            return;
        }
        act.runOnUiThread(() -> {
            try {
                if (width >= screenW && height >= screenH) {
                    act.getWindow().setLayout(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT);
                } else {
                    act.getWindow().setGravity(android.view.Gravity.CENTER);
                    act.getWindow().setLayout(width, height);
                }
            } catch (Throwable ignored) {
            }
        });
    }

    private void exportActiveDnsServers() {
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return;
            }
            android.net.Network net = cm.getActiveNetwork();
            if (net == null) {
                return;
            }
            android.net.LinkProperties lp = cm.getLinkProperties(net);
            if (lp == null) {
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (java.net.InetAddress addr : lp.getDnsServers()) {
                String host = addr.getHostAddress();
                if (host != null && !host.isEmpty()) {
                    if (sb.length() > 0) sb.append(',');
                    sb.append(host);
                }
            }
            if (sb.length() > 0) {
                android.system.Os.setenv("FCL_DNS_SERVERS", sb.toString(), true);
            }
        } catch (Throwable ignored) {
        }
    }

    private void startLogTailer() {
        if (logTailRunning) {
            return;
        }
        logTailRunning = true;
        final java.io.File logFile = new java.io.File(getFilesDir(), "game/logs/latest.log");
        Thread t = new Thread(() -> {
            long pos = 0L;
            while (logTailRunning && !isFinishing() && !isDestroyed()) {
                try {
                    if (logFile.exists()) {
                        long len = logFile.length();
                        if (len < pos) {
                            pos = 0L; // log rotated/recreated
                        } else if (pos == 0L && len > 16384L) {
                            pos = len - 16384L; // skip very old lines on initial attach
                        }
                        if (len > pos) {
                            try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(logFile, "r")) {
                                raf.seek(pos);
                                int toRead = (int) Math.min(len - pos, 65536L);
                                byte[] buf = new byte[toRead];
                                int read = raf.read(buf, 0, toRead);
                                if (read > 0) {
                                    pos += read;
                                    final String chunk = new String(buf, 0, read, java.nio.charset.StandardCharsets.UTF_8);
                                    if (gameMenu != null) {
                                        gameMenu.appendHorizonLog(chunk);
                                    }
                                }
                            }
                        }
                    }
                    Thread.sleep(300L);
                } catch (InterruptedException ie) {
                    break;
                } catch (Throwable ignored) {
                    try {
                        Thread.sleep(500L);
                    } catch (InterruptedException ie) {
                        break;
                    }
                }
            }
        }, "horizon-log-tailer");
        t.setDaemon(true);
        t.start();
    }

    public static void toggleKeyboardFromFcl() {
        HorizonActivity act = activeInstance;
        if (act != null && !act.isFinishing() && !act.isDestroyed()) {
            act.runOnUiThread(() -> {
                boolean show = !act.fclKeyboardForced && !act.keyboardShown;
                act.fclKeyboardForced = show;
                act.keyboard(show);
            });
        }
    }

    public void onCursorModeChanged(int mode) {
        runOnUiThread(() -> {
            if (gameMenu != null) {
                gameMenu.onCursorModeChange(mode);
            }
        });
    }

    public void audioWrite(byte[] pcmBytes, int len) {
        if (len <= 0 || pcmBytes == null) {
            return;
        }
        android.media.AudioTrack track;
        synchronized (audioLock) {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (audioTrack == null) {
                int minBuf = android.media.AudioTrack.getMinBufferSize(
                        44100,
                        android.media.AudioFormat.CHANNEL_OUT_STEREO,
                        android.media.AudioFormat.ENCODING_PCM_16BIT);
                int bufSize = Math.max(minBuf, 8192);
                audioTrack = new android.media.AudioTrack.Builder()
                        .setAudioAttributes(new android.media.AudioAttributes.Builder()
                                .setUsage(android.media.AudioAttributes.USAGE_GAME)
                                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build())
                        .setAudioFormat(new android.media.AudioFormat.Builder()
                                .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(44100)
                                .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_STEREO)
                                .build())
                        .setBufferSizeInBytes(bufSize)
                        .setTransferMode(android.media.AudioTrack.MODE_STREAM)
                        .build();
                if (audioTrack.getState() == android.media.AudioTrack.STATE_INITIALIZED) {
                    audioTrack.play();
                }
            }
            track = audioTrack;
        }
        if (track != null && track.getState() == android.media.AudioTrack.STATE_INITIALIZED) {
            try {
                track.write(pcmBytes, 0, len, android.media.AudioTrack.WRITE_BLOCKING);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (activeInstance == this) {
            activeInstance = null;
        }
        logTailRunning = false;
        com.tungsten.fclauncher.bridge.FCLBridge.horizonSink = null;
        if (splashHandler != null) {
            splashHandler.removeCallbacksAndMessages(null);
            splashHandler = null;
        }
        if (splashOverlay != null) {
            try {
                getWindowManager().removeViewImmediate(splashOverlay);
            } catch (Throwable ignored) {
            }
            splashOverlay = null;
        }
        if (overlayAttached && gameMenu != null) {
            try {
                getWindowManager().removeViewImmediate(gameMenu.getLayout());
            } catch (Throwable ignored) {
            }
            overlayAttached = false;
        }
        synchronized (audioLock) {
            if (audioTrack != null) {
                try {
                    audioTrack.stop();
                    audioTrack.release();
                } catch (Throwable ignored) {
                }
                audioTrack = null;
            }
        }
        super.onDestroy();
    }

    @Override
    public ClassLoader getClassLoader() {
        if (pluginClassLoader != null) {
            return pluginClassLoader;
        }
        return super.getClassLoader();
    }

    @Override
    protected void onCreate(Bundle state) {
        activeInstance = this;
        try {
            Intent launchIntent = getIntent();
            if (launchIntent != null) {
                String mcVer = launchIntent.getStringExtra("horizon_mc_version");
                if (mcVer != null && !mcVer.isEmpty()) {
                    activeMcVersion = mcVer;
                }
                String pluginSo = launchIntent.getStringExtra("horizon_plugin_so");
                if (pluginSo != null && !pluginSo.isEmpty() && new java.io.File(pluginSo).isFile()) {
                    activePluginSo = pluginSo;
                }
            }
            java.io.File serverJar = new java.io.File(getFilesDir(), "launcher/server-jars/" + activeMcVersion + ".jar");
            if (serverJar.isFile()) {
                android.system.Os.setenv("HORIZON_SERVER_JAR", serverJar.getAbsolutePath(), true);
                android.util.Log.i("HorizonActivity", "Exported HORIZON_SERVER_JAR=" + serverJar.getAbsolutePath());
            }
            if (activePluginSo != null) {
                final String resolvedSo = activePluginSo;
                final ClassLoader parent = super.getClassLoader();
                pluginClassLoader = new dalvik.system.BaseDexClassLoader("", null, new java.io.File(resolvedSo).getParent(), parent) {
                    @Override
                    public String findLibrary(String name) {
                        if ("horizon".equals(name) || "horizon_android".equals(name)) {
                            return resolvedSo;
                        }
                        return super.findLibrary(name);
                    }
                };
                System.load(resolvedSo);
                android.util.Log.i("HorizonActivity", "Loaded Horizon plugin engine " + activeMcVersion + " from " + resolvedSo);
            } else {
                System.loadLibrary("horizon");
                android.util.Log.i("HorizonActivity", "Loaded bundled Horizon engine (" + activeMcVersion + ")");
            }
        } catch (Throwable t) {
            android.util.Log.e("HorizonActivity", "Failed to load Horizon plugin engine, falling back to bundled 26.3", t);
            activePluginSo = null;
            pluginClassLoader = null;
            try {
                System.loadLibrary("horizon");
            } catch (Throwable ignored) {
            }
        }
        exportActiveDnsServers();
        final Thread.UncaughtExceptionHandler prevHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                java.io.File dir = new java.io.File(getFilesDir(), "launcher");
                dir.mkdirs();
                java.io.StringWriter sw = new java.io.StringWriter();
                throwable.printStackTrace(new java.io.PrintWriter(sw));
                try (java.io.FileWriter fw = new java.io.FileWriter(new java.io.File(dir, "last-crash.txt"))) {
                    fw.write("JAVA CRASH (" + thread.getName() + "): " + sw.toString());
                }
            } catch (Throwable ignored) {
            }
            if (prevHandler != null) {
                prevHandler.uncaughtException(thread, throwable);
            }
        });
        com.tungsten.fcllibrary.component.theme.ThemeEngine.getInstance().setupThemeEngine(this);
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            getWindow().setAttributes(lp);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        com.mio.util.DisplayUtil.updateWindowSize(this);
        com.tungsten.fclauncher.utils.FCLPath.loadPaths(this);
        com.tungsten.fclauncher.bridge.FCLBridge.FORCE_RESOLUTION = false;
        sink = new TextSink(this);
        addContentView(sink, new ViewGroup.LayoutParams(1, 1));
        String controllerId = getIntent() != null ? getIntent().getStringExtra("controller") : null;
        horizonBridge = new HorizonFclBridge(this, controllerId);
        gameMenu = new com.tungsten.fcl.control.GameMenu();
        gameMenu.setup(this, horizonBridge);
        getWindow().getDecorView().post(() -> {
            if (isFinishing() || isDestroyed() || overlayAttached || gameMenu == null) {
                return;
            }
            try {
                WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                        android.graphics.PixelFormat.TRANSLUCENT);
                params.token = getWindow().getDecorView().getWindowToken();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                }
                getWindowManager().addView(gameMenu.getLayout(), params);
                overlayAttached = true;
                startLogTailer();
                attachSplashOverlay();
            } catch (Throwable t) {
                try {
                    java.io.File dir = new java.io.File(getFilesDir(), "launcher");
                    dir.mkdirs();
                    java.io.StringWriter sw = new java.io.StringWriter();
                    t.printStackTrace(new java.io.PrintWriter(sw));
                    try (java.io.FileWriter fw = new java.io.FileWriter(new java.io.File(dir, "last-crash.txt"))) {
                        fw.write("OVERLAY ERROR: " + sw.toString());
                    }
                } catch (Throwable ignored) {
                }
            }
        });
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().getDecorView().setOnApplyWindowInsetsListener((view, insets) -> {
                boolean shown = insets.isVisible(WindowInsets.Type.ime());
                if (shown != keyboardShown) {
                    keyboardShown = shown;
                    if (!shown) {
                        fclKeyboardForced = false;
                    }
                    setOverlayImeHidden(shown);
                    nativeKeyboard(shown);
                }
                return view.onApplyWindowInsets(insets);
            });
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> nativeKey(3));
        }
        immersive();
    }

    @Override
    protected void onResume() {
        super.onResume();
        immersive();
        if (gameMenu != null) {
            gameMenu.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (gameMenu != null) {
            gameMenu.onPause();
        }
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        nativeKey(3);
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            immersive();
        }
    }

    private void immersive() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    public String platform(String op, String arg) {
        switch (op) {
            case "clipboard_get":
                return clipboard();
            case "clipboard_set":
                runOnUiThread(() -> {
                    ClipboardManager manager = getSystemService(ClipboardManager.class);
                    if (manager != null) {
                        manager.setPrimaryClip(ClipData.newPlainText("Horizon", arg));
                    }
                });
                return null;
            case "open_url":
                runOnUiThread(() -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(arg))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (RuntimeException e) {
                        Toast.makeText(this, arg, Toast.LENGTH_LONG).show();
                    }
                });
                return null;
            case "keyboard": {
                final boolean show = arg.equals("1");
                runOnUiThread(() -> {
                    if (!show && fclKeyboardForced) {
                        return;
                    }
                    keyboard(show);
                });
                return null;
            }
            case "gyroscope":
                runOnUiThread(() -> gyroscope(arg.equals("1")));
                return null;
            case "toast":
                runOnUiThread(() -> Toast.makeText(this, arg, Toast.LENGTH_LONG).show());
                return null;
            case "vibrate":
                vibrate(Integer.parseInt(arg));
                return null;
            case "native_lib_dir":
                return getApplicationInfo().nativeLibraryDir;
            case "files_dir":
                return getFilesDir().getAbsolutePath();
            case "external_dir": {
                java.io.File dir = getExternalFilesDir(null);
                return dir == null ? null : dir.getAbsolutePath();
            }
            case "total_memory": {
                ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
                getSystemService(ActivityManager.class).getMemoryInfo(info);
                return Long.toString(info.totalMem);
            }
            case "insets":
                return insets();
            case "density":
                return Float.toString(getResources().getDisplayMetrics().density);
            case "dark":
                return (getResources().getConfiguration().uiMode
                        & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                        == android.content.res.Configuration.UI_MODE_NIGHT_YES ? "1" : "0";
            case "language":
                return java.util.Locale.getDefault().toLanguageTag();
            case "save_document": {
                int cut = arg.indexOf('\n');
                String name = arg.substring(0, cut);
                String text = arg.substring(cut + 1);
                runOnUiThread(() -> saveDocument(name, text));
                return null;
            }
            case "open_documents":
                runOnUiThread(this::openDocuments);
                return null;
            case "version_code":
                try {
                    return Long.toString(getPackageManager()
                            .getPackageInfo(getPackageName(), 0).getLongVersionCode());
                } catch (android.content.pm.PackageManager.NameNotFoundException e) {
                    return null;
                }
            case "install_update":
                runOnUiThread(() -> Toast.makeText(this,
                        "Vui lòng cập nhật thông qua Fold Craft Launcher", Toast.LENGTH_LONG).show());
                return null;
            case "model":
                return Build.MANUFACTURER + " " + Build.MODEL + " (Android " + Build.VERSION.RELEASE + ")";
            default:
                return null;
        }
    }

    private String clipboard() {
        ClipboardManager manager = getSystemService(ClipboardManager.class);
        if (manager == null || !manager.hasPrimaryClip()) {
            return "";
        }
        ClipData clip = manager.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            return "";
        }
        CharSequence text = clip.getItemAt(0).coerceToText(this);
        return text == null ? "" : text.toString();
    }

    private void gyroscope(boolean on) {
        SensorManager sensors = getSystemService(SensorManager.class);
        if (sensors == null) {
            return;
        }
        if (gyroscope != null) {
            sensors.unregisterListener(gyroscope);
            gyroscope = null;
        }
        Sensor sensor = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        if (!on || sensor == null) {
            return;
        }
        gyroscope = new SensorEventListener() {
            private long last;

            @Override
            public void onSensorChanged(SensorEvent event) {
                if (last != 0) {
                    float seconds = (event.timestamp - last) / 1e9f;
                    float sign = getWindowManager().getDefaultDisplay().getRotation()
                            == android.view.Surface.ROTATION_270 ? -1f : 1f;
                    nativeGyro(sign * event.values[0] * seconds, sign * event.values[1] * seconds);
                }
                last = event.timestamp;
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
            }
        };
        sensors.registerListener(gyroscope, sensor, SensorManager.SENSOR_DELAY_GAME);
    }

    private void vibrate(int millis) {
        Vibrator vibrator = getSystemService(Vibrator.class);
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    private String insets() {
        if (Build.VERSION.SDK_INT < 28) {
            return "0,0,0,0";
        }
        WindowInsets insets = getWindow().getDecorView().getRootWindowInsets();
        DisplayCutout cutout = insets == null ? null : insets.getDisplayCutout();
        if (cutout == null) {
            return "0,0,0,0";
        }
        return cutout.getSafeInsetLeft() + "," + cutout.getSafeInsetTop() + ","
                + cutout.getSafeInsetRight() + "," + cutout.getSafeInsetBottom();
    }

    private void saveDocument(String name, String text) {
        toSave = text;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(name.endsWith(".json") ? "application/json" : "text/plain")
                .putExtra(Intent.EXTRA_TITLE, name);
        startActivityForResult(intent, SAVE_DOCUMENT);
    }

    private void openDocuments() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, OPEN_DOCUMENTS);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) {
            return;
        }
        if (request == SAVE_DOCUMENT && data.getData() != null && toSave != null) {
            try (java.io.OutputStream out =
                    getContentResolver().openOutputStream(data.getData(), "wt")) {
                out.write(toSave.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
            } catch (java.io.IOException | RuntimeException e) {
                Toast.makeText(this, "Not saved: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
            toSave = null;
        } else if (request == OPEN_DOCUMENTS) {
            java.util.List<Uri> uris = new java.util.ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    uris.add(data.getClipData().getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            for (Uri uri : uris) {
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    byte[] bytes = new byte[4 << 20];
                    int length = 0;
                    for (int n; length < bytes.length
                            && (n = in.read(bytes, length, bytes.length - length)) > 0; ) {
                        length += n;
                    }
                    nativePicked(displayName(uri),
                            new String(bytes, 0, length, java.nio.charset.StandardCharsets.UTF_8));
                } catch (java.io.IOException | RuntimeException e) {
                    nativePicked(displayName(uri), "");
                }
            }
        }
    }

    private String displayName(Uri uri) {
        try (android.database.Cursor c = getContentResolver().query(uri,
                new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                return c.getString(0);
            }
        } catch (RuntimeException e) {
            // ignore
        }
        String last = uri.getLastPathSegment();
        return last == null ? "file" : last;
    }

    private void attachSplashOverlay() {
        if (isFinishing() || isDestroyed() || splashOverlay != null) {
            return;
        }
        launchStartMs = System.currentTimeMillis();
        float d = getResources().getDisplayMetrics().density;
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(android.graphics.Color.argb(235, 16, 18, 24));

        android.widget.LinearLayout card = new android.widget.LinearLayout(this);
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        card.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        int padH = (int) (28 * d);
        int padV = (int) (22 * d);
        card.setPadding(padH, padV, padH, padV);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.rgb(28, 31, 40));
        bg.setCornerRadius(20 * d);
        bg.setStroke((int) d, android.graphics.Color.argb(48, 255, 255, 255));
        card.setBackground(bg);

        android.widget.ProgressBar spinner = new android.widget.ProgressBar(this);
        spinner.setIndeterminate(true);
        card.addView(spinner);

        android.widget.TextView title = new android.widget.TextView(this);
        title.setText("Đang khởi động Horizon (MC " + activeMcVersion + ")");
        title.setTextColor(android.graphics.Color.WHITE);
        title.setTextSize(16f);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setPadding(0, (int) (14 * d), 0, (int) (4 * d));
        card.addView(title);

        android.widget.TextView sub = new android.widget.TextView(this);
        sub.setText("Đang tải tài nguyên & khởi tạo đồ họa...");
        sub.setTextColor(android.graphics.Color.argb(190, 210, 215, 230));
        sub.setTextSize(12.5f);
        card.addView(sub);

        android.widget.FrameLayout.LayoutParams cardLp = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER);
        root.addView(card, cardLp);

        try {
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    android.graphics.PixelFormat.TRANSLUCENT);
            params.token = getWindow().getDecorView().getWindowToken();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }
            getWindowManager().addView(root, params);
            splashOverlay = root;
            startSplashWatcher(sub);
        } catch (Throwable ignored) {
        }
    }

    private void startSplashWatcher(android.widget.TextView statusView) {
        splashHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        final java.io.File logFile = new java.io.File(getFilesDir(), "game/logs/latest.log");
        final Runnable poll = new Runnable() {
            @Override
            public void run() {
                if (splashOverlay == null || isFinishing() || isDestroyed()) {
                    return;
                }
                long elapsed = System.currentTimeMillis() - launchStartMs;
                if (elapsed > 25000L) {
                    dismissSplashOverlay();
                    return;
                }
                try {
                    if (logFile.isFile() && logFile.lastModified() >= launchStartMs - 1500L) {
                        long len = logFile.length();
                        if (len > 0) {
                            int toRead = (int) Math.min(len, 16384L);
                            try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(logFile, "r")) {
                                raf.seek(len - toRead);
                                byte[] buf = new byte[toRead];
                                raf.readFully(buf);
                                String tail = new String(buf, java.nio.charset.StandardCharsets.UTF_8);
                                if (tail.contains("Horizon: first frame after")) {
                                    dismissSplashOverlay();
                                    return;
                                } else if (tail.contains("Horizon: world renderer ready")) {
                                    statusView.setText("Đang mở menu Minecraft...");
                                } else if (tail.contains("Horizon: loading the title artwork")) {
                                    statusView.setText("Đang tải giao diện trò chơi...");
                                } else if (tail.contains("Horizon: resources loaded")) {
                                    statusView.setText("Đang chuẩn bị trình kết xuất đồ họa...");
                                }
                            }
                        }
                    }
                } catch (Throwable ignored) {
                }
                if (splashHandler != null) {
                    splashHandler.postDelayed(this, 250L);
                }
            }
        };
        splashHandler.postDelayed(poll, 300L);
    }

    private void dismissSplashOverlay() {
        View view = splashOverlay;
        if (view == null) {
            return;
        }
        splashOverlay = null;
        if (splashHandler != null) {
            splashHandler.removeCallbacksAndMessages(null);
            splashHandler = null;
        }
        view.animate().alpha(0f).setDuration(220L).withEndAction(() -> {
            try {
                getWindowManager().removeViewImmediate(view);
            } catch (Throwable ignored) {
            }
        }).start();
    }

    private void setOverlayImeHidden(boolean hidden) {
        if (!overlayAttached || gameMenu == null) {
            return;
        }
        View layout = gameMenu.getLayout();
        if (layout == null) {
            return;
        }
        layout.setVisibility(hidden ? View.GONE : View.VISIBLE);
        try {
            WindowManager.LayoutParams lp = (WindowManager.LayoutParams) layout.getLayoutParams();
            if (lp != null) {
                int newFlags = hidden
                        ? (lp.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                        : (lp.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
                if (newFlags != lp.flags) {
                    lp.flags = newFlags;
                    getWindowManager().updateViewLayout(layout, lp);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void keyboard(boolean show) {
        setOverlayImeHidden(show);
        InputMethodManager manager = getSystemService(InputMethodManager.class);
        if (manager == null) {
            return;
        }
        if (show) {
            sink.setFocusableInTouchMode(true);
            sink.requestFocus();
            manager.restartInput(sink);
            sink.post(() -> {
                if (Build.VERSION.SDK_INT >= 30) {
                    WindowInsetsController controller = getWindow().getInsetsController();
                    if (controller != null) {
                        controller.show(WindowInsets.Type.ime());
                    }
                }
                manager.showSoftInput(sink, 0);
            });
        } else {
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController controller = getWindow().getInsetsController();
                if (controller != null) {
                    controller.hide(WindowInsets.Type.ime());
                }
            }
            manager.hideSoftInputFromWindow(sink.getWindowToken(), 0);
            sink.clearFocus();
        }
    }

    static final class TextSink extends View {
        TextSink(Context context) {
            super(context);
            setFocusable(true);
        }

        @Override
        public boolean onCheckIsTextEditor() {
            return true;
        }

        @Override
        public InputConnection onCreateInputConnection(EditorInfo info) {
            // Do not set TYPE_TEXT_FLAG_NO_SUGGESTIONS: Vietnamese Telex IMEs (Gboard, Laban Key,
            // Samsung/OriginOS keyboards) rely on composition & word context to apply tone marks.
            info.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT;
            info.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN
                    | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                    | EditorInfo.IME_ACTION_DONE;
            return new Connection(this);
        }
    }

    static final class Connection extends BaseInputConnection {
        private static final int MAX_BUFFER = 256;
        private final StringBuilder buffer = new StringBuilder();
        private String composing = "";

        Connection(View view) {
            super(view, false);
        }

        private void appendToBuffer(String s) {
            if (s.isEmpty()) {
                return;
            }
            buffer.append(s);
            if (buffer.length() > MAX_BUFFER) {
                int drop = buffer.length() - MAX_BUFFER;
                if (drop < buffer.length() && Character.isLowSurrogate(buffer.charAt(drop))) {
                    drop++;
                }
                buffer.delete(0, drop);
            }
        }

        private void deleteFromBuffer(int charCount) {
            int remove = Math.min(charCount, buffer.length());
            if (remove > 0) {
                buffer.delete(buffer.length() - remove, buffer.length());
            }
        }

        private void deleteCodePointsFromBuffer(int codePoints) {
            int pos = buffer.length();
            int left = codePoints;
            while (left > 0 && pos > 0) {
                pos = Character.offsetByCodePoints(buffer, pos, -1);
                left--;
            }
            if (pos < buffer.length()) {
                buffer.delete(pos, buffer.length());
            }
        }

        private void replaceComposing(String text) {
            int same = 0;
            int max = Math.min(composing.length(), text.length());
            while (same < max) {
                int cp1 = composing.codePointAt(same);
                int cp2 = text.codePointAt(same);
                if (cp1 != cp2) {
                    break;
                }
                same += Character.charCount(cp1);
            }
            int delChars = composing.length() - same;
            int delCodePoints = composing.codePointCount(same, composing.length());
            if (delChars > 0) {
                deleteFromBuffer(delChars);
                for (int i = 0; i < delCodePoints; i++) {
                    nativeKey(1);
                }
            }
            if (same < text.length()) {
                String added = text.substring(same);
                appendToBuffer(added);
                nativeText(added);
            }
            composing = text;
        }

        @Override
        public CharSequence getTextBeforeCursor(int n, int flags) {
            if (n <= 0 || buffer.length() == 0) {
                return "";
            }
            int start = Math.max(0, buffer.length() - n);
            if (start > 0 && Character.isLowSurrogate(buffer.charAt(start))) {
                start--;
            }
            return buffer.substring(start);
        }

        @Override
        public CharSequence getTextAfterCursor(int n, int flags) {
            return "";
        }

        @Override
        public boolean setComposingText(CharSequence text, int position) {
            replaceComposing(text != null ? text.toString() : "");
            return true;
        }

        @Override
        public boolean setComposingRegion(int start, int end) {
            return true;
        }

        @Override
        public boolean finishComposingText() {
            composing = "";
            return true;
        }

        @Override
        public boolean commitText(CharSequence text, int position) {
            replaceComposing(text != null ? text.toString() : "");
            composing = "";
            return true;
        }

        @Override
        public boolean deleteSurroundingText(int before, int after) {
            composing = "";
            if (before > 0) {
                int actualStart = Math.max(0, buffer.length() - before);
                int codePoints = buffer.codePointCount(actualStart, buffer.length());
                deleteFromBuffer(before);
                int sendCount = codePoints > 0 ? codePoints : before;
                for (int i = 0; i < sendCount; i++) {
                    nativeKey(1);
                }
            }
            return true;
        }

        @Override
        public boolean deleteSurroundingTextInCodePoints(int before, int after) {
            composing = "";
            if (before > 0) {
                deleteCodePointsFromBuffer(before);
                for (int i = 0; i < before; i++) {
                    nativeKey(1);
                }
            }
            return true;
        }

        @Override
        public boolean sendKeyEvent(KeyEvent event) {
            if (event.getAction() != KeyEvent.ACTION_DOWN) {
                return true;
            }
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_DEL:
                    composing = "";
                    deleteCodePointsFromBuffer(1);
                    nativeKey(1);
                    break;
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    composing = "";
                    buffer.setLength(0);
                    nativeKey(2);
                    break;
                default:
                    int c = event.getUnicodeChar();
                    if (c != 0) {
                        String s = new String(Character.toChars(c));
                        appendToBuffer(s);
                        nativeText(s);
                    }
            }
            return true;
        }

        @Override
        public boolean performEditorAction(int action) {
            composing = "";
            buffer.setLength(0);
            nativeKey(2);
            return true;
        }
    }
}
