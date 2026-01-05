package com.assistant.speech;

import com.assistant.audio.AudioListener;
import com.assistant.events.VoiceEvent;
import com.assistant.events.VoiceEventBus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.IOException;

public class OfflineSpeechRecognizer implements AudioListener.AudioDataConsumer, AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(OfflineSpeechRecognizer.class);
    private final Recognizer recognizer;
    private volatile boolean enabled = false;
    private final ObjectMapper mapper = new ObjectMapper();

    public OfflineSpeechRecognizer(Model model) throws IOException {
        this.recognizer = new Recognizer(model, 16000);
        logger.info("OfflineSpeechRecognizer initialized.");
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (enabled) {
            recognizer.reset();
            logger.info("Speech recognition ENABLED");
        } else {
            logger.info("Speech recognition DISABLED");
        }
    }

    @Override
    public void onData(byte[] data, int length) {
        if (!enabled)
            return;

        if (recognizer.acceptWaveForm(data, length)) {
            String resultJson = recognizer.getResult();
            processResult(resultJson, true);
        } else {
            String partialJson = recognizer.getPartialResult();
            processResult(partialJson, false);
        }
    }

    private void processResult(String json, boolean isFinal) {
        try {
            JsonNode root = mapper.readTree(json);
            String text = isFinal ? root.path("text").asText() : root.path("partial").asText();

            if (text != null && !text.isEmpty()) {
                VoiceEvent.Type type = isFinal ? VoiceEvent.Type.FINAL_RESULT : VoiceEvent.Type.PARTIAL_RESULT;
                VoiceEventBus.getInstance().publish(new VoiceEvent(type, text));
            }
        } catch (Exception e) {
            logger.error("Error parsing recognition result", e);
        }
    }

    @Override
    public void close() {
        recognizer.close();
    }
}
