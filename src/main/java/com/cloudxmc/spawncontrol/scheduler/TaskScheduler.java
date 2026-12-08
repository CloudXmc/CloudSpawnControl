package com.cloudxmc.spawncontrol.scheduler;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** 唯一调度入口；返回实体/区域的任务至少延迟一 tick。 */
public final class TaskScheduler implements AutoCloseable {
    private final Plugin plugin;
    private final AtomicBoolean open = new AtomicBoolean(true);
    private final Set<Registration> tasks = ConcurrentHashMap.newKeySet();
    public TaskScheduler(Plugin plugin) { this.plugin = plugin; }

    public void async(Runnable action) {
        Registration registration = register();
        if (registration == null) return;
        try {
            if (FoliaPlatform.isFolia()) {
                var task = Bukkit.getAsyncScheduler().runNow(plugin, ignored -> execute(registration, action));
                registration.attach(task::cancel);
            } else {
                var task = Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> execute(registration, action));
                registration.attach(task::cancel);
            }
        } catch (RuntimeException failure) { registration.finish(); throw failure; }
    }

    public void reply(CommandSender sender, Runnable action) {
        Registration registration = register();
        if (registration == null) return;
        try {
            if (FoliaPlatform.isFolia()) {
                if (sender instanceof Player player) {
                    var task = player.getScheduler().runDelayed(plugin,
                            ignored -> execute(registration, action), registration::finish, 1L);
                    if (task == null) registration.finish();
                    else registration.attach(task::cancel);
                } else {
                    var task = Bukkit.getGlobalRegionScheduler().runDelayed(plugin,
                            ignored -> execute(registration, action), 1L);
                    registration.attach(task::cancel);
                }
            } else {
                var task = Bukkit.getScheduler().runTaskLater(plugin, () -> execute(registration, action), 1L);
                registration.attach(task::cancel);
            }
        } catch (RuntimeException failure) { registration.finish(); throw failure; }
    }

    private Registration register() {
        if (!open.get()) return null;
        Registration registration = new Registration();
        tasks.add(registration);
        if (!open.get()) { registration.finish(); return null; }
        return registration;
    }
    private void execute(Registration registration, Runnable action) {
        try { if (open.get() && !registration.done.get()) action.run(); }
        finally { registration.finish(); }
    }
    @Override public void close() {
        open.set(false);
        for (Registration task : tasks) task.cancel();
        tasks.clear();
    }
    private final class Registration {
        private final AtomicBoolean done = new AtomicBoolean();
        private volatile Runnable cancel;
        void attach(Runnable cancel) {
            this.cancel = cancel;
            if (done.get()) cancel.run();
        }
        void finish() { done.set(true); tasks.remove(this); }
        void cancel() {
            finish();
            Runnable cancellation = cancel;
            if (cancellation != null) cancellation.run();
        }
    }
}

