package org.agmas.legion.shop;

import io.wifi.starrailexpress.cca.DynamicShopComponent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.legion.logic.LegionKnifeDurability;
import org.agmas.noellesroles.utils.RoleUtils;

/**
 * 棱刺刀的商店条目
 *
 * 抄 KillerKnifeShopEntry，改动两处：判据物品换成军团刀（SRE 那套写死原版刀），
 * 耐久逻辑走 LegionKnifeDurability。背包里已有耗尽的刀时原地刷新为满耐久，否则发一把新的
 */
public class LegionKnifeShopEntry extends ShopEntry {
	public int discount = 50;

	public LegionKnifeShopEntry(ItemStack stack, int price) {
		super(stack, price, ShopEntry.Type.WEAPON);
	}

	@Override
	public boolean onBuy(Player player) {
		boolean murder = LegionKnifeDurability.isMurderMode(player.level());
		boolean durabilityMode = LegionKnifeDurability.isDurabilityModeEnabled(player.level());

		boolean success;
		if (durabilityMode) {
			if (LegionKnifeDurability.refreshDepleted(player)) {
				success = true;
			} else {
				ItemStack fresh = this.stack().copy();
				LegionKnifeDurability.applyFresh(fresh);
				success = RoleUtils.insertStackInFreeSlot(player, fresh);
			}
		} else {
			success = super.onBuy(player);
		}

		if (success && murder) applyFirstPurchaseDiscount(player);
		return success;
	}

	/** 首购后给后续购买挂 -50% 折扣，与原版刀一致 */
	private void applyFirstPurchaseDiscount(Player player) {
		if (!LegionKnifeDurability.isDurabilityModeEnabled(player.level())) return;
		DynamicShopComponent dynamicShop = DynamicShopComponent.KEY.get(player);
		ResourceLocation id = BuiltInRegistries.ITEM.getKey(this.stack().getItem());
		if (dynamicShop.getPurchaseCount(id) == 0) {
			dynamicShop.setPercentDiscount(id, discount);
		}
		dynamicShop.recordPurchase(id);
	}
}
