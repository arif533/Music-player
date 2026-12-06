package com.arif.musicplayer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;
import java.util.ArrayList;

public class MusicPlaybackService extends Service {
    public static final String ACTION_PLAY_QUEUE = "com.arif.musicplayer.PLAY_QUEUE";
    public static final String ACTION_TOGGLE = "com.arif.musicplayer.TOGGLE";
    public static final String ACTION_PAUSE = "com.arif.musicplayer.PAUSE";
    public static final String ACTION_RESUME = "com.arif.musicplayer.RESUME";
    public static final String ACTION_NEXT = "com.arif.musicplayer.NEXT";
    public static final String ACTION_PREVIOUS = "com.arif.musicplayer.PREVIOUS";
    public static final String ACTION_STOP = "com.arif.musicplayer.STOP";
    private static final String CHANNEL = "music_playback";
    private static final int NOTIFICATION_ID = 7;
    private final ArrayList<String> uris = new ArrayList<>();
    private final ArrayList<String> titles = new ArrayList<>();
    private MediaPlayer player;
    private int index = 0;
    private boolean prepared = false;

    @Override public void onCreate() { super.onCreate(); createChannel(); }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        String action = intent.getAction();
        if (ACTION_PLAY_QUEUE.equals(action)) {
            ArrayList<String> u = intent.getStringArrayListExtra("uris");
            ArrayList<String> t = intent.getStringArrayListExtra("titles");
            if (u != null && t != null) { uris.clear(); uris.addAll(u); titles.clear(); titles.addAll(t); }
            index = intent.getIntExtra("index", 0);
            playCurrent();
        } else if (ACTION_TOGGLE.equals(action)) {
            if (player != null && prepared && player.isPlaying()) pause();
            else if (player != null && prepared) resume();
            else if (!uris.isEmpty()) playCurrent();
            else stopSelf();
        } else if (ACTION_PAUSE.equals(action)) pause();
        else if (ACTION_RESUME.equals(action)) resume();
        else if (ACTION_NEXT.equals(action)) { index = (index + 1) % Math.max(1, uris.size()); playCurrent(); }
        else if (ACTION_PREVIOUS.equals(action)) { index = (index - 1 + Math.max(1, uris.size())) % Math.max(1, uris.size()); playCurrent(); }
        else if (ACTION_STOP.equals(action)) { stopPlayback(); stopForeground(true); stopSelf(); }
        return START_NOT_STICKY;
    }

    private void playCurrent() {
        if (index < 0 || index >= uris.size()) return;
        releasePlayer(); prepared = false;
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            player.setDataSource(this, Uri.parse(uris.get(index)));
            player.setOnPreparedListener(mp -> { prepared = true; mp.start(); updateNotification(true); broadcastState(true); });
            player.setOnCompletionListener(mp -> { index = (index + 1) % uris.size(); playCurrent(); });
            player.setOnErrorListener((mp, what, extra) -> { broadcastState(false); return true; });
            startForeground(NOTIFICATION_ID, buildNotification(false));
            player.prepareAsync();
        } catch (Exception e) { releasePlayer(); broadcastState(false); stopForeground(true); stopSelf(); }
    }

    private void pause() {
        if (player != null && prepared && player.isPlaying()) player.pause();
        updateNotification(false); broadcastState(false);
    }
    private void resume() {
        if (player != null && prepared) { player.start(); updateNotification(true); broadcastState(true); }
    }
    private void stopPlayback() { releasePlayer(); broadcastState(false); }
    private void releasePlayer() {
        if (player != null) { try { player.reset(); player.release(); } catch (Exception ignored) {} player = null; }
        prepared = false;
    }

    private void broadcastState(boolean playing) {
        Intent i = new Intent("com.arif.musicplayer.STATE");
        i.setPackage(getPackageName());
        i.putExtra("title", index >= 0 && index < titles.size() ? titles.get(index) : "Nothing playing");
        i.putExtra("playing", playing);
        sendBroadcast(i);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(CHANNEL, "Music playback", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(c);
        }
    }

    private PendingIntent action(String action, int request) {
        Intent i = new Intent(this, MusicPlaybackService.class); i.setAction(action);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getService(this, request, i, flags);
    }

    private Notification buildNotification(boolean playing) {
        String title = index >= 0 && index < titles.size() ? titles.get(index) : "My Music";
        Intent open = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent content = PendingIntent.getActivity(this, 0, open, flags);
        return new NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title).setContentText("Offline music player")
            .setContentIntent(content).setOngoing(playing).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_previous, "Previous", action(ACTION_PREVIOUS, 3))
            .addAction(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                playing ? "Pause" : "Play", action(playing ? ACTION_PAUSE : ACTION_RESUME, 1))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", action(ACTION_STOP, 2))
            .build();
    }

    private void updateNotification(boolean playing) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIFICATION_ID, buildNotification(playing));
    }

    @Override public void onDestroy() { releasePlayer(); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}
