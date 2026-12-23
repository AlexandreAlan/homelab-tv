package io.github.alexandrealan.webkiosk;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.List;

/**
 * One or more pages, full screen, like the notebook it replaces: a WebView pointed at whatever
 * config.json says, moving to the next page on its own timer when there is more than one - this
 * add-on's own rotation, not a dependency on the page's own "playlist" feature (if it even has
 * one). Remote's OK/Center jumps to the next page right away; Back exits, same as any other app.
 * No navigation chrome, no address bar: this is a kiosk, not a browser.
 */
public class MainActivity extends Activity {
    private WebView webView;
    private TextView notConfigured;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private List<KioskConfig.Page> pages;
    private int pageIndex;
    private int refreshSeconds;
    private int rotateSeconds;
    private int zoomPercent = 100;
    private int scrollSeconds;

    private final Runnable rotate = new Runnable() {
        @Override
        public void run() {
            if (pages == null || pages.size() < 2) return;
            pageIndex = (pageIndex + 1) % pages.size();
            showCurrentPage();
            handler.postDelayed(this, rotateSeconds * 1000L);
        }
    };
    private final Runnable singlePageReload = new Runnable() {
        @Override
        public void run() {
            if (webView != null) webView.reload();
            if (refreshSeconds > 0) handler.postDelayed(this, refreshSeconds * 1000L);
        }
    };
    // A page with too many repeated panels to all fit at a readable zoom pages itself down instead.
    // WebView does not forward a synthetic Page Down key the way a real keyboard would, so this
    // finds whatever element on the page actually scrolls - the window itself, or (as with Grafana)
    // some inner <div> of the dashboard's own - by looking for the biggest overflow:auto/scroll
    // area, and advances that by roughly one screenful, wrapping back to the top once it runs out.
    // This add-on never needs to know that page's own layout or class names for this to work.
    private static final String SCROLL_DOWN_JS =
            "(function(){function scrollable(){var best=null,room=0;"
            + "var all=document.querySelectorAll('*');"
            + "for(var i=0;i<all.length;i++){var e=all[i],s=getComputedStyle(e);"
            + "if((s.overflowY==='auto'||s.overflowY==='scroll')&&e.scrollHeight>e.clientHeight+40){"
            + "var r=e.scrollHeight-e.clientHeight;if(r>room){room=r;best=e;}}}"
            + "return best;}"
            + "var el=scrollable();"
            + "if(el){var step=el.clientHeight*0.9,max=el.scrollHeight-el.clientHeight,next=el.scrollTop+step;"
            + "el.scrollTop=next>max?0:next;}"
            + "else{var step2=window.innerHeight*0.9,max2=document.documentElement.scrollHeight-window.innerHeight,"
            + "next2=(window.scrollY||document.documentElement.scrollTop)+step2;"
            + "window.scrollTo(0,next2>max2?0:next2);}"
            + "})();";
    private final Runnable autoScroll = new Runnable() {
        @Override
        public void run() {
            if (webView == null || scrollSeconds <= 0) return;
            webView.evaluateJavascript(SCROLL_DOWN_JS, null);
            handler.postDelayed(this, scrollSeconds * 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        // Wide viewport + overview mode fits the whole dashboard on screen instead of cropping it;
        // bumping textZoom on top of that breaks pixel-sized panel layouts, so leave text at 100%
        // and rely on each page's own "zoom" in config.json instead.
        webView.getSettings().setLoadWithOverviewMode(true);
        webView.getSettings().setUseWideViewPort(true);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                // CSS zoom, not WebView's own textZoom: textZoom only resizes text and breaks
                // pixel-sized dashboard panels, while this shrinks (or grows) the whole page, panels
                // included, the same way Ctrl/Cmd and - does in a desktop browser. Re-applied once
                // more shortly after: some dashboards reset inline styles once their own data and
                // panels finish loading, after the page itself has already fired "finished".
                String js = "document.body.style.zoom='" + zoomPercent + "%';";
                view.evaluateJavascript(js, null);
                handler.postDelayed(() -> view.evaluateJavascript(js, null), 1500);
            }
        });
        root.addView(webView);

        notConfigured = new TextView(this);
        notConfigured.setTextColor(Color.WHITE);
        notConfigured.setTextSize(18);
        notConfigured.setGravity(Gravity.CENTER);
        notConfigured.setPadding(px(48), px(48), px(48), px(48));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        root.addView(notConfigured, tp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ConfigStore store = new ConfigStore(this);
        store.importPushed();
        KioskConfig config = store.load();
        handler.removeCallbacks(rotate);
        handler.removeCallbacks(singlePageReload);
        handler.removeCallbacks(autoScroll);
        if (config == null) {
            webView.setVisibility(View.GONE);
            notConfigured.setVisibility(View.VISIBLE);
            notConfigured.setText(getString(R.string.not_configured_title) + "\n\n" + getString(R.string.not_configured_detail));
            return;
        }
        notConfigured.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
        pages = config.pages;
        pageIndex = 0;
        refreshSeconds = config.refreshSeconds;
        rotateSeconds = config.rotateSeconds;
        showCurrentPage();
        if (pages.size() > 1) {
            handler.postDelayed(rotate, rotateSeconds * 1000L);
        } else if (refreshSeconds > 0) {
            handler.postDelayed(singlePageReload, refreshSeconds * 1000L);
        }
    }

    private void showCurrentPage() {
        KioskConfig.Page page = pages.get(pageIndex);
        zoomPercent = page.zoomPercent;
        scrollSeconds = page.scrollSeconds;
        handler.removeCallbacks(autoScroll);
        webView.loadUrl(page.url);
        webView.requestFocus();
        if (scrollSeconds > 0) handler.postDelayed(autoScroll, scrollSeconds * 1000L);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(rotate);
        handler.removeCallbacks(singlePageReload);
        handler.removeCallbacks(autoScroll);
        super.onPause();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)
                && webView.getVisibility() == View.VISIBLE) {
            if (pages != null && pages.size() > 1) {
                handler.removeCallbacks(rotate);
                rotate.run();
            } else {
                webView.reload();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private int px(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
