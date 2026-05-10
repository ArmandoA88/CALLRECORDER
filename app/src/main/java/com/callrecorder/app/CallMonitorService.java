package com.callrecorder.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.IBinder;
import android.telephony.TelephonyManager;

import java.io.File;

public class CallMonitorService extends Service {
    static final String ACTION_START = "com.callrecorder.app.START";
    static final String ACTION_STOP = "com.callrecorder.app.STOP";
    static final String ACTION_PHONE_STATE = "com.callrecorder.app.PHONE_STATE";
    static final String ACTION_RECORDINGS_CHANGED = "com.callrecorder.app.RECORDINGS_CHANGED";

    private static final String CHANNEL_ID = "call_recording";
    private static final int NOTIFICATION_ID = 42;

    private MediaRecorder recorder;
    private File activeFile;
    private boolean receiverRegistered;

    private final BroadcastReceiver phoneReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) {
                handlePhoneState(intent.getStringExtra(TelephonyManager.EXTRA_STATE));
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        registerPhoneReceiver();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIFICATION_ID, buildNotification());

        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopRecording();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (intent != null && ACTION_PHONE_STATE.equals(action)) {
            handlePhoneState(intent.getStringExtra(TelephonyManager.EXTRA_STATE));
        } else {
            checkCurrentCallState();
        }

        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        stopRecording();
        if (receiverRegistered) {
            unregisterReceiver(phoneReceiver);
            receiverRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void registerPhoneReceiver() {
        if (receiverRegistered) {
            return;
        }
        IntentFilter filter = new IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(phoneReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(phoneReceiver, filter);
        }
        receiverRegistered = true;
    }

    private void checkCurrentCallState() {
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        TelephonyManager telephonyManager = getSystemService(TelephonyManager.class);
        if (telephonyManager == null) {
            return;
        }

        int callState = telephonyManager.getCallState();
        if (callState == TelephonyManager.CALL_STATE_OFFHOOK) {
            startRecording();
        } else if (callState == TelephonyManager.CALL_STATE_IDLE) {
            stopRecording();
        }
    }

    private void handlePhoneState(String state) {
        if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
            startRecording();
        } else if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)) {
            stopRecording();
        }
    }

    private void startRecording() {
        if (recorder != null) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        activeFile = RecordingStore.newRecordingFile(this);
        try {
            recorder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    ? new MediaRecorder(this)
                    : new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioEncodingBitRate(128000);
            recorder.setAudioSamplingRate(44100);
            recorder.setOutputFile(activeFile.getAbsolutePath());
            recorder.prepare();
            recorder.start();
            startForeground(NOTIFICATION_ID, buildNotification());
        } catch (RuntimeException | java.io.IOException e) {
            releaseRecorder();
            if (activeFile != null && activeFile.exists()) {
                activeFile.delete();
            }
            activeFile = null;
        }
    }

    private void stopRecording() {
        if (recorder == null) {
            return;
        }

        try {
            recorder.stop();
        } catch (RuntimeException ignored) {
            if (activeFile != null && activeFile.exists()) {
                activeFile.delete();
            }
        } finally {
            releaseRecorder();
            activeFile = null;
            sendBroadcast(new Intent(ACTION_RECORDINGS_CHANGED).setPackage(getPackageName()));
            startForeground(NOTIFICATION_ID, buildNotification());
        }
    }

    private void releaseRecorder() {
        if (recorder != null) {
            recorder.reset();
            recorder.release();
            recorder = null;
        }
    }

    private Notification buildNotification() {
        Intent activityIntent = new Intent(this, MainActivity.class);
        PendingIntent contentIntent = PendingIntent.getActivity(
                this,
                0,
                activityIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        String text = recorder == null ? "Waiting for calls" : "Recording call";
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        return builder
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("Call Recorder")
                .setContentText(text)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Call recording",
                NotificationManager.IMPORTANCE_LOW
        );
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(channel);
        }
    }
}
