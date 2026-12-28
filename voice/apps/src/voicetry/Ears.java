package voicetry;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioRecordingConfiguration;
import android.media.MediaRecorder;
import android.os.SystemClock;
import android.util.Log;

import java.util.Locale;

/** Records for a while from the microphone and says how much it heard: zeros mean that Android silenced it. */
final class Ears {
    static final String TAG = "VoiceTry";

    private Ears() {}

    static String listen(Context context, int ms, String who) {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.i(TAG, who + " heard nothing: no RECORD_AUDIO");
            return "no RECORD_AUDIO";
        }
        int rate = 16000;
        int min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord record;
        try {
            record = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, rate));
        } catch (RuntimeException e) {
            Log.i(TAG, who + " heard nothing: " + e);
            return "AudioRecord failed: " + e.getClass().getSimpleName();
        }
        if (record.getState() != AudioRecord.STATE_INITIALIZED) {
            record.release();
            Log.i(TAG, who + " heard nothing: AudioRecord not initialized");
            return "AudioRecord not initialized";
        }
        short[] buffer = new short[rate / 10];
        long squares = 0;
        int peak = 0, nonzero = 0, total = 0, reads = 0;
        String silenced = "unknown";
        String state = "";
        try {
            record.startRecording();
            state = record.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING ? "recording" : "not recording";
            Log.i(TAG, who + " listening (" + state + ")");
            long end = SystemClock.elapsedRealtime() + ms;
            while (SystemClock.elapsedRealtime() < end) {
                int n = record.read(buffer, 0, buffer.length);
                if (n < 0) {
                    state += ", read error " + n;
                    break;
                }
                reads++;
                for (int k = 0; k < n; k++) {
                    int v = Math.abs(buffer[k]);
                    if (v > peak) peak = v;
                    if (v != 0) nonzero++;
                    squares += (long) buffer[k] * buffer[k];
                }
                total += n;
                if (!"true".equals(silenced)) {
                    AudioRecordingConfiguration configuration = record.getActiveRecordingConfiguration();
                    if (configuration != null) silenced = String.valueOf(configuration.isClientSilenced());
                }
            }
            record.stop();
        } catch (RuntimeException e) {
            state += ", " + e.getClass().getSimpleName();
        } finally {
            record.release();
        }
        double rms = total == 0 ? 0 : Math.sqrt(squares / (double) total);
        String stats = String.format(Locale.ROOT, "%s samples=%d nonzero=%d peak=%d rms=%.1f silenced=%s reads=%d",
                state, total, nonzero, peak, rms, silenced, reads);
        Log.i(TAG, who + " heard " + stats);
        return stats;
    }
}
