package io.github.alexandrealan.webkiosk;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The whole config file: one or more pages to show, and how to move between them. Parsing is
 * strict so a typo in config.json fails loudly (in the log) instead of silently opening the wrong
 * page.
 */
public final class KioskConfig {
    /** One page: its URL, how zoomed in or out it needs to be, and whether it auto-scrolls. */
    public static final class Page {
        public final String url;
        public final int zoomPercent;
        public final int scrollSeconds;

        Page(String url, int zoomPercent, int scrollSeconds) {
            this.url = url;
            this.zoomPercent = zoomPercent;
            this.scrollSeconds = scrollSeconds;
        }
    }

    public final List<Page> pages;
    public final int refreshSeconds;
    public final int rotateSeconds;

    private KioskConfig(List<Page> pages, int refreshSeconds, int rotateSeconds) {
        this.pages = pages;
        this.refreshSeconds = refreshSeconds;
        this.rotateSeconds = rotateSeconds;
    }

    /** @throws IllegalArgumentException when the JSON is not a usable config. */
    public static KioskConfig parse(String json) {
        JSONObject o;
        try {
            o = new JSONObject(json);
        } catch (JSONException e) {
            throw new IllegalArgumentException("not valid JSON: " + e.getMessage());
        }

        List<Page> pages = new ArrayList<>();
        JSONArray pagesArray = o.optJSONArray("pages");
        if (pagesArray != null) {
            for (int i = 0; i < pagesArray.length(); i++) {
                JSONObject p = pagesArray.optJSONObject(i);
                if (p == null) throw new IllegalArgumentException("\"pages\"[" + i + "] is not an object");
                pages.add(new Page(requireUrl(p, "pages[" + i + "].url"), parseZoom(p), parseScrollSeconds(p)));
            }
        } else {
            // A single page, same as before: "url" and "zoom" at the top level.
            pages.add(new Page(requireUrl(o, "url"), parseZoom(o), parseScrollSeconds(o)));
        }
        if (pages.isEmpty()) throw new IllegalArgumentException("\"pages\" is empty");

        int refresh = o.optInt("refresh_seconds", 0);
        if (refresh < 0) refresh = 0;

        // How long each page stays up before moving to the next one. Only meaningful with more than
        // one page; a single page never rotates, no matter what this says.
        int rotate = o.optInt("rotate_seconds", 60);
        if (rotate < 5) rotate = 5;

        return new KioskConfig(pages, refresh, rotate);
    }

    private static String requireUrl(JSONObject o, String field) {
        String url = o.optString("url", "").trim();
        if (url.isEmpty()) throw new IllegalArgumentException("\"" + field + "\" is missing or empty");
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new IllegalArgumentException("\"" + field + "\" must start with http:// or https://");
        }
        return url;
    }

    private static int parseZoom(JSONObject o) {
        // Many dashboards (Grafana included) scroll a container of their own rather than the page
        // itself, so there is no reliable way to measure "does it all fit" from outside that
        // container and shrink it automatically. A manual percentage is less clever but it is
        // predictable: try 100, and if the bottom is cut off on the real screen, lower it.
        int zoom = o.optInt("zoom", 100);
        if (zoom < 10) zoom = 10;
        if (zoom > 200) zoom = 200;
        return zoom;
    }

    private static int parseScrollSeconds(JSONObject o) {
        // A page with many repeated panels (one row per server, say) does not fit a screen at any
        // readable zoom - this pages down through it on its own instead, like someone pressing Page
        // Down on the remote. 0 (the default) means no auto-scroll: the page stays put.
        int s = o.optInt("scroll_seconds", 0);
        if (s < 0) s = 0;
        if (s > 0 && s < 2) s = 2;
        return s;
    }
}
