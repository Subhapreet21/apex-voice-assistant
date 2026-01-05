package com.assistant.skills;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class SkillManager {
    private static final Logger logger = LoggerFactory.getLogger(SkillManager.class);
    private List<Skill> skills = new ArrayList<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public void loadSkills(String filePath) {
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                logger.warn("Skills file not found: {}", filePath);
                return;
            }
            skills = mapper.readValue(file, new TypeReference<List<Skill>>() {
            });
            logger.info("Loaded {} skills from {}", skills.size(), filePath);
        } catch (IOException e) {
            logger.error("Failed to load skills", e);
        }
    }

    public Skill matchSkill(String text) {
        if (text == null || text.isEmpty())
            return null;

        String lowerText = text.toLowerCase().trim();
        Skill bestMatch = null;
        int minDistance = Integer.MAX_VALUE;

        for (Skill skill : skills) {
            List<String> triggers = skill.getTriggers();
            if (triggers == null)
                continue;

            for (String rawTrigger : triggers) {
                String trigger = rawTrigger.toLowerCase();

                // 1. Direct contains match (highest priority)
                if (lowerText.contains(trigger)) {
                    return skill;
                }

                // 2. Fuzzy match
                int distance = levenshteinDistance(lowerText, trigger);

                // Allow simplified matching: if the recognized text is longer, check if it
                // *ends* with a fuzzy match
                // or if the important part matches. For now, we compare the whole string vs
                // trigger
                // but also allow if the distance is small relative to the string length.

                // Threshold: allow 1 error per 4 characters (approx 25% error rate)
                int threshold = Math.max(2, trigger.length() / 4);

                if (distance <= threshold && distance < minDistance) {
                    minDistance = distance;
                    bestMatch = skill;
                }
            }
        }

        return bestMatch;
    }

    private int levenshteinDistance(String s1, String s2) {
        int[] costs = new int[s2.length() + 1];
        for (int j = 0; j < costs.length; j++)
            costs[j] = j;
        for (int i = 1; i <= s1.length(); i++) {
            costs[0] = i;
            int nw = i - 1;
            for (int j = 1; j <= s2.length(); j++) {
                int cj = Math.min(1 + Math.min(costs[j], costs[j - 1]),
                        s1.charAt(i - 1) == s2.charAt(j - 1) ? nw : nw + 1);
                nw = costs[j];
                costs[j] = cj;
            }
        }
        return costs[s2.length()];
    }
}
