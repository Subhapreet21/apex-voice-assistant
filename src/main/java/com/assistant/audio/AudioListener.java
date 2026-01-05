package com.assistant.audio;

import javax.sound.sampled.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class AudioListener implements AutoCloseable {
    // 16kHz, 16-bit, Mono, Signed, Little Endian - standard for Vosk
    public static final AudioFormat FORMAT = new AudioFormat(16000, 16, 1, true, false);
    private TargetDataLine microphone;
    private volatile boolean running = false;
    private final List<AudioDataConsumer> consumers = new CopyOnWriteArrayList<>();
    private Thread captureThread;

    public void addConsumer(AudioDataConsumer consumer) {
        consumers.add(consumer);
    }

    public void removeConsumer(AudioDataConsumer consumer) {
        consumers.remove(consumer);
    }

    public void start() throws LineUnavailableException {
        if (running)
            return;

        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        if (!AudioSystem.isLineSupported(info)) {
            throw new LineUnavailableException("Microphone not supported");
        }

        microphone = (TargetDataLine) AudioSystem.getLine(info);
        microphone.open(FORMAT);
        microphone.start();
        running = true;

        captureThread = new Thread(this::captureLoop, "Audio-Capture-Thread");
        captureThread.start();
    }

    private void captureLoop() {
        byte[] buffer = new byte[4096];
        while (running) {
            int bytesRead = microphone.read(buffer, 0, buffer.length);
            if (bytesRead > 0) {
                // Broadcast to all consumers
                for (AudioDataConsumer consumer : consumers) {
                    consumer.onData(buffer, bytesRead);
                }
            }
        }
    }

    public void stop() {
        running = false;
        if (microphone != null) {
            microphone.stop();
            microphone.close();
        }
    }

    @Override
    public void close() {
        stop();
    }

    public interface AudioDataConsumer {
        void onData(byte[] data, int length);
    }
}
