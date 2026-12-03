package org.agmas.legion.logic;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.agmas.legion.init.ModEffects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 倒地：同一名玩家在狂暴期间被创伤（黑屏）累计三次触发
 *
 * 口径（主人裁定）：算的是被打的那个人身上挨了几次创伤，不是「谁捅了谁几次」。
 * 计数挂在受害者身上，两名军团各打一下也累加到同一个人头上。
 *
 * 倒地期间：趴姿（Pose.SWIMMING，原版游泳姿态本身即趴卧）、降速、技能一律拦下。
 * 禁背包 / 禁物品 / 禁技能三者都借现成效果，不写 mixin：
 * INVENTORY_BANED 与 USED_BANED 在客户端 MobEffectKeyMixin 吞键位，
 * SKILL_BANED 在服务端 RoleSkill.blockForSpectator 读，七个技能包入口都过这道门。
 */
public class DownedHandler {
	private static final Logger LOGGER = LoggerFactory.getLogger("Legion-Downed");

	/** 倒地时长 5 秒 */
	public static final int DOWNED_TICKS = 20 * 5;
	/** 趴着时的水平速度上限 */
	private static final double CRAWL_SPEED = 0.08;

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(DownedHandler::tick);
	}

	public static void apply(ServerPlayer victim) {
		victim.addEffect(new MobEffectInstance(ModEffects.DOWNED, DOWNED_TICKS, 0, false, false, true));
		// 禁开背包与禁用物品：直接借 noellesroles 的两个效果，客户端按键层就拦掉，与愚者同一条路
		victim.addEffect(new MobEffectInstance(org.agmas.noellesroles.init.ModEffects.INVENTORY_BANED, DOWNED_TICKS, 0, false, false, false));
		victim.addEffect(new MobEffectInstance(org.agmas.noellesroles.init.ModEffects.USED_BANED, DOWNED_TICKS, 0, false, false, false));
		victim.addEffect(new MobEffectInstance(org.agmas.noellesroles.init.ModEffects.SKILL_BANED, DOWNED_TICKS, 0, false, false, false));
		victim.setPose(Pose.SWIMMING);
		victim.setDeltaMovement(0.0, victim.getDeltaMovement().y, 0.0);
		victim.hurtMarked = true;
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.hasEffect(ModEffects.DOWNED)) continue;
			if (!player.isAlive() || player.isSpectator()) continue;

			// 姿态每 tick 补一次：移动、受击都会把它刷回站立
			if (player.getPose() != Pose.SWIMMING) player.setPose(Pose.SWIMMING);

			Vec3 dv = player.getDeltaMovement();
			double h = Math.sqrt(dv.x * dv.x + dv.z * dv.z);
			if (h > CRAWL_SPEED && h > 1.0E-4) {
				double k = CRAWL_SPEED / h;
				player.setDeltaMovement(dv.x * k, dv.y, dv.z * k);
				player.hurtMarked = true;
			}
		}
	}

	public static boolean isDowned(ServerPlayer player) {
		return player.hasEffect(ModEffects.DOWNED);
	}
}
