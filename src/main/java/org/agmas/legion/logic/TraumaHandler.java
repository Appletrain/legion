package org.agmas.legion.logic;

import io.wifi.starrailexpress.contract.economy.EconomyEvents.LedgerCategory;

import io.wifi.starrailexpress.util.PlayerStaminaGetter;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.net.TraumaSyncPayload;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import org.agmas.legion.net.StaminaSyncPayload;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.UUID;

/**
 * 创伤的施加端 + 名单同步端
 *
 * 走 AttackEntityCallback（玩家左键攻击实体时触发）而不是 onServerAttack，
 * 因为后者的签名要求目标是 ServerPlayer，打傀儡与非玩家都进不来。
 * 这里只对玩家生效（创伤要扣体力，只有玩家有体力）。
 *
 * 「不可再施加」由效果本身保证：已经带着 TRAUMA 的目标直接跳过。
 * 「1.5 秒冷却」用一张服务端表节流，同时给施暴者挂一个不可见标记效果供 HUD 读。
 *
 * 同步：创伤是效果，MC 靠目标玩家自己的连接推给观察者——假玩家（embedded）
 * 没有真实连接，效果挂得上但客户端读不到。所以每 20 tick 检查变化，有变化才推送完整名单，
 * 客户端只信这张表。客户端是整体替换，任何一次推送都必须是完整名单，
 * 只推增量会把之前的目标冲掉。
 */
public class TraumaHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("Legion-Trauma");

    /** 完全黑暗时长，1.5 秒 */
    private static final int DARKNESS_TICKS = 30;
    /** 同一个施加者对同一目标的施加冷却，1.5 秒 */
    private static final int APPLY_COOLDOWN_TICKS = 30;
    /** 首次受创后保留的当前体力比例：扣 75% */
    private static final float CURRENT_STAMINA_KEEP = 0.25f;
    /** 名单推送周期，1 秒 */
    private static final int SYNC_INTERVAL_TICKS = 20;
    /** 每名玩家首次受创，施创者得 25 金币 */
    private static final int FIRST_TRAUMA_REWARD = 25;

    private static final Map<UUID, Long> LAST_APPLY = new HashMap<>();
    /**
     * 受害者被创伤的累计次数，键是被打的那个人
     *
     * 口径来自主人：「被创伤（黑屏）三次的玩家会倒地」。算的是受害者身上挨了几次，
     * 不是「谁捅了谁几次」——两名军团各打一下也累加到同一个人头上。
     */
    private static final Map<UUID, Integer> TRAUMA_HITS = new HashMap<>();
    private static final Map<UUID, Long> LAST_TRAUMA = new HashMap<>();
    /** 计数窗口：超过这么久没有新的创伤则从头算 */
    private static final int TRAUMA_COUNT_WINDOW_TICKS = 20 * 6;
    /** 累计几次创伤触发倒地 */
    private static final int TRAUMA_HITS_TO_DOWN = 3;
    private static int syncTicker = 0;
    private static List<UUID> lastBroadcast;

    public static void init() {
        AttackEntityCallback.EVENT.register(TraumaHandler::onAttack);
        ServerTickEvents.END_SERVER_TICK.register(TraumaHandler::syncTraumaList);
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> pushTraumaList(server, handler.player));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAll());
        // 三张表都是静态的，跨局必须清，否则上一局的次数会带到下一局
        OnGameStarted.EVENT.register(level -> clearAll());
        OnGameEnd.EVENT.register((level, game) -> clearAll());
    }

    /** 清空所有按玩家记录的临时状态 */
    public static void clearAll() {
        lastBroadcast = null;
        LAST_APPLY.clear();
        TRAUMA_HITS.clear();
        LAST_TRAUMA.clear();
        syncTicker = 0;
    }

    /** 收集全服带创伤的玩家，整体推给每个真玩家 */
    private static void pushTraumaList(MinecraftServer server, ServerPlayer only) {
        List<UUID> victims = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.hasEffect(ModEffects.TRAUMA)) {
                victims.add(p.getUUID());
            }
        }
        if (only == null && victims.equals(lastBroadcast)) return;
        TraumaSyncPayload payload = new TraumaSyncPayload(victims);
        if (only != null) {
            // A targeted update may be reverted before the next poll. Force reconciliation.
            if (!victims.equals(lastBroadcast)) lastBroadcast = null;
            try {
                ServerPlayNetworking.send(only, payload);
            } catch (Exception ignored) {
                // 假玩家没有真实连接，发不出去是正常的
            }
            return;
        }
        lastBroadcast = List.copyOf(victims);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                ServerPlayNetworking.send(p, payload);
            } catch (Exception ignored) {
                lastBroadcast = null;
            }
        }
    }

    private static void syncTraumaList(MinecraftServer server) {
        if (++syncTicker < SYNC_INTERVAL_TICKS) {
            return;
        }
        syncTicker = 0;
        pushTraumaList(server, null);
    }

    private static InteractionResult onAttack(Player attacker, Level level, InteractionHand hand, Entity entity,
            EntityHitResult hitResult) {
        if (level.isClientSide()) return InteractionResult.PASS;
        if (!(entity instanceof ServerPlayer victim)) return InteractionResult.PASS;
        if (!(attacker instanceof ServerPlayer serverAttacker)) return InteractionResult.PASS;

        // 只有狂暴期间才施加
        if (!serverAttacker.hasEffect(ModEffects.RAMPAGE)) return InteractionResult.PASS;

        ItemStack main = serverAttacker.getItemInHand(hand);
        if (main.getItem() != ModItems.SPIKE_BAYONET) return InteractionResult.PASS;

        // 命中即刷新 3 秒加速。放在创伤冷却之前：1.5 秒的施加冷却不该卡住 3 秒的加速窗口，
        // 否则 3 秒内再打一下延不了时长
        RampageHandler.onKnifeHit(serverAttacker);

        // 创伤无法对杀手阵营玩家施加
        if (SREGameWorldComponent.isKillerTeamStatic(victim)) return InteractionResult.PASS;

        long now = level.getGameTime();
        Long last = LAST_APPLY.get(serverAttacker.getUUID());
        if (last != null && now - last < APPLY_COOLDOWN_TICKS) return InteractionResult.PASS;
        LAST_APPLY.put(serverAttacker.getUUID(), now);

        // 首次与后续分开：致残是永久的只给一次，黑屏每次都刷新时长
        boolean first = !victim.hasEffect(ModEffects.TRAUMA);
        if (first) {
            // 首次受创：扣当前体力 75%
            if (victim instanceof PlayerStaminaGetter getter) {
                float remaining = getter.starrailexpress$getStamina() * CURRENT_STAMINA_KEEP;
                getter.starrailexpress$setStamina(remaining);
                // SRE 的体力两端各自模拟，改完必须推给客户端，否则体力条不动
                try {
                    ServerPlayNetworking.send(victim, new StaminaSyncPayload(remaining));
                } catch (Exception ignored) {
                    // 假玩家没有真实连接，发不出去是正常的
                }
            }
            // 永久创伤标记：上限与恢复的下降由 ModEffectsStaminaMixin 读它实现
            victim.addEffect(new MobEffectInstance(ModEffects.TRAUMA, MobEffectInstance.INFINITE_DURATION, 0, false, true, true));
            // 每名玩家各自的首次，只给施创者一次
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(serverAttacker);
            if (shop != null) shop.award(FIRST_TRAUMA_REWARD, LedgerCategory.MODIFIER_EFFECT);
        }
        // 黑屏每次刷新：addEffect 对同级会覆盖并重置时长
        victim.addEffect(new MobEffectInstance(ModEffects.TOTAL_DARKNESS, DARKNESS_TICKS, 0, false, false, false));
        // 冷却标记：不给粒子不给图标，客户端 HUD 读它
        serverAttacker.addEffect(new MobEffectInstance(ModEffects.TRAUMA_COOLDOWN, APPLY_COOLDOWN_TICKS, 0, false, false, false));

        // 累计创伤次数：挨到第三次就倒地。次数挂在受害者身上，谁打的都算
        UUID vid = victim.getUUID();
        Long lastTrauma = LAST_TRAUMA.get(vid);
        int hitCount = (lastTrauma != null && now - lastTrauma <= TRAUMA_COUNT_WINDOW_TICKS)
                ? TRAUMA_HITS.getOrDefault(vid, 0) : 0;
        hitCount++;
        LAST_TRAUMA.put(vid, now);
        if (hitCount >= TRAUMA_HITS_TO_DOWN) {
            TRAUMA_HITS.remove(vid);
            LAST_TRAUMA.remove(vid);
            DownedHandler.apply(victim);
            LOGGER.info("trauma downed {}", victim.getName().getString());
        } else {
            TRAUMA_HITS.put(vid, hitCount);
        }

        // 立刻推一次，不等下一个周期
        pushTraumaList(serverAttacker.server, serverAttacker);

        return InteractionResult.PASS;
    }
}
