package org.agmas.legion;

import com.habitrain.core.api.client.input.ClientInputLockApi;
import io.wifi.starrailexpress.contract.client.PsychoAmbience;
import io.wifi.starrailexpress.cca.SREPlayerPsychoComponent;
import io.wifi.starrailexpress.api.role.RoleClient;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.agmas.legion.game.roles.killer.LegionRole;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.init.ModSounds;
import org.agmas.legion.client.ManaBlast;
import io.wifi.starrailexpress.api.registry.RoleClientBootstrap;
import org.agmas.legion.client.FakeGirlHud;
import org.agmas.legion.client.LegionHud;
import org.agmas.legion.client.StaffBeamClient;
import org.agmas.legion.client.FakeGirlDashClient;
import org.agmas.legion.client.LegionInstinctHandler;
import org.agmas.legion.client.TraumaClient;
import org.agmas.legion.client.StaminaClient;
import org.agmas.legion.client.ManaBeamClient;

public class LegionClient implements RoleClientBootstrap.Initializer {
	@Override
	public void onInitializeClient() {
		ClientInputLockApi.START_ATTACK.register(ManaBlast::fire);
		PsychoAmbience.register(ModSounds.PSYCHO_MUSIC, player -> hasLegionPsycho());
		HudRenderCallback.EVENT.register((graphics, delta) -> {
			var player = Minecraft.getInstance().player;
			if (player == null) return;
			var darkness = player.getEffect(ModEffects.TOTAL_DARKNESS);
			if (darkness == null) return;
			int alpha = (int) (Math.min(darkness.getDuration() / 20f, 1f) * 255f) << 24;
			graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha);
		});
		StaffBeamClient.init();
		FakeGirlDashClient.init();
		FakeGirlHud.init();
		LegionHud.init();
		TraumaClient.init();
		StaminaClient.init();
		ManaBeamClient.init();
		LegionInstinctHandler.init();
	}

	private static boolean hasLegionPsycho() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || RoleClient.game() == null) return false;
		for (AbstractClientPlayer p : client.level.players()) {
			if (SREPlayerPsychoComponent.KEY.get(p).getPsychoTicks() <= 0) continue;
			var role = RoleClient.game().getRole(p);
			if (role != null && LegionRole.LEGION_ID.equals(role.identifier())) return true;
		}
		return false;
	}
}
