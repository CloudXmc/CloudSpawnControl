package com.cloudxmc.spawncontrol.command;

import com.cloudxmc.spawncontrol.manager.PolicyManager;
import org.bukkit.command.CommandSender;
public final class ReloadSubcommand {
    private final PolicyManager manager;
    public ReloadSubcommand(PolicyManager manager) { this.manager = manager; }
    public void execute(CommandSender sender) { manager.reload(sender); }
}

