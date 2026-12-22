package org.agmas.legion.logic;

import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.agmas.legion.Legion;
import org.agmas.legion.init.ModEffects;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 狂暴冲刺的开关端
 *
 * 技能在 LegionRole 里注册成 toggleable，这里只管开关两态。
 * 开启：挂 RAMPAGE 效果加移动速度加成；关闭：摘效果、摘加成。
 *
 * 安全时间必须自己挡：框架对 toggleable 技能在 skillReady 为假时仍然放行到 handler
 * （RoleSkill.useUnified 里那一段，注释写明是留给「冷却中关闭」用的），
 * 所以安全时间里按 G 会走进「开」这一支，把狂暴开出来还不扣冷却。
 * 关闭永远放行，只有开启才查安全时间。冷却是同一回事，开启那一支也要自己查。
 *
 * 冷却起算时机：框架在 handler 返回 true 后立刻写冷却（markSkillUsed），
 * 那是按下那一刻。需求是效果结束后才起算，所以：
 *   进狂暴的那一 tick 把冷却抹成 0，效果消失的那一 tick 才写上 90 秒。
 * 靠 serverTick 盯状态进出，不靠 handler 的返回值——handler 里改会被框架随后覆盖。
 *
 * 速度改法（10-17 退回效果方案，属性方案走不通）：
 * SRE 的 PlayerEntityMixin 用 @ModifyReturnValue 接管了 LivingEntity.getSpeed()，
 * 生存/冒险模式下直接返回硬编码的 0.1f（非冲刺 0.07f）乘一串系数，属性表根本不参与
 * 计算；只有创造/旁观走原值。所以 AttributeModifier 那条路在生存里注定无效
 * ——10-04 曾把这里改成属性修饰符，恰好是死路。
 *
 * 那段代码本身认原版 MOVEMENT_SPEED 效果：
 *   factor *= 1 + (amplifier + 1) * 0.25
 * amplifier = 3（4 级）时系数正好 2.0。这就是本类现在用的办法。
 */
public class RampageHandler {

    /** 与 LegionRole 里注册的那个技能同一个 id */
    private static final ResourceLocation SKILL_ID = Legion.id("rampage");
    /** 技能冷却，60 秒 */
    private static final int COOLDOWN_TICKS = 20 * 60;
    /** 狂暴时长：30 秒。到点由效果自己摘除，不需要额外清理 */
    private static final int DURATION_TICKS = 20 * 30;
    /**
     * 加速时长：3 秒，与狂暴解耦。
     * 开场给一次，之后每次用棱刺刀命中再给一次（刷新），不打人就断。
     */
    private static final int SPEED_TICKS = 20 * 3;

    /**
     * 加速效果的等级（amplifier）。
     * SRE 的系数公式是 1 + (amplifier + 1) * 0.25，填 3 正好得 2.0 倍。
     * 不能改小：SRE 只认这个效果的等级，不看属性。
     */
    private static final int SPEED_AMPLIFIER = 3;

    /** 上一 tick 处于狂暴中的玩家，用来抓状态的两条边 */
    private static final Set<UUID> ACTIVE = new HashSet<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(RampageHandler::tick);
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> ACTIVE.clear());
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            boolean now = player.hasEffect(ModEffects.RAMPAGE);
            boolean was = ACTIVE.contains(id);
            if (now == was) {
                // 状态没变就不管。加速是独立 3 秒窗口，这里补时会把 3 秒无限续上
                continue;
            }

            SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
            if (ability == null) continue;
            if (now) {
                ACTIVE.add(id);
                applySpeed(player);
                // 刚开：把框架写在按下那一刻的冷却抹掉，改由效果结束起算
                ability.setSkillCooldown(SKILL_ID, 0);
            } else {
                ACTIVE.remove(id);
                clearSpeed(player);
                ability.setSkillCooldown(SKILL_ID, COOLDOWN_TICKS);
            }
        }
    }

    /** 已经挂着同级或更强的加速就不覆盖，避免每 tick 重置时长 */
    private static void applySpeed(ServerPlayer player) {
        MobEffectInstance cur = player.getEffect(MobEffects.MOVEMENT_SPEED);
        if (cur != null && cur.getAmplifier() >= SPEED_AMPLIFIER) return;
        player.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SPEED, SPEED_TICKS, SPEED_AMPLIFIER, false, false, true));
    }

    /**
     * 只摘我们挂的那一档。若此刻身上是别的等级（别人给的更强加速），不动它。
     * 已知边界：若玩家本来带着较低等级的加速，被我们覆盖后关闭时会一并摘掉，
     * 那是 addEffect 的天然行为，不做原值还原。
     */
    private static void clearSpeed(ServerPlayer player) {
        MobEffectInstance cur = player.getEffect(MobEffects.MOVEMENT_SPEED);
        if (cur == null || cur.getAmplifier() != SPEED_AMPLIFIER) return;
        player.removeEffect(MobEffects.MOVEMENT_SPEED);
    }

    public static boolean toggle(ServerPlayer player) {
        if (player.hasEffect(ModEffects.RAMPAGE)) {
            player.removeEffect(ModEffects.RAMPAGE);
            clearSpeed(player);
            return true;
        }
        // 安全时间内不许开启。技能本身的禁用在框架里走 SAFE_TIME 效果判定，
        // 但 toggleable 那一条分支绕过了它
        if (player.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)) {
            return false;
        }
        // 冷却中不许开启，同一个原因：toggleable 分支会绕开框架的 skillReady 检查。
        // 关闭那一支不能挡，否则冷却期间关不掉
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (ability != null && !ability.canUseSkill(SKILL_ID)) {
            return false;
        }
        player.addEffect(new MobEffectInstance(ModEffects.RAMPAGE, DURATION_TICKS, 0, false, false, true));
        // 强制重建，避免上一轮残留的旧等级
        clearSpeed(player);
        applySpeed(player);
        return true;
    }

    /** 棱刺刀命中时调用：刷新 3 秒加速。不在狂暴里什么都不做 */
    public static void onKnifeHit(ServerPlayer player) {
        if (!player.hasEffect(ModEffects.RAMPAGE)) return;
        player.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SPEED, SPEED_TICKS, SPEED_AMPLIFIER, false, false, true));
    }

    public static boolean isActive(ServerPlayer player) {
        return player.hasEffect(ModEffects.RAMPAGE);
    }
}
