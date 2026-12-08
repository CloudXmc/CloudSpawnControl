package com.cloudxmc.spawncontrol.command;

import com.cloudxmc.spawncontrol.text.TextMessages;
import org.bukkit.command.CommandSender;
public final class CommandAccess {
    private final TextMessages messages;
    public CommandAccess(TextMessages messages) { this.messages = messages; }
    public boolean allowed(CommandSender sender) { return sender.hasPermission("cloudspawn.admin"); }
    public boolean require(CommandSender sender) {
        if (allowed(sender)) return true;
        messages.send(sender, "no-permission");
        return false;
    }
}

