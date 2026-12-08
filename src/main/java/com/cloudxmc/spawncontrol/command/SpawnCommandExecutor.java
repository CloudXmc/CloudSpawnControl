package com.cloudxmc.spawncontrol.command;

import com.cloudxmc.spawncontrol.text.TextMessages;
import org.bukkit.command.CommandSender;
import java.util.Locale;

public final class SpawnCommandExecutor {
    private final CommandAccess access;
    private final ReloadSubcommand reload;
    private final StatusSubcommand status;
    private final TextMessages messages;
    public SpawnCommandExecutor(CommandAccess access, ReloadSubcommand reload,
                                StatusSubcommand status, TextMessages messages) {
        this.access = access; this.reload = reload; this.status = status; this.messages = messages;
    }
    public void execute(CommandSender sender, String[] args) {
        if (!access.require(sender)) return;
        if (args.length == 0) { messages.send(sender, "usage"); return; }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> { if (args.length == 1) reload.execute(sender); else messages.send(sender, "usage"); }
            case "status" -> { if (args.length <= 2) status.execute(sender, args.length == 2 ? args[1] : "*");
                               else messages.send(sender, "usage"); }
            default -> messages.send(sender, "usage");
        }
    }
}

