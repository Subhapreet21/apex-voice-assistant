package com.assistant;

import com.assistant.audio.AudioListener;
import com.assistant.events.VoiceEvent;
import com.assistant.events.VoiceEventBus;
import com.assistant.intent.IntentParser;
import com.assistant.skills.SkillManager;
import com.assistant.speech.OfflineSpeechRecognizer;
import com.assistant.system.CommandExecutor;
import com.assistant.ui.DashboardController;
import com.assistant.wakeword.WakeWordDetector;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;

import java.io.File;
import java.io.IOException;

public class MainApp extends Application {
    private AudioListener audioListener;
    private WakeWordDetector wakeWordDetector;
    private OfflineSpeechRecognizer speechRecognizer;

    private Stage primaryStage; // Added to support the user's requested change

    @Override
    public void start(Stage primaryStage) {
        System.out.println("DEBUG: MainApp.start() called");
        try {
            this.primaryStage = primaryStage; // Assign to field
            this.primaryStage.initStyle(javafx.stage.StageStyle.UNDECORATED);
            this.primaryStage.setTitle("Apex Assistant");

            this.primaryStage.setMaximized(true);
            this.primaryStage.setResizable(false);
            // Optional: Remove title bar for true full screen feel if desired,
            // but user only said "resizable option on top is disabled" which likely means
            // the button.
            // stage.initStyle(StageStyle.UNDECORATED);

            // Original initRootLayout logic (from the original start method)
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/layout.fxml"));
            Parent root = loader.load();
            DashboardController controller = loader.getController();

            Scene scene = new Scene(root);
            scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
            this.primaryStage.setScene(scene);

            // Original initCoreComponents logic (from the original start method)
            initSystem(controller);

            this.primaryStage.show();
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("CRITICAL ERROR in MainApp.start(): " + e.getMessage());
        }
    }

    private void initSystem(DashboardController controller) {
        new Thread(() -> {
            try {
                // Initialize Skills
                SkillManager skillManager = new SkillManager();
                skillManager.loadSkills("skills.json");
                CommandExecutor commandExecutor = new CommandExecutor();
                new IntentParser(skillManager, commandExecutor);

                // Initialize Audio
                audioListener = new AudioListener();
                audioListener.addConsumer(controller);

                // Initialize Vosk Model
                String modelPath = "models/model";
                File modelDir = new File(modelPath);

                if (!modelDir.exists() || !modelDir.isDirectory()) {
                    Platform.runLater(() -> {
                        Alert alert = new Alert(Alert.AlertType.ERROR);
                        alert.setTitle("Model Missing");
                        alert.setHeaderText("Vosk Model Not Found");
                        alert.setContentText("Please download a Vosk model and unpack it into 'models/model'.");
                        alert.showAndWait();
                    });
                    return;
                }

                try {
                    LibVosk.setLogLevel(LogLevel.WARNINGS);
                    Model model = new Model(modelPath);

                    // Initialize Wake Word
                    wakeWordDetector = new WakeWordDetector(model, "hey java");
                    audioListener.addConsumer(wakeWordDetector);

                    // Initialize Recognition
                    speechRecognizer = new OfflineSpeechRecognizer(model);
                    audioListener.addConsumer(speechRecognizer);

                    // Logic to toggle modes
                    VoiceEventBus.getInstance().subscribe(event -> {
                        if (event.type() == VoiceEvent.Type.WAKE_WORD_DETECTED) {
                            wakeWordDetector.setEnabled(false);
                            speechRecognizer.setEnabled(true);
                        } else if (event.type() == VoiceEvent.Type.FINAL_RESULT) {
                            speechRecognizer.setEnabled(false);
                            wakeWordDetector.setEnabled(true);
                        }
                    });

                    // Start in Wake Word mode
                    wakeWordDetector.setEnabled(true);
                    speechRecognizer.setEnabled(false);

                    audioListener.start();

                } catch (IOException e) {
                    e.printStackTrace();
                }

            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    @Override
    public void stop() throws Exception {
        if (audioListener != null)
            audioListener.stop();
        if (wakeWordDetector != null)
            wakeWordDetector.close();
        if (speechRecognizer != null)
            speechRecognizer.close();
        super.stop();
        System.exit(0);
    }

    public static void main(String[] args) {
        System.out.println("DEBUG: MainApp.main() started");
        launch(args);
    }
}
