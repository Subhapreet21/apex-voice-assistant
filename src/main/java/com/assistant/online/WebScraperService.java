package com.assistant.online;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class WebScraperService {
    private static final Logger logger = LoggerFactory.getLogger(WebScraperService.class);
    private static final String SEARCH_URL = "https://html.duckduckgo.com/html/?q=";
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36";

    public record SearchResult(String title, String snippet, String url, String imageUrl) {
    }

    public SearchResult internalSearch(String query) {
        try {
            String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String searchUrl = SEARCH_URL + encodedQuery;

            logger.info("Scraping URL: {}", searchUrl);
            Document doc = Jsoup.connect(searchUrl)
                    .userAgent(USER_AGENT)
                    .timeout(5000)
                    .get();

            // DuckDuckGo HTML selectors are more stable
            // Results are in div.result
            Elements results = doc.select(".result");

            for (Element res : results) {
                Element link = res.selectFirst("a.result__a");
                Element snippetDiv = res.selectFirst("a.result__snippet");

                if (link != null && snippetDiv != null) {
                    String title = link.text();
                    String url = link.attr("href");
                    String snippet = snippetDiv.text();

                    if (!title.isEmpty() && !url.isEmpty()) {
                        String imageUrl = null;
                        // Deep Scrape for Image
                        try {
                            Document page = Jsoup.connect(url).userAgent(USER_AGENT).timeout(3000).get();
                            Element imgMeta = page.selectFirst("meta[property=og:image]");
                            if (imgMeta != null) {
                                imageUrl = imgMeta.attr("content");
                            }
                        } catch (Exception ignored) {
                        }

                        return new SearchResult(title, snippet, url, imageUrl);
                    }
                }
            }
        } catch (Exception e) {
            logger.error("Scraping failed", e);
        }
        return null;
    }
}
