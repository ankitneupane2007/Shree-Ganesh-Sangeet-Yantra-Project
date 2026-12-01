package com.sangeetyantra.app;

import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.IBinder;

public class RadioWidgetService extends Service {
    private MediaPlayer player;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if ("STOP".equals(action)) {
            stopPlayer();
            stopSelf();
            return START_NOT_STICKY;
        }
        String url = intent != null ? intent.getStringExtra("url") : null;
        if (url != null && !url.isEmpty()) {
            playStream(url);
        }
        return START_STICKY;
    }

    private void playStream(String url) {
        stopPlayer();
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            player.setDataSource(url);
            player.setOnPreparedListener(MediaPlayer::start);
            player.setOnErrorListener((mp, what, extra) -> {
                WidgetHelper.prefs(this).edit().putBoolean("radioPlaying", false).putBoolean("isPlaying", false).apply();
                WidgetHelper.updateAllWidgets(this);
                stopSelf();
                return true;
            });
            player.prepareAsync();
        } catch (Exception e) {
            WidgetHelper.prefs(this).edit().putBoolean("radioPlaying", false).putBoolean("isPlaying", false).apply();
            WidgetHelper.updateAllWidgets(this);
            stopSelf();
        }
    }

    private void stopPlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
    }

    @Override
    public void onDestroy() {
        stopPlayer();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
