package com.cloudxmc.spawncontrol.config;

import com.cloudxmc.spawncontrol.injected.state.PolicySnapshot;
import java.util.Map;
public record ConfigurationBundle(PolicySnapshot policy, Map<String, String> messages) {
    public ConfigurationBundle { messages = Map.copyOf(messages); }
}

