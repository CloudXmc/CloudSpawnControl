package com.cloudxmc.spawncontrol.command;

import com.cloudxmc.spawncontrol.text.TextMessages;
import io.papermc.paper.command.brigadier.*;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Collection;

/** Leaves 插件走官方 Paper 命令生命周期；执行与补全仍独立封装。 */
public final class CommandRegistration {
    private CommandRegistration() {}
    public static void register(JavaPlugin plugin, SpawnCommandExecutor executor,
                                SpawnTabCompleter completer, TextMessages messages) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register("cloudspawn", messages.raw("command-description"), new BasicCommand() {
                    @Override public void execute(CommandSourceStack source, String[] args) {
                        if (plugin.isEnabled()) executor.execute(source.getSender(), args);
                    }
                    @Override public Collection<String> suggest(CommandSourceStack source, String[] args) {
                        return plugin.isEnabled() ? completer.complete(source.getSender(), args) : java.util.List.of();
                    }
                }));
    }
}

