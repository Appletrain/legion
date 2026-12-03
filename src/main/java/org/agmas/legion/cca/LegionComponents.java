package org.agmas.legion.cca;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.agmas.legion.Legion;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;

public class LegionComponents implements EntityComponentInitializer {

	public static final ComponentKey<FakeGirlComponent> FAKE_GIRL_KEY = ComponentRegistry.getOrCreate(
			ResourceLocation.fromNamespaceAndPath(Legion.MOD_ID, "fake_girl"), FakeGirlComponent.class);

	public static final ComponentKey<FakeGirlManaComponent> MANA_KEY = ComponentRegistry.getOrCreate(
			ResourceLocation.fromNamespaceAndPath(Legion.MOD_ID, "fake_girl_mana"), FakeGirlManaComponent.class);

	public static FakeGirlComponent getFakeGirl(Player player) {
		return player == null ? null : FAKE_GIRL_KEY.get(player);
	}

	public static FakeGirlManaComponent getMana(Player player) {
		return player == null ? null : MANA_KEY.get(player);
	}

	@Override
	public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
		registry.beginRegistration(Player.class, FAKE_GIRL_KEY)
				.respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
				.end(FakeGirlComponent::new);
		registry.beginRegistration(Player.class, MANA_KEY)
				.respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
				.end(FakeGirlManaComponent::new);
	}
}
