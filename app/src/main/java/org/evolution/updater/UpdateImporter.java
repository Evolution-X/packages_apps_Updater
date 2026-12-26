/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: 2020-2022 SHIFT GmbH
 * SPDX-License-Identifier: Apache-2.0
 */
package org.evolution.updater;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.util.Log;

import org.evolution.updater.controller.UpdaterController;
import org.evolution.updater.data.Update;
import org.evolution.updater.data.UpdateStatus;
import org.evolution.updater.misc.Utils;
import org.evolution.updater.util.OtaMetadataParser;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;

public class UpdateImporter {
    private static final int REQUEST_PICK = 9061;
    private static final String TAG = "UpdateImporter";
    private static final String MIME_ZIP = "application/zip";
    private static final String FILE_NAME = "localUpdate.zip";
    private static final int COPY_BUFFER_SIZE = 1024 * 1024;
    private static final long WAKE_LOCK_TIMEOUT_MS = 15 * 60 * 1000;

    private final Activity activity;
    private final Callbacks callbacks;

    private Thread workingThread;

    public UpdateImporter(Activity activity, Callbacks callbacks) {
        this.activity = activity;
        this.callbacks = callbacks;
    }

    public void stopImport() {
        if (workingThread != null && workingThread.isAlive()) {
            workingThread.interrupt();
            workingThread = null;
        }
    }

    public void openImportPicker() {
        final Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(MIME_ZIP);
        activity.startActivityForResult(intent, REQUEST_PICK);
    }

    public boolean onResult(int requestCode, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || requestCode != REQUEST_PICK) {
            return false;
        }

        return onPicked(data.getData());
    }

    @SuppressWarnings("ResultOfMethodCallIgnored")
    private boolean onPicked(Uri uri) {
        callbacks.onImportStarted();

        final PowerManager.WakeLock wakeLock = activity.getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Updater:import");
        wakeLock.acquire(WAKE_LOCK_TIMEOUT_MS);

        workingThread = new Thread(() -> {
            File importedFile = null;
            try {
                removePreviousUpdate();
                importedFile = importFile(uri);
                verifyPackage(importedFile);

                final Update update = buildLocalUpdate(importedFile);
                addUpdate(update);
                notifyCompleted(update);
            } catch (Exception e) {
                Log.e(TAG, "Failed to import update package", e);
                // Do not store invalid update
                if (importedFile != null) {
                    importedFile.delete();
                }

                notifyCompleted(null);
            } finally {
                if (wakeLock.isHeld()) {
                    wakeLock.release();
                }
            }
        });
        workingThread.start();
        return true;
    }

    private void notifyCompleted(Update update) {
        activity.runOnUiThread(() -> {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                callbacks.onImportCompleted(update);
            }
        });
    }

    /** The new package replaces the file of the previous one, so do not offer that any longer. */
    private void removePreviousUpdate() throws IOException {
        final UpdaterController controller = UpdaterController.getInstance(activity);
        if (controller.isInstallingUpdate(Update.LOCAL_ID)) {
            throw new IOException("The previous local update is being installed");
        }
        controller.removeLocalUpdate();
    }

    @SuppressLint("SetWorldReadable")
    @SuppressWarnings("ResultOfMethodCallIgnored")
    private File importFile(Uri uri) throws IOException {
        final ParcelFileDescriptor parcelDescriptor = activity.getContentResolver()
                .openFileDescriptor(uri, "r");
        if (parcelDescriptor == null) {
            throw new IOException("Failed to obtain fileDescriptor");
        }

        final File downloadDir = Utils.getDownloadPath(activity);
        final File outFile = new File(downloadDir, FILE_NAME);
        if (outFile.exists()) {
            outFile.delete();
        }

        try (parcelDescriptor;
             FileInputStream iStream = new FileInputStream(parcelDescriptor.getFileDescriptor());
             FileOutputStream oStream = new FileOutputStream(outFile)) {
            int read;
            final byte[] buffer = new byte[COPY_BUFFER_SIZE];
            while ((read = iStream.read(buffer)) > 0) {
                if (Thread.interrupted()) {
                    throw new InterruptedIOException("Import cancelled");
                }
                oStream.write(buffer, 0, read);
            }
        } catch (IOException e) {
            outFile.delete();
            throw e;
        }

        outFile.setReadable(true, false);

        return outFile;
    }

    private Update buildLocalUpdate(File file) throws IOException {
        final OtaMetadataParser metadata = new OtaMetadataParser(file);
        final String name = activity.getString(R.string.local_update_name);
        return new Update.Builder()
            .setName(name)
            .setFile(file)
            .setFileSize(file.length())
            .setTimestamp(metadata.getTimestamp())
            .setOsPatchLevel(metadata.getSecurityPatchLevel())
            .setOsSdkLevel(metadata.getSdkLevel())
            .setStatus(UpdateStatus.VERIFIED)
            .setVersion(name)
            .build();
    }

    @SuppressWarnings("ResultOfMethodCallIgnored")
    private void verifyPackage(File file) throws Exception {
        try {
            android.os.RecoverySystem.verifyPackage(file, null, null);
        } catch (Exception e) {
            if (file.exists()) {
                file.delete();
                throw new Exception("Verification failed, file has been deleted", e);
            } else {
                throw e;
            }
        }
    }

    private void addUpdate(Update update) {
        UpdaterController controller = UpdaterController.getInstance(activity);
        controller.addLocalUpdate(update);
    }

    public interface Callbacks {
        void onImportStarted();

        void onImportCompleted(Update update);
    }
}
