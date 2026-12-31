package falso;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;

/**
 * Las sesiones de música como se vieron en el carro: com.tw.bt avanza cada segundo, avisa por SEND_ID3_INFO y no atiende controles;
 * NavRadio+ dice «sonando» siempre y tampoco los atiende; YouTube Music tiene una canción vieja en pausa.
 */
public class S extends Service {
    private static final String[][] SONGS = {{"Te Voy hacer Falta", "Rikarena"}, {"Crossing Field", "LiSA"},
        {"Una canción con un título larguísimo para ver cómo se corta en la tarjeta", "Un artista con un nombre también muy largo y compañía"}};
    private MediaSession session;
    private final Handler h = new Handler();
    private int song, pos = 30000;
    private boolean bt, playing, used;
    /** Como com.tw.bt en el carro: 1 = su sesión dice «pausa» mientras suena; 2 = además deja de mandar el tiempo. */
    private int lie;
    private android.media.AudioTrack audio;
    /** Como com.tw.bt con ZLINK sonando: no cuenta la canción hasta que se la piden, y no contesta los primeros «deaf» pedidos. */
    private boolean mute;
    private int deaf;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("f", "f", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "f").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("simulada").build());
        if (session != null) return START_NOT_STICKY;
        bt = "com.tw.bt".equals(getPackageName());
        boolean radio = "com.navimods.radio".equals(getPackageName());
        playing = bt || radio;
        session = new MediaSession(this, "simulada");
        final boolean app = !bt && !radio;
        session.setCallback(app ? new MediaSession.Callback() {   // YouTube Music sí atiende los controles
            @Override public void onPlay() { app(true); }
            @Override public void onPause() { app(false); }
        } : new MediaSession.Callback() { });
        if (app) registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent x) {
            // «tarde»: el aviso de la app llega cuando la unidad ya está en otra fuente
            if (x.hasExtra("tarde")) { used = true; playing = x.getIntExtra("tarde", 0) == 1; state(); return; }
            app(x.getIntExtra("suena", 0) == 1);
        } }, new IntentFilter("falso.app"));
        if (bt) meta(SONGS[0][0], SONGS[0][1]); else if (radio) meta("CARACOL", "-"); else meta("Vale la Pena", "Juan Luis Guerra 4.40");
        state();
        session.setActive(true);
        if (bt) {
            registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent x) {
                if (x.hasExtra("miente")) { lie = x.getIntExtra("miente", 0); sound(lie == 2 && x.getIntExtra("audio", 1) == 1); state(); return; }
                if (x.hasExtra("muda")) {
                    mute = true; lie = 0; playing = false; deaf = x.getIntExtra("muda", 0); sound(x.getIntExtra("audio", 1) == 1);
                    session.setMetadata(null); state();
                    sendBroadcast(new Intent("com.unisound.intent.action.SEND_ID3_INFO").putExtra("musicTitle", "").putExtra("musicArtist", ""));
                    return;
                }
                if (x.hasExtra("audio")) { sound(x.getIntExtra("audio", 0) == 1); return; }
                int w = x.getIntExtra("tecla", 0);
                Log.i("TWSIM", "llega al celular: " + w);
                if (w == 23) playing = !playing;
                else { song = (song + (w == 25 ? 1 : SONGS.length - 1)) % SONGS.length; pos = 0; meta(SONGS[song][0], SONGS[song][1]); }
                state();
            } }, new IntentFilter("falso.tecla"));
            registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent x) {
                Log.i("TWSIM", "le piden la canción");
                if (!mute || deaf-- > 0) return;
                mute = false; playing = true; sound(false); meta(SONGS[song][0], SONGS[song][1]); state();
            } }, new IntentFilter("com.unisound.intent.action.GET_ID3_INFO"));
            h.post(new Runnable() { public void run() {
                if (playing && lie < 2) { pos += 1000; state(); id3(); }
                h.postDelayed(this, 1000);
            } });
        }
        return START_NOT_STICKY;
    }

    /** Audio de verdad, en silencio, para que Android diga que hay música sonando. */
    private void sound(boolean on) {
        if (audio != null) { audio.stop(); audio.release(); audio = null; }
        if (!on) return;
        int n = 44100 * 2;   // 1 s
        audio = new android.media.AudioTrack(android.media.AudioManager.STREAM_MUSIC, 44100, android.media.AudioFormat.CHANNEL_OUT_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, n, android.media.AudioTrack.MODE_STATIC);
        audio.write(new byte[n], 0, n);
        audio.setLoopPoints(0, n / 2, -1);
        audio.play();
    }

    /** Al sonar una app, la unidad suelta la radio o el Bluetooth. */
    private void app(boolean on) {
        Log.i("TWSIM", "app de música: " + (on ? "suena" : "pausa"));
        playing = used = true;
        playing = on;
        state();
        if (on) sendBroadcast(new Intent("cx5.sim").putExtra("fuente", 0));
    }

    private void meta(String t, String a) {
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, t).putString(MediaMetadata.METADATA_KEY_ARTIST, a).build());
    }

    private void state() {
        session.setPlaybackState(new PlaybackState.Builder().setState(playing && lie == 0 ? PlaybackState.STATE_PLAYING : bt || used ? PlaybackState.STATE_PAUSED : PlaybackState.STATE_NONE, bt ? pos : 0, 1f).build());
    }

    private void id3() {
        sendBroadcast(new Intent("com.unisound.intent.action.SEND_ID3_INFO").putExtra("musicTitle", SONGS[song][0]).putExtra("musicArtist", SONGS[song][1])
            .putExtra("musicProgress", pos).putExtra("musicDuration", 264000));
    }
}
