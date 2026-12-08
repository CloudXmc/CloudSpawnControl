package com.cloudxmc.spawncontrol.injected.mixin;

import com.cloudxmc.spawncontrol.injected.state.RuntimePolicy;
import com.cloudxmc.spawncontrol.injected.entity.EntityPolicies;
import com.cloudxmc.spawncontrol.injected.entity.NaturalSpawnCounts;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Map;

@Mixin(value = NaturalSpawner.SpawnState.class, remap = false)
public abstract class SpawnStateMixin {
    @Shadow @Final private Object2IntOpenHashMap<MobCategory> mobCategoryCounts;
    // SpawnState 由核心逐次创建并仅在所属区域使用；此表不共享、不保存实体引用。
    @Unique private Map<EntityType<?>, Integer> cloudspawn$typeCounts;

    // 核心 SpawnState 每区域每次刷怪统计一次，成功生成后 afterSpawn 立即加一。
    // 在每个候选生成前检查，防止一次生成组越过插件的区域上限。
    @Inject(method = "canSpawn", at = @At("HEAD"), cancellable = true, require = 1)
    private void cloudspawn$regionalCap(EntityType<?> type, Level level, BlockPos pos,
                                       ChunkAccess chunk, CallbackInfoReturnable<Boolean> callback) {
        MobCategory category = type.getCategory();
        var policy = RuntimePolicy.current();
        String world = level.getWorld().getName();
        int cap = policy.spawning(world, category.name()).limit();
        if (cap >= 0 && mobCategoryCounts.getInt(category) >= cap) {
            callback.setReturnValue(false);
            return;
        }
        int typeCap = policy.entity(world, EntityPolicies.typeKey(type)).naturalLimit();
        if (typeCap < 0) return; // 默认不额外遍历实体，不建立类型计数表。
        if (typeCap == 0) { callback.setReturnValue(false); return; }
        if (cloudspawn$typeCounts == null) cloudspawn$typeCounts = NaturalSpawnCounts.collect((ServerLevel) level);
        if (cloudspawn$typeCounts.getOrDefault(type, 0) >= typeCap) callback.setReturnValue(false);
    }

    @Inject(method = "afterSpawn", at = @At("RETURN"), require = 1)
    private void cloudspawn$incrementType(Mob mob, ChunkAccess chunk, CallbackInfo callback) {
        // 与原核心 afterSpawn 同步累加，避免同次刷怪多个候选越过类型上限。
        if (cloudspawn$typeCounts != null) cloudspawn$typeCounts.merge(mob.getType(), 1, Integer::sum);
    }
}

