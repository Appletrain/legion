package org.agmas.legion.mixin.client;

import dev.doctor4t.ratatouille.client.util.ambience.AmbienceUtil;
import dev.doctor4t.ratatouille.client.util.ambience.BackgroundAmbience;
import io.wifi.starrailexpress.cca.SREPlayerPsychoComponent;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.sounds.SoundEvent;
import org.agmas.legion.game.roles.killer.LegionRole;
import org.agmas.legion.init.ModSounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 疯魔背景氛围音按角色分流：
 * - 军团在疯魔 -> 播军团专属音乐
 * - 其余任何疯魔 -> 保持 SRE 原版 psycho_drone
 *
 * 做法：重定向 SRE 那一处构造，把原 predicate 原样保留并各套一层互斥条件，
 * 军团那条单独注册，原版那条照常返回给原来的 registerBackgroundAmbience 调用。
 */
@Mixin(SREClient.class)
public class SREClientPsychoMusicMixin {
	@Redirect(
		method = "onInitializeClient",
		at = @At(value = "NEW",
			target = "(Lnet/minecraft/sounds/SoundEvent;Ldev/doctor4t/ratatouille/client/util/ambience/BackgroundAmbience$PlayPredicate;I)Ldev/doctor4t/ratatouille/client/util/ambience/BackgroundAmbience;"))
	private static BackgroundAmbience legion$splitPsychoMusic(SoundEvent sound, BackgroundAmbience.PlayPredicate predicate, int interval) {
		// 军团专属：仅当“场上有人疯魔”且“有军团角色在疯魔”时响
		AmbienceUtil.registerBackgroundAmbience(new BackgroundAmbience(
			ModSounds.PSYCHO_MUSIC,
			player -> predicate.shouldPlay(player) && legion$hasLegionPsycho(),
			interval));
		// 原版：仅当“场上有人疯魔”且“没有军团角色在疯魔”时响
		return new BackgroundAmbience(sound,
			player -> predicate.shouldPlay(player) && !legion$hasLegionPsycho(),
			interval);
	}

	/** 本地客户端视图中，是否有军团角色的疯魔 tick 大于 0 */
	private static boolean legion$hasLegionPsycho() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || SREClient.gameComponent == null) return false;
		for (AbstractClientPlayer p : client.level.players()) {
			if (SREPlayerPsychoComponent.KEY.get(p).getPsychoTicks() <= 0) continue;
			var role = SREClient.gameComponent.getRole(p);
			if (role != null && LegionRole.LEGION_ID.equals(role.identifier())) return true;
		}
		return false;
	}
}
