package org.agmas.legion.game.roles.killer;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.legion.Legion;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.logic.RampageHandler;
import org.agmas.legion.shop.LegionBlackoutShopEntry;
import org.agmas.legion.shop.LegionKnifeShopEntry;
import org.agmas.legion.shop.LegionPsychoShopEntry;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * 军团 —— 杀手阵营
 *
 * 初始自带一把棱刺刀（无举刀与挥刀音效），商店与普通杀手一致，
 * 但左轮、手雷、鞭炮、撬棍、裹尸袋、便签买不到（那两样是远程武器，军团只近身）
 *
 * 商店定价：停电 150 / 疯魔 540 / 短管霰弹枪枪 250
 */
public class LegionRole extends NormalRole {

	public static final ResourceLocation LEGION_ID = Legion.id("legion");
	public static final int LEGION_COLOR = new Color(168, 44, 44).getRGB();

	public static final SRERole LEGION;

	/** 商店里要挡掉的物品：左轮、手雷、鞭炮、裹尸袋、便签 */
	private static final List<net.minecraft.world.item.Item> SHOP_BLOCKED =
			List.of(TMMItems.REVOLVER, TMMItems.GRENADE, TMMItems.FIRECRACKER,
					TMMItems.BODY_BAG, TMMItems.NOTE);

	/** 军团商店价格覆盖：短管霰弹枪 250（全局 300） */
	/** 固定价格：停电 150 / 疯魔 540（需自建条目才能换 onBuy） */
	private static final int BLACKOUT_PRICE = 150;
	private static final int PSYCHO_PRICE = 540;

	private static final java.util.Map<net.minecraft.world.item.Item, Integer> PRICE_OVERRIDE =
			java.util.Map.of(org.agmas.noellesroles.init.ModItems.SHORT_SHOTGUN, 250);

	public LegionRole(ResourceLocation identifier, int color, boolean isInnocent, boolean canUseKiller,
			SRERole.MoodType moodType, int maxSprintTime, boolean canSeeTime) {
		super(identifier, color, isInnocent, canUseKiller, moodType, maxSprintTime, canSeeTime);
	}

	static {
		LEGION = TMMRoles.registerRole(new LegionRole(
				LEGION_ID,
				LEGION_COLOR,
				false,			// isInnocent - 杀手侧
				true,			// canUseKiller - 给刀
				SRERole.MoodType.FAKE,	// 假心情：看不了心情
				Integer.MAX_VALUE, // 无限体力：SRE 判定 MAX_VALUE 时直接跳过消耗
				true			// canSeeTime - 杀手都能看时间
		))
				.setOccupiedRoleCount(1)
				.setCanBeRandomedByOtherRoles(true)
				.setCanSetSpawnInfoInConfig(false)	// 概率以代码为准，不受配置文件覆盖
				.setDefaultMax(1)
				.setDefaultEnableChance(10000)	// 100%
				.setCanSeeCoin(true);
	}

	public static void init() {
		RoleSkill.register(LEGION,
				RoleSkill.skill(Legion.id("rampage"), "skill.legion.rampage", context -> {
					ServerPlayer player = context.player();
					if (player == null || player.isSpectator()) return false;
					// toggleable：框架只在 PRESS 进 handler，RELEASE 直接跳过，
					// 所以这里一个分支就是开关两态
					return RampageHandler.toggle(player);
				}).cooldownSeconds(60).toggleable(true).showOnHud(true).announceToSelf(false).build());
	}

	/**
	 * 杀手商店去掉左轮与手雷
	 *
	 * 直接覆写实例方法，不用往 ShopContent.customEntries 注册——
	 * 那张 map 会被 SRE 自家开局注册时 clear() 冲掉，覆写冲不掉
	 */
	@Override
	public List<ShopEntry> getShopEntries() {
		List<ShopEntry> base = ShopContent.getDefaultKnifeEntries();
		if (base == null || base.isEmpty()) return List.of();
		List<ShopEntry> out = new ArrayList<>(base.size());
		for (ShopEntry e : base) {
			if (e == null) continue;
			net.minecraft.world.item.ItemStack st = e.stack();
			if (!st.isEmpty() && SHOP_BLOCKED.contains(st.getItem())) continue;
			// 默认刀商店发的是原版刀实例，这把刀是自己的物品，这里换成自建条目
			if (!st.isEmpty() && st.getItem() == TMMItems.KNIFE) {
				out.add(new LegionKnifeShopEntry(new net.minecraft.world.item.ItemStack(ModItems.SPIKE_BAYONET), e.price()));
				continue;
			}
			if (!st.isEmpty() && st.getItem() == TMMItems.BLACKOUT) {
				out.add(new LegionBlackoutShopEntry(new net.minecraft.world.item.ItemStack(TMMItems.BLACKOUT), BLACKOUT_PRICE));
				continue;
			}
			if (!st.isEmpty() && st.getItem() == TMMItems.PSYCHO_MODE) {
				out.add(new LegionPsychoShopEntry(new net.minecraft.world.item.ItemStack(TMMItems.PSYCHO_MODE), PSYCHO_PRICE));
				continue;
			}
			Integer ov = PRICE_OVERRIDE.get(st.getItem());
			if (ov != null) {
				out.add(new ShopEntry(new net.minecraft.world.item.ItemStack(st.getItem()), ov, ShopEntry.Type.WEAPON));
				continue;
			}
			out.add(e);
		}
		return out;
	}
}
