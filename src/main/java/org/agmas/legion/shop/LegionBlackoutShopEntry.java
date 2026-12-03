package org.agmas.legion.shop;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 军团的停电商店条目
 *
 * 抄 SRE 的 ShopContent$2：原版停电的 canBuy 只在 super 里判钱，没有额外门，
 * onBuy 直接交给 useBlackout，不落物品进背包
 */
public class LegionBlackoutShopEntry extends ShopEntry {
	public LegionBlackoutShopEntry(ItemStack stack, int price) {
		super(stack, price, ShopEntry.Type.TOOL);
	}

	@Override
	public boolean onBuy(Player player) {
		return SREPlayerShopComponent.useBlackout(player);
	}
}
