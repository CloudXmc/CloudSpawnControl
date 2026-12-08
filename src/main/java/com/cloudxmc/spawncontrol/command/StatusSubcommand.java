package com.cloudxmc.spawncontrol.command;

import com.cloudxmc.spawncontrol.injected.state.*;
import com.cloudxmc.spawncontrol.manager.PolicyManager;
import com.cloudxmc.spawncontrol.text.TextMessages;
import org.bukkit.command.CommandSender;
import java.util.*;

public final class StatusSubcommand {
    private final PolicyManager manager;
    private final TextMessages messages;
    public StatusSubcommand(PolicyManager manager, TextMessages messages) {
        this.manager = manager; this.messages = messages;
    }
    public void execute(CommandSender sender, String world) {
        PolicySnapshot policy = manager.snapshot();
        messages.send(sender, "status", Map.of("world", world, "enabled", policy.enabled(),
                "revision", policy.revision(), "hooks", RuntimePolicy.hooks()));
        for (String category : new TreeSet<>(PolicySnapshot.CATEGORIES)) {
            SpawnRule rule = policy.spawning(world, category);
            messages.send(sender, "spawn-rule", Map.of("category", category.toLowerCase(Locale.ROOT),
                    "limit", rule.limit(), "interval", rule.interval()));
        }
        Set<String> types = new TreeSet<>(policy.defaults().entities().keySet());
        types.addAll(policy.worlds().getOrDefault(world, WorldPolicy.EMPTY).entities().keySet());
        for (String type : types) {
            EntityRule rule = policy.entity(world, type);
            messages.send(sender, "entity-rule", Map.of("type", type,
                    "interval", rule.aiInterval(), "remove", rule.removal(), "natural_limit", rule.naturalLimit()));
        }
        CleanupOptions cleanup = policy.cleanup();
        messages.send(sender, "cleanup-status", Map.of("enabled", policy.enabled() && cleanup.enabled(),
                "interval", cleanup.checkInterval(), "budget", cleanup.budget()));
    }
}

