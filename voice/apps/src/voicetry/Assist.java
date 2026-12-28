package voicetry;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import java.util.Set;
import java.util.TreeSet;

/** What Android opens for the assistant gesture when voicetry.bare holds the role: it says it came, and with what. */
public class Assist extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Bundle extras = getIntent().getExtras();
        Set<String> keys = extras == null ? new TreeSet<>() : new TreeSet<>(extras.keySet());
        String line = getPackageName() + " assist opened: action=" + getIntent().getAction() + " extras=" + keys;
        Log.i(Ears.TAG, line);
        TextView text = new TextView(this);
        text.setTextSize(18);
        text.setPadding(40, 160, 40, 40);
        text.setText(line);
        setContentView(text);
    }
}
