package browser;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

/**
 * Says which address it was opened on, by its shape: the host, and of the path the parts that say what it is (a track, a
 * search, a video) with only how long the rest is. A search has the words in its path: they are never written, here or on
 * the screen.
 */
public class Open extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        said(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        said(intent);
    }

    private void said(Intent intent) {
        String shape = shape(intent.getData());
        Log.i("Browser", "opened " + shape + " from " + getReferrerName());
        TextView text = new TextView(this);
        text.setText("Browser of the test\n\n" + shape);
        text.setTextSize(22);
        text.setPadding(48, 160, 48, 48);
        setContentView(text);
    }

    private String getReferrerName() {
        Uri from = getReferrer();
        return from == null ? "nobody" : String.valueOf(from.getHost());
    }

    static String shape(Uri address) {
        if (address == null) return "nothing";
        String scheme = String.valueOf(address.getScheme());
        String host = String.valueOf(address.getHost());
        java.util.List<String> parts = address.getPathSegments();
        StringBuilder out = new StringBuilder(scheme).append("://").append(host);
        // The first part names what the page is; what comes after it is an id or the words, and only its length is said.
        if (!parts.isEmpty()) out.append('/').append(word(parts.get(0)));
        for (int i = 1; i < parts.size(); i++) {
            String part = parts.get(i);
            boolean last = i == parts.size() - 1;
            if (last && (part.equals("tracks") || part.equals("track") || part.equals("videos") || part.equals("sounds"))) out.append('/').append(part);
            else out.append("/(").append(part.length()).append(part.matches("[A-Za-z0-9_-]+") ? " letters and digits)" : " characters)");
        }
        if (address.getQuery() != null) {
            for (String name : address.getQueryParameterNames()) {
                String value = address.getQueryParameter(name);
                out.append(out.indexOf("?") < 0 ? '?' : '&').append(word(name)).append("=(").append(value == null ? 0 : value.length()).append(')');
            }
        }
        return out.toString();
    }

    private static String word(String part) {
        return part.matches("[A-Za-z_-]{1,20}") ? part : "(" + part.length() + ")";
    }
}
