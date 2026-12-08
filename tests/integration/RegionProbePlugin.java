package com.cloudxmc.spawncontrol.probe;

import com.cloudxmc.spawncontrol.injected.state.RuntimePolicy;
import com.cloudxmc.spawncontrol.probe.injected.SpawnStateProbeAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.NaturalSpawner;
import org.bukkit.*;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftZombie;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.command.*;

public final class RegionProbePlugin extends JavaPlugin {
    private ProbeScheduler scheduler;
    private final Map<Integer, AtomicInteger> goalCounters = new ConcurrentHashMap<>();
    @Override public void onEnable() {
        scheduler = new ProbeScheduler(this);
        // Leaves 插件通过公开生命周期入口注册测试指令。
        getLifecycleManager().registerEventHandler(io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents.COMMANDS,
                event -> event.registrar().register("regionprobe", "隔离服区域策略测试",
                        new io.papermc.paper.command.brigadier.BasicCommand() {
                            @Override public void execute(io.papermc.paper.command.brigadier.CommandSourceStack source, String[] args) {
                                onCommand(source.getSender(), null, "regionprobe", args);
                            }
                        }));
        scheduler.global(() -> {
            World world = Bukkit.getWorld("test_world");
            for (int chunk : new int[] {0, 128}) {
                world.getChunkAtAsync(chunk, 0).thenAccept(ignored ->
                        scheduler.region(world, chunk, () -> setup(world, chunk), 1));
            }
        }, 20);
    }
    private void setup(World world, int chunk) {
        world.addPluginChunkTicket(chunk, 0, this);
        int naturalCount = chunk == 0 ? 5 : 1;
        for (int i = 0; i < naturalCount; i++) spawn(world, chunk, i, false);
        Zombie sentinel = spawn(world, chunk, 8, true);
        AtomicInteger aiTicks = new AtomicInteger();
        goalCounters.put(chunk, aiTicks);
        var mob = ((CraftZombie) sentinel).getHandle();
        mob.activatedTick = Long.MAX_VALUE / 2;
        mob.getGoalSelector().removeAllGoals(goal -> true);
        mob.getGoalSelector().addGoal(0, new Goal() {
            @Override public boolean canUse() { return true; }
            @Override public boolean canContinueToUse() { return true; }
            @Override public boolean requiresUpdateEveryTick() { return true; }
            @Override public void tick() { aiTicks.incrementAndGet(); }
        });
        ServerLevel level = ((CraftWorld) world).getHandle();
        var state = NaturalSpawner.createState(289, level, (key, consumer) -> {
            var loaded = level.getChunkSource().getChunkNow((int) key, (int) (key >> 32));
            if (loaded != null) consumer.accept(loaded);
        }, null, false);
        List<MobCategory> categories = NaturalSpawner.getFilteredSpawningCategories(state, false, true, true, level);
        boolean allowed = categories.contains(MobCategory.MONSTER);
        var access = (SpawnStateProbeAccess) (Object) state;
        var chunkAccess = level.getChunkSource().getChunkNow(chunk, 0);
        var position = net.minecraft.core.BlockPos.containing(chunk * 16 + 0.5, 2, 0.5);
        boolean zombieAllowed = access.probeCanSpawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, level, position, chunkAccess);
        boolean skeletonAllowed = access.probeCanSpawn(net.minecraft.world.entity.EntityTypes.SKELETON, level, position, chunkAccess);
        if (zombieAllowed != (chunk != 0) || !skeletonAllowed) throw new AssertionError("species cap isolation");
        getLogger().info("PROBE_SPECIES chunk=" + chunk + " zombieAllowed=" + zombieAllowed
                + " skeletonAllowed=" + skeletonAllowed + " expectedZombie=" + (chunk != 0));
        if (chunk != 0) {
            Zombie added = spawn(world, chunk, 12, false);
            access.probeAfterSpawn(((CraftZombie) added).getHandle(), chunkAccess);
            if (access.probeCanSpawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, level, position, chunkAccess))
                throw new AssertionError("afterSpawn did not enforce species cap");
            if (!access.probeCanSpawn(net.minecraft.world.entity.EntityTypes.SKELETON, level, position, chunkAccess))
                throw new AssertionError("zombie count blocked skeleton");
            getLogger().info("PROBE_INCREMENT chunk=" + chunk + " zombieAllowed=false skeletonAllowed=true");
        }
        getLogger().info("PROBE_SETUP chunk=" + chunk + " region=" + System.identityHashCode(level.getCurrentWorldData())
                + " natural=" + state.getMobCategoryCounts().getInt(MobCategory.MONSTER)
                + " monsterAllowed=" + allowed + " expected=true");
        scheduler.region(world, chunk, () -> {
            int count = 0;
            for (var entity : level.getCurrentWorldData().getLocalEntities()) {
                if (entity instanceof net.minecraft.world.entity.monster.zombie.Zombie && !entity.isRemoved()) count++;
            }
            int expected = 3;
            getLogger().info("PROBE_RESULT chunk=" + chunk + " remaining=" + count + " expected=" + expected
                    + " namedAlive=" + sentinel.isValid() + " aiTicks=" + aiTicks.get() + " hooks=" + RuntimePolicy.hooks());
        }, 100);
    }
    private Zombie spawn(World world, int chunk, int offset, boolean named) {
        return world.spawn(new Location(world, chunk * 16 + 0.5 + offset, 2, 0.5), Zombie.class,
                named ? SpawnReason.CUSTOM : SpawnReason.NATURAL, false, zombie -> {
                    zombie.setInvulnerable(true);
                    zombie.setGravity(false);
                    if (named) zombie.customName(net.kyori.adventure.text.Component.text("protected-probe"));
                });
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof ConsoleCommandSender)) return true;
        World world = Bukkit.getWorld("test_world");
        for (int chunk : new int[] {0, 128}) scheduler.region(world, chunk, () -> {
            ServerLevel level = ((CraftWorld) world).getHandle();
            var state = NaturalSpawner.createState(289, level, (key, consumer) -> {
                var loaded = level.getChunkSource().getChunkNow((int) key, (int) (key >> 32));
                if (loaded != null) consumer.accept(loaded);
            }, null, false);
            boolean allowed = NaturalSpawner.getFilteredSpawningCategories(state, false, true, true, level)
                    .contains(MobCategory.MONSTER);
            var access = (SpawnStateProbeAccess) (Object) state;
            var position = net.minecraft.core.BlockPos.containing(chunk * 16 + 0.5, 2, 0.5);
            boolean zombieAllowed = access.probeCanSpawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, level, position,
                    level.getChunkSource().getChunkNow(chunk, 0));
            boolean skeletonAllowed = access.probeCanSpawn(net.minecraft.world.entity.EntityTypes.SKELETON, level, position,
                    level.getChunkSource().getChunkNow(chunk, 0));
            getLogger().info("PROBE_AUDIT chunk=" + chunk + " monsterAllowed=" + allowed
                    + " zombieAllowed=" + zombieAllowed + " skeletonAllowed=" + skeletonAllowed
                    + " revision=" + RuntimePolicy.latest().revision() + " goalTicks=" + goalCounters.get(chunk).get());
        }, 1);
        return true;
    }
    @Override public void onDisable() {
        if (scheduler != null) scheduler.close();
        goalCounters.clear();
    }
}

