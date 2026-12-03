package org.agmas.legion.logic;

import io.wifi.starrailexpress.game.KillerKnifeDurability;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.agmas.legion.init.ModItems;

/**
 * 棱刺刀的有限耐久
 *
 * 抄自 SRE 的 KillerKnifeDurability，唯一区别是判据物品：
 * 那一套写死 stack.is(TMMItems.KNIFE)，军团刀不是那个物品，直接调会全程判假。
 * 两个开关（配置项 knifeDurabilityMode、murder 模式判定）仍转发给 SRE 原方法，保持一致
 */
public final class LegionKnifeDurability {
	/** 与杀手刀一致：3 点耐久，每次成功捅人消耗 1 */
	public static final int MAX_DURABILITY = 3;

	private LegionKnifeDurability() {
	}

	public static boolean isMurderMode(Level level) {
		return KillerKnifeDurability.isMurderMode(level);
	}

	public static boolean isDurabilityModeEnabled(Level level) {
		return KillerKnifeDurability.isDurabilityModeEnabled(level);
	}

	/** 是否为被本系统打过耐久标记的棱刺刀 */
	public static boolean isMarked(ItemStack stack) {
		return stack.is(ModItems.SPIKE_BAYONET) && stack.has(DataComponents.MAX_DAMAGE);
	}

	public static boolean isDepleted(ItemStack stack) {
		return isMarked(stack) && stack.getDamageValue() >= stack.getMaxDamage();
	}

	public static void applyFresh(ItemStack stack) {
		stack.set(DataComponents.MAX_DAMAGE, MAX_DURABILITY);
		stack.set(DataComponents.DAMAGE, 0);
	}

	/** 消耗一点耐久，返回消耗后是否已耗尽 */
	public static boolean consumeOne(ItemStack stack, ServerPlayer player) {
		if (!isMarked(stack)) return false;
		int next = Math.min(stack.getMaxDamage(), stack.getDamageValue() + 1);
		// 原版按配置走 hurtAndBreak 或 setDamageValue 两条；SREConfig 依赖不可传递（ConfigData 访问不到），
		// 这里固定走默认配置的那条，行为与默认设置一致
		stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		return next >= stack.getMaxDamage();
	}

	/** 把背包内所有耗尽的棱刺刀整理为最多一把满耐久，其余清除 */
	public static boolean refreshDepleted(Player player) {
		var inventory = player.getInventory();
		ItemStack refreshed = null;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.isEmpty() || !isDepleted(stack)) continue;
			if (refreshed == null) {
				applyFresh(stack);
				refreshed = stack;
			} else {
				inventory.setItem(i, ItemStack.EMPTY);
			}
		}
		return refreshed != null;
	}
}
