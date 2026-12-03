package org.agmas.legion.shop;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 军团的疯魔商店条目
 *
 * 抄 SRE 的 ShopContent$1，只换价格：手上已经拿着疯魔道具时禁买，
 * 否则交给 usePsychoMode 走原版流程（内部自己发包、自己发武器钩子）
 */
public class LegionPsychoShopEntry extends ShopEntry {
	public LegionPsychoShopEntry(ItemStack stack, int price) {
		super(stack, price, ShopEntry.Type.WEAPON);
	}

	@Override
	public boolean canBuy(Player player) {
		if (player.getMainHandItem().is(TMMItems.PSYCHO_MODE)) return false;
		return super.canBuy(player);
	}

	@Override
	public boolean onBuy(Player player) {
		if (player.getMainHandItem().is(TMMItems.PSYCHO_MODE)) return false;
		return SREPlayerShopComponent.usePsychoMode(player);
	}
}
