package com.foodspot.desktop.ui;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Non-blocking pure Java audio chime + optional Windows TTS announcement for Kitchen prep alerts.
 */
public final class AudioNotifier {

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "FoodSpot-KitchenAudio");
        t.setDaemon(true);
        return t;
    });

    private static volatile boolean muted = false;

    private AudioNotifier() {}

    public static boolean isMuted() { return muted; }
    public static void setMuted(boolean m) { muted = m; }

    public static void announceAsync(String message) {
        if (muted || message == null || message.isBlank()) return;
        EXEC.submit(() -> {
            playChime();
            speakWindows(message);
        });
    }

    private static void playChime() {
        try {
            float sampleRate = 22050f;
            AudioFormat af = new AudioFormat(sampleRate, 8, 1, true, false);
            try (SourceDataLine line = AudioSystem.getSourceDataLine(af)) {
                line.open(af);
                line.start();
                writeTone(line, sampleRate, 660.0, 120);
                writeTone(line, sampleRate, 880.0, 170);
                line.drain();
            }
        } catch (Exception ignored) {}
    }

    private static void writeTone(SourceDataLine line, float sampleRate, double hz, int ms) {
        int count = (int) ((sampleRate * ms) / 1000.0);
        byte[] buf = new byte[count];
        for (int i = 0; i < count; i++) {
            double angle = i / (sampleRate / hz) * 2.0 * Math.PI;
            double env = Math.min(1.0, (count - i) / 400.0);
            buf[i] = (byte) (Math.sin(angle) * 65.0 * env);
        }
        line.write(buf, 0, buf.length);
    }

    private static void speakWindows(String text) {
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) return;
        String safe = text.replace("'", " ").replace("\"", " ").replace("\n", " ");
        try {
            Process p = new ProcessBuilder(
                    "powershell", "-NoProfile", "-Command",
                    "Add-Type -AssemblyName System.Speech; "
                            + "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; "
                            + "$s.Rate = 0; $s.Speak('" + safe + "')"
            ).start();
            p.waitFor();
        } catch (Exception ignored) {}
    }
}
