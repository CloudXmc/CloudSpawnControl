package com.cloudxmc.spawncontrol.injected.mixin;

import com.cloudxmc.spawncontrol.injected.entity.EntityPolicies;
import com.cloudxmc.spawncontrol.injected.state.RuntimePolicy;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Mob.class, remap = false)
public abstract class MobAiMixin {
    @Inject(method = "<clinit>", at = @At("RETURN"), require = 1)
    private static void cloudspawn$installed(CallbackInfo callback) { RuntimePolicy.markHook(2); }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true, require = 1)
    private void cloudspawn$ai(CallbackInfo callback) {
        Mob mob = (Mob) (Object) this;
        if (EntityPolicies.skipAi(mob)) {
            // 保留这条路径的无活动计时，不冻结正常 despawn 计时。
            mob.setNoActionTime(mob.getNoActionTime() + 1);
            callback.cancel();
        }
    }

    @WrapOperation(method = "inactiveTick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;inactiveTick()Z"),
            require = 2, allow = 2)
    private boolean cloudspawn$inactiveAi(GoalSelector selector, Operation<Boolean> original) {
        return !EntityPolicies.skipAi((Mob) (Object) this) && original.call(selector);
    }
}

