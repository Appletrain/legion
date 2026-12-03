package org.agmas.legion.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import org.agmas.legion.Legion;
import org.agmas.legion.net.FakeGirlDashPayload;

/**
 * 读 WASD 按键，按当前朝向换算成世界水平方向，变化时上报给服务端
 * 服务端拿不到按键状态，这是唯一的通路；零向量表示没按方向键
 */
public class FakeGirlDashClient {
	private static final int FORCE_RESEND_TICKS = 20;
	private static int tick = 0;
	private static float lastX = 0f;
	private static float lastZ = 0f;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(FakeGirlDashClient::onTick);
	}

	private static void onTick(Minecraft mc) {
		if (mc == null || mc.player == null || mc.level == null) return;
		tick++;
		LocalPlayer p = mc.player;

		// 只有本人是魔法少女时才上报方向
		SREGameWorldComponent world = SREGameWorldComponent.KEY.get(p.level());
		if (world == null || !world.isRunning()) return;
		SRERole role = world.getRole(p);
		if (role == null || !role.identifier().equals(Legion.id("fake_girl"))) return;

		float forward = 0f;
		float strafe = 0f;
		if (mc.options.keyUp.isDown()) forward += 1f;
		if (mc.options.keyDown.isDown()) forward -= 1f;
		if (mc.options.keyRight.isDown()) strafe += 1f;
		if (mc.options.keyLeft.isDown()) strafe -= 1f;
		float yaw = p.getYRot() * 0.017453292f;
		float sin = (float) Math.sin(yaw);
		float cos = (float) Math.cos(yaw);
		// 前方水平 (-sin, cos)，右方水平 (-cos, -sin)
		float x = forward * (-sin) + strafe * (-cos);
		float z = forward * cos + strafe * (-sin);
		float len = (float) Math.sqrt(x * x + z * z);
		if (len > 1e-4f) { x /= len; z /= len; } else { x = 0f; z = 0f; }
		boolean moved = len > 1e-4f;
		boolean changed = (x != lastX || z != lastZ);
		// 方向变化时发一次（含松手清零）；按住不放每 20 tick 保活；零向量不保活
		if (!changed && !(moved && tick % FORCE_RESEND_TICKS == 0)) return;
		lastX = x;
		lastZ = z;
		ClientPlayNetworking.send(new FakeGirlDashPayload(x, z));
	}
}
