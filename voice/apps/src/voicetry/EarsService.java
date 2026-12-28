package voicetry;

import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.util.Log;

/**
 * What myCar would offer to myGlass: an app that has the microphone listens while the app that bound it is on the screen.
 * Message 1 asks it to listen for "ms" milliseconds; the answer (message 2) says how much it heard.
 */
public class EarsService extends Service {
    private HandlerThread thread;
    private Messenger messenger;

    @Override
    public void onCreate() {
        thread = new HandlerThread("ears");
        thread.start();
        messenger = new Messenger(new Handler(thread.getLooper(), this::handle));
    }

    @Override
    public IBinder onBind(Intent intent) {
        Log.i(Ears.TAG, "voicetry.ears bound");
        return messenger.getBinder();
    }

    @Override
    public void onDestroy() {
        thread.quitSafely();
    }

    private boolean handle(Message message) {
        Messenger reply = message.replyTo;
        int ms = message.getData().getInt("ms", 4000);
        String stats = Ears.listen(this, ms, "voicetry.ears service");
        Message answer = Message.obtain(null, 2);
        Bundle data = new Bundle();
        data.putString("stats", stats);
        answer.setData(data);
        try {
            if (reply != null) reply.send(answer);
        } catch (RemoteException e) {
            Log.i(Ears.TAG, "voicetry.ears could not answer");
        }
        return true;
    }
}
