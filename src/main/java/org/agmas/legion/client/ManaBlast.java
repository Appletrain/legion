package org.agmas.legion.client;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.legion.cca.FakeGirlManaComponent;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.net.ManaBlastPayload;

public final class ManaBlast {
    private static final double RANGE = 20.0;
    private static final ResourceLocation GIRL_ID =
            ResourceLocation.fromNamespaceAndPath("legion", "fake_girl");

    public static boolean fire(LocalPlayer player) {
        if (player.getMainHandItem().getItem() != ModItems.MAGICAL_STAFF) return false;

        SREGameWorldComponent world = SREGameWorldComponent.KEY.get(player.level());
        if (world == null || !world.isRunning()) return false;
        SRERole role = world.getRole(player);
        if (role == null || !GIRL_ID.equals(role.identifier())) return false;

        FakeGirlManaComponent mana = LegionComponents.getMana(player);
        if (mana == null || !mana.hasMana(FakeGirlManaComponent.BLAST_COST)) return false;
        // 开火冷却中不发射（只认 MANA_COOLDOWN，不受右键挥杖的冷却影响）
        if (player.hasEffect(ModEffects.MANA_COOLDOWN)) return false;

        EntityHitResult hit = findTarget(player);
        Entity target = hit == null ? null : hit.getEntity();
        ClientPlayNetworking.send(new ManaBlastPayload(target == null ? -1 : target.getId()));
        if (target != null) CrosshairaddonsCompat.onAttack(target);

        return true;
    }

    private static EntityHitResult findTarget(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(RANGE));
        AABB box = player.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0);
        return ProjectileUtil.getEntityHitResult(player, eye, end, box,
                e -> e != player && e.isPickable() && !e.isSpectator(), RANGE * RANGE);
    }
}
