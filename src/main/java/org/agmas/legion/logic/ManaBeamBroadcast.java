package org.agmas.legion.logic;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.agmas.legion.net.ManaBeamPayload;

/**
 * 把一次开火的光束发给附近所有客户端
 * 只带开枪者 ID 与终点，起点由客户端算
 */
public final class ManaBeamBroadcast {

    private static final double RADIUS = 30.0;

    private ManaBeamBroadcast() {
    }

    public static void send(ServerPlayer shooter, Vec3 to) {
        ServerLevel level = shooter.serverLevel();
        ManaBeamPayload payload = new ManaBeamPayload(
                shooter.getId(), to.x, to.y, to.z);
        for (ServerPlayer viewer : PlayerLookup.around(level, shooter.position(), RADIUS)) {
            ServerPlayNetworking.send(viewer, payload);
        }
    }
}
