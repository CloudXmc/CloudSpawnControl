package com.cloudxmc.spawncontrol.injected.state;

import java.util.Map;

public record WorldPolicy(Map<String, SpawnRule> spawning, Map<String, EntityRule> entities) {
    public static final WorldPolicy EMPTY = new WorldPolicy(Map.of(), Map.of());
    public WorldPolicy {
        spawning = Map.copyOf(spawning);
        entities = Map.copyOf(entities);
    }
}

