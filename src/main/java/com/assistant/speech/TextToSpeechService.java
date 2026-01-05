package com.assistant.speech;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class TextToSpeechService {
    private static final Logger logger = LoggerFactory.getLogger(TextToSpeechService.class);

    public void speak(String text) {
        if (text == null || text.trim().isEmpty())
            return;

        logger.info("Speaking: {}", text);

        // Run in a separate thread to avoid blocking the UI
        new Thread(() -> {
            try {
                // Use PowerShell to access System.Speech.Synthesis
                // -Command "Add-Type -AssemblyName System.Speech; $speak = New-Object
                // System.Speech.Synthesis.SpeechSynthesizer; $speak.Speak('text')"
                String escapedText = text.replace("'", "''"); // Escape single quotes for PowerShell
                String command = String.format(
                        "Add-Type -AssemblyName System.Speech; " +
                                "$speak = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                                "$speak.Rate = 0; " + // Normal speed
                                "$speak.Speak('%s');",
                        escapedText);

                ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-Command", command);
                pb.start().waitFor();
            } catch (IOException | InterruptedException e) {
                logger.error("Failed to execute TTS", e);
            }
        }).start();
    }
}
