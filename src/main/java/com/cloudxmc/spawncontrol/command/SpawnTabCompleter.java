package com.cloudxmc.spawncontrol.command;

import com.cloudxmc.spawncontrol.manager.PolicyManager;
import org.bukkit.command.CommandSender;
import java.util.*;

public final class SpawnTabCompleter {
    private final CommandAccess access;
    private final PolicyManager manager;
    public SpawnTabCompleter(CommandAccess access, PolicyManager manager) { this.access = access; this.manager = manager; }
    public Collection<String> complete(CommandSender sender, String[] args) {
        if (!access.allowed(sender)) return List.of();
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            return List.of("reload", "status", "help").stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("status")) {
            return manager.snapshot().worlds().keySet().stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).sorted().toList();
        }
        return List.of();
    }
}

