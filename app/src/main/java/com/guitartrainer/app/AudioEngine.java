package com.guitartrainer.app;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Process;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure-Java real-time audio engine using AudioTrack:
 * - Extended Karplus-Strong guitar & bass synthesis (acoustic, clean electric, saturated, bass)
 * - Synthesized kick, snare, hi-hat drums
 * - Sample-accurate metronome clicks
 * - Polyphonic voice mixer with smooth session fade-out
 */
public final class AudioEngine {

    public static final int SAMPLE_RATE = 44100;
    private static final int CHUNK_FRAMES = 512;

    private static final class Voice {
        final float[] buf;
        final long startFrame;
        final int holdFrames;
        final float gainL;
        final float gainR;
        final int sessionId;
        final boolean isClick;
        int pos = 0;
        float env = 1.0f;
        boolean releasing = false;

        Voice(float[] buf, long startFrame, int holdFrames, float gainL, float gainR, int sessionId, boolean isClick) {
            this.buf = buf;
            this.startFrame = startFrame;
            this.holdFrames = holdFrames;
            this.gainL = gainL;
            this.gainR = gainR;
            this.sessionId = sessionId;
            this.isClick = isClick;
        }
    }

    private final ConcurrentHashMap<String, float[]> ksCache = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<Voice> incoming = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger currentSession = new AtomicInteger(1);
    private final ExecutorService synthExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "GuitarSynthWorker");
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

    private AudioTrack track;
    private Thread renderThread;
    private volatile long writtenFrames = 0;

    private final float[] clickAccentBuf;
    private final float[] clickNormalBuf;
    private final float[] kickBuf;
    private final float[] snareBuf;
    private final float[] hatBuf;

    public AudioEngine() {
        clickAccentBuf = buildClick(true);
        clickNormalBuf = buildClick(false);
        kickBuf = buildKick();
        snareBuf = buildSnare();
        hatBuf = buildHat();
    }

    public synchronized void start() {
        if (running.get()) return;
        int minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        int bufBytes = Math.max(minBuf, CHUNK_FRAMES * 4 * 4);

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        AudioFormat fmt = new AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build();

        track = new AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(fmt)
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build();

        writtenFrames = 0;
        incoming.clear();
        running.set(true);
        track.play();

        renderThread = new Thread(this::renderLoop, "GuitarAudioEngine");
        renderThread.start();
    }

    public synchronized void stop() {
        if (!running.getAndSet(false)) return;
        if (renderThread != null) {
            try {
                renderThread.join(400);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            renderThread = null;
        }
        if (track != null) {
            try {
                track.pause();
                track.flush();
                track.stop();
            } catch (IllegalStateException ignored) {
            }
            track.release();
            track = null;
        }
        incoming.clear();
    }

    public void newSession() {
        currentSession.incrementAndGet();
    }

    public void endSession() {
        currentSession.incrementAndGet();
    }

    /**
     * Current audible playback time in seconds (based on hardware playback head).
     */
    public double getCurrentTimeSec() {
        AudioTrack t = track;
        if (t != null && running.get()) {
            long head = t.getPlaybackHeadPosition() & 0xFFFFFFFFL;
            return head / (double) SAMPLE_RATE;
        }
        return writtenFrames / (double) SAMPLE_RATE;
    }

    public void preloadNote(int midi, String timbre) {
        String key = timbre + midi;
        if (ksCache.containsKey(key)) return;
        synthExecutor.execute(() -> getKsBuffer(midi, timbre));
    }

    public void preloadNotesAsync(Iterable<Integer> midis, String timbre) {
        for (int midi : midis) {
            preloadNote(midi, timbre);
        }
    }

    public void shutdown() {
        stop();
        synthExecutor.shutdownNow();
    }

    public void scheduleClick(double timeSec, boolean accent) {
        if (!running.get()) return;
        long sf = Math.max(writtenFrames, Math.round(timeSec * SAMPLE_RATE));
        float[] buf = accent ? clickAccentBuf : clickNormalBuf;
        float vol = accent ? 0.80f : 0.54f;
        incoming.add(new Voice(buf, sf, buf.length, vol, vol, currentSession.get(), true));
    }

    public void scheduleNote(int midi, double timeSec, double holdSec, float vol, float pan, String timbre) {
        if (!running.get() || vol <= 0.001f) return;
        String key = timbre + midi;
        float[] buf = ksCache.get(key);
        if (buf == null) {
            // Synthesize asynchronously so the UI thread never freezes on a cache miss
            final int sess = currentSession.get();
            synthExecutor.execute(() -> {
                float[] ready = getKsBuffer(midi, timbre);
                if (!running.get() || currentSession.get() != sess) return;
                enqueueVoice(ready, timeSec, holdSec, vol, pan, sess);
            });
            return;
        }
        enqueueVoice(buf, timeSec, holdSec, vol, pan, currentSession.get());
    }

    private void enqueueVoice(float[] buf, double timeSec, double holdSec, float vol, float pan, int sess) {
        long sf = Math.max(writtenFrames, Math.round(timeSec * SAMPLE_RATE));
        int holdFrames = Math.max(256, (int) Math.round(holdSec * SAMPLE_RATE));
        float p = Math.max(-1f, Math.min(1f, pan));
        float gL = vol * (float) Math.cos((p + 1f) * Math.PI * 0.25);
        float gR = vol * (float) Math.sin((p + 1f) * Math.PI * 0.25);
        incoming.add(new Voice(buf, sf, holdFrames, gL, gR, sess, false));
    }

    public void scheduleStrum(int[] voicing, double timeSec, double holdSec, float vol, String timbre) {
        if (voicing == null || voicing.length == 0) return;
        // Limit strum polyphony to at most 4 strings to keep audio mixing silky smooth
        int count = Math.min(voicing.length, 4);
        for (int i = 0; i < count; i++) {
            float v = vol * (1f - i * 0.05f);
            float pan = (i - (count - 1) / 2f) * 0.15f;
            scheduleNote(voicing[i], timeSec + i * 0.013, holdSec, v, pan, timbre);
        }
    }

    public void scheduleKick(double timeSec, float vol) {
        if (!running.get() || vol <= 0.001f) return;
        long sf = Math.max(writtenFrames, Math.round(timeSec * SAMPLE_RATE));
        incoming.add(new Voice(kickBuf, sf, kickBuf.length, vol, vol, currentSession.get(), false));
    }

    public void scheduleSnare(double timeSec, float vol) {
        if (!running.get() || vol <= 0.001f) return;
        long sf = Math.max(writtenFrames, Math.round(timeSec * SAMPLE_RATE));
        incoming.add(new Voice(snareBuf, sf, snareBuf.length, vol, vol, currentSession.get(), false));
    }

    public void scheduleHat(double timeSec, float vol) {
        if (!running.get() || vol <= 0.001f) return;
        long sf = Math.max(writtenFrames, Math.round(timeSec * SAMPLE_RATE));
        incoming.add(new Voice(hatBuf, sf, hatBuf.length, vol, vol, currentSession.get(), false));
    }

    private void renderLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        List<Voice> active = new ArrayList<>(32);
        float[] mixL = new float[CHUNK_FRAMES];
        float[] mixR = new float[CHUNK_FRAMES];
        short[] pcm = new short[CHUNK_FRAMES * 2];

        // Simple stereo room ambience delay line (~28ms / ~37ms)
        int revLenL = 1237;
        int revLenR = 1631;
        float[] revL = new float[revLenL];
        float[] revR = new float[revLenR];
        int rpL = 0, rpR = 0;

        final float releaseDecay = (float) Math.exp(-1.0 / (0.06 * SAMPLE_RATE));
        final float stopDecay = (float) Math.exp(-1.0 / (0.025 * SAMPLE_RATE));

        while (running.get()) {
            Voice vNew;
            while ((vNew = incoming.poll()) != null) {
                if (active.size() >= 18) {
                    // Drop oldest non-click voice so polyphony never stalls the audio thread
                    for (int r = 0; r < active.size(); r++) {
                        if (!active.get(r).isClick) {
                            active.remove(r);
                            break;
                        }
                    }
                }
                active.add(vNew);
            }

            for (int i = 0; i < CHUNK_FRAMES; i++) {
                mixL[i] = 0f;
                mixR[i] = 0f;
            }

            long blockStart = writtenFrames;
            long blockEnd = blockStart + CHUNK_FRAMES;
            int sess = currentSession.get();

            Iterator<Voice> it = active.iterator();
            while (it.hasNext()) {
                Voice v = it.next();
                boolean stale = !v.isClick && v.sessionId != sess;
                if (v.startFrame >= blockEnd) {
                    if (stale) it.remove();
                    continue;
                }

                int startOffset = (int) Math.max(0, v.startFrame - blockStart);
                float[] buf = v.buf;
                int bufLen = buf.length;
                float gL = v.gainL;
                float gR = v.gainR;
                boolean done = false;

                for (int i = startOffset; i < CHUNK_FRAMES; i++) {
                    if (v.pos >= bufLen) {
                        done = true;
                        break;
                    }
                    if (stale) {
                        v.env *= stopDecay;
                    } else if (v.pos >= v.holdFrames || v.releasing) {
                        v.releasing = true;
                        v.env *= releaseDecay;
                    }
                    if (v.env < 0.0005f) {
                        done = true;
                        break;
                    }
                    float s = buf[v.pos++] * v.env;
                    mixL[i] += s * gL;
                    mixR[i] += s * gR;
                }

                if (done) {
                    it.remove();
                }
            }

            // Light stereo ambience + soft saturation master bus
            for (int i = 0; i < CHUNK_FRAMES; i++) {
                float dryL = mixL[i];
                float dryR = mixR[i];

                float rOutL = revL[rpL];
                float rOutR = revR[rpR];
                revL[rpL] = dryL * 0.14f + rOutR * 0.32f;
                revR[rpR] = dryR * 0.14f + rOutL * 0.32f;
                if (++rpL >= revLenL) rpL = 0;
                if (++rpR >= revLenR) rpR = 0;

                float outL = softLimit((dryL + rOutL) * 0.85f);
                float outR = softLimit((dryR + rOutR) * 0.85f);

                pcm[i * 2] = (short) (outL * 32767f);
                pcm[i * 2 + 1] = (short) (outR * 32767f);
            }

            AudioTrack t = track;
            if (t == null || !running.get()) break;
            int written = t.write(pcm, 0, pcm.length);
            if (written > 0) {
                writtenFrames += written / 2;
            }
        }
    }

    private static float softLimit(float x) {
        if (x > 0.85f) return 0.85f + 0.15f * (float) Math.tanh((x - 0.85f) / 0.15f);
        if (x < -0.85f) return -0.85f + 0.15f * (float) Math.tanh((x + 0.85f) / 0.15f);
        return x;
    }

    private float[] getKsBuffer(int midi, String timbre) {
        String key = timbre + midi;
        float[] cached = ksCache.get(key);
        if (cached != null) return cached;
        float[] synth = ksRaw(midi, timbre, SAMPLE_RATE);
        if (ksCache.size() > 160) {
            ksCache.clear();
        }
        ksCache.put(key, synth);
        return synth;
    }

    /**
     * Extended Karplus-Strong plucked string model matching the original app's timbres.
     */
    private static float[] ksRaw(int midi, String tm, int sr) {
        double f = 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
        double t60 = "bs".equals(tm) ? 1.6 : ("ac".equals(tm) ? 1.6 : 2.0);
        int n = (int) Math.floor(sr * Math.min(t60 + 0.2, 1.8));
        double d = sr / f - 0.5;
        int len = Math.max(2, (int) Math.floor(d - 0.5));
        double fr = d - len;
        double c = (1.0 - fr) / (1.0 + fr);
        double decay = Math.pow(0.001, 1.0 / (f * t60));

        float[] line = new float[len];
        double a = "ac".equals(tm) ? 0.5 : ("bs".equals(tm) ? 0.7 : 0.35);
        Random rnd = new Random(midi * 31L + tm.hashCode());
        double lp = 0;
        for (int i = 0; i < len; i++) {
            lp = a * lp + (1.0 - a) * (rnd.nextDouble() * 2.0 - 1.0);
            line[i] = (float) lp;
        }

        double pkRatio = "ac".equals(tm) ? 0.13 : ("bs".equals(tm) ? 0.2 : 0.18);
        int pk = Math.max(1, (int) Math.floor(len * pkRatio));
        for (int i = len - 1; i >= pk; i--) {
            line[i] -= line[i - pk];
        }

        float[] out = new float[n];
        int p = 0;
        double pv = 0, ax = 0, ay = 0;
        for (int i = 0; i < n; i++) {
            double y = line[p];
            double l = 0.5 * (y + pv) * decay;
            pv = y;
            double ap = c * l + ax - c * ay;
            ax = l;
            ay = ap;
            line[p] = (float) ap;
            if (++p >= len) p = 0;
            out[i] = (float) y;
        }

        if ("el".equals(tm) || "sat".equals(tm)) {
            int k = Math.max(1, (int) Math.floor(len * 0.17));
            for (int i = n - 1; i >= k; i--) {
                out[i] -= out[i - k];
            }
        }

        double lo = "ac".equals(tm) ? 0.3 : ("bs".equals(tm) ? 0.6 : 0.15);
        double z = 0;
        double pkv = 1e-9;
        for (int i = 0; i < n; i++) {
            z = lo * z + (1.0 - lo) * out[i];
            out[i] = (float) z;
            double av = Math.abs(z);
            if (av > pkv) pkv = av;
        }

        double sc = 0.85 / pkv;
        int tail = (int) Math.floor(sr * 0.08);
        double cabLp = 0;
        for (int i = 0; i < n; i++) {
            double v = out[i] * sc;
            if ("sat".equals(tm)) {
                v = Math.tanh(4.5 * v) * 0.72;
                cabLp = 0.45 * cabLp + 0.55 * v;
                v = cabLp;
            } else if ("bs".equals(tm)) {
                cabLp = 0.72 * cabLp + 0.28 * v;
                v = cabLp * 1.1;
            }
            if (i < 64) v *= i / 64.0;
            if (i > n - tail) v *= (n - i) / (double) tail;
            out[i] = (float) v;
        }
        return out;
    }

    /**
     * Warm, crisp, non-fatiguing studio woodblock + subtle clave transient.
     * Avoids harsh aliased square waves while remaining unmistakably identifiable
     * over acoustic or electric guitar practice.
     */
    private static float[] buildClick(boolean accent) {
        int n = (int) (SAMPLE_RATE * 0.055);
        float[] out = new float[n];
        double fBody = accent ? 1480.0 : 980.0;
        double fHarm = accent ? 2960.0 : 1960.0;
        double fWood = fBody * 2.76; // hollow woodblock resonant overtone
        double decayBody = accent ? 0.011 : 0.013;
        double decayTap = 0.0022;
        int fadeIn = Math.max(1, (int) (SAMPLE_RATE * 0.0012)); // 1.2ms cosine ramp (zero pop)
        int fadeOut = Math.max(1, (int) (SAMPLE_RATE * 0.006));
        Random rng = new Random(accent ? 1901 : 1902);
        double lpNoise = 0.0;

        for (int i = 0; i < n; i++) {
            double t = i / (double) SAMPLE_RATE;
            // Warm wooden body (pure sines — zero harsh aliasing)
            double body = Math.sin(2.0 * Math.PI * fBody * t) * Math.exp(-t / decayBody);
            double harm = 0.24 * Math.sin(2.0 * Math.PI * fHarm * t) * Math.exp(-t / (decayBody * 0.65));
            double wood = 0.12 * Math.sin(2.0 * Math.PI * fWood * t) * Math.exp(-t / (decayBody * 0.35));

            // Short clave-like filtered transient for instant rhythmic precision
            double raw = rng.nextDouble() * 2.0 - 1.0;
            lpNoise = 0.55 * lpNoise + 0.45 * raw;
            double tap = 0.32 * lpNoise * Math.exp(-t / decayTap);

            double env = 1.0;
            if (i < fadeIn) {
                env = 0.5 * (1.0 - Math.cos(Math.PI * i / fadeIn));
            } else if (i > n - fadeOut) {
                env = (n - i) / (double) fadeOut;
            }
            out[i] = (float) Math.max(-0.95, Math.min(0.95, (body + harm + wood + tap) * env * 0.78));
        }
        return out;
    }

    private static float[] buildKick() {
        int n = (int) (SAMPLE_RATE * 0.32);
        float[] out = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) SAMPLE_RATE;
            double freq = 48.0 + 92.0 * Math.exp(-t / 0.045);
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double env = Math.exp(-t / 0.085);
            out[i] = (float) (Math.sin(phase) * env);
        }
        return out;
    }

    private static float[] buildSnare() {
        int n = (int) (SAMPLE_RATE * 0.20);
        float[] out = new float[n];
        Random rnd = new Random(77);
        double lp = 0, hp = 0, prevIn = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) SAMPLE_RATE;
            double noise = rnd.nextDouble() * 2.0 - 1.0;
            // Simple bandpass approximation around 1900 Hz
            hp = 0.85 * (hp + noise - prevIn);
            prevIn = noise;
            lp = 0.65 * lp + 0.35 * hp;
            double nEnv = Math.exp(-t / 0.045);
            double body = Math.sin(2.0 * Math.PI * 190.0 * t) * Math.exp(-t / 0.028) * 0.5;
            out[i] = (float) (lp * nEnv * 1.4 + body);
        }
        return out;
    }

    private static float[] buildHat() {
        int n = (int) (SAMPLE_RATE * 0.06);
        float[] out = new float[n];
        Random rnd = new Random(99);
        double hp = 0, prevIn = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) SAMPLE_RATE;
            double noise = rnd.nextDouble() * 2.0 - 1.0;
            hp = 0.45 * (hp + noise - prevIn);
            prevIn = noise;
            double env = Math.exp(-t / 0.012);
            out[i] = (float) (hp * env);
        }
        return out;
    }
}
