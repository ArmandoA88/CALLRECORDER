package com.callrecorder.app;

import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

final class RecordingStore {
    private static final String DIRECTORY_NAME = "CallRecordings";
    private static final SimpleDateFormat FILE_DATE =
            new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US);

    private RecordingStore() {
    }

    static File recordingsDirectory(Context context) {
        File musicDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        File dir = new File(musicDir, DIRECTORY_NAME);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    static File newRecordingFile(Context context) {
        String fileName = "call_" + FILE_DATE.format(new Date()) + ".m4a";
        return new File(recordingsDirectory(context), fileName);
    }

    static File[] listRecordings(Context context) {
        File[] files = recordingsDirectory(context).listFiles((dir, name) -> name.endsWith(".m4a"));
        if (files == null) {
            return new File[0];
        }
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return files;
    }
}
