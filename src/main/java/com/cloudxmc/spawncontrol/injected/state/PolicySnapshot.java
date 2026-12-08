package com.cloudxmc.spawncontrol.injected.state;

import java.util.*;

/** 仅持有不可变值；核心区域线程和异步配置线程通过快照通信。 */
public record PolicySnapshot(boolean enabled, WorldPolicy defaults, Map<String, WorldPolicy> worlds,
                             CleanupOptions cleanup, long revision) {
    public static final PolicySnapshot DISABLED =
            new PolicySnapshot(false, WorldPolicy.EMPTY, Map.of(), CleanupOptions.DISABLED, 0);
    public static final Set<String> CATEGORIES = Set.of(
            "MONSTER", "CREATURE", "AMBIENT", "WATER_CREATURE",
            "WATER_AMBIENT", "UNDERGROUND_WATER_CREATURE", "AXOLOTLS");
    public PolicySnapshot {
        WorldPolicy base = normalize(WorldPolicy.EMPTY, defaults);
        Map<String, WorldPolicy> resolved = new HashMap<>();
        worlds.forEach((name, policy) -> resolved.put(name, normalize(base, policy)));
        defaults = base;
        worlds = Map.copyOf(resolved);
    }

    public SpawnRule spawning(String world, String category) {
        if (!enabled) return SpawnRule.INHERIT;
        return worlds.getOrDefault(world, defaults).spawning().getOrDefault(category, SpawnRule.INHERIT);
    }

    public EntityRule entity(String world, String type) {
        if (!enabled) return EntityRule.DEFAULT;
        Map<String, EntityRule> rules = worlds.getOrDefault(world, defaults).entities();
        return rules.getOrDefault(type, rules.getOrDefault("*", EntityRule.DEFAULT));
    }

    // 只在配置发布时合并一次；AI 高频路径仅做 Map 查询，不逐实体分配配置对象。
    private static WorldPolicy normalize(WorldPolicy base, WorldPolicy local) {
        Map<String, SpawnRule> spawning = new HashMap<>(base.spawning());
        spawning.putAll(local.spawning());
        Map<String, EntityRule> entities = new HashMap<>();
        EntityRule baseWildcard = base.entities().getOrDefault("*", EntityRule.DEFAULT);
        EntityRule wildcard = merge(baseWildcard, local.entities().get("*"));
        entities.put("*", wildcard);
        Set<String> keys = new HashSet<>(base.entities().keySet());
        keys.addAll(local.entities().keySet());
        keys.remove("*");
        for (String key : keys) {
            EntityRule rule = base.entities().getOrDefault(key, baseWildcard);
            rule = merge(rule, local.entities().get("*"));
            entities.put(key, merge(rule, local.entities().get(key)));
        }
        return new WorldPolicy(spawning, entities);
    }

    private static EntityRule merge(EntityRule base, EntityRule override) {
        if (override == null) return base;
        return new EntityRule(override.aiInterval() < 0 ? base.aiInterval() : override.aiInterval(),
                override.removal() == -2 ? base.removal() : override.removal(),
                override.naturalLimit() == -2 ? base.naturalLimit() : override.naturalLimit());
    }

    public boolean hasRemoval(String world) {
        if (!enabled || !cleanup.enabled()) return false;
        if (defaults.entities().values().stream().anyMatch(r -> r.removal() >= 0)) return true;
        return worlds.getOrDefault(world, WorldPolicy.EMPTY).entities().values()
                .stream().anyMatch(r -> r.removal() >= 0);
    }
}

