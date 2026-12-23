package io.github.alexandrealan.webkiosk;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Where config.json lives on the TV. A copy pushed over ADB lands in the app's external files
 * folder (or arrives through ConfigProvider on firmware that locks the shell out of that folder);
 * importPushed() validates it, keeps it in private storage and deletes the pushed copy.
 */
public final class ConfigStore {
    static final String TAG = "WebKiosk";
    private static final String NAME = "config.json";

    private final Context context;

    public ConfigStore(Context context) {
        this.context = context.getApplicationContext();
    }

    /** The stored config, or null when none has been imported yet or it no longer parses. */
    public KioskConfig load() {
        File f = new File(context.getFilesDir(), NAME);
        if (!f.isFile()) return null;
        try {
            return KioskConfig.parse(read(f));
        } catch (IOException | IllegalArgumentException e) {
            Log.w(TAG, "config unreadable: " + e.getMessage());
            return null;
        }
    }

    /** Imports a pushed config.json, if there is one. True when one was imported. */
    public boolean importPushed() {
        File dir = context.getExternalFilesDir(null);
        File pushed = dir == null ? null : new File(dir, NAME);
        if (pushed == null || !pushed.isFile()) return false;
        try {
            return importJson(read(pushed));
        } catch (IOException e) {
            Log.w(TAG, "pushed config unreadable: " + e.getMessage());
            return false;
        } finally {
            if (!pushed.delete()) Log.w(TAG, "could not delete the pushed config");
        }
    }

    /** Validates and stores a config file's text. */
    public boolean importJson(String json) {
        try {
            KioskConfig.parse(json);
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "pushed config rejected: " + e.getMessage());
            return false;
        }
        try (FileOutputStream out = new FileOutputStream(new File(context.getFilesDir(), NAME))) {
            out.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w(TAG, "could not store config: " + e.getMessage());
            return false;
        }
        Log.i(TAG, "config imported");
        return true;
    }

    private static String read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }
}
