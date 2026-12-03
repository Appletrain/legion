package org.agmas.legion;

import net.fabricmc.api.ClientModInitializer;
import org.agmas.legion.client.FakeGirlHud;
import org.agmas.legion.client.LegionHud;
import org.agmas.legion.client.StaffBeamClient;
import org.agmas.legion.client.FakeGirlDashClient;
import org.agmas.legion.client.LegionInstinctHandler;
import org.agmas.legion.client.TraumaClient;
import org.agmas.legion.client.StaminaClient;
import org.agmas.legion.client.ManaBeamClient;

public class LegionClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		StaffBeamClient.init();
		FakeGirlDashClient.init();
		FakeGirlHud.init();
		LegionHud.init();
		TraumaClient.init();
		StaminaClient.init();
		ManaBeamClient.init();
		LegionInstinctHandler.init();
	}
}
