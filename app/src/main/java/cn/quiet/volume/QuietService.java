package cn.quiet.volume;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.DynamicsProcessing;
import android.os.*;
import android.util.Log;
import java.util.*;

public final class QuietService extends Service {
    static final String PREFS = "settings", STOP = "cn.quiet.volume.STOP";
    static QuietService current;
    static String lastError = "";
    private static final int ID = 18;
    private static final String CHANNEL = "quiet";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<Integer,DynamicsProcessing> active = new HashMap<>();
    private boolean players, listening;
    private int percent;
    private String error = "";
    private String lastNotice = "";
    private final Runnable check = new Runnable() {
        @Override public void run() {
            if (current != QuietService.this) return;
            for (int session : new ArrayList<>(active.keySet())) {
                if (!verified(active.get(session))) {
                    detach(session);
                    error = getString(R.string.lost);
                }
            }
            updateNotice();
            handler.postDelayed(this, 2500);
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL,getString(R.string.channel),NotificationManager.IMPORTANCE_LOW));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || STOP.equals(intent.getAction())) {
            shutdown();
            return START_NOT_STICKY;
        }
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        percent = Gain.clamp(prefs.getInt("percent",10));
        players = prefs.getBoolean("players",false);
        lastError = "";
        try {
            startForeground(ID, notice(getString(R.string.connecting)), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            current = this;
            configure(percent,players);
            handler.removeCallbacks(check);
            handler.postDelayed(check, 2500);
        } catch (RuntimeException ex) {
            Log.w("Quiet","Service",ex);
            lastError = getString(R.string.error_start);
            shutdown();
        }
        return START_NOT_STICKY;
    }

    void configure(int level, boolean usePlayers) {
        if (players != usePlayers) releaseAll();
        players = usePlayers;
        percent = Gain.clamp(level);
        error = "";
        if (players && !listening) {
            IntentFilter f = new IntentFilter(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);
            f.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
            registerReceiver(receiver, f, RECEIVER_EXPORTED);
            listening = true;
        } else if (!players && listening) {
            unregisterReceiver(receiver);
            listening = false;
        }
        if (players) {
            for (int session : new ArrayList<>(active.keySet())) apply(session);
        } else if (percent == 100) {
            detach(0);
        } else {
            apply(0);
        }
        handler.removeCallbacks(notifyLater);
        handler.postDelayed(notifyLater,180);
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (!players || current == null) return;
            int session = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1);
            if (session <= 0) return;
            if (AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(intent.getAction())) {
                detach(session);
            } else if (AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION.equals(intent.getAction())
                    && intent.getIntExtra(AudioEffect.EXTRA_CONTENT_TYPE, 0) != AudioEffect.CONTENT_TYPE_VOICE
                    && (active.containsKey(session) || active.size() < 16)) {
                apply(session);
            }
            updateNotice();
        }
    };

    private void apply(int session) {
        try {
            DynamicsProcessing dp = active.get(session);
            if (dp == null) {
                // Only one flat gain stage. Do not compress, limit or reshape the spectrum.
                DynamicsProcessing.Config cfg = new DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                    false,0, false,0, false,0, false)
                    .setInputGainAllChannelsTo(Gain.db(percent)).build();
                dp = new DynamicsProcessing(0, session, cfg);
                active.put(session,dp);
            }
            if (!dp.hasControl()) throw new IllegalStateException("No effect control");
            dp.setInputGainAllChannelsTo(Gain.db(percent));
            if (dp.setEnabled(percent < 100) != AudioEffect.SUCCESS || !verified(dp))
                throw new IllegalStateException("Gain readback mismatch");
            error = "";
        } catch (RuntimeException ex) {
            Log.w("Quiet","Failed to apply audio gain",ex);
            detach(session);
            error = players ? getString(R.string.error_player) : getString(R.string.error_global);
        }
    }

    private boolean verified(DynamicsProcessing dp) {
        try {
            if (!dp.hasControl() || dp.getEnabled() != (percent < 100)) return false;
            int count = dp.getChannelCount();
            for (int ch = 0; ch < count; ch++) {
                float value = dp.getInputGainByChannelIndex(ch);
                if (!Float.isFinite(value) || Math.abs(value-Gain.db(percent)) > .05f) return false;
            }
            return count > 0;
        } catch (RuntimeException ex) { return false; }
    }

    private void detach(int session) {
        DynamicsProcessing dp = active.remove(session);
        if (dp == null) return;
        try { if (dp.hasControl()) dp.setEnabled(false); } catch (RuntimeException ignored) {}
        try { dp.release(); } catch (RuntimeException ignored) {}
    }
    private void releaseAll() {
        for (int session : new ArrayList<>(active.keySet())) detach(session);
    }
    boolean ready() { return !active.isEmpty() && percent < 100; }
    String status() {
        if (percent == 100) return getString(R.string.original);
        if (!error.isEmpty()) return error;
        if (ready()) return players ? getString(R.string.linked) : getString(R.string.connected);
        return getString(R.string.waiting);
    }

    private Notification notice(String text) {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(this,1,new Intent(this, MainActivity.class),flags);
        PendingIntent stop = PendingIntent.getService(this,2,new Intent(this,QuietService.class).setAction(STOP),flags);
        return new Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.moon).setContentTitle(getString(R.string.notice)+percent+"%")
            .setContentText(text).setContentIntent(open).setOngoing(true)
            .setOnlyAlertOnce(true).setShowWhen(false)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(new Notification.Action.Builder(null,getString(R.string.stop),stop).build()).build();
    }
    private final Runnable notifyLater = this::updateNotice;
    private void updateNotice() {
        String state = percent + status();
        if (current == this && !state.equals(lastNotice)) {
            getSystemService(NotificationManager.class).notify(ID,notice(status()));
            lastNotice = state;
        }
    }
    private void cleanup() {
        if (current == this) current = null;
        handler.removeCallbacksAndMessages(null);
        if (listening) { unregisterReceiver(receiver); listening = false; }
        releaseAll();
        lastNotice = "";
    }
    void shutdown() {
        cleanup();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    @Override public void onDestroy() { cleanup(); super.onDestroy(); }
}
