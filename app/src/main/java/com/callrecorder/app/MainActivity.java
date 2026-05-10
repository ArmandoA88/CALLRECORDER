package com.callrecorder.app;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class MainActivity extends Activity {
    private static final int REQUEST_PERMISSIONS = 100;

    private LinearLayout recordingsList;
    private TextView emptyView;
    private TextView statusView;
    private Switch autoSwitch;
    private SharedPreferences prefs;
    private MediaPlayer player;
    private File playingFile;

    private final BroadcastReceiver recordingsChangedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadRecordings();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PhoneStateReceiver.PREFS, MODE_PRIVATE);
        setContentView(buildContentView());
        requestNeededPermissions();
        loadRecordings();
        updateStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(CallMonitorService.ACTION_RECORDINGS_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(recordingsChangedReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(recordingsChangedReceiver, filter);
        }
        autoSwitch.setChecked(prefs.getBoolean(PhoneStateReceiver.KEY_AUTO_ENABLED, false));
        loadRecordings();
        updateStatus();
    }

    @Override
    protected void onPause() {
        unregisterReceiver(recordingsChangedReceiver);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopPlayback();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS) {
            updateStatus();
        }
    }

    private View buildContentView() {
        int padding = dp(20);
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.rgb(246, 248, 250));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(padding, padding, padding, padding);
        scrollView.addView(root);

        TextView title = new TextView(this);
        title.setText("Call Recorder");
        title.setTextSize(28);
        title.setTextColor(Color.rgb(17, 24, 39));
        title.setGravity(Gravity.START);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setTextSize(14);
        statusView.setTextColor(Color.rgb(75, 85, 99));
        statusView.setPadding(0, dp(8), 0, dp(16));
        root.addView(statusView);

        LinearLayout toggleRow = new LinearLayout(this);
        toggleRow.setOrientation(LinearLayout.HORIZONTAL);
        toggleRow.setGravity(Gravity.CENTER_VERTICAL);
        toggleRow.setPadding(0, dp(8), 0, dp(8));
        root.addView(toggleRow);

        TextView toggleLabel = new TextView(this);
        toggleLabel.setText("Auto record calls");
        toggleLabel.setTextSize(18);
        toggleLabel.setTextColor(Color.rgb(17, 24, 39));
        toggleRow.addView(toggleLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        autoSwitch = new Switch(this);
        autoSwitch.setChecked(prefs.getBoolean(PhoneStateReceiver.KEY_AUTO_ENABLED, false));
        autoSwitch.setOnCheckedChangeListener(this::onAutoRecordChanged);
        toggleRow.addView(autoSwitch);

        TextView recordingsHeader = new TextView(this);
        recordingsHeader.setText("Recordings");
        recordingsHeader.setTextSize(22);
        recordingsHeader.setTextColor(Color.rgb(17, 24, 39));
        recordingsHeader.setPadding(0, dp(24), 0, dp(8));
        root.addView(recordingsHeader);

        emptyView = new TextView(this);
        emptyView.setText("No recordings yet");
        emptyView.setTextSize(15);
        emptyView.setTextColor(Color.rgb(107, 114, 128));
        emptyView.setPadding(0, dp(12), 0, dp(12));
        root.addView(emptyView);

        recordingsList = new LinearLayout(this);
        recordingsList.setOrientation(LinearLayout.VERTICAL);
        root.addView(recordingsList);

        return scrollView;
    }

    private void onAutoRecordChanged(CompoundButton button, boolean enabled) {
        if (enabled && !hasRequiredPermissions()) {
            button.setChecked(false);
            requestNeededPermissions();
            return;
        }

        prefs.edit().putBoolean(PhoneStateReceiver.KEY_AUTO_ENABLED, enabled).apply();
        Intent intent = new Intent(this, CallMonitorService.class);
        intent.setAction(enabled ? CallMonitorService.ACTION_START : CallMonitorService.ACTION_STOP);

        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } else {
            startService(intent);
        }
        updateStatus();
    }

    private void loadRecordings() {
        recordingsList.removeAllViews();
        File[] files = RecordingStore.listRecordings(this);
        emptyView.setVisibility(files.length == 0 ? View.VISIBLE : View.GONE);

        for (File file : files) {
            recordingsList.addView(recordingRow(file));
        }
    }

    private View recordingRow(File file) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));

        TextView name = new TextView(this);
        name.setText(file.getName());
        name.setTextSize(16);
        name.setTextColor(Color.rgb(17, 24, 39));
        row.addView(name);

        String date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(file.lastModified()));
        TextView meta = new TextView(this);
        meta.setText(date + "  " + Formatter.formatShortFileSize(this, file.length()));
        meta.setTextSize(13);
        meta.setTextColor(Color.rgb(107, 114, 128));
        meta.setPadding(0, dp(2), 0, dp(8));
        row.addView(meta);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(actions);

        Button play = new Button(this);
        play.setText(file.equals(playingFile) ? "Stop" : "Play");
        play.setOnClickListener(v -> {
            if (file.equals(playingFile)) {
                stopPlayback();
            } else {
                playRecording(file);
            }
            loadRecordings();
        });
        actions.addView(play);

        Button delete = new Button(this);
        delete.setText("Delete");
        delete.setOnClickListener(v -> {
            if (file.equals(playingFile)) {
                stopPlayback();
            }
            if (!file.delete()) {
                Toast.makeText(this, "Could not delete recording", Toast.LENGTH_SHORT).show();
            }
            loadRecordings();
        });
        actions.addView(delete);

        return row;
    }

    private void playRecording(File file) {
        stopPlayback();
        try {
            player = new MediaPlayer();
            player.setDataSource(file.getAbsolutePath());
            player.setOnCompletionListener(mp -> {
                stopPlayback();
                loadRecordings();
            });
            player.prepare();
            player.start();
            playingFile = file;
        } catch (Exception e) {
            stopPlayback();
            Toast.makeText(this, "Could not play recording", Toast.LENGTH_SHORT).show();
        }
    }

    private void stopPlayback() {
        if (player != null) {
            player.release();
            player = null;
        }
        playingFile = null;
    }

    private void requestNeededPermissions() {
        List<String> permissions = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.RECORD_AUDIO);
        }
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.READ_PHONE_STATE);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!permissions.isEmpty()) {
            requestPermissions(permissions.toArray(new String[0]), REQUEST_PERMISSIONS);
        }
    }

    private boolean hasRequiredPermissions() {
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
    }

    private void updateStatus() {
        boolean enabled = prefs.getBoolean(PhoneStateReceiver.KEY_AUTO_ENABLED, false);
        if (!hasRequiredPermissions()) {
            statusView.setText("Microphone and phone permissions are required.");
        } else if (enabled) {
            statusView.setText("Ready. The foreground service is monitoring calls.");
        } else {
            statusView.setText("Off. Turn on auto recording to monitor calls.");
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
