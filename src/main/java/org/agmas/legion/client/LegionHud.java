package org.agmas.legion.client;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.agmas.legion.cca.FakeGirlManaComponent;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.game.roles.killer.LegionRole;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.game.roles.vigilante.FakeGirlRole;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 军团右下角 HUD。
 *
 * 军团本人：只画创伤施加冷却。
 * 狂暴技能冷却由 SRE 自带的技能 HUD（UnifiedSkillHud，走全局渲染事件）负责显示，这里不重复画。
 * 创伤真正的冷却表在服务端内存里，客户端读不到，
 * 所以服务端施加成功后会给自己挂一个不可见的 TRAUMA_COOLDOWN 效果，这里读它。
 *
 * 魔法少女：画魔力条（上限 1000，每发 100，每秒回 1）。
 * 左键开火的冷却走原版物品冷却，由热键栏遮罩显示，这里不重复画。
 */
public final class LegionHud {
    private LegionHud() {
    }

    private static final int MANA_BAR_WIDTH = 120;
    private static final int MANA_BAR_HEIGHT = 4;

    public static void init() {
        RoleHudRenderCallback.EVENT.register(LegionRole.LEGION_ID,
                (context, tracker) -> renderLegion(context, tracker));
        RoleHudRenderCallback.EVENT.register(FakeGirlRole.FAKE_GIRL_ID,
                (context, tracker) -> renderMana(context, tracker));
    }

    private static void renderLegion(FakeGuiGraphics context, DeltaTracker tracker) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        SREGameWorldComponent world = SREGameWorldComponent.KEY.get(player.level());
        if (world == null || !world.isRunning()) return;
        SRERole role = world.getRole(player);
        if (role == null || !role.identifier().equals(LegionRole.LEGION_ID)) return;

        int width = client.getWindow().getGuiScaledWidth();
        int height = client.getWindow().getGuiScaledHeight();
        int x = width - 180;
        int y = height - 100;

        context.fill(x - 3, y - 2, x + 116, y + 14, 0x66000000);
        boolean traumaReady = !player.hasEffect(ModEffects.TRAUMA_COOLDOWN);
        Component line = traumaReady
                ? Component.literal("创伤 就绪").withStyle(ChatFormatting.GREEN)
                : Component.literal("创伤 冷却中").withStyle(ChatFormatting.GRAY);
        context.drawString(client.font, line, x, y, 0xFFFFFF);
    }

    /** 魔力条：底槽 + 填充 + 数值，位置照巫师那条（底部居中） */
    private static void renderMana(FakeGuiGraphics context, DeltaTracker tracker) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) return;

        SREGameWorldComponent world = SREGameWorldComponent.KEY.get(player.level());
        if (world == null || !world.isRunning()) return;
        SRERole role = world.getRole(player);
        if (role == null || !role.identifier().equals(FakeGirlRole.FAKE_GIRL_ID)) return;

        FakeGirlManaComponent mana = LegionComponents.getMana(player);
        float cur = mana == null ? 0f : mana.mana();
        float ratio = Math.max(0f, Math.min(cur / FakeGirlManaComponent.MAX_MANA, 1f));

        int guiWidth = client.getWindow().getGuiScaledWidth();
        int guiHeight = client.getWindow().getGuiScaledHeight();
        int x = guiWidth / 2 - 60;
        int y = guiHeight - 47;

        int fillW = Math.round(MANA_BAR_WIDTH * ratio);
        context.fill(x - 1, y - 1, x + MANA_BAR_WIDTH + 1, y + MANA_BAR_HEIGHT + 1, 0xAA000000);
        context.fill(x, y, x + MANA_BAR_WIDTH, y + MANA_BAR_HEIGHT, 0x66000000);
        if (fillW > 0) {
            context.fill(x, y, x + fillW, y + MANA_BAR_HEIGHT, 0xFFE37CB4);
        }
        Component text = Component.literal("魔力 " + (int) cur + " / " + (int) FakeGirlManaComponent.MAX_MANA)
                .withStyle(Style.EMPTY.withColor(0xE37CB4));
        context.drawString(client.font, text, x, y - 12, 0xFFFFFF);

    }
}
