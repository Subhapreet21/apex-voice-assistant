package com.assistant.events;

public record VoiceEvent(Type type, Object payload) {
    public enum Type {
        WAKE_WORD_DETECTED,
        PARTIAL_RESULT,
        FINAL_RESULT,
        INTENT_PROCESSED,
        COMMAND_EXECUTED,
        WEB_RESULT,
        ERROR
    }
}
