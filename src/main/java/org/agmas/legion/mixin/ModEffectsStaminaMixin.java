package org.agmas.legion.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.agmas.legion.init.ModEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 创伤对体力的两项永久惩罚
 *
 * 为什么必须 mixin：SRE 那两个倍率是 1f + k*(amp+1) 的形式，amp 最低只能到 -1，
 * 表达式本身回到 1f 就到底了，压不到 1 以下。挂效果这条路在这里是堵死的，
 * 只能从外面把返回值改掉。
 *
 * 上限降 25%；恢复速率主人未给具体数，按降 50% 取整，可随时改。
 */
@Mixin(org.agmas.noellesroles.init.ModEffects.class)
public class ModEffectsStaminaMixin {

    @Inject(method = "getStaminaCapacityMultiplier", at = @At("RETURN"), cancellable = true)
    private static void legion$traumaCapacity(LivingEntity entity, CallbackInfoReturnable<Float> cir) {
        if (entity != null && entity.hasEffect(ModEffects.TRAUMA)) {
            cir.setReturnValue(cir.getReturnValue() * 0.75f);
        }
    }

    @Inject(method = "getStaminaRecoveryMultiplier", at = @At("RETURN"), cancellable = true)
    private static void legion$traumaRecovery(LivingEntity entity, CallbackInfoReturnable<Float> cir) {
        if (entity != null && entity.hasEffect(ModEffects.TRAUMA)) {
            cir.setReturnValue(cir.getReturnValue() * 0.5f);
        }
    }
}
