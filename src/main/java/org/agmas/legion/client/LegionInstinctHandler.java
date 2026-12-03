package org.agmas.legion.client;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.event.client.CommonInstinctEvents;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.legion.Legion;

/**
 * 军团的本能透视：整个杀手阵营（含杀手中立）看创伤目标时涂成 #422323。
 *
 * 挂 BEFORE 并前置一个独立 phase：
 * SRE 自家的 registerNormalLogic 也挂在 BEFORE 默认 phase，它对幽灵 / 提灯人 /
 * 小丑 / 赌徒这四种「不可透视」目标直接返 disallow，一旦它先跑，链就被掐断，
 * 后面所有层（含 MIDDLE）都看不到这些人。用 addPhaseOrdering 把本监听器排到
 * 默认 phase 之前，先拿到判定权。
 *
 * 命中返 custom（覆盖一切）；不命中返 pass（放行原逻辑，隐身保护照常生效）。
 *
 * 判据读 TraumaClient 的名单而不是目标身上的效果——效果同步靠目标自己的连接，
 * 假玩家没有连接就永远读不到。名单由服务端每 20 tick 整体推。
 */
public class LegionInstinctHandler {

    private static final int TRAUMA_COLOR = 0x0D3900;
    private static final ResourceLocation TRAUMA_PHASE = Legion.id("trauma_instinct");

    public static void init() {
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.addPhaseOrdering(TRAUMA_PHASE, Event.DEFAULT_PHASE);
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(TRAUMA_PHASE, LegionInstinctHandler::onCheck);
    }

    private static TrueFalseAndCustomResult<Integer> onCheck(LocalPlayer self, Entity target,
            boolean isInstinctEnabled) {
        if (!isInstinctEnabled) return TrueFalseAndCustomResult.pass();
        if (!(target instanceof Player targetPlayer)) return TrueFalseAndCustomResult.pass();
        if (!TraumaClient.has(targetPlayer)) return TrueFalseAndCustomResult.pass();
        if (SREClient.gameComponent == null) return TrueFalseAndCustomResult.pass();
        SRERole selfRole = SREClient.gameComponent.getRole(self);
        if (!SREGameWorldComponent.isKillerTeamRoleStatic(selfRole)) return TrueFalseAndCustomResult.pass();
        return TrueFalseAndCustomResult.custom(TRAUMA_COLOR);
    }
}
