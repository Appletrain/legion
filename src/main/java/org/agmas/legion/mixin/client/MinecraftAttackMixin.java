package org.agmas.legion.mixin.client;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.legion.cca.FakeGirlManaComponent;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.net.ManaBlastPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 魔法少女左键开火：在 startAttack 之前接管，吃掉这次原版攻击
 * 四条全中才拦（本地玩家、主手魔法杖、局内是魔法少女、魔力够），其余情况原版左键照旧
 */
@Mixin(Minecraft.class)
public class MinecraftAttackMixin {

	private static final double RANGE = 20.0;
	private static final ResourceLocation GIRL_ID =
			ResourceLocation.fromNamespaceAndPath("legion", "fake_girl");

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void legion$manaBlast(CallbackInfoReturnable<Boolean> cir) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.screen != null) return;
		if (player.getMainHandItem().getItem() != ModItems.MAGICAL_STAFF) return;

		SREGameWorldComponent world = SREGameWorldComponent.KEY.get(player.level());
		if (world == null || !world.isRunning()) return;
		SRERole role = world.getRole(player);
		if (role == null || !GIRL_ID.equals(role.identifier())) return;

		FakeGirlManaComponent mana = LegionComponents.getMana(player);
		if (mana == null || !mana.hasMana(FakeGirlManaComponent.BLAST_COST)) return;
		// 开火冷却中不发射（只认 MANA_COOLDOWN，不受右键挥杖的冷却影响）
		if (player.hasEffect(ModEffects.MANA_COOLDOWN)) return;

		EntityHitResult hit = findTarget(player);
		Entity target = hit == null ? null : hit.getEntity();
		ClientPlayNetworking.send(new ManaBlastPayload(target == null ? -1 : target.getId()));
		if (target != null) CrosshairaddonsCompat.onAttack(target);

		cir.setReturnValue(true);
	}

	private static EntityHitResult findTarget(LocalPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 end = eye.add(look.scale(RANGE));
		AABB box = player.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0);
		return ProjectileUtil.getEntityHitResult(player, eye, end, box,
				e -> e != player && e.isPickable() && !e.isSpectator(), RANGE * RANGE);
	}
}
