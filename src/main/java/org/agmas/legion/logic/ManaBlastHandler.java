package org.agmas.legion.logic;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.agmas.legion.Legion;
import org.agmas.legion.init.ModSounds;
import org.agmas.legion.cca.FakeGirlManaComponent;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.net.ManaBlastPayload;
import net.minecraft.world.phys.Vec3;

/**
 * 魔法少女左键开火：扣魔力、放音效、按客户端上报的目标结算
 * 客户端只上报瞄到了谁，身份与距离在服务端再校验一遍
 */
public class ManaBlastHandler {

	public static final double RANGE = 20.0;
	private static final double SERVER_RANGE = RANGE + 2.0;
	/** 开火冷却（tick）。门禁走 MANA_COOLDOWN 效果，遮罩另写一份原版物品冷却 */
	private static final int FIRE_COOLDOWN_TICKS = 200;   // 10 秒
	private static final ResourceLocation GIRL_ID =
			ResourceLocation.fromNamespaceAndPath("legion", "fake_girl");

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(ManaBlastPayload.TYPE,
				(payload, context) -> context.player().server.execute(
						() -> handle(context.player(), payload.targetId())));
	}

	private static void handle(ServerPlayer player, int targetId) {
		if (player == null || player.isSpectator() || !player.isAlive()) return;
		if (player.getMainHandItem().getItem() != ModItems.MAGICAL_STAFF) return;
		SREGameWorldComponent world = SREGameWorldComponent.getInstance(player);
		if (world == null || !world.isRunning()) return;
		SRERole role = world.getRole(player);
		if (role == null || !GIRL_ID.equals(role.identifier())) return;

		FakeGirlManaComponent mana = LegionComponents.getMana(player);
		if (mana == null) return;
		if (player.hasEffect(ModEffects.MANA_COOLDOWN)) return;
		// 安全时间与开火冷却都记在物品冷却表上，这里必须读同一张表
		if (player.getCooldowns().isOnCooldown(ModItems.MAGICAL_STAFF)) return;
		if (!mana.hasMana(FakeGirlManaComponent.BLAST_COST)) return;
		mana.spendMana(FakeGirlManaComponent.BLAST_COST);
		player.getCooldowns().addCooldown(ModItems.MAGICAL_STAFF, FIRE_COOLDOWN_TICKS);
		player.addEffect(new MobEffectInstance(ModEffects.MANA_COOLDOWN, FIRE_COOLDOWN_TICKS, 0, false, false, false));

		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				ModSounds.MANA_BLAST, SoundSource.PLAYERS, 0.7f, 1.15f);

		// 光束：打到人就用命中点，没打到就沿视线推 20 格
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(RANGE));

		if (targetId != -1) {
			Entity target = player.serverLevel().getEntity(targetId);
			if (target != null && target != player
					&& player.distanceTo(target) <= SERVER_RANGE
					&& player.hasLineOfSight(target)
					&& target instanceof LivingEntity living && living.isAlive()) {
				end = target.getEyePosition();
				if (target instanceof ServerPlayer victim
						&& GameUtils.isPlayerAliveAndSurvival(victim)) {
					GameUtils.killPlayer(victim, true, player, Legion.id("general_attack"));
				}
			}
		}
		ManaBeamBroadcast.send(player, end);
	}
}
