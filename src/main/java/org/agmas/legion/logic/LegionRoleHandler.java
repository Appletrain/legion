package org.agmas.legion.logic;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.legion.game.roles.killer.LegionRole;
import org.agmas.legion.init.ModItems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 军团角色的开局配发与安全时间
 *
 * 配刀只在「分配到角色」这一处。中途换角色不走这个事件，
 * 但军团不参与任何传承机制，所以不需要第二处兜底
 */
public class LegionRoleHandler {
	private static final Logger LOGGER = LoggerFactory.getLogger("Legion-Role");

	/**
	 * 安全时间长度，与原版 GameUtils.addItemCooldowns 用的是同一个配置项
	 *
	 * SREConfig 的依赖不可传递到第三方工程，读不到 safeTimeCooldown，按默认值 30 秒写死。
	 * 服务器若改过该配置，这里不会跟随
	 */
	private static final int SAFE_TIME_TICKS = 600;

	public static void init() {
		ModdedRoleAssigned.EVENT.register(LegionRoleHandler::onRoleAssigned);
		OnGameStarted.EVENT.register(LegionRoleHandler::onGameStarted);
	}

	private static void onRoleAssigned(ServerPlayer player, SRERole role) {
		if (player == null || role == null) return;
		if (!LegionRole.LEGION_ID.equals(role.identifier())) return;
		if (hasKnife(player)) return;
		// 开局这把也要带耐久标记，否则它与商店买的刀行为不一致
		ItemStack knife = new ItemStack(ModItems.SPIKE_BAYONET);
		LegionKnifeDurability.applyFresh(knife);
		player.addItem(knife);
		LOGGER.info("Legion knife issued to {}", player.getName().getString());
	}

	/**
	 * 安全时间里让军团刀也进冷却，与原版刀同一套
	 *
	 * 原版那套在 GameUtils.addItemCooldowns 里按命名空间白名单批量加，legion 不在名单里，
	 * 所以这里自己补一条。挂点选在 OnGameStarted 而不是分配角色那一刻，是为了跟原版冷却
	 * 加在同一时刻，不会因为分配顺序不同而长短不一
	 */
	private static void onGameStarted(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (hasKnife(player)) {
				player.getCooldowns().addCooldown(ModItems.SPIKE_BAYONET, SAFE_TIME_TICKS);
			}
			if (hasStaff(player)) {
				/* 魔法杖左键不读物品表，只认 MANA_COOLDOWN 效果，所以安全时间要另挂一份 SAFE_TIME
				   物品表那条保留，用来画原版遮罩 */
				player.getCooldowns().addCooldown(ModItems.MAGICAL_STAFF, SAFE_TIME_TICKS);
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						org.agmas.noellesroles.init.ModEffects.SAFE_TIME, SAFE_TIME_TICKS, 0, false, false, false));
			}
		}
	}

	private static boolean hasStaff(ServerPlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack st = player.getInventory().getItem(i);
			if (!st.isEmpty() && st.getItem() == ModItems.MAGICAL_STAFF) return true;
		}
		return false;
	}

	private static boolean hasKnife(ServerPlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack st = player.getInventory().getItem(i);
			if (!st.isEmpty() && st.getItem() == ModItems.SPIKE_BAYONET) return true;
		}
		return false;
	}
}
