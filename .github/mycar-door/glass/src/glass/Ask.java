package glass;

import android.app.Activity;
import android.content.ContentProviderClient;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * What the search of myGlass would ask the door of myCar, one step after the other, from "--es steps":
 *
 *   hello            who it is and what it has
 *   allow / forget   the yes, and taking it back
 *   ask/id/n         the words number n (--es w<n>) asked of the service id; with "/covers" each cover is opened too
 *   over/id/a/b      the words a, and the words b 600 ms later from another thread
 *   many/id/s        one search after the other, the words in turn, for s seconds or until two in a row say "driving"
 *   stop/id/n        the words n, stopped 700 ms later
 *   icon/id          the icon of a service
 *   table            a query, as of a table
 *
 * With "--ez anyway true" a door signed by somebody else is asked all the same, to see what it answers.
 *
 * The words are in here (1, 2, 3) and are never written by it: the log says "w1". What came back goes to the log (Glass)
 * and to a file the shell reads; the last line is DONE.
 */
public class Ask extends Activity {
    private static final String ACTION = "io.github.sirionero.myglass.MEDIA";
    private final StringBuilder said = new StringBuilder();
    // Here and not in the command that starts this: adb writes its commands in the phone's log.
    private static final String[] WORDS = {"bohemian rhapsody", "dancing queen", "yesterday beatles"};

    private static String word(String number) {
        return WORDS[Integer.parseInt(number) - 1];
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final Intent intent = getIntent();
        new Thread(() -> {
            try {
                for (String step : intent.getStringExtra("steps").split(" ")) {
                    try {
                        step(step, intent);
                    } catch (Throwable t) {
                        say(step + " -> " + t.getClass().getName() + (t.getMessage() == null ? "" : ": " + t.getMessage()));
                    }
                }
            } finally {
                say("DONE");
                finish();
            }
        }).start();
    }

    private synchronized void say(String line) {
        Log.i("Glass", line);
        said.append(line).append('\n');
        try (FileOutputStream out = new FileOutputStream(new File(getExternalFilesDir(null), "said.txt"))) {
            out.write(said.toString().getBytes("UTF-8"));
        } catch (Exception e) {
            Log.w("Glass", "not written: " + e);
        }
    }

    private ProviderInfo door() {
        List<ResolveInfo> found = getPackageManager().queryIntentContentProviders(new Intent(ACTION), 0);
        for (ResolveInfo r : found) {
            ProviderInfo p = r.providerInfo;
            boolean same = getPackageManager().checkSignatures(getPackageName(), p.packageName) == PackageManager.SIGNATURE_MATCH;
            if (same || getIntent().getBooleanExtra("anyway", false)) return p;
            say("a door of " + p.packageName + " signed by somebody else: not asked");
        }
        return null;
    }

    private Bundle call(Uri uri, String method, Bundle extras) throws Exception {
        try (ContentProviderClient client = getContentResolver().acquireUnstableContentProviderClient(uri)) {
            if (client == null) throw new IllegalStateException("no provider at " + uri);
            return client.call(method, null, extras);
        }
    }

    private void step(String step, Intent intent) throws Exception {
        ProviderInfo door = door();
        if (door == null) {
            say(step + " -> no door found");
            return;
        }
        Uri uri = Uri.parse("content://" + door.authority);
        String[] p = step.split("/");
        long from = SystemClock.uptimeMillis();
        switch (p[0]) {
            case "hello": {
                Bundle in = new Bundle();
                in.putInt("version", 1);
                Bundle out = call(uri, "hello", in);
                StringBuilder line = new StringBuilder("hello -> " + (SystemClock.uptimeMillis() - from) + " ms, door of " + door.packageName
                        + ", version " + out.getInt("version") + ", state " + out.getString("state") + ", name " + out.getString("name"));
                ArrayList<Bundle> services = out.getParcelableArrayList("services");
                line.append(", services ").append(services == null ? "none given" : String.valueOf(services.size()));
                say(line.toString());
                if (services != null) for (Bundle s : services) {
                    say("  " + s.getString("id") + " · " + s.getString("name") + " · " + s.getString("kind") + " · signed_in " + s.getInt("signed_in")
                            + " · answers " + s.getInt("answers") + " · app " + s.getString("app") + " · icon " + s.getString("icon"));
                }
                break;
            }
            case "allow":
            case "forget": {
                Bundle in = new Bundle();
                in.putBoolean("on", p[0].equals("allow"));
                say(p[0] + " -> state " + call(uri, "allow", in).getString("state"));
                break;
            }
            case "ask":
                say(step + " -> " + search(uri, p[1], word(p[2]), p.length > 3));
                break;
            case "over": {
                final String[] first = new String[1];
                Thread a = new Thread(() -> {
                    try {
                        first[0] = search(uri, p[1], word(p[2]), false);
                    } catch (Throwable t) {
                        first[0] = t.toString();
                    }
                });
                a.start();
                Thread.sleep(600);
                String second = search(uri, p[1], word(p[3]), false);
                a.join(20000);
                say(step + " -> the first: " + first[0]);
                say(step + " -> the second: " + second);
                break;
            }
            case "many": {
                long until = from + Long.parseLong(p[2]) * 1000;
                int driving = 0;
                for (int n = 0; SystemClock.uptimeMillis() < until && driving < 2; n++) {
                    String answer = search(uri, p[1], WORDS[n % WORDS.length], false);
                    // Only how it went: the titles are said by the other steps.
                    say("many " + (n + 1) + " at " + (SystemClock.uptimeMillis() - from) + " ms -> " + answer.split("\n")[0]);
                    driving = answer.contains("error driving") ? driving + 1 : 0;
                    Thread.sleep(answer.contains("error null") ? 100 : 400);
                }
                break;
            }
            case "stop": {
                new Thread(() -> {
                    try {
                        Thread.sleep(700);
                        call(uri, "stop", null);
                    } catch (Throwable t) {
                        say("stop -> " + t);
                    }
                }).start();
                say(step + " -> " + search(uri, p[1], word(p[2]), false));
                break;
            }
            case "icon": {
                byte[] bytes = read(Uri.parse("content://" + door.authority + "/icon/" + p[1]));
                say(step + " -> " + bytes.length + " bytes, " + size(bytes) + ", " + (SystemClock.uptimeMillis() - from) + " ms");
                break;
            }
            case "table":
                say(step + " -> " + getContentResolver().query(Uri.parse("content://" + door.authority + "/things"), null, null, null, null));
                break;
            default:
                say(step + " -> not a step");
        }
    }

    private String search(Uri uri, String service, String words, boolean covers) throws Exception {
        Bundle in = new Bundle();
        in.putString("service", service);
        in.putString("words", words);
        in.putInt("limit", 10);
        long from = SystemClock.uptimeMillis();
        Bundle out = call(uri, "search", in);
        long took = SystemClock.uptimeMillis() - from;
        if (out == null) return "nothing back, " + took + " ms";
        ArrayList<Bundle> results = out.getParcelableArrayList("results");
        StringBuilder line = new StringBuilder(took + " ms, error " + out.getString("error") + ", results " + (results == null ? "none" : String.valueOf(results.size()))
                + ", page " + (out.getString("page") == null ? "none" : "on " + Uri.parse(out.getString("page")).getHost()));
        if (results != null) {
            int n = 0;
            long art = 0;
            for (Bundle r : results) {
                String cover = "no cover";
                if (r.getString("art") != null && covers) {
                    long before = SystemClock.uptimeMillis();
                    try {
                        byte[] bytes = read(Uri.parse(r.getString("art")));
                        cover = "cover " + size(bytes) + " " + bytes.length + " bytes";
                    } catch (Throwable t) {
                        cover = "cover " + t.getClass().getSimpleName();
                    }
                    art += SystemClock.uptimeMillis() - before;
                } else if (r.getString("art") != null) {
                    cover = "cover " + Uri.parse(r.getString("art")).getPathSegments().get(0);
                }
                // The titles are what the service found, not what was typed: said, to see that they are the right ones.
                line.append("\n    ").append(++n).append(". ").append(r.getString("title")).append(" · ").append(r.getString("by")).append(" · ")
                        .append(r.getLong("duration") / 1000).append(" s · ").append(cover).append(" · ").append(r.getString("kind")).append(" · ").append(r.getString("open"));
            }
            if (covers) line.append("\n    the covers: ").append(art).append(" ms in all");
        }
        return line.toString();
    }

    private byte[] read(Uri uri) throws Exception {
        try (ParcelFileDescriptor fd = getContentResolver().openFileDescriptor(uri, "r"); InputStream in = new FileInputStream(fd.getFileDescriptor())) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    private static String size(byte[] bytes) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
        return o.outWidth + "x" + o.outHeight + " " + o.outMimeType;
    }
}
