package org.agmas.legion;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.combat.PlayerEliminationEvents;
import io.wifi.starrailexpress.contract.match.PlayerRuleEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.game.roles.vigilante.FakeGirlRole;
import org.agmas.legion.init.ModEffects;

final class LegionRules {
    private static final ResourceLocation FAIL_EXAM = ResourceLocation.parse("noellesroles:fail_exam");
    private static final float EXAM_COST_MANA = 150f;

    static void registerEffects() {
        PlayerRuleEvents.MODIFY_STAMINA.register((entity, kind, value) -> {
            if (entity == null || !entity.hasEffect(ModEffects.TRAUMA)) return value;
            return value * (kind == PlayerRuleEvents.Stamina.CAPACITY ? 0.75f : 0.5f);
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                player.hasEffect(ModEffects.DOWNED) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    static void registerManaProtection() {
        PlayerEliminationEvents.BEFORE_STANDARD_REQUEST.register(attempt -> {
            if (!FAIL_EXAM.equals(attempt.reason()) || !(attempt.victim() instanceof ServerPlayer player)) return attempt;
            var world = SREGameWorldComponent.getInstance(player);
            var role = world == null ? null : world.getRole(player);
            if (role == null || !FakeGirlRole.FAKE_GIRL_ID.equals(role.identifier())) return attempt;
            var mana = LegionComponents.getMana(player);
            if (mana == null || !mana.hasMana(EXAM_COST_MANA)) return attempt;
            mana.spendMana(EXAM_COST_MANA);
            player.displayClientMessage(Component.translatable("message.legion.fake_girl.mana_death"), true);
            return null;
        });
    }
}
