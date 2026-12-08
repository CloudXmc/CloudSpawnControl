package com.cloudxmc.spawncontrol.probe;

import org.bukkit.*;
import org.bukkit.plugin.Plugin;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 测试工具同样只通过这一层使用官方调度。 */
final class ProbeScheduler {
    private final Plugin plugin;
    private final Set<ScheduledTask> tasks = ConcurrentHashMap.newKeySet();
    ProbeScheduler(Plugin plugin) { this.plugin = plugin; }
    void global(Runnable action, long ticks) {
        var task = Bukkit.getGlobalRegionScheduler().runDelayed(plugin, scheduled -> {
            try { if (plugin.isEnabled()) action.run(); }
            finally { tasks.remove(scheduled); }
        }, Math.max(1, ticks));
        track(task);
    }
    void region(World world, int chunk, Runnable action, long ticks) {
        var task = Bukkit.getRegionScheduler().runDelayed(plugin, world, chunk, 0, scheduled -> {
            try { if (plugin.isEnabled()) action.run(); }
            finally { tasks.remove(scheduled); }
        }, Math.max(1, ticks));
        track(task);
    }
    private void track(ScheduledTask task) {
        tasks.add(task);
        if (task.getExecutionState() != ScheduledTask.ExecutionState.IDLE) tasks.remove(task);
    }
    void close() {
        for (ScheduledTask task : tasks) task.cancel();
        tasks.clear();
        Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
    }
}

