package org.agmas.legion.mixin;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.legion.cca.FakeGirlManaComponent;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.game.roles.vigilante.FakeGirlRole;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 只在考题挂科这条死因上免死。
 * 考题走 GameUtils.killPlayer 四参入口且 force 为真，会跳过全部 allowDeath 门，
 * 挂在 AfterShieldAllowPlayerDeath 上收不到，所以注这里并按死因精确匹配 fail_exam。
 */
@Mixin(targets = "io.wifi.starrailexpress.game.GameUtils")
public class FakeGirlExamDeathMixin {

	private static final float LEGION_EXAM_COST_MANA = 150f;

	@Inject(method = "killPlayer(Lnet/minecraft/world/entity/player/Player;ZLnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;)V", at = @At("HEAD"), cancellable = true)
	private static void legion$examManaShield(Player victim, boolean force, Player killer, ResourceLocation reason, CallbackInfo ci) {
		if (victim == null || reason == null) return;
		if (!"noellesroles".equals(reason.getNamespace())) return;
		if (!"fail_exam".equals(reason.getPath())) return;
		if (!(victim instanceof ServerPlayer sp)) return;
		SREGameWorldComponent world = SREGameWorldComponent.getInstance(sp);
		if (world == null) return;
		SRERole role = world.getRole(sp);
		if (role == null || !FakeGirlRole.FAKE_GIRL_ID.equals(role.identifier())) return;
		FakeGirlManaComponent mana = LegionComponents.getMana(sp);
		if (mana == null || !mana.hasMana(LEGION_EXAM_COST_MANA)) return;
		mana.spendMana(LEGION_EXAM_COST_MANA);
		sp.displayClientMessage(Component.translatable("message.legion.fake_girl.mana_death"), true);
		ci.cancel();
	}
}
