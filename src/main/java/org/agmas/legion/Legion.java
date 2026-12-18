package org.agmas.legion;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.ResourceLocation;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.init.ModSounds;
import org.agmas.legion.cca.LegionComponents;
import io.wifi.starrailexpress.api.TMMRoles;
import org.agmas.legion.init.ModRoles;
import org.agmas.legion.logic.FakeGirlHandler;
import org.agmas.legion.logic.SpikeBayonetHandler;
import org.agmas.legion.logic.LegionRoleHandler;
import org.agmas.legion.logic.RampageHandler;
import org.agmas.legion.logic.TraumaHandler;
import org.agmas.legion.logic.DownedHandler;
import org.agmas.legion.logic.ManaBlastHandler;
import org.agmas.legion.net.MagicalStaffBeamPayload;
import org.agmas.legion.net.MagicalStaffStabPayload;
import org.agmas.legion.net.FakeGirlDashPayload;
import org.agmas.legion.net.SpikeBayonetDashPayload;
import org.agmas.legion.net.SpikeBayonetStabPayload;
import org.agmas.legion.net.TraumaSyncPayload;
import org.agmas.legion.net.ManaBlastPayload;
import org.agmas.legion.net.StaminaSyncPayload;
import org.agmas.legion.net.ManaBeamPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Legion implements ModInitializer {
	public static final String MOD_ID = "legion";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LegionRules.register();
		LOGGER.info("Loading Legion...");
		PayloadTypeRegistry.playC2S().register(MagicalStaffStabPayload.TYPE, MagicalStaffStabPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MagicalStaffBeamPayload.TYPE, MagicalStaffBeamPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(FakeGirlDashPayload.TYPE, FakeGirlDashPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SpikeBayonetStabPayload.TYPE, SpikeBayonetStabPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SpikeBayonetDashPayload.TYPE, SpikeBayonetDashPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ManaBlastPayload.TYPE, ManaBlastPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TraumaSyncPayload.TYPE, TraumaSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(StaminaSyncPayload.TYPE, StaminaSyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ManaBeamPayload.TYPE, ManaBeamPayload.CODEC);
		ModSounds.init();
		ModEffects.init();
		ModItems.init();
		ModRoles.init();
		// 登记进 SRE 的组件名单，开局/结束由 RoleMethodDispatcher 统一 init/clear（原先没登记，导致对局结束魔力值不重置）
		TMMRoles.addRoleComponents(LegionComponents.FAKE_GIRL_KEY);
		TMMRoles.addRoleComponents(LegionComponents.MANA_KEY);
		FakeGirlHandler.init();
		SpikeBayonetHandler.init();
		TraumaHandler.init();
		ManaBlastHandler.init();
		LegionRoleHandler.init();
		RampageHandler.init();
		DownedHandler.init();
		LOGGER.info("Legion loaded successfully!");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
