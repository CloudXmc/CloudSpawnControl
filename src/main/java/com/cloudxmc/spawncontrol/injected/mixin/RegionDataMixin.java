package com.cloudxmc.spawncontrol.injected.mixin;

import com.cloudxmc.spawncontrol.injected.entity.RegionCleanup;
import com.cloudxmc.spawncontrol.injected.state.*;
import io.papermc.paper.threadedregions.RegionizedWorldData;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RegionizedWorldData.class, remap = false)
public abstract class RegionDataMixin {
    @Unique private long cloudspawn$passes;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void cloudspawn$installed(CallbackInfo callback) { RuntimePolicy.markHook(4); }

    @Inject(method = "forEachTickingEntity", at = @At("HEAD"), require = 1)
    private void cloudspawn$cleanup(CallbackInfo callback) {
        PolicySnapshot policy = RuntimePolicy.latest();
        if (!policy.enabled() || !policy.cleanup().enabled()) return;
        if (++cloudspawn$passes % policy.cleanup().checkInterval() != 0) return;
        RegionizedWorldData data = (RegionizedWorldData) (Object) this;
        if (policy.hasRemoval(data.world.getWorld().getName())) RegionCleanup.run(data, policy);
    }
}

