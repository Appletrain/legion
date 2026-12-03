package org.agmas.legion.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.legion.init.ModEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 倒地期间左键不产生伤害：拦在服务端 Player.attack 入口，结算与包都不进
 */
@Mixin(Player.class)
public class PlayerAttackMixin {

	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void legion$noAttackWhileDowned(Entity target, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (self.hasEffect(ModEffects.DOWNED)) {
			ci.cancel();
		}
	}
}
