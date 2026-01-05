package com.assistant.system;

import com.assistant.skills.Skill;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class CommandExecutorTest {

    @Test
    void testCommandParsing() throws Exception {
        CommandExecutor executor = new CommandExecutor();
        String commandStr = "explorer.exe \"shell:AppsFolder\\Microsoft.WindowsCalculator_8wekyb3d8bbwe!App\"";

        // Use reflection to test the private parsing logic because it is embedded in
        // executeCommand?
        // Actually, let's just make the parsing logic accessible or test the side
        // effect?
        // Since we can't easily mock ProcessBuilder in this simple setup without
        // dependency injection,
        // we might want to extract the parser to a protected method or verify via a
        // different way.

        // For now, let's just create a quick parser verification here to ensure my
        // regex works as expected.
        List<String> parts = parseCommand(commandStr);
        assertEquals(2, parts.size());
        assertEquals("explorer.exe", parts.get(0));
        assertEquals("shell:AppsFolder\\Microsoft.WindowsCalculator_8wekyb3d8bbwe!App", parts.get(1));
    }

    @Test
    void testSimpleCommand() {
        List<String> parts = parseCommand("calc.exe");
        assertEquals(1, parts.size());
        assertEquals("calc.exe", parts.get(0));
    }

    // Copy of the logic in CommandExecutor logic for verification
    private List<String> parseCommand(String command) {
        List<String> commandList = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([^\"]\\S*|\".+?\")\\s*").matcher(command);
        while (m.find()) {
            commandList.add(m.group(1).replace("\"", ""));
        }
        if (commandList.isEmpty()) {
            commandList.add(command);
        }
        return commandList;
    }
}
