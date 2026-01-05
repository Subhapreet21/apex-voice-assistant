package com.assistant.system;

import com.assistant.skills.Skill;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class CommandExecutor {
    private static final Logger logger = LoggerFactory.getLogger(CommandExecutor.class);

    public void executeSkill(Skill skill) {
        if (skill.getCommands() == null || skill.getCommands().isEmpty()) {
            return;
        }

        String os = System.getProperty("os.name").toLowerCase();
        String commandToRun = null;

        for (Skill.Command cmd : skill.getCommands()) {
            String platform = cmd.getPlatform().toLowerCase();
            if (os.contains(platform)) {
                commandToRun = cmd.getCommand();
                break;
            }
        }

        if (commandToRun != null) {
            executeCommand(commandToRun);
        } else {
            logger.warn("No command found for OS: {} in skill: {}", os, skill.getName());
        }
    }

    private void executeCommand(String command) {
        logger.info("Executing system command: {}", command);
        try {
            // Split by spaces but respect quotes
            java.util.List<String> commandList = new java.util.ArrayList<>();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("([^\"]\\S*|\".+?\")\\s*").matcher(command);
            while (m.find()) {
                commandList.add(m.group(1).replace("\"", ""));
            }

            if (commandList.isEmpty()) {
                // Fallback
                commandList.add(command);
            }

            ProcessBuilder pb = new ProcessBuilder(commandList);
            pb.start();
        } catch (IOException e) {
            logger.error("Failed to execute command: " + command, e);
        }
    }
}
