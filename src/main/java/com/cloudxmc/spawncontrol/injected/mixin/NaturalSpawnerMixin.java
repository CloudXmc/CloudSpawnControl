package com.cloudxmc.spawncontrol.injected.mixin;

import com.cloudxmc.spawncontrol.injected.state.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.bukkit.craftbukkit.util.CraftSpawnCategory;
import org.bukkit.entity.SpawnCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Mixin(value = NaturalSpawner.class, remap = false)
public abstract class NaturalSpawnerMixin {
    @Inject(method = "<clinit>", at = @At("RETURN"), require = 1)
    private static void cloudspawn$installed(CallbackInfo callback) { RuntimePolicy.markHook(1); }

    // 同一次刷怪流程固定一份快照，避免重载切换时两次读取间隔不一致而除零。
    @WrapMethod(method = "getFilteredSpawningCategories", require = 1)
    private static List<MobCategory> cloudspawn$filterScope(
            NaturalSpawner.SpawnState state, boolean friendlies, boolean enemies, boolean persistent,
            ServerLevel level, Operation<List<MobCategory>> original) {
        PolicySnapshot previous = RuntimePolicy.enter();
        try {
            List<MobCategory> categories = original.call(state, friendlies, enemies, persistent, level);
            PolicySnapshot policy = RuntimePolicy.current();
            String world = level.getWorld().getName();
            categories.removeIf(category -> {
                int cap = policy.spawning(world, category.name()).limit();
                return cap >= 0 && state.getMobCategoryCounts().getInt(category) >= cap;
            });
            return categories;
        } finally { RuntimePolicy.exit(previous); }
    }

    @WrapMethod(method = "spawnForChunk", require = 1)
    private static void cloudspawn$spawnScope(ServerLevel level, LevelChunk chunk,
            NaturalSpawner.SpawnState state, List<MobCategory> categories, Operation<Void> original) {
        PolicySnapshot previous = RuntimePolicy.enter();
        try { original.call(level, chunk, state, categories); }
        finally { RuntimePolicy.exit(previous); }
    }

    @Redirect(method = "getFilteredSpawningCategories",
            at = @At(value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/objects/Object2LongOpenHashMap;getLong(Ljava/lang/Object;)J"),
            require = 2, allow = 2)
    private static long cloudspawn$interval(Object2LongOpenHashMap<SpawnCategory> cache, Object key,
            NaturalSpawner.SpawnState state, boolean friendlies, boolean enemies, boolean persistent,
            ServerLevel level) {
        String category = CraftSpawnCategory.toNMS((SpawnCategory) key).name();
        SpawnRule rule = RuntimePolicy.current().spawning(level.getWorld().getName(), category);
        return rule.effectiveInterval(cache.getLong(key));
    }
}

