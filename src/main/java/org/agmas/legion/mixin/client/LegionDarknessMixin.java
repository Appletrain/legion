package org.agmas.legion.mixin.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffectInstance;
import org.agmas.legion.init.ModEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 完全黑暗的客户端视觉补丁
 *
 * 服务端施加的是军团专属的完全黑暗，原版视觉只有屏幕四周的暗边脉冲，
 * 强度不足以叫「完全黑暗」。这里在 GUI 渲染尾端补一层全屏黑，透明度按剩余
 * 时长线性渐亮，避免一次跳回白屏。
 *
 * 注入目标为 net.minecraft.client.gui.Gui#render(GuiGraphics, DeltaTracker)
 * （intermediary 名 class_329，签名方法体与 BlindnessEffectMixin 一致）。
 *
 * 判据只看本地玩家身上的军团专属黑暗。用专属效果而不是原版 DARKNESS——
 * 关灯等其他系统也挂原版 DARKNESS，判它会被误伤成整屏黑。
 */
@Mixin(Gui.class)
public class LegionDarknessMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void legion$darknessOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        MobEffectInstance inst = client.player.getEffect(ModEffects.TOTAL_DARKNESS);
        if (inst == null) return;
        float progress = Math.min(inst.getDuration() / 20f, 1f);
        int alpha = (int) (progress * 255f) << 24;
        guiGraphics.fill(0, 0, client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight(), alpha);
    }
}
