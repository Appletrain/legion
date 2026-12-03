package org.agmas.legion.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.agmas.legion.Legion;
import org.agmas.legion.content.item.SpikeBayonetItem;
import org.agmas.legion.content.item.MagicalStaffItem;

public class ModItems {
	public static final MagicalStaffItem MAGICAL_STAFF = new MagicalStaffItem(new Item.Properties().stacksTo(1));
	public static final SpikeBayonetItem SPIKE_BAYONET = new SpikeBayonetItem(new Item.Properties().stacksTo(1));

	public static void init() {
		Registry.register(BuiltInRegistries.ITEM, Legion.id("magical_staff"), MAGICAL_STAFF);
		Registry.register(BuiltInRegistries.ITEM, Legion.id("spike_bayonet"), SPIKE_BAYONET);
	}
}
