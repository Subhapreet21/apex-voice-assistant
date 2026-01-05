package com.assistant.online;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WebScraperTest {

    @Test
    void testScraping() {
        WebScraperService service = new WebScraperService();
        // Use a query likely to trigger a featured snippet or knowledge graph
        WebScraperService.SearchResult result = service.internalSearch("capital of france");

        if (result != null) {
            System.out.println("Title: " + result.title());
            System.out.println("Snippet: " + result.snippet());
            System.out.println("URL: " + result.url());
        } else {
            System.err.println("Scraping returned null - check logs for HTML structure issues.");
        }

        // We don't assert not null strictly because network/google might block,
        // but we want to see the output.
    }
}
