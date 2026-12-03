package org.agmas.legion.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.agmas.legion.net.MagicalStaffBeamPayload;
import org.joml.Vector3f;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
* 魔法杖粒子束的纯客户端表现
* 收到光束后按固定节奏沿线铺粉紫粒子，存活 LIFE_TICKS 后消散
*/
public final class StaffBeamClient {
	private static final int LIFE_TICKS = 6;
	private static final double STEP = 0.35;
	private static final Vector3f BEAM_COLOR = new Vector3f(1.0f, 0.51f, 0.78f);

	private static final List<Beam> BEAMS = new CopyOnWriteArrayList<>();
	private static int ticks;

	private StaffBeamClient() {
	}

	private record Beam(Vec3 start, Vec3 end, int expireAt) {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(MagicalStaffBeamPayload.TYPE, (payload, ctx) ->
				BEAMS.add(new Beam(
						new Vec3(payload.sx(), payload.sy(), payload.sz()),
						new Vec3(payload.ex(), payload.ey(), payload.ez()),
						ticks + LIFE_TICKS)));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			ticks++;
			if (BEAMS.isEmpty()) return;
			ClientLevel level = client.level;
			if (level == null) {
				BEAMS.clear();
				return;
			}
			BEAMS.removeIf(b -> b.expireAt() <= ticks);
			for (Beam b : BEAMS) spawnBeam(level, b);
		});
	}

	private static void spawnBeam(ClientLevel level, Beam b) {
		Vec3 delta = b.end().subtract(b.start());
		double len = delta.length();
		if (len < 0.05) return;
		Vec3 dir = delta.scale(1.0 / len);
		int steps = Math.max(2, (int) Math.round(len / STEP));
		float life = Math.max(0f, (b.expireAt() - ticks) / (float) LIFE_TICKS);
		float size = 0.45f + 0.55f * life;
		RandomSource rand = level.random;
		double jitter = 0.03;
		for (int i = 0; i <= steps; i++) {
			Vec3 p = b.start().add(dir.scale(len * i / steps));
			level.addParticle(new DustParticleOptions(BEAM_COLOR, size),
					p.x + (rand.nextDouble() - 0.5) * jitter,
					p.y + (rand.nextDouble() - 0.5) * jitter,
					p.z + (rand.nextDouble() - 0.5) * jitter,
					0.0, 0.0, 0.0);
		}
	}
}
