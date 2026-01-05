package com.assistant.ui;

import com.assistant.audio.AudioListener;
import com.assistant.events.VoiceEvent;
import com.assistant.events.VoiceEventBus;
import com.assistant.online.WebScraperService;
import javafx.animation.AnimationTimer;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class DashboardController implements AudioListener.AudioDataConsumer {

    @FXML
    private Label statusLabel;
    @FXML
    private Label privacyLabel;
    @FXML
    private Canvas waveformCanvas;
    @FXML
    private TextField inputField;
    @FXML
    private VBox chatContainer;
    @FXML
    private ScrollPane chatScrollPane;

    // Widgets
    @FXML
    private Label clockLabel;
    @FXML
    private Label dateLabel;
    @FXML
    private javafx.scene.shape.Circle cpuRing;
    @FXML
    private Label cpuLabel;
    @FXML
    private javafx.scene.shape.Circle ramRing;
    @FXML
    private Label ramLabel;
    // timerLabel replaced by TextFields
    @FXML
    private TextArea scratchpad;

    @FXML
    private VBox newsContainer;
    @FXML
    private Button timerBtn;

    // New Widget Fields
    @FXML
    private Label weatherTemp, weatherDesc, weatherHeader;
    @FXML
    private VBox storageContainer;
    @FXML
    private javafx.scene.control.ListView<String> clipboardList;

    private GraphicsContext gc;
    private Timeline timerTimeline;
    // timerSeconds moved to TextField
    private boolean isTimerRunning = false;
    private final Path scratchpadPath = Paths.get("scratchpad.txt");
    private final java.lang.management.OperatingSystemMXBean osBean = java.lang.management.ManagementFactory
            .getOperatingSystemMXBean();

    private int currentNewsIndex = 0;
    private java.util.List<NewsItem> allNewsItems = new java.util.ArrayList<>();

    public void initialize() {
        VoiceEventBus.getInstance().subscribe(this::onVoiceEvent);
        gc = waveformCanvas.getGraphicsContext2D();
        clearWaveform();
        addMessage("System initialized. Waiting for wake word 'hey java'...", false);

        initWidgets();
    }

    private void initWidgets() {
        // Clock
        AnimationTimer clockTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                LocalDateTime current = LocalDateTime.now();
                clockLabel.setText(current.format(DateTimeFormatter.ofPattern("HH:mm")));
                dateLabel.setText(current.format(DateTimeFormatter.ofPattern("EEE, MMM dd")));
            }
        };
        clockTimer.start();

        // System Stats (Real-time)
        Timeline statsTimer = new Timeline(new KeyFrame(Duration.seconds(2), e -> updateStats()));
        statsTimer.setCycleCount(Timeline.INDEFINITE);
        statsTimer.play();

        // Scratchpad
        if (scratchpad != null) {
            try {
                if (Files.exists(scratchpadPath)) {
                    scratchpad.setText(Files.readString(scratchpadPath));
                }
            } catch (IOException e) {
                e.printStackTrace();
            }

            scratchpad.textProperty().addListener((obs, oldVal, newVal) -> {
                try {
                    Files.writeString(scratchpadPath, newVal);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            });
        }

        // News Ticker
        startNewsTicker();
        // Continue with new widgets initialization

        // 1. Weather (Async)
        new Thread(this::fetchWeather).start();

        // 2. Clipboard Monitor
        initClipboardMonitor();

        // 3. Storage Monitor
        initStorageMonitor();

        // 4. Connectivity Monitor
        initConnectivityMonitor();

        // 4. Clipboard Click Logic
        if (clipboardList != null) {
            clipboardList.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal != null) {
                    inputField.setText(newVal);
                    Platform.runLater(() -> clipboardList.getSelectionModel().clearSelection());
                }
            });
        }
    }

    private void fetchWeather() {
        try {
            double lat = 40.71;
            double lon = -74.01;
            String cityName = "WEATHER";

            // 1. Auto-detect Location (IP-API)
            try {
                java.net.HttpURLConnection ipCon = (java.net.HttpURLConnection) new java.net.URL(
                        "http://ip-api.com/json/?fields=lat,lon,city").openConnection();
                ipCon.setConnectTimeout(3000);
                java.util.Scanner sc = new java.util.Scanner(ipCon.getInputStream());
                String ipRes = sc.useDelimiter("\\A").next();
                sc.close();

                java.util.regex.Matcher mLat = java.util.regex.Pattern.compile("\"lat\":([-0-9.]+)").matcher(ipRes);
                java.util.regex.Matcher mLon = java.util.regex.Pattern.compile("\"lon\":([-0-9.]+)").matcher(ipRes);
                java.util.regex.Matcher mCity = java.util.regex.Pattern.compile("\"city\":\"([^\"]+)\"").matcher(ipRes);

                if (mLat.find() && mLon.find()) {
                    lat = Double.parseDouble(mLat.group(1));
                    lon = Double.parseDouble(mLon.group(1));
                }
                if (mCity.find()) {
                    cityName = mCity.group(1).toUpperCase();
                }
            } catch (Exception ignored) {
                System.out.println("Location auto-detect failed, using default.");
            }

            final String locationDisplay = cityName;
            Platform.runLater(() -> {
                if (weatherHeader != null)
                    weatherHeader.setText(locationDisplay);
            });

            // 2. Fetch Weather
            String url = String.format(
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current_weather=true", lat,
                    lon);
            java.net.HttpURLConnection con = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            con.setRequestMethod("GET");
            con.setConnectTimeout(5000);

            java.util.Scanner scanner = new java.util.Scanner(con.getInputStream());
            String response = scanner.useDelimiter("\\A").next();
            scanner.close();

            // 3. Robust Parse (Regex support for negative numbers)
            java.util.regex.Matcher mTemp = java.util.regex.Pattern.compile("\"temperature\":([-0-9.]+)")
                    .matcher(response);
            java.util.regex.Matcher mCode = java.util.regex.Pattern.compile("\"weathercode\":([0-9]+)")
                    .matcher(response);

            if (mTemp.find()) {
                String temp = mTemp.group(1);
                Platform.runLater(() -> {
                    if (weatherTemp != null)
                        weatherTemp.setText(temp + "°C");
                });
            }
            if (mCode.find()) {
                int code = Integer.parseInt(mCode.group(1));
                String desc;
                if (code == 0)
                    desc = "Clear Sky";
                else if (code < 3)
                    desc = "Partly Cloudy";
                else if (code < 48)
                    desc = "Foggy";
                else if (code < 55)
                    desc = "Drizzle";
                else if (code < 65)
                    desc = "Rainy";
                else if (code < 75)
                    desc = "Snow";
                else if (code < 82)
                    desc = "Showers";
                else
                    desc = "Stormy";

                Platform.runLater(() -> {
                    if (weatherDesc != null)
                        weatherDesc.setText(desc);
                });
            }

        } catch (Exception e) {
            e.printStackTrace();
            Platform.runLater(() -> {
                if (weatherDesc != null)
                    weatherDesc.setText("Unavailable");
            });
        }
    }

    private void initClipboardMonitor() {
        Timeline clipTimer = new Timeline(new KeyFrame(Duration.seconds(2), e -> {
            try {
                javafx.scene.input.Clipboard cb = javafx.scene.input.Clipboard.getSystemClipboard();
                if (cb.hasString()) {
                    String content = cb.getString();
                    if (clipboardList != null && !clipboardList.getItems().contains(content)) {
                        clipboardList.getItems().add(0, content);
                        if (clipboardList.getItems().size() > 5) {
                            clipboardList.getItems().remove(5);
                        }
                    }
                }
            } catch (Exception ex) {
                // Ignore clipboard access errors
            }
        }));
        clipTimer.setCycleCount(Timeline.INDEFINITE);
        clipTimer.play();
    }

    // Quick Launch Actions
    @FXML
    private void launchBrowser() {
        runCommand("start chrome");
    }

    @FXML
    private void launchTerminal() {
        runCommand("start powershell");
    }

    @FXML
    private void launchEditor() {
        runCommand("code");
    }

    @FXML
    private void launchCalc() {
        runCommand("calc");
    }

    @FXML
    private void launchFileExplorer() {
        runCommand("explorer");
    }

    @FXML
    private void launchSettings() {
        runCommand("start ms-settings:");
    }

    // Media Actions
    @FXML
    private void mediaPrev() {
        simulateMediaKey("Previous Track");
    }

    @FXML
    private void mediaPlayPause() {
        simulateMediaKey("Play/Pause");
    }

    @FXML
    private void mediaNext() {
        simulateMediaKey("Next Track");
    }

    private void runCommand(String cmd) {
        new Thread(() -> {
            try {
                new ProcessBuilder("cmd", "/c", cmd).start();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void simulateMediaKey(String key) {
        Platform.runLater(() -> addMessage("Media Intercept: " + key, false));
    }

    private void updateStats() {
        // Try to get real CPU load
        double cpuLoad = 0.0;
        long freeMemory = 0;
        long totalMemory = 1;

        try {
            if (osBean instanceof com.sun.management.OperatingSystemMXBean) {
                com.sun.management.OperatingSystemMXBean sunOsBean = (com.sun.management.OperatingSystemMXBean) osBean;
                cpuLoad = sunOsBean.getCpuLoad(); // 0.0 to 1.0
                freeMemory = sunOsBean.getFreeMemorySize();
                totalMemory = sunOsBean.getTotalMemorySize();
            }
        } catch (Throwable e) {
            // Fallback
            cpuLoad = Math.random();
        }

        if (cpuLoad < 0)
            cpuLoad = 0;

        double memUsage = (double) (totalMemory - freeMemory) / totalMemory;

        updateRingProgress(cpuRing, cpuLoad);
        cpuLabel.setText(String.format("%.0f%%", cpuLoad * 100));

        updateRingProgress(ramRing, memUsage);
        ramLabel.setText(String.format("%.0f%%", memUsage * 100));

        // Color transition
        updateRingColor(cpuRing, cpuLoad);
        updateRingColor(ramRing, memUsage);
    }

    private void updateRingProgress(javafx.scene.shape.Circle ring, double progress) {
        if (progress > 1.0)
            progress = 1.0;
        if (progress < 0)
            progress = 0;

        double circumference = 2 * Math.PI * 30; // Radius = 30
        double filled = circumference * progress;
        double empty = circumference - filled;

        ring.getStrokeDashArray().setAll(filled, circumference);
    }

    private void updateRingColor(javafx.scene.shape.Circle ring, double load) {
        if (load > 0.8) {
            ring.setStyle(
                    "-fx-stroke: #ef4444; -fx-stroke-width: 6; -fx-stroke-type: CENTERED; -fx-stroke-line-cap: ROUND;");
        } else if (load > 0.5) {
            ring.setStyle(
                    "-fx-stroke: #f59e0b; -fx-stroke-width: 6; -fx-stroke-type: CENTERED; -fx-stroke-line-cap: ROUND;");
        } else {
            ring.setStyle(
                    "-fx-stroke: #3b82f6; -fx-stroke-width: 6; -fx-stroke-type: CENTERED; -fx-stroke-line-cap: ROUND;");
        }
    }

    private int timerTotalSeconds = 25 * 60; // Default 25 mins

    @FXML
    private TextField timerHours, timerMinutes, timerSeconds;

    @FXML
    private void toggleTimer() {
        if (isTimerRunning) {
            timerTimeline.stop();
            isTimerRunning = false;
            timerHours.setDisable(false);
            timerMinutes.setDisable(false);
            timerSeconds.setDisable(false);
            timerBtn.setText("Start");
        } else {
            // Parse inputs
            try {
                int h = Integer.parseInt(timerHours.getText().replaceAll("[^0-9]", ""));
                int m = Integer.parseInt(timerMinutes.getText().replaceAll("[^0-9]", ""));
                int s = Integer.parseInt(timerSeconds.getText().replaceAll("[^0-9]", ""));
                timerTotalSeconds = h * 3600 + m * 60 + s;
            } catch (Exception e) {
                timerTotalSeconds = 0;
            }

            if (timerTotalSeconds <= 0)
                return;

            if (timerTimeline == null) {
                timerTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
                    if (timerTotalSeconds > 0) {
                        timerTotalSeconds--;
                        updateTimerLabel();
                    } else {
                        timerTimeline.stop();
                        isTimerRunning = false;
                        timerHours.setDisable(false);
                        timerMinutes.setDisable(false);
                        timerSeconds.setDisable(false);
                        timerBtn.setText("Start");
                        // Play alarm sound (optional)
                    }
                }));
                timerTimeline.setCycleCount(Timeline.INDEFINITE);
            }
            timerTimeline.play();
            isTimerRunning = true;
            timerHours.setDisable(true);
            timerMinutes.setDisable(true);
            timerSeconds.setDisable(true);
            timerBtn.setText("Pause");
        }
    }

    @FXML
    private void resetTimer() {
        if (timerTimeline != null)
            timerTimeline.stop();
        isTimerRunning = false;
        timerHours.setDisable(false);
        timerMinutes.setDisable(false);
        timerSeconds.setDisable(false);
        timerTotalSeconds = 25 * 60;
        updateTimerLabel();
        timerBtn.setText("Start");
    }

    private void updateTimerLabel() {
        int hours = timerTotalSeconds / 3600;
        int mins = (timerTotalSeconds % 3600) / 60;
        int secs = timerTotalSeconds % 60;

        timerHours.setText(String.format("%02d", hours));
        timerMinutes.setText(String.format("%02d", mins));
        timerSeconds.setText(String.format("%02d", secs));
    }

    private void startNewsTicker() {
        // Fetch news on a background thread
        Thread newsThread = new Thread(() -> {
            while (true) {
                try {
                    // Google News Technology RSS
                    String rssUrl = "https://news.google.com/rss/search?q=technology&hl=en-US&gl=US&ceid=US:en";
                    org.jsoup.nodes.Document doc = org.jsoup.Jsoup.connect(rssUrl).get();
                    org.jsoup.select.Elements items = doc.select("item");

                    java.util.List<NewsItem> newsItems = new java.util.ArrayList<>();
                    for (int i = 0; i < Math.min(items.size(), 10); i++) {
                        org.jsoup.nodes.Element item = items.get(i);
                        String title = item.select("title").text();
                        String link = item.select("link").text();

                        // Clean title
                        int idx = title.lastIndexOf("-");
                        if (idx > 0)
                            title = title.substring(0, idx).trim();

                        if (!title.isEmpty() && !link.isEmpty()) {
                            newsItems.add(new NewsItem(title, link));
                        }
                    }

                    if (!newsItems.isEmpty()) {
                        Platform.runLater(() -> startCarousel(newsItems));
                    }
                    Thread.sleep(15 * 60 * 1000); // 15 mins
                } catch (Exception e) {
                    try {
                        Thread.sleep(60000);
                    } catch (Exception ignored) {
                    }
                }
            }
        });
        newsThread.setDaemon(true);
        newsThread.start();
    }

    private void startCarousel(java.util.List<NewsItem> items) {
        this.allNewsItems = items;
        this.currentNewsIndex = 0;

        if (items.isEmpty())
            return;
        newsContainer.setSpacing(15);
        newsContainer.translateXProperty().unbind();
        newsContainer.setTranslateX(0);

        // Initial Show
        rotateNews();

        // Rotate every 5 seconds
        Timeline newsTimer = new Timeline(new KeyFrame(Duration.seconds(5), e -> rotateNews()));
        newsTimer.setCycleCount(Timeline.INDEFINITE);
        newsTimer.play();
    }

    private void rotateNews() {
        if (allNewsItems.isEmpty())
            return;

        newsContainer.getChildren().clear();

        // Show 3 items at a time
        for (int i = 0; i < 3; i++) {
            int idx = (currentNewsIndex + i) % allNewsItems.size();
            NewsItem item = allNewsItems.get(idx);

            Hyperlink link = new Hyperlink("• " + item.title);
            link.getStyleClass().add("news-link");
            link.setOnAction(e -> openLink(item.link));
            link.setWrapText(true);
            link.setMaxWidth(200);
            link.setFocusTraversable(false);

            // Fade In Animation
            javafx.animation.FadeTransition ft = new javafx.animation.FadeTransition(Duration.millis(800), link);
            ft.setFromValue(0);
            ft.setToValue(1);
            ft.play();

            newsContainer.getChildren().add(link);
        }

        currentNewsIndex = (currentNewsIndex + 3) % allNewsItems.size();
    }

    private record NewsItem(String title, String link) {
    }

    @FXML
    public void handleSendAction() {
        String text = inputField.getText();
        if (text != null && !text.trim().isEmpty()) {
            VoiceEventBus.getInstance().publish(new VoiceEvent(VoiceEvent.Type.FINAL_RESULT, text));
            inputField.clear();
        }
    }

    private void onVoiceEvent(VoiceEvent event) {
        Platform.runLater(() -> {
            switch (event.type()) {
                case WAKE_WORD_DETECTED -> {
                    statusLabel.setText("Listening...");
                    statusLabel.getStyleClass().setAll("status-label", "status-listening");
                }
                case FINAL_RESULT -> {
                    statusLabel.setText("Processing");
                    statusLabel.getStyleClass().setAll("status-label", "status-active");
                }
                case INTENT_PROCESSED -> {
                    String text = (String) event.payload();
                    isProcessingCommand = true; // Block connectivity updates

                    if (text.startsWith("Searching:")) {
                        addMessage(text.replace("Searching: ", ""), true);
                        if (privacyLabel != null) {
                            privacyLabel.setText("ONLINE REQUEST");
                            privacyLabel.setStyle(
                                    "-fx-text-fill: #a855f7; -fx-opacity: 1.0; -fx-font-weight:bold; -fx-font-family: 'Segoe UI';");
                        }
                    } else {
                        addMessage(text, true);
                        if (privacyLabel != null) {
                            privacyLabel.setText("SYSTEM COMMAND");
                            privacyLabel.setStyle(
                                    "-fx-text-fill: #3b82f6; -fx-opacity: 1.0; -fx-font-weight:bold; -fx-font-family: 'Segoe UI';");
                        }
                    }
                }
                case COMMAND_EXECUTED -> {
                    addMessage((String) event.payload(), false);
                    setIdle();
                    delayReset();
                }
                case WEB_RESULT -> {
                    WebScraperService.SearchResult result = (WebScraperService.SearchResult) event.payload();
                    addRichCard(result);
                    setIdle();
                    delayReset();
                }
                case ERROR -> {
                    addMessage("Error: " + event.payload(), false);
                    setIdle();
                    delayReset();
                }
            }
        });
    }

    private void delayReset() {
        javafx.animation.PauseTransition pause = new javafx.animation.PauseTransition(Duration.seconds(3));
        pause.setOnFinished(e -> {
            isProcessingCommand = false;
            checkConnectivity();
        });
        pause.play();
    }

    private void addMessage(String text, boolean isUser) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("chat-bubble");
        label.getStyleClass().add(isUser ? "user-bubble" : "bot-bubble");

        HBox container = new HBox(label);
        container.setAlignment(isUser ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        chatContainer.getChildren().add(container);
        scrollToBottom();
    }

    private void addRichCard(WebScraperService.SearchResult result) {
        VBox card = new VBox(5);
        card.getStyleClass().add("bot-card");

        if (result.imageUrl() != null) {
            try {
                ImageView imageView = new ImageView(new Image(result.imageUrl(), true));
                imageView.setFitWidth(400); // Reduced size for sidebar layout
                imageView.setPreserveRatio(true);
                card.getChildren().add(imageView);
            } catch (Exception e) {
            }
        }

        VBox content = new VBox(5);
        content.getStyleClass().add("card-content");

        Label title = new Label(result.title());
        title.getStyleClass().add("card-title");

        Label snippet = new Label(result.snippet());
        snippet.getStyleClass().add("card-snippet");

        Label link = new Label("Source: " + result.url());
        link.getStyleClass().add("card-link");
        link.setOnMouseClicked(e -> openLink(result.url()));

        content.getChildren().addAll(title, snippet, link);
        card.getChildren().add(content);

        HBox container = new HBox(card);
        container.setAlignment(Pos.CENTER_LEFT);

        chatContainer.getChildren().add(container);
        scrollToBottom();
    }

    private void openLink(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(new URI(url));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void scrollToBottom() {
        chatScrollPane.setVvalue(1.0);
    }

    private void setIdle() {
        statusLabel.setText("Idle");
        statusLabel.getStyleClass().setAll("status-label", "status-idle");
    }

    private void clearWaveform() {
        gc.setFill(Color.web("#0f172a"));
        gc.fillRect(0, 0, waveformCanvas.getWidth(), waveformCanvas.getHeight());
        gc.setStroke(Color.web("#7aa2f7"));
        gc.setLineWidth(1.5);
        gc.strokeLine(0, waveformCanvas.getHeight() / 2, waveformCanvas.getWidth(), waveformCanvas.getHeight() / 2);
    }

    @Override
    public void onData(byte[] data, int length) {
        if (Math.random() > 0.8) {
            Platform.runLater(() -> drawVisuals(data, length));
        }
    }

    private void drawVisuals(byte[] data, int length) {
        double width = waveformCanvas.getWidth();
        double height = waveformCanvas.getHeight();
        double midY = height / 2;

        gc.setFill(Color.web("#0f172a"));
        gc.fillRect(0, 0, width, height);
        gc.setStroke(Color.web("#7aa2f7"));

        for (int i = 0; i < length; i += 100) {
            float val = data[i] / 128.0f;
            double x = (double) i / length * width;
            double y = midY + (val * 20);
            gc.strokeLine(x, midY, x, y);
        }
    }

    private boolean isProcessingCommand = false;

    private void initConnectivityMonitor() {
        Timeline t = new Timeline(new KeyFrame(Duration.seconds(10), e -> {
            if (!isProcessingCommand)
                checkConnectivity();
        }));
        t.setCycleCount(Timeline.INDEFINITE);
        t.play();
        checkConnectivity(); // Initial
    }

    private void checkConnectivity() {
        new Thread(() -> {
            boolean isConnected = false;
            try {
                java.net.URL url = new java.net.URL("http://www.google.com");
                java.net.URLConnection conn = url.openConnection();
                conn.setConnectTimeout(2000);
                conn.connect();
                isConnected = true;
            } catch (Exception e) {
            }

            final boolean status = isConnected;
            Platform.runLater(() -> {
                if (privacyLabel != null) {
                    if (status) {
                        privacyLabel.setText("ONLINE");
                        privacyLabel.setStyle(
                                "-fx-text-fill: #4ade80; -fx-opacity: 1.0; -fx-font-weight:bold; -fx-font-family: 'Segoe UI';");
                    } else {
                        privacyLabel.setText("OFFLINE MODE");
                        privacyLabel.setStyle("-fx-text-fill: #94a3b8; -fx-opacity: 0.7; -fx-font-family: 'Segoe UI';");
                    }
                }
            });
        }).start();
    }

    private void initStorageMonitor() {
        // Initial Update
        updateStorage();

        // Update every minute (Disk usage changes slowly)
        Timeline storageTimer = new Timeline(new KeyFrame(Duration.minutes(1), e -> updateStorage()));
        storageTimer.setCycleCount(Timeline.INDEFINITE);
        storageTimer.play();
    }

    private void updateStorage() {
        if (storageContainer == null)
            return;
        storageContainer.getChildren().clear();

        for (java.io.File root : java.io.File.listRoots()) {
            if (root.getTotalSpace() > 0) {
                double total = root.getTotalSpace();
                double used = total - root.getUsableSpace();
                double progress = used / total;

                VBox driveBox = new VBox(5);
                Label nameLabel = new Label(root.getAbsolutePath() + " " + String.format("%.0f%%", progress * 100));
                nameLabel.setStyle("-fx-text-fill: white; -fx-font-size: 12px; -fx-font-weight: bold;");

                javafx.scene.control.ProgressBar pb = new javafx.scene.control.ProgressBar(progress);
                pb.setMaxWidth(Double.MAX_VALUE);
                pb.setStyle("-fx-accent: #3b82f6; -fx-control-inner-background: rgba(255,255,255,0.1);");

                Label detailLabel = new Label(formatBytes(root.getUsableSpace()) + " free of " + formatBytes(total));
                detailLabel.setStyle("-fx-text-fill: #94a3b8; -fx-font-size: 10px;");

                driveBox.getChildren().addAll(nameLabel, pb, detailLabel);
                storageContainer.getChildren().add(driveBox);
            }
        }
    }

    private String formatBytes(double bytes) {
        String[] units = new String[] { "B", "KB", "MB", "GB", "TB" };
        int unitIndex = 0;
        while (bytes >= 1024 && unitIndex < units.length - 1) {
            bytes /= 1024;
            unitIndex++;
        }
        return String.format("%.1f %s", bytes, units[unitIndex]);
    }

    private double xOffset = 0;
    private double yOffset = 0;

    @FXML
    private void handleMinimize(javafx.event.ActionEvent event) {
        ((javafx.stage.Stage) ((javafx.scene.Node) event.getSource()).getScene().getWindow()).setIconified(true);
    }

    @FXML
    private void handleClose(javafx.event.ActionEvent event) {
        Platform.exit();
        System.exit(0);
    }

    @FXML
    private void handleWindowDrag(javafx.scene.input.MouseEvent event) {
        xOffset = event.getSceneX();
        yOffset = event.getSceneY();
    }

    @FXML
    private void handleWindowMove(javafx.scene.input.MouseEvent event) {
        javafx.stage.Stage stage = (javafx.stage.Stage) ((javafx.scene.Node) event.getSource()).getScene().getWindow();
        stage.setX(event.getScreenX() - xOffset);
        stage.setY(event.getScreenY() - yOffset);
    }
}
