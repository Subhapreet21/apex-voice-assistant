package com.assistant.online;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class OnlineQueryHandler {
    private static final Logger logger = LoggerFactory.getLogger(OnlineQueryHandler.class);
    private static final String SEARCH_URL = "https://www.google.com/search?q=";

    private final WebScraperService scraperService = new WebScraperService();

    public void searchOnline(String query) {
        if (query == null || query.trim().isEmpty())
            return;

        logger.info("Performing online search for: {}", query);

        // 1. Try to scrape first
        WebScraperService.SearchResult result = scraperService.internalSearch(query);
        if (result != null) {
            logger.info("Scraping successful: {}", result.title());
            com.assistant.events.VoiceEventBus.getInstance().publish(
                    new com.assistant.events.VoiceEvent(com.assistant.events.VoiceEvent.Type.WEB_RESULT, result));
            return; // We displayed it in UI
        }

        // 2. Fallback to opening browser if scraping fails or returns nothing
        fallbackToBrowser(query);
    }

    public void fallbackToBrowser(String query) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
                Desktop.getDesktop().browse(new URI(SEARCH_URL + encodedQuery));
            } else {
                new ProcessBuilder("explorer", SEARCH_URL + URLEncoder.encode(query, StandardCharsets.UTF_8)).start();
            }
        } catch (Exception e) {
            logger.error("Failed to open browser for online search", e);
        }
    }
}
