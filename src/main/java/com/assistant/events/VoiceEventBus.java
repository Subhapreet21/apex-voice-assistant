package com.assistant.events;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class VoiceEventBus {
    private static final VoiceEventBus INSTANCE = new VoiceEventBus();
    private final List<Consumer<VoiceEvent>> listeners = new ArrayList<>();

    private VoiceEventBus() {}

    public static VoiceEventBus getInstance() {
        return INSTANCE;
    }

    public void subscribe(Consumer<VoiceEvent> listener) {
        listeners.add(listener);
    }

    public void publish(VoiceEvent event) {
        for (Consumer<VoiceEvent> listener : listeners) {
            listener.accept(event);
        }
    }
}
