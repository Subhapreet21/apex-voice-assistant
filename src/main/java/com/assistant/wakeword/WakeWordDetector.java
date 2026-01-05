package com.assistant.wakeword;

import com.assistant.audio.AudioListener;
import com.assistant.events.VoiceEvent;
import com.assistant.events.VoiceEventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.IOException;

public class WakeWordDetector implements AudioListener.AudioDataConsumer, AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(WakeWordDetector.class);
    private final Recognizer recognizer;
    private final String wakeWord;
    private volatile boolean enabled = true;

    public WakeWordDetector(Model model, String wakeWord) throws IOException {
        this.wakeWord = wakeWord;
        // Construct grammar to only listen for the wake word
        // "[unk]" is for unknown words
        String grammar = "[\"" + wakeWord + "\", \"[unk]\"]";
        this.recognizer = new Recognizer(model, 16000, grammar);
        logger.info("WakeWordDetector initialized for word: {}", wakeWord);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (enabled) {
            recognizer.reset();
        }
    }

    @Override
    public void onData(byte[] data, int length) {
        if (!enabled)
            return;

        // processing audio with Vosk
        if (recognizer.acceptWaveForm(data, length)) {
            String result = recognizer.getResult();
            // Simple parsing to avoid full JSON lib overhead here if possible,
            // but the result is {"text": "hey java"} or {"text": "[unk]"} or {"text": ""}
            if (result.contains("\"" + wakeWord + "\"")) {
                logger.info("Wake word detected!");
                VoiceEventBus.getInstance().publish(new VoiceEvent(VoiceEvent.Type.WAKE_WORD_DETECTED, wakeWord));
            }
        }
    }

    @Override
    public void close() {
        recognizer.close();
    }
}
