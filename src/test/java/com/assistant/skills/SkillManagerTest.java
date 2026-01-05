package com.assistant.skills;

import org.junit.jupiter.api.Test;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class SkillManagerTest {

    @Test
    void testLoadAndMatchSkills() throws IOException {
        // Create a temporary skills.json
        File tempFile = File.createTempFile("skills_test", ".json");
        tempFile.deleteOnExit();

        String json = "[{\"name\":\"Test Skill\",\"triggers\":[\"test command\", \"alias command\"],\"commands\":[{\"platform\":\"windows\",\"command\":\"echo test\"}]}]";
        try (FileWriter writer = new FileWriter(tempFile)) {
            writer.write(json);
        }

        SkillManager manager = new SkillManager();
        manager.loadSkills(tempFile.getAbsolutePath());

        // Test matching primary trigger
        Skill matched = manager.matchSkill("please test command now");
        assertNotNull(matched);
        assertEquals("Test Skill", matched.getName());

        // Test matching synonym/alias
        Skill aliasMatch = manager.matchSkill("run alias command");
        assertNotNull(aliasMatch, "Should match synonym 'alias command'");
        assertEquals("Test Skill", aliasMatch.getName());

        // Test non-matching
        Skill notMatched = manager.matchSkill("random gibberish");
        assertNull(notMatched);

        // Test partial match logic
        Skill caseInsensitive = manager.matchSkill("TEST COMMAND");
        assertNotNull(caseInsensitive);

        // Test fuzzy match
        // "open not bad" vs "open notepad" (distance is small)
        Skill fuzzyMatch = manager.matchSkill("test commamd"); // Typo 'm' instead of 'n'
        assertNotNull(fuzzyMatch, "Should match 'test commamd' to 'test command'");
    }

    @Test
    void testLoadRealSkillsJson() {
        SkillManager manager = new SkillManager();
        // Assuming running from project root
        File realFile = new File("skills.json");
        if (realFile.exists()) {
            manager.loadSkills("skills.json");
            // We expect at least the base skills + some new ones
            // "open calculator" is in the new skills.json
            assertNotNull(manager.matchSkill("open calculator"), "Should have loaded 'open calculator'");
            // "open vscode" is a synonym for Visual Studio Code in the new list
            assertNotNull(manager.matchSkill("vscode"), "Should have loaded 'vscode' synonym");
        } else {
            System.out.println("Skipping real skills.json test - file not found in CWD");
        }
    }
}
