package com.assistant.intent;

import com.assistant.events.VoiceEvent;
import com.assistant.events.VoiceEventBus;
import com.assistant.online.OnlineQueryHandler;
import com.assistant.skills.Skill;
import com.assistant.skills.SkillManager;
import com.assistant.speech.TextToSpeechService;
import com.assistant.system.CommandExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class IntentParser {
    private static final Logger logger = LoggerFactory.getLogger(IntentParser.class);
    private final SkillManager skillManager;
    private final CommandExecutor commandExecutor;
    private final OnlineQueryHandler onlineHandler;
    private final TextToSpeechService ttsService;

    public IntentParser(SkillManager skillManager, CommandExecutor commandExecutor) {
        this.skillManager = skillManager;
        this.commandExecutor = commandExecutor;
        this.onlineHandler = new OnlineQueryHandler();
        this.ttsService = new TextToSpeechService();
        VoiceEventBus.getInstance().subscribe(this::onVoiceEvent);
    }

    private void onVoiceEvent(VoiceEvent event) {
        if (event.type() == VoiceEvent.Type.FINAL_RESULT) {
            String text = (String) event.payload();
            logger.info("Processing intent for: {}", text);

            Skill skill = skillManager.matchSkill(text);
            if (skill != null) {
                logger.info("Matched skill: {}", skill.getName());
                VoiceEventBus.getInstance().publish(new VoiceEvent(VoiceEvent.Type.INTENT_PROCESSED, skill.getName()));

                String response = skill.getResponse();
                if (response == null) {
                    response = "Opening " + skill.getName();
                }

                commandExecutor.executeSkill(skill);

                if (response.contains("{date}")) {
                    response = response.replace("{date}",
                            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d")));
                }

                ttsService.speak(response);
                VoiceEventBus.getInstance().publish(new VoiceEvent(VoiceEvent.Type.COMMAND_EXECUTED, response));

            } else {
                logger.info("No skill matched for: {}", text);
                VoiceEventBus.getInstance()
                        .publish(new VoiceEvent(VoiceEvent.Type.INTENT_PROCESSED, "Searching: " + text));

                ttsService.speak("Searching Google for " + text);
                onlineHandler.searchOnline(text);
            }
        }
    }
}
