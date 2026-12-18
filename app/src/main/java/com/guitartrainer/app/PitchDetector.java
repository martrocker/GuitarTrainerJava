package com.guitartrainer.app;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Process;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure-Java real-time microphone pitch detector using AudioRecord + YIN algorithm.
 */
public final class PitchDetector {

    private static final int SAMPLE_RATE = 44100;
    private static final int WIN = 4096;
    private static final int HALF = 2048;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger latestMidi = new AtomicInteger(-1);

    private AudioRecord recorder;
    private Thread thread;

    @SuppressLint("MissingPermission")
    public synchronized boolean start() {
        if (running.get()) return true;

        int minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        if (minBuf <= 0) return false;
        int bufSize = Math.max(minBuf * 2, WIN * 2);

        int[] sources = {
                MediaRecorder.AudioSource.UNPROCESSED,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC
        };

        AudioRecord rec = null;
        for (int src : sources) {
            try {
                AudioRecord candidate = new AudioRecord(
                        src,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufSize
                );
                if (candidate.getState() == AudioRecord.STATE_INITIALIZED) {
                    rec = candidate;
                    break;
                }
                candidate.release();
            } catch (IllegalArgumentException | SecurityException ignored) {
            }
        }

        if (rec == null) return false;

        try {
            rec.startRecording();
        } catch (IllegalStateException e) {
            rec.release();
            return false;
        }

        recorder = rec;
        latestMidi.set(-1);
        running.set(true);
        thread = new Thread(this::captureLoop, "GuitarPitchYIN");
        thread.start();
        return true;
    }

    public synchronized void stop() {
        if (!running.getAndSet(false)) return;
        if (thread != null) {
            try {
                thread.join(350);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            thread = null;
        }
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (IllegalStateException ignored) {
            }
            recorder.release();
            recorder = null;
        }
        latestMidi.set(-1);
    }

    public boolean isRunning() {
        return running.get();
    }

    public int getLatestMidi() {
        return latestMidi.get();
    }

    private void captureLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        short[] readBuf = new short[1024];
        float[] ring = new float[WIN];
        float[] frame = new float[WIN];
        int ringPos = 0;
        int filled = 0;

        int tmax = Math.min(HALF - 1, SAMPLE_RATE / 70);
        int tmin = SAMPLE_RATE / 1000;
        float[] diff = new float[tmax + 1];

        while (running.get()) {
            AudioRecord rec = recorder;
            if (rec == null) break;
            int n = rec.read(readBuf, 0, readBuf.length);
            if (n <= 0) continue;

            for (int i = 0; i < n; i++) {
                ring[ringPos] = readBuf[i] / 32768f;
                ringPos = (ringPos + 1) & (WIN - 1);
            }
            if (filled < WIN) {
                filled += n;
                if (filled < WIN) continue;
            }

            // Linearize circular buffer
            int tail = WIN - ringPos;
            System.arraycopy(ring, ringPos, frame, 0, tail);
            System.arraycopy(ring, 0, frame, tail, ringPos);

            latestMidi.set(detectYin(frame, diff, tmin, tmax));
        }
    }

    private static int detectYin(float[] buf, float[] d, int tmin, int tmax) {
        double r = 0;
        for (int i = 0; i < WIN; i++) {
            r += buf[i] * buf[i];
        }
        if (Math.sqrt(r / WIN) < 0.008) return -1;

        for (int tau = 1; tau <= tmax; tau++) {
            float sum = 0f;
            for (int j = 0; j < HALF; j++) {
                float x = buf[j] - buf[j + tau];
                sum += x * x;
            }
            d[tau] = sum;
        }

        float run = 0f;
        for (int tau = 1; tau <= tmax; tau++) {
            run += d[tau];
            d[tau] = run > 0f ? (d[tau] * tau / run) : 1f;
        }

        for (int tau = tmin; tau < tmax; tau++) {
            if (d[tau] < 0.15f) {
                while (tau + 1 < tmax && d[tau + 1] < d[tau]) {
                    tau++;
                }
                double freq = SAMPLE_RATE / (double) tau;
                return (int) Math.round(69.0 + 12.0 * (Math.log(freq / 440.0) / Math.log(2.0)));
            }
        }
        return -1;
    }
}
