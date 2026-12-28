package voicetry;

import android.content.Intent;
import android.os.Bundle;
import android.os.RemoteException;
import android.speech.RecognitionService;
import android.speech.SpeechRecognizer;
import android.util.Log;

import java.util.ArrayList;

/**
 * A recognition service that understands nothing: it records as Whisper does (with its own context) and gives words made
 * of what it heard, a partial one every second and a final one. It says who may call it and whether it can hear.
 */
public class TryRecognizer extends RecognitionService {
    private volatile Thread worker;

    @Override
    protected void onStartListening(Intent intent, Callback callback) {
        Log.i(Ears.TAG, "voicetry.ears recognizer starts for uid " + callback.getCallingUid());
        try {
            callback.readyForSpeech(new Bundle());
        } catch (RemoteException e) {
            return;
        }
        Thread thread = new Thread(() -> {
            for (int second = 1; second <= 2; second++) {
                try {
                    Thread.sleep(1000);
                    callback.partialResults(words("partial " + second));
                } catch (InterruptedException | RemoteException e) {
                    return;
                }
            }
        });
        thread.start();
        worker = new Thread(() -> {
            String stats = Ears.listen(this, 4000, "voicetry.ears recognizer");
            try {
                callback.endOfSpeech();
                callback.results(words("heard " + stats));
            } catch (RemoteException e) {
                Log.i(Ears.TAG, "voicetry.ears recognizer could not answer");
            }
        });
        worker.start();
    }

    private static Bundle words(String text) {
        Bundle bundle = new Bundle();
        ArrayList<String> list = new ArrayList<>();
        list.add(text);
        bundle.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, list);
        return bundle;
    }

    @Override
    protected void onCancel(Callback callback) {
        Log.i(Ears.TAG, "voicetry.ears recognizer cancelled");
    }

    @Override
    protected void onStopListening(Callback callback) {
        Log.i(Ears.TAG, "voicetry.ears recognizer stopped");
    }
}
