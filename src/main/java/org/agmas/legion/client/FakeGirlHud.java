package org.agmas.legion.client;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.agmas.legion.Legion;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
* 魔法少女右下角 HUD：技能冷却
*/
public final class FakeGirlHud {
	private FakeGirlHud() {
	}

	public static void init() {
		RoleHudRenderCallback.EVENT.register(Legion.id("fake_girl"),
				(context, tracker) -> render(context, tracker));
	}

	private static void render(FakeGuiGraphics context, DeltaTracker tracker) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null) return;

		SREGameWorldComponent world = SREGameWorldComponent.KEY.get(player.level());
		if (world == null || !world.isRunning()) return;
		SRERole role = world.getRole(player);
		if (role == null || !role.identifier().equals(Legion.id("fake_girl"))) return;

		int width = client.getWindow().getGuiScaledWidth();
		int height = client.getWindow().getGuiScaledHeight();
		int x = width - 180;
		int y = height - 100;

		SREAbilityPlayerComponent ab = SREAbilityPlayerComponent.KEY.get(player);
		SREAbilityPlayerComponent.SkillState state =
				ab == null ? null : ab.getSkillState(Legion.id("fake_dash"));
		int cd = state == null ? 0 : Math.max(0, state.cooldown);

		context.fill(x - 3, y - 2, x + 110, y + 12, 0x66000000);
		Component cdText = cd > 0
				? Component.literal("冲刺技能 " + ((cd + 19) / 20) + "s").withStyle(ChatFormatting.GRAY)
				: Component.literal("冲刺技能 就绪").withStyle(ChatFormatting.GREEN);
		context.drawString(client.font, cdText, x, y, 0xFFFFFF);
	}
}
