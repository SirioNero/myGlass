package voicetry;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.AudioFormat;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.speech.RecognitionListener;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/**
 * One try per start, chosen by the extra "do"; what happens goes to the log (tag VoiceTry) and on the screen. The same code
 * is in three apps: voicetry.client has the microphone and SET_ALARM, voicetry.bare has no permission (as myGlass),
 * voicetry.ears has the microphone (as myCar).
 */
public class Main extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private long start;
    private TextView text;
    private String run;
    private SpeechRecognizer recognizer;
    private ServiceConnection connection;

    private void say(String line) {
        Log.i(Ears.TAG, getPackageName() + " [" + run + "] " + line);
        text.append(line + "\n");
    }

    private long ms() {
        return SystemClock.elapsedRealtime() - start;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        text = new TextView(this);
        text.setTextSize(16);
        text.setPadding(40, 160, 40, 40);
        setContentView(text);
        start = SystemClock.elapsedRealtime();
        Intent intent = getIntent();
        run = String.valueOf(intent.getStringExtra("run"));
        String what = String.valueOf(intent.getStringExtra("do"));
        say("do=" + what + " sdk=" + Build.VERSION.SDK_INT + " mic="
                + (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED));
        switch (what) {
            case "who": who(); break;
            case "listen": new Thread(() -> say("myself: " + Ears.listen(this, intent.getIntExtra("ms", 4000), getPackageName() + " itself"))).start(); break;
            case "bind": bind(intent.getBooleanExtra("caps", true), intent.getBooleanExtra("back", false)); break;
            case "sr": recognize(intent.getStringExtra("component")); break;
            case "act": window(intent.getStringExtra("component")); break;
            case "clock": clock(intent.getStringExtra("pkg"), intent.getStringExtra("action"), intent.getBooleanExtra("skip", true)); break;
            case "role": role(); break;
            case "field": field(); break;
            default: say("nothing to do");
        }
    }

    @Override
    protected void onDestroy() {
        if (recognizer != null) recognizer.destroy();
        if (connection != null) unbindService(connection);
        super.onDestroy();
    }

    private void who() {
        PackageManager pm = getPackageManager();
        String[] actions = {AlarmClock.ACTION_SET_TIMER, AlarmClock.ACTION_SET_ALARM, RecognizerIntent.ACTION_RECOGNIZE_SPEECH,
                Intent.ACTION_ASSIST, Intent.ACTION_VOICE_COMMAND};
        for (String action : actions) {
            StringBuilder found = new StringBuilder();
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(action), PackageManager.MATCH_ALL)) {
                found.append(' ').append(r.activityInfo.packageName).append('/').append(r.activityInfo.name);
                if (r.activityInfo.permission != null) found.append(" (needs ").append(r.activityInfo.permission).append(')');
            }
            say("who takes " + action + ":" + (found.length() == 0 ? " nobody" : found));
        }
        StringBuilder services = new StringBuilder();
        for (ResolveInfo r : pm.queryIntentServices(new Intent(RecognitionService.SERVICE_INTERFACE), PackageManager.MATCH_ALL)) {
            services.append(' ').append(r.serviceInfo.packageName).append('/').append(r.serviceInfo.name);
            if (r.serviceInfo.permission != null) services.append(" (needs ").append(r.serviceInfo.permission).append(')');
        }
        say("recognition services:" + (services.length() == 0 ? " none" : services));
        say("recognition available=" + SpeechRecognizer.isRecognitionAvailable(this)
                + " on-device=" + SpeechRecognizer.isOnDeviceRecognitionAvailable(this));
    }

    private void bind(boolean caps, boolean back) {
        Intent service = new Intent("voicetry.EARS").setPackage("voicetry.ears");
        int flags = Context.BIND_AUTO_CREATE | (caps ? Context.BIND_INCLUDE_CAPABILITIES : 0);
        Messenger reply = new Messenger(new Handler(Looper.getMainLooper(), message -> {
            say("ears answered at " + ms() + " ms: " + message.getData().getString("stats"));
            return true;
        }));
        connection = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder binder) {
                say("bound with caps=" + caps + " at " + ms() + " ms");
                Messenger ears = new Messenger(binder);
                Runnable ask = () -> {
                    Message message = Message.obtain(null, 1);
                    message.replyTo = reply;
                    Bundle data = new Bundle();
                    data.putInt("ms", 4000);
                    message.setData(data);
                    try {
                        ears.send(message);
                        say("asked the ears at " + ms() + " ms");
                    } catch (RemoteException e) {
                        say("could not ask the ears");
                    }
                };
                if (back) {
                    moveTaskToBack(true);
                    say("went behind at " + ms() + " ms");
                    main.postDelayed(ask, 3000);
                } else {
                    ask.run();
                }
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                say("ears gone");
            }
        };
        say("bindService=" + bindService(service, connection, flags));
    }

    private void recognize(String component) {
        recognizer = component == null ? SpeechRecognizer.createSpeechRecognizer(this)
                : SpeechRecognizer.createSpeechRecognizer(this, ComponentName.unflattenFromString(component));
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) { say("ready at " + ms() + " ms"); }
            @Override public void onBeginningOfSpeech() { say("speech begins at " + ms() + " ms"); }
            @Override public void onRmsChanged(float rms) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() { say("speech ends at " + ms() + " ms"); }
            @Override public void onError(int error) { say("error " + error + " (" + error(error) + ") at " + ms() + " ms"); }
            @Override public void onResults(Bundle results) {
                say("final at " + ms() + " ms: " + results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION));
            }
            @Override public void onPartialResults(Bundle results) {
                say("partial at " + ms() + " ms: " + results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION));
            }
            @Override public void onEvent(int type, Bundle params) {}
        });
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        if (getIntent().getBooleanExtra("audio", false)) {
            // The sound given by the app, instead of the microphone: three seconds of a tone, through a pipe.
            try {
                ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
                intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe[0])
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000);
                new Thread(() -> {
                    try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) {
                        byte[] chunk = new byte[3200];
                        for (int n = 0, t = 0; n < 30; n++) {
                            for (int k = 0; k < chunk.length; k += 2, t++) {
                                short v = (short) (8000 * Math.sin(2 * Math.PI * 440 * t / 16000.0));
                                chunk[k] = (byte) v;
                                chunk[k + 1] = (byte) (v >> 8);
                            }
                            out.write(chunk);
                        }
                    } catch (IOException e) {
                        Log.i(Ears.TAG, getPackageName() + " [" + run + "] the pipe closed: " + e.getMessage());
                    }
                }).start();
                say("gives its own sound (EXTRA_AUDIO_SOURCE)");
            } catch (IOException e) {
                say("no pipe: " + e.getMessage());
            }
        }
        recognizer.startListening(intent);
        say("asked to listen at " + ms() + " ms (" + (component == null ? "the default service" : component) + ")");
    }

    private static String error(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "network timeout";
            case SpeechRecognizer.ERROR_NETWORK: return "network";
            case SpeechRecognizer.ERROR_AUDIO: return "audio";
            case SpeechRecognizer.ERROR_SERVER: return "server";
            case SpeechRecognizer.ERROR_CLIENT: return "client";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: return "speech timeout";
            case SpeechRecognizer.ERROR_NO_MATCH: return "no match";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "busy";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "insufficient permissions";
            case SpeechRecognizer.ERROR_TOO_MANY_REQUESTS: return "too many requests";
            case SpeechRecognizer.ERROR_SERVER_DISCONNECTED: return "server disconnected";
            case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED: return "language not supported";
            case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE: return "language unavailable";
            case SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT: return "cannot check support";
            default: return "?";
        }
    }

    private void window(String component) {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT");
        if (component != null) intent.setComponent(ComponentName.unflattenFromString(component));
        try {
            startActivityForResult(intent, 7);
            say("window asked at " + ms() + " ms");
        } catch (RuntimeException e) {
            say("window refused: " + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        say("window answered " + result + " at " + ms() + " ms: "
                + (data == null ? null : data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)));
    }

    private void clock(String pkg, String action, boolean skip) {
        Intent intent = new Intent(action);
        if (AlarmClock.ACTION_SET_TIMER.equals(action)) {
            intent.putExtra(AlarmClock.EXTRA_LENGTH, 600);
        } else {
            intent.putExtra(AlarmClock.EXTRA_HOUR, 7).putExtra(AlarmClock.EXTRA_MINUTES, 0);
        }
        intent.putExtra(AlarmClock.EXTRA_MESSAGE, "VoiceTry").putExtra(AlarmClock.EXTRA_SKIP_UI, skip);
        if (pkg != null) intent.setPackage(pkg);
        String what = "clock " + pkg + " " + action.substring(action.lastIndexOf('.') + 1) + " skip=" + skip + ": ";
        try {
            startActivity(intent);
            say(what + "taken");
        } catch (SecurityException e) {
            say(what + "refused, " + e.getMessage());
        } catch (ActivityNotFoundException e) {
            say(what + "nobody takes it");
        }
    }

    /** A field with the keyboard, as the one of the search: what a keyboard that listens writes in it. */
    private void field() {
        EditText field = new EditText(this);
        field.setHint("Cerca");
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { say("field at " + ms() + " ms: " + s); }
        });
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(40, 160, 40, 40);
        ((android.view.ViewGroup) text.getParent()).removeView(text);
        column.addView(field);
        column.addView(text);
        setContentView(column);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        field.requestFocus();
        say("field ready, keyboard " + android.provider.Settings.Secure.getString(getContentResolver(), android.provider.Settings.Secure.DEFAULT_INPUT_METHOD));
    }

    private void role() {
        RoleManager roles = getSystemService(RoleManager.class);
        say("assistant role available=" + roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT)
                + " held=" + roles.isRoleHeld(RoleManager.ROLE_ASSISTANT));
        List<ResolveInfo> assist = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_ASSIST), 0);
        say("ACTION_ASSIST activities: " + assist.size());
    }
}
