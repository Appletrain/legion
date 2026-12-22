package org.agmas.legion.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.agmas.legion.net.ManaBeamPayload;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 魔法少女左键开火的光束表现
 *
 * 直接用原版信标光束的渲染方法，省掉自定义渲染类型与顶点计算。
 * 原版那个方法内部会自己把 pose 平移半格到方块中心，所以调用前要先反向补回来（顺序在旋转之前）。
 * 高度 = 段数 × 长度系数 × 0.5 ÷ 内半径，长度系数取内半径的两倍，算出来正好等于两点距离。
 */
public final class ManaBeamClient {

    private static final int LIFE_TICKS = 8;
    private static final int BEAM_COLOR = 0xFFFF82C7;
    private static final float BEAM_RADIUS = 0.04f;
    private static final float OUTER_RADIUS = BEAM_RADIUS * 1.25f;
    // 原版高度公式 = 段数 × 第5参 × 0.5 / 内半径，第5参取内半径的两倍，高度正好等于两点距离
    private static final float LENGTH_SCALE = BEAM_RADIUS * 2.0f;

    private static final List<Beam> BEAMS = new CopyOnWriteArrayList<>();

    private ManaBeamClient() {
    }

    private record Beam(Vec3 from, Vec3 to, int expireAt) {
    }

    public static void init() {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> BEAMS.clear());
        ClientPlayNetworking.registerGlobalReceiver(ManaBeamPayload.TYPE, (payload, ctx) -> {
            Minecraft client = ctx.client();
            if (client.level == null) return;
            Entity shooter = client.level.getEntity(payload.shooterId());
            if (shooter == null) return;
            Vec3 to = new Vec3(payload.toX(), payload.toY(), payload.toZ());
            BEAMS.add(new Beam(muzzle(shooter.getEyePosition(), to), to,
                    (int) client.level.getGameTime() + LIFE_TICKS));
        });

        WorldRenderEvents.AFTER_ENTITIES.register(ManaBeamClient::render);
    }

    /** 枪口位置：从眼睛沿视线推出去一点，再往右偏、往下沉 */
    private static Vec3 muzzle(Vec3 eye, Vec3 to) {
        Vec3 d = to.subtract(eye);
        double len = d.length();
        if (len < 0.01) return eye;
        Vec3 dir = d.scale(1.0 / len);
        Vec3 right = dir.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0e-6) return eye;
        right = right.normalize();
        return eye.add(dir.scale(0.6)).add(right.scale(0.12)).add(0.0, -0.18, 0.0);
    }

    private static void render(WorldRenderContext ctx) {
        if (BEAMS.isEmpty()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            BEAMS.clear();
            return;
        }
        long gameTime = client.level.getGameTime();
        BEAMS.removeIf(b -> b.expireAt() <= gameTime);
        if (BEAMS.isEmpty()) return;

        var buffers = ctx.consumers();
        var pose = ctx.matrixStack();
        if (buffers == null || pose == null) return;
        if (ctx.camera() == null) return;
        Vec3 cam = ctx.camera().getPosition();

        Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f);
        for (Beam b : BEAMS) {
            Vec3 d = b.to().subtract(b.from());
            double len = d.length();
            if (len < 0.01) continue;
            Vec3 dir = d.scale(1.0 / len);
            pose.pushPose();
            pose.translate(b.from().x - cam.x, b.from().y - cam.y, b.from().z - cam.z);
            pose.mulPose(new Quaternionf().rotationTo(up,
                    new Vector3f((float) dir.x, (float) dir.y, (float) dir.z)));
            // 抵消原版方法内部那半格平移。必须在旋转之后，否则半格会被一起转走，起点偏出枪口
            pose.translate(-0.5, 0.0, -0.5);
            BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION,
                    OUTER_RADIUS, LENGTH_SCALE, gameTime, 0, (int) Math.ceil(len), BEAM_COLOR,
                    BEAM_RADIUS, OUTER_RADIUS);
            pose.popPose();
        }
    }
}
