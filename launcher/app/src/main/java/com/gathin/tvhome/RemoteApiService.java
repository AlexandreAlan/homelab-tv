package com.gathin.tvhome;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.IBinder;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Small HTTP server for the companion phone app/PWA on the same Wi-Fi: lets it push a new
 * wallpaper without a cable. Local network only, no auth beyond "on the same LAN" - this is a
 * personal customization, not something meant to be reachable from outside the house.
 */
public class RemoteApiService extends Service {
    private static final String TAG = "RemoteApiService";
    static final int PORT = 8766;

    private Thread serverThread;
    private volatile boolean running;

    private static final String CHANNEL_ID = "remote_api";
    private static final int NOTIFICATION_ID = 1;

    @Override
    public void onCreate() {
        super.onCreate();
        startForeground(NOTIFICATION_ID, buildNotification());
        running = true;
        serverThread = new Thread(this::serve, "RemoteApiServer");
        serverThread.start();
        // Safety net: some firmware is slow or unreliable delivering BOOT_COMPLETED to non-system apps.
        AlarmScheduler.rescheduleIfEnabled(this);
    }

    /**
     * A foreground service survives Android killing background services after the app has been
     * out of focus a while (seen as "Stopping service due to app idle" in logcat) - without this
     * the companion phone app and the Despertador addon stop being able to reach this API.
     */
    private Notification buildNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Controle remoto", NotificationManager.IMPORTANCE_MIN);
        channel.setShowBadge(false);
        nm.createNotificationChannel(channel);
        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Pronto para o celular e o Despertador")
                .setSmallIcon(android.R.drawable.ic_menu_preferences)
                .setOngoing(true)
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void serve() {
        try (ServerSocket server = new ServerSocket(PORT)) {
            while (running) {
                try {
                    Socket client = server.accept();
                    new Thread(() -> handle(client), "RemoteApiClient").start();
                } catch (IOException e) {
                    if (running) Log.w(TAG, "accept failed", e);
                }
            }
        } catch (IOException e) {
            Log.e(TAG, "could not bind port " + PORT, e);
        }
    }

    private void handle(Socket client) {
        try (Socket s = client) {
            InputStream in = s.getInputStream();
            String requestLine = readLine(in);
            if (requestLine == null) return;
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            String method = parts[0];
            String path = parts[1];

            int contentLength = 0;
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                String lower = line.toLowerCase();
                if (lower.startsWith("content-length:")) {
                    contentLength = Integer.parseInt(line.substring(line.indexOf(':') + 1).trim());
                }
            }

            if ("OPTIONS".equals(method)) {
                respondCors(s.getOutputStream());
            } else if ("POST".equals(method) && "/wallpaper".equals(path)) {
                byte[] body = readBody(in, contentLength);
                boolean ok = saveWallpaper(body);
                respond(s.getOutputStream(), ok ? 200 : 500, ok ? "ok" : "failed to save");
            } else if ("GET".equals(method) && "/ping".equals(path)) {
                respond(s.getOutputStream(), 200, "ok");
            } else if ("GET".equals(method) && "/alarm".equals(path)) {
                respondJson(s.getOutputStream(), 200, alarmStatusJson());
            } else if ("POST".equals(method) && "/alarm".equals(path)) {
                byte[] body = readBody(in, contentLength);
                respondJson(s.getOutputStream(), setAlarmFromBody(body) ? 200 : 400, alarmStatusJson());
            } else if ("POST".equals(method) && "/alarm/cancel".equals(path)) {
                AlarmScheduler.cancel(this);
                respondJson(s.getOutputStream(), 200, alarmStatusJson());
            } else {
                respond(s.getOutputStream(), 404, "not found");
            }
        } catch (IOException e) {
            Log.w(TAG, "client handling failed", e);
        }
    }

    private boolean saveWallpaper(byte[] jpeg) {
        if (jpeg == null || jpeg.length == 0) return false;
        File dir = getExternalFilesDir(null);
        if (dir == null) return false;
        File target = new File(dir, "wallpaper.jpg");
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(target))) {
            out.write(jpeg);
        } catch (IOException e) {
            Log.e(TAG, "failed writing wallpaper", e);
            return false;
        }
        bumpSettingsRevision();
        return true;
    }

    /** Same mechanism LauncherSettingsActivity uses: MainActivity.onResume() rebuilds Home when this moves. */
    private void bumpSettingsRevision() {
        SharedPreferences choices = getSharedPreferences("launcher_settings", Context.MODE_PRIVATE);
        choices.edit().putLong("settings_revision", choices.getLong("settings_revision", 0) + 1).apply();
    }

    private boolean setAlarmFromBody(byte[] body) {
        try {
            JSONObject json = new JSONObject(new String(body, StandardCharsets.UTF_8));
            int hour = json.getInt("hour");
            int minute = json.getInt("minute");
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return false;
            AlarmScheduler.set(this, hour, minute);
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    private String alarmStatusJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("enabled", AlarmScheduler.isEnabled(this));
            json.put("hour", AlarmScheduler.hour(this));
            json.put("minute", AlarmScheduler.minute(this));
        } catch (JSONException ignored) {
            // put() on a plain JSONObject with scalar values never throws in practice.
        }
        return json.toString();
    }

    private static void respondJson(OutputStream out, int code, String json) throws IOException {
        byte[] bodyBytes = json.getBytes(StandardCharsets.UTF_8);
        String status = code == 200 ? "OK" : "Bad Request";
        String headers = "HTTP/1.1 " + code + " " + status + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(bodyBytes);
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        boolean any = false;
        while ((c = in.read()) != -1) {
            any = true;
            if (c == '\n') break;
            if (c != '\r') sb.append((char) c);
        }
        if (!any) return null;
        return sb.toString();
    }

    private static byte[] readBody(InputStream in, int length) throws IOException {
        byte[] buf = new byte[length];
        int off = 0;
        while (off < length) {
            int n = in.read(buf, off, length - off);
            if (n < 0) break;
            off += n;
        }
        return buf;
    }

    private static void respondCors(OutputStream out) throws IOException {
        String headers = "HTTP/1.1 204 No Content\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Access-Control-Allow-Methods: POST, GET, OPTIONS\r\n"
                + "Access-Control-Allow-Headers: Content-Type\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private static void respond(OutputStream out, int code, String body) throws IOException {
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        String status = code == 200 ? "OK" : code == 404 ? "Not Found" : "Internal Server Error";
        String headers = "HTTP/1.1 " + code + " " + status + "\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(bodyBytes);
        out.flush();
    }
}
