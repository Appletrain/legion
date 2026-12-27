package org.agmas.legion.game.roles.vigilante;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.legion.Legion;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.cca.FakeGirlComponent;
import org.agmas.legion.cca.FakeGirlManaComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.logic.FakeGirlHandler;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.index.tag.TMMItemTags;
import io.wifi.starrailexpress.util.SREItemUtils;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.utils.MCItemsUtils;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 魔法少女 - 警长阵营
 * 技能：向前冲刺 3 格（冷却 90 秒）
 * 传承：身份被切换或死亡时，在活着的平民里随机挑一人成为新的魔法少女
 */
public class FakeGirlRole extends NormalRole {

	public static final ResourceLocation FAKE_GIRL_ID = Legion.id("fake_girl");
	public static final int FAKE_GIRL_COLOR = new Color(255, 130, 200).getRGB();

	public static final SRERole FAKE_GIRL;

	/** 传承黑名单：这些角色不会被选中变成魔法少女（按角色 id 的路径名比，与命名空间无关） */
	private static final Set<String> TRANSFORM_BLACKLIST = Set.of(
			"ghost",	// 小透明
			"werewolf",	// 范海辛（habi_role_port）
			"huziwara_no_mokou",	// 藤原妹红（th_lost_forest）
			"magician",	// 魔术师（noellesroles）
			"killer_duelist",	// 对决者（western_cowboy）
			"neutral_duelist"	// 对决者（western_cowboy）
	);

	public FakeGirlRole(ResourceLocation identifier, int color, boolean isInnocent, boolean canUseKiller,
			SRERole.MoodType moodType, int maxSprintTime, boolean canSeeTime) {
		super(identifier, color, isInnocent, canUseKiller, moodType, maxSprintTime, canSeeTime);
	}

	static {
		FAKE_GIRL = new FakeGirlRole(
				FAKE_GIRL_ID,
				FAKE_GIRL_COLOR,
				true,			// isInnocent - 好人侧
				false,			// canUseKiller - 不给刀
				SRERole.MoodType.REAL,
				100,
				false			// canSeeTime
		)
				.setVigilanteTeam(true)		// 警长阵营
				.setOccupiedRoleCount(1)
				.setCanBeRandomedByOtherRoles(false)
				.setCanSetSpawnInfoInConfig(false)	// 概率以代码为准，不受配置文件覆盖
				.setDefaultMax(1)
				.setDefaultEnableChance(500)	// 5%
				.setCanPickUpRevolver(false)	// 不能捡枪
				.setCanSeeCoin(false);	// 看不见金币
	}

	/**
	 * 捡枪的条件：背包里没有魔法杖才允许。
	 *
	 * 用的是 jar 4.3.0 的签名（InteractionResult），不是源码工程那份 TrueFalseResult——
	 * 源码工程比 jar 新，两者签名不兼容。
	 *
	 * canPickUpRevolver() 是无参方法，拿不到玩家背包，所以只能在这个能同时看到
	 * 玩家与物品的钩子里做判断。返 SUCCESS 会在原版判定链之前直接放行；
	 * 返 PASS 交回原逻辑（有杖时由 setCanPickUpRevolver(false) 拦住）。
	 */
	@Override
	public InteractionResult onPickUpItem(Player player, ItemStack item) {
		if (player == null || item == null || item.isEmpty()) return InteractionResult.PASS;
		if (!item.is(TMMItemTags.GUNS)) return InteractionResult.PASS;
		// 已经有枪了，不捡第二把——交回原逻辑
		if (SREItemUtils.hasItem(player, TMMItemTags.GUNS)) return InteractionResult.PASS;
		// 背包里有魔法杖，不许捡枪——交回原逻辑（那边 setCanPickUpRevolver(false) 会拦）
		if (SREItemUtils.hasItem(player, ModItems.MAGICAL_STAFF)) return InteractionResult.PASS;
		// 装不下就不捡——交回原逻辑（hasHotbarFreeSlot 那道门会拦）
		if (!MCItemsUtils.hasHotbarFreeSlot(player)) return InteractionResult.PASS;
		// 没杖、没枪、装得下，放行
		return InteractionResult.SUCCESS;
	}

	/**
	 * 传承：在存活的平民里随机挑一人成为新的魔法少女
	 * 调用时机 - 原持有者死亡，或原持有者被换成别的角色
	 */
	public static void succeed(ServerPlayer from) {
		if (from == null || from.level().isClientSide()) return;
		if (!(from.level() instanceof ServerLevel level)) return;
		SREGameWorldComponent world = SREGameWorldComponent.getInstance(level);
		if (world == null) return;

		List<ServerPlayer> pool = new ArrayList<>();
		for (ServerPlayer sp : level.players()) {
			if (sp == from) continue;
			if (sp.isSpectator() || !sp.isAlive()) continue;
			if (!PlayerParticipation.isActive(sp)) continue;
			if (!world.isInnocent(sp)) continue;
			// 警长阵营的 isInnocent 同样为真，必须单独排掉，否则会传染给其他警长角色
			if (world.isVigilanteTeam(sp)) continue;
			SRERole spRole = world.getRole(sp);
			if (spRole != null && TRANSFORM_BLACKLIST.contains(spRole.identifier().getPath())) continue;
			pool.add(sp);
		}
		if (pool.isEmpty()) return;

		java.util.Collections.shuffle(pool, ThreadLocalRandom.current());
		ServerPlayer target = null;
		for (ServerPlayer candidate : pool) {
			org.agmas.noellesroles.utils.RoleUtils.changeRole(candidate, FAKE_GIRL, true, false, false, false);
			if (world.isRole(candidate, FAKE_GIRL)) {
				target = candidate;
				break;
			}
		}
		if (target == null) return;

		// 传承卸械（确认转职成功后再卸枪，避免误缴受保护候选人的武器）：枪落地，弹药清掉
		int guns = MCItemsUtils.clearItem(target, TMMItemTags.GUNS);
		for (int i = 0; i < guns; i++) {
			target.drop(new ItemStack(TMMItems.REVOLVER), false);
		}
		MCItemsUtils.clearItem(target, TMMItems.MAGNUM_BULLET);
		MCItemsUtils.clearItem(target, org.agmas.noellesroles.init.ModItems.BULLET);
		MCItemsUtils.clearItem(target, org.agmas.noellesroles.init.ModItems.BLANK_CARTRIDGE);

		FakeGirlComponent comp = LegionComponents.getFakeGirl(target);
		if (comp != null) comp.markGirl();
		// 魔力传承：新持有者拿到上一名的一半，外加自己当前金币折算的魔力
		// 金币在这里就清零，否则下一 tick 的 serverTick 会把同一笔金币再折一次
		FakeGirlManaComponent fromMana = LegionComponents.getMana(from);
		FakeGirlManaComponent toMana = LegionComponents.getMana(target);
		if (toMana != null) {
			float inherited = fromMana == null ? 0f : fromMana.takeHalf();
			int coins = 0;
			SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(target);
			if (shop != null && shop.balance > 0) {
				coins = shop.balance;
				shop.balance = 0;
				shop.sync();
			}
			toMana.setMana(inherited + coins * FakeGirlManaComponent.MANA_PER_COIN);
		}
		// 冷却必须在 changeRole 之后转移，避免被 RoleAssignmentService#assign 覆写归零
		FakeGirlHandler.transferDashCooldown(from, target);
		FakeGirlHandler.transferStaffCooldown(from, target);
		FakeGirlHandler.transferManaCooldown(from, target);
		boolean hasStaff = false;
		for (int i = 0; i < target.getInventory().getContainerSize(); i++) {
			ItemStack st = target.getInventory().getItem(i);
			if (!st.isEmpty() && st.getItem() == ModItems.MAGICAL_STAFF) { hasStaff = true; break; }
		}
		if (!hasStaff) target.addItem(new ItemStack(ModItems.MAGICAL_STAFF));
		target.displayClientMessage(Component.translatable("message.legion.mg.succeed"), true);
	}
}
