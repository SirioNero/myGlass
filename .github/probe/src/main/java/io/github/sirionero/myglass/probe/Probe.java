package io.github.sirionero.myglass.probe;

import android.app.Activity;
import android.content.ComponentName;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.support.v4.media.MediaBrowserCompat;
import android.util.Log;

import java.util.List;

/**
 * Only to try (ci/try-music…): asks Xonos what myGlass asks it, with MediaBrowserCompat as myGlass does, and writes in the log
 * (tag "probe", each line after the [run] it was given) what came back, after how long, how many songs carried MORE and how
 * many can be played. Not the words, nor the titles.
 *
 * <pre>am start -n io.github.sirionero.myglass/.probe.Probe --es run 3 --es words banda --es way patto [--el within 60000]</pre>
 *
 * [within]: how long it waits for all the answers, 40 s if not said (myGlass waits 15).
 *
 * The ways, with the signs of the agreement between myGlass and Xonos (io.github.sirionero.myglass.AGAIN, ALL, MORE):
 * patto     AGAIN; then, if the songs carry MORE, ALL on the same connection (what myGlass 0.9.0 does);
 * insieme   AGAIN and ALL at once, on the same connection: each must have its own answer;
 * niente    no sign at all, as myGlass 0.8.0 and 0.8.1 (Xonos goes by the version of this app);
 * via       ALL, and the connection let go after a second, before the answer.
 */
public class Probe extends Activity {
    private static final String TAG = "probe";
    private static final String AGAIN = "io.github.sirionero.myglass.AGAIN";
    private static final String ALL = "io.github.sirionero.myglass.ALL";
    private static final String MORE = "io.github.sirionero.myglass.MORE";
    private static final long WITHIN = 40_000;

    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaBrowserCompat browser;
    private String run;
    private String words;
    private String way;
    private long begun;
    private int waiting;
    private boolean over;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        run = String.valueOf(getIntent().getStringExtra("run"));
        words = String.valueOf(getIntent().getStringExtra("words"));
        way = String.valueOf(getIntent().getStringExtra("way"));
        long within = getIntent().getLongExtra("within", WITHIN);
        begun = SystemClock.elapsedRealtime();
        say("asks in the way " + way);
        browser = new MediaBrowserCompat(this, new ComponentName("it.xonos.ma", "it.xonos.ma.playback.PlaybackService"),
                new MediaBrowserCompat.ConnectionCallback() {
                    @Override
                    public void onConnected() {
                        say("connected in " + (SystemClock.elapsedRealtime() - begun) + " ms");
                        go();
                    }

                    @Override
                    public void onConnectionFailed() {
                        say("connection refused");
                        end();
                    }

                    @Override
                    public void onConnectionSuspended() {
                        say("connection lost");
                        end();
                    }
                }, null);
        browser.connect();
        main.postDelayed(() -> {
            say("no answer in " + within + " ms");
            end();
        }, within);
    }

    private void go() {
        switch (way) {
            case "patto":
                ask("AGAIN", AGAIN, true);
                break;
            case "insieme":
                ask("AGAIN", AGAIN, false);
                ask("ALL", ALL, false);
                break;
            case "niente":
                ask("NONE", null, false);
                break;
            case "via":
                ask("ALL", ALL, false);
                main.postDelayed(() -> {
                    say("goes away before the answer");
                    end();
                }, 1_000);
                break;
            default:
                say("no such way");
                end();
        }
    }

    private void ask(String label, String sign, boolean thenAll) {
        waiting++;
        Bundle extras = null;
        if (sign != null) {
            extras = new Bundle();
            extras.putBoolean(sign, true);
        }
        long at = SystemClock.elapsedRealtime();
        browser.search(words, extras, new MediaBrowserCompat.SearchCallback() {
            @Override
            public void onSearchResult(String query, Bundle back, List<MediaBrowserCompat.MediaItem> items) {
                long took = SystemClock.elapsedRealtime() - at;
                int more = 0;
                int playable = 0;
                for (MediaBrowserCompat.MediaItem item : items) {
                    Bundle said = item.getDescription().getExtras();
                    if (said != null && said.getBoolean(MORE)) more++;
                    if (item.isPlayable()) playable++;
                }
                say(label + ": " + items.size() + " songs in " + took + " ms, MORE on " + more + " of " + items.size() + ", playable " + playable);
                waiting--;
                if (thenAll && more > 0) {
                    ask("ALL", ALL, false);
                } else if (waiting == 0) {
                    end();
                }
            }

            @Override
            public void onError(String query, Bundle back) {
                say(label + ": error in " + (SystemClock.elapsedRealtime() - at) + " ms");
                waiting--;
                if (waiting == 0) end();
            }
        });
    }

    private void end() {
        if (over) return;
        over = true;
        main.removeCallbacksAndMessages(null);
        if (browser != null) browser.disconnect();
        say("done");
        finish();
    }

    private void say(String line) {
        Log.i(TAG, run + " " + line);
    }
}
