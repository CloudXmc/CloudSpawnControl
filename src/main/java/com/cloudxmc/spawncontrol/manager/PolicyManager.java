package com.cloudxmc.spawncontrol.manager;

import com.cloudxmc.spawncontrol.config.*;
import com.cloudxmc.spawncontrol.injected.state.*;
import com.cloudxmc.spawncontrol.scheduler.TaskScheduler;
import com.cloudxmc.spawncontrol.text.TextMessages;
import org.bukkit.command.CommandSender;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** 串行的配置发布生命周期；IO 始终异步，关闭后旧任务不能再发布。 */
public final class PolicyManager implements AutoCloseable {
    private final PluginConfiguration configuration;
    private final TaskScheduler scheduler;
    private final TextMessages messages;
    private final AtomicBoolean reloading = new AtomicBoolean();
    private boolean open = true;
    private long revision;
    public PolicyManager(PluginConfiguration configuration, TaskScheduler scheduler,
                         TextMessages messages, ConfigurationBundle initial) {
        this.configuration = configuration;
        this.scheduler = scheduler;
        this.messages = messages;
        publish(initial);
    }
    private synchronized boolean publish(ConfigurationBundle bundle) {
        if (!open) return false;
        revision = bundle.policy().revision();
        messages.replace(bundle.messages());
        RuntimePolicy.publish(bundle.policy());
        return true;
    }
    public void reload(CommandSender sender) {
        if (!reloading.compareAndSet(false, true)) { messages.send(sender, "busy"); return; }
        messages.send(sender, "loading");
        final long nextRevision;
        synchronized (this) {
            if (!open) { reloading.set(false); return; }
            nextRevision = revision + 1;
        }
        try {
            scheduler.async(() -> {
                try {
                    ConfigurationBundle bundle = configuration.reload(nextRevision);
                    if (publish(bundle)) scheduler.reply(sender,
                            () -> messages.send(sender, "reloaded", Map.of("revision", nextRevision)));
                } catch (Exception failure) {
                    scheduler.reply(sender, () -> messages.send(sender, "reload-failed",
                            Map.of("reason", failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage())));
                } finally { reloading.set(false); }
            });
        } catch (RuntimeException failure) { reloading.set(false); throw failure; }
    }
    public PolicySnapshot snapshot() { return RuntimePolicy.latest(); }
    @Override public synchronized void close() {
        open = false;
        RuntimePolicy.clear();
    }
}

