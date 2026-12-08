package com.cloudxmc.spawncontrol;

import com.cloudxmc.spawncontrol.command.*;
import com.cloudxmc.spawncontrol.config.*;
import com.cloudxmc.spawncontrol.injected.state.RuntimePolicy;
import com.cloudxmc.spawncontrol.manager.PolicyManager;
import com.cloudxmc.spawncontrol.scheduler.*;
import com.cloudxmc.spawncontrol.text.TextMessages;
import net.minecraft.world.level.NaturalSpawner;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Map;

public final class CloudSpawnControlPlugin extends JavaPlugin {
    private TaskScheduler scheduler;
    private PolicyManager manager;
    private TextMessages messages;

    @Override public void onEnable() {
        FoliaPlatform.detectOnce();
        PluginConfiguration configuration = new PluginConfiguration(getDataFolder().toPath(), getClassLoader());
        Map<String, String> defaults = Map.of();
        try {
            defaults = configuration.defaultMessages();
            configuration.createDefaults();
            messages = new TextMessages(defaults);
            // 直接访问官方核心字段来触发目标类初始化；不反射组装任何调度或核心调用。
            int categoryCount = NaturalSpawner.SPAWNING_CATEGORIES.length;
            if (!FoliaPlatform.isFolia() || !Boolean.getBoolean("leavesclip.enable.mixin")
                    || categoryCount == 0 || (RuntimePolicy.hooks() & 1) == 0) {
                messages.send(getServer().getConsoleSender(), "unsupported");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
            ConfigurationBundle initial = configuration.reload(1);
            scheduler = new TaskScheduler(this);
            manager = new PolicyManager(configuration, scheduler, messages, initial);
            CommandAccess access = new CommandAccess(messages);
            SpawnCommandExecutor executor = new SpawnCommandExecutor(access, new ReloadSubcommand(manager),
                    new StatusSubcommand(manager, messages), messages);
            CommandRegistration.register(this, executor, new SpawnTabCompleter(access, manager), messages);
            messages.send(getServer().getConsoleSender(), "started");
        } catch (LinkageError failure) {
            getLogger().severe(defaults.getOrDefault("dependency-missing", failure.getClass().getSimpleName())
                    .replaceAll("<[^>]+>", ""));
            getServer().getPluginManager().disablePlugin(this);
        } catch (Exception failure) {
            if (messages != null) messages.send(getServer().getConsoleSender(), "startup-failed",
                    Map.of("reason", failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage()));
            else getLogger().severe(String.valueOf(failure.getMessage()));
            getServer().getPluginManager().disablePlugin(this);
        }
    }
    @Override public void onDisable() {
        if (manager != null) manager.close();
        else RuntimePolicy.clear();
        if (scheduler != null) scheduler.close();
        HandlerList.unregisterAll(this);
        if (messages != null) messages.send(getServer().getConsoleSender(), "stopped");
        manager = null;
        scheduler = null;
        messages = null;
    }
}

