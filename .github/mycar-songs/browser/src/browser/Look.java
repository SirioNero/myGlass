package browser;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.LocaleList;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * Spotify's page of a search as a web engine of this phone gets it in a language, out of sight as myCar's door has it (a
 * computer's user agent, laid out by hand and never on a screen): its search page without words, each search's words told to
 * its own router (the rows of the one before taken away first, as the door does), then the address with the first words in
 * it. Of each it says only the shape, in the log and on its screen: where the page is (the words only as how long they
 * are), its language, how many rows of songs it has, how the links in them begin, and whether it has what myCar's reader
 * takes for a question whether a person is there. Never the words, never a title. The words come as hex, so that no command
 * line has them.
 *
 *     am start -n org.example.browser/browser.Look --es lang it-IT --es hex (each search's words in UTF-8, as hex, with commas)
 */
public class Look extends Activity {
    private static final String TAG = "Look";
    private static final String SITE = "https://open.spotify.com";
    private static final long POLL_MS = 300;
    /** As long as myCar's door waits for a page's rows (DoorPact.SEARCH_MS). */
    private static final long READ_MS = 12_000;
    private static final long LOAD_MS = 20_000;
    /** Readings the same, with rows, before they are taken for all there is. */
    private static final int SETTLED = 3;
    /** How long the rows of the search before may take to go, as the door waits for them. */
    private static final long CLEAR_MS = 6_000;
    private static final int HOME = 0, CLEAR = 1, ROUTER = 2, WHOLE = 3;

    /**
     * What the page shows, by its shape only: where it is, its language, its rows of songs, how the links in them begin, how
     * many of the rows have a link that begins with /track/ and has words (what myCar's reader of 0.8.5-alpha takes for a
     * song of Spotify: its read.js, the line of spotify), which of the reader's signs of a question whether a person is there
     * the page has (the reader looks at them only where it read no rows), and the frames of a captcha, by host and path.
     */
    private static final String SHAPE = "(function () {"
        + "function part(p) { if (!p) return p;"
        + " if (/^intl-[a-z]{2}(-[a-z0-9]+)?$/i.test(p) || /^(search|tracks|track|artist|artists|album|albums|playlist|playlists|episode|show|genre|section|collection|user)$/.test(p)) return p;"
        + " return '(' + p.length + ')'; }"
        + "function kind(h) { var p; try { p = new URL(h, location.href).pathname; } catch (e) { return 'other'; }"
        + " var m = /^\\/(intl-[a-z]{2}(?:-[a-z0-9]+)?\\/)?(track|artist|album|playlist|episode|show)\\//i.exec(p);"
        + " return m ? '/' + (m[1] || '') + m[2] + '/...' : 'other'; }"
        + "function count(list, into) { for (var i = 0; i < list.length; i++) { var k = kind(list[i].getAttribute('href')); into[k] = (into[k] || 0) + 1; } return into; }"
        + "var rows = document.querySelectorAll('[data-testid=\"tracklist-row\"]'), links = {}, plain = 0;"
        + "for (var i = 0; i < rows.length; i++) { count(rows[i].querySelectorAll('a[href]'), links);"
        + " var t = rows[i].querySelector('a[href^=\"/track/\"]'); if (t && (t.textContent || '').trim()) plain++; }"
        + "var page = count(document.querySelectorAll('a[href]'), {}); delete page.other;"
        + "var human = ['iframe[src*=\"captcha\" i]', 'iframe[title*=\"captcha\" i]', '#challenge-form', '#captcha-form', '[class*=\"g-recaptcha\"]']"
        + ".filter(function (s) { try { return !!document.querySelector(s); } catch (e) { return false; } });"
        + "var frames = Array.prototype.slice.call(document.querySelectorAll('iframe[src*=\"captcha\" i]'))"
        + ".map(function (f) { try { var u = new URL(f.src); return u.host + u.pathname; } catch (e) { return '?'; } });"
        + "return JSON.stringify({at: location.pathname.split('/').map(part).join('/'), lang: document.documentElement.lang || '',"
        + " navigator: navigator.language, rows: rows.length, links: links, plainTrackRows: plain, page: page, human: human, captchaFrames: frames});"
        + "})()";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            poll();
        }
    };
    private WebView page;
    private TextView screen;
    private String lang = "";
    private String[] words = new String[0];
    private int which;
    private int step;
    private boolean loaded;
    private long begun;
    private long rowsAt;
    private String last;
    private int same;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        screen = new TextView(this);
        screen.setTextSize(15);
        screen.setPadding(48, 160, 48, 48);
        setContentView(screen);
        String tag = getIntent().getStringExtra("lang");
        String had = LocaleList.getDefault().toLanguageTags();
        // As myCar's process has it from Android: the language of the app is the default one, which the web engine takes.
        if (tag != null && !tag.isEmpty()) LocaleList.setDefault(LocaleList.forLanguageTags(tag));
        lang = LocaleList.getDefault().toLanguageTags();
        String hex = getIntent().getStringExtra("hex");
        java.util.List<String> searches = new java.util.ArrayList<>();
        for (String one : (hex == null ? "" : hex).split(",")) {
            String read = unhex(one);
            if (!read.isEmpty()) searches.add(read);
        }
        words = searches.toArray(new String[0]);
        StringBuilder lengths = new StringBuilder();
        for (String one : words) lengths.append(lengths.length() == 0 ? "" : ", ").append(one.length());
        tell("the language Android gave this app: " + had + ", its web engine's: " + lang + "; " + words.length + " searches, of " + lengths + " characters");
        if (words.length == 0) {
            done();
            return;
        }
        page = make();
        begin(HOME);
        page.loadUrl(SITE + "/search");
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(poll);
        if (page != null) page.destroy();
        page = null;
        super.onDestroy();
    }

    private WebView make() {
        WebView view = new WebView(getApplicationContext());
        WebSettings s = view.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        // A computer's, with the Chrome of this phone's web engine: as myCar's door (userAgentFor in its CinemaApp.kt).
        Matcher chrome = Pattern.compile("Chrome/([\\d.]+)").matcher(WebSettings.getDefaultUserAgent(this));
        String version = chrome.find() ? chrome.group(1) : "130.0.0.0";
        s.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + version + " Safari/537.36");
        view.setWebChromeClient(new WebChromeClient() {
            // What the page writes on its console stays there: Android would copy it, addresses and all, into the log.
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                return true;
            }
        });
        view.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                // The second address has the words: of it only the host is looked at.
                if (v == page && "open.spotify.com".equals(Uri.parse(String.valueOf(url)).getHost())) loaded = true;
            }

            // A link that would leave for an app (spotify:, intent:): nowhere.
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                return !"https".equals(request.getUrl().getScheme());
            }
        });
        // Never on a screen: a computer's window, laid out by hand, as myCar's door has it.
        view.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1280, 1800);
        tell("web engine Chrome/" + version + ", with a computer's user agent");
        return view;
    }

    private void begin(int next) {
        step = next;
        loaded = false;
        begun = SystemClock.uptimeMillis();
        rowsAt = -1;
        last = "";
        same = 0;
        main.removeCallbacks(poll);
        main.postDelayed(poll, POLL_MS);
    }

    private void poll() {
        if (page == null) return;
        if ((step == HOME || step == WHOLE) && !loaded && SystemClock.uptimeMillis() - begun < LOAD_MS) {
            main.postDelayed(poll, POLL_MS);
            return;
        }
        page.evaluateJavascript(SHAPE, new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String value) {
                read(unquote(value));
            }
        });
    }

    private void read(String shape) {
        if (page == null) return;
        long at = SystemClock.uptimeMillis() - begun;
        int rows = rowsOf(shape);
        if (rows > 0 && rowsAt < 0) rowsAt = at;
        same = shape.equals(last) ? same + 1 : 0;
        last = shape;
        if (step == HOME) {
            tell("the search page without words, " + (loaded ? "loaded" : "not loaded") + " after " + secs(at) + ": " + shape);
            which = 0;
            clear();
            return;
        }
        if (step == CLEAR) {
            // The rows of the search before go first, as the door waits for them; then the words to the page's own router, as
            // the door tells them (DoorSearch.route).
            if (rows > 0 && at < CLEAR_MS) {
                main.postDelayed(poll, POLL_MS);
                return;
            }
            route("/search/" + Uri.encode(words[which]) + "/tracks");
            begin(ROUTER);
            return;
        }
        if (!(rows > 0 && same >= SETTLED) && at < READ_MS) {
            main.postDelayed(poll, POLL_MS);
            return;
        }
        String search = "the words " + (step == WHOLE ? 1 : which + 1) + " (" + words[step == WHOLE ? 0 : which].length() + " characters)";
        String how = step == ROUTER ? search + ", told to its router" : search + ", the address with them, " + (loaded ? "loaded" : "not loaded");
        tell(how + ": " + (rowsAt >= 0 ? "first rows after " + secs(rowsAt) : "no rows") + ", read for " + secs(at) + ": " + shape);
        if (step == ROUTER && which + 1 < words.length) {
            which++;
            clear();
        } else if (step == ROUTER) {
            begin(WHOLE);
            page.loadUrl(SITE + "/search/" + Uri.encode(words[0]) + "/tracks");
        } else {
            done();
        }
    }

    /** Back to the search page without words, by its router, as the door does before the next words. */
    private void clear() {
        route("/search");
        begin(CLEAR);
    }

    private void route(String path) {
        page.evaluateJavascript("history.pushState(null,''," + quote(path) + ");window.dispatchEvent(new PopStateEvent('popstate',{state:null}));", null);
    }

    private void done() {
        main.removeCallbacks(poll);
        if (page != null) {
            page.stopLoading();
            // What was asked is not left in this engine's cache either.
            page.clearCache(true);
            page.destroy();
            page = null;
        }
        tell("done");
    }

    private void tell(String line) {
        String said = "spotify " + lang + ": " + line;
        Log.i(TAG, said);
        screen.append(said + "\n\n");
    }

    private static int rowsOf(String shape) {
        try {
            return new JSONObject(shape).optInt("rows", 0);
        } catch (Exception e) {
            return 0;
        }
    }

    private static String unquote(String value) {
        try {
            Object read = new JSONTokener(String.valueOf(value)).nextValue();
            return read instanceof String ? (String) read : "unreadable: " + String.valueOf(read).length() + " characters";
        } catch (Exception e) {
            return "unreadable: " + e.getClass().getSimpleName();
        }
    }

    private static String unhex(String hex) {
        if (hex == null || hex.length() % 2 != 0) return "";
        byte[] bytes = new byte[hex.length() / 2];
        try {
            for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        } catch (NumberFormatException e) {
            return "";
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String secs(long ms) {
        return String.format(Locale.ROOT, "%.1f s", ms / 1000.0);
    }
}
