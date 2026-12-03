package org.agmas.legion.logic;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.roles.SpecialGameModeRoles;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowPlayerPunching;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import org.agmas.legion.Legion;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.net.SpikeBayonetDashPayload;
import org.agmas.legion.net.SpikeBayonetStabPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 棱刺刀的出手结算
 *
 * 与 SRE 原版接收器的差别只在死因：用军团自己的 id。挥刀音与原版一致，对着被打的人播
 * 距离校验同样卡 3.0 格（客户端射线也是 3 格，这里只是防改包）
 */
public class SpikeBayonetHandler {
	private static final Logger LOGGER = LoggerFactory.getLogger("Legion-Knife");

	/** 与原版接收器一致的容差 */
	private static final double MAX_REACH = 3.0;
	/** 结算用的死因资源位置，播报文案挂在 death_reason.legion.spike_bayonet 上 */
	private static final net.minecraft.resources.ResourceLocation DEATH_REASON = Legion.id("knife_stab");
	/** 冲刺距离 2 格（主人定） */
	private static final double DASH_DISTANCE = 3.0;
	/** 冲刺间隔，防连发 */
	private static final int DASH_COOLDOWN_TICKS = 20;
	/** 落地留出的余量，避免把身体塞进方块 */
	private static final double DASH_MARGIN = 0.35;
	/** uuid -> 上一次冲刺的 gameTime */
	private static final java.util.Map<java.util.UUID, Long> LAST_DASH = new java.util.concurrent.ConcurrentHashMap<>();

	public static void init() {
		// 左键对齐原版刀：SRE 客户端的攻击入口第一道门里，原版刀是靠 is(TMMItems.KNIFE)
		// 硬编码放行的，其余物品只能通过 LeftClickHurtable 接口或两个事件进来。这把刀若是
		// 实现 LeftClickHurtable，左键会被 SRE 接管成它自己那套（upd 到 onServerAttack），
		// 与「和原版刀一样」的要求相反；正确做法是只加放行、别实现接口，让两端都走原版流程
		AllowPlayerPunching.EVENT.register(
				player -> player.getMainHandItem().getItem() == ModItems.SPIKE_BAYONET);
		ServerPlayNetworking.registerGlobalReceiver(SpikeBayonetDashPayload.TYPE,
				(payload, context) -> context.player().server.execute(
						() -> handleDash(context.player(), payload.dirX(), payload.dirZ())));
		ServerPlayNetworking.registerGlobalReceiver(SpikeBayonetStabPayload.TYPE,
				(payload, context) -> context.player().server.execute(
						() -> handleStab(context.player(), payload.targetId())));
		LOGGER.info("SpikeBayonet receiver registered");
	}

	/**
	 * 右键冲刺：纯位移，不打人不带无敌
	 *
	 * 用方块射线裁路径，落点取命中距离减余量，撞墙不会穿过去。
	 * 位移一次到位而不是给初速：服务端 setDeltaMovement 会被客户端上行的移动包覆盖，
	 * 初速撑不过一 tick
	 */
	private static void handleDash(ServerPlayer player, double dirX, double dirZ) {
		if (player == null || player.isSpectator() || !player.isAlive()) return;
		if (player.getMainHandItem().getItem() != ModItems.SPIKE_BAYONET) return;
		if (!(player instanceof ServerPlayer sp)) return;
		if (DownedHandler.isDowned(sp)) return;

		double len = Math.sqrt(dirX * dirX + dirZ * dirZ);
		if (len < 1.0E-4) return;

		long now = player.level().getGameTime();
		Long last = LAST_DASH.get(player.getUUID());
		if (last != null && now - last < DASH_COOLDOWN_TICKS) return;

		double dx = dirX / len * DASH_DISTANCE;
		double dz = dirZ / len * DASH_DISTANCE;
		Vec3 from = player.position();
		Vec3 to = from.add(dx, 0.0, dz);
		HitResult blockHit = player.serverLevel().clip(new ClipContext(
				from.add(0.0, 0.1, 0.0), to.add(0.0, 0.1, 0.0),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (blockHit.getType() != HitResult.Type.MISS) {
			Vec3 d = blockHit.getLocation().subtract(from);
			double hl = Math.sqrt(d.x * d.x + d.z * d.z);
			double allow = Math.max(0.0, hl - DASH_MARGIN);
			if (hl > 1.0E-4) {
				to = from.add(d.x / hl * allow, 0.0, d.z / hl * allow);
			}
		}

		LAST_DASH.put(player.getUUID(), now);
		player.teleportTo(to.x, from.y, to.z);
		player.resetFallDistance();
		player.hurtMarked = true;
	}

	private static void handleStab(ServerPlayer player, int targetId) {
		if (player == null || player.isSpectator() || !player.isAlive()) return;
		// 倒地期间不能出手。原版 attack 已被拦，但军刀捅人走的是这条自定义包，不判就绕过去了
		if (DownedHandler.isDowned(player)) return;
		if (player.getMainHandItem().getItem() != ModItems.SPIKE_BAYONET) return;
		// 耐久模式下的这把刀：耗尽则不可用（不消失），需重新购买
		ItemStack knife = player.getMainHandItem();
		boolean durabilityKnife = LegionKnifeDurability.isDurabilityModeEnabled(player.level())
				&& LegionKnifeDurability.isMarked(knife);
		if (durabilityKnife && LegionKnifeDurability.isDepleted(knife)) {
			player.displayClientMessage(
					Component.translatable("message.sre.knife.depleted").withStyle(ChatFormatting.DARK_RED), true);
			return;
		}

		SREGameWorldComponent world = SREGameWorldComponent.getInstance(player);
		if (world == null || !world.isRunning()) return;
		SRERole role = world.getRole(player);
		if (role == null) return;

		Entity found = player.serverLevel().getEntity(targetId);
		if (!(found instanceof ServerPlayer victim)) return;
		if (victim == player) return;
		if (player.distanceTo(victim) > MAX_REACH) return;

		// 隔墙不能捅：上面只有一道距离门，中间隔着墙照样能杀。
		// 从眼睛打到受害者身位中心，方块命中距离比目标更近就整次拒绝。
		// 与 ProjektRed 袖剑同一范式。别拿 handleDash 那段来比——那是冲刺路径裁剪。
		Vec3 eye = player.getEyePosition();
		Vec3 aim = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0);
		HitResult wallHit = player.serverLevel().clip(new ClipContext(
				eye, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (wallHit.getType() != HitResult.Type.MISS
				&& eye.distanceToSqr(wallHit.getLocation()) < eye.distanceToSqr(aim)) {
			return;
		}

		// 角色侧的出手门禁，与原版刀同一条
		if (!role.onUseKnifeHit(player, victim)) return;

		// 倒地由 TraumaHandler 按「受害者累计被创伤三次」触发，这里只照常落刀

		GameUtils.killPlayer(victim, true, player, DEATH_REASON);
		victim.playSound(TMMSounds.ITEM_KNIFE_STAB, 1.0f, 1.0f);
		player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		// 成功捅人后消耗一点耐久，耗尽时提示重新购买
		if (durabilityKnife && LegionKnifeDurability.consumeOne(knife, player)) {
			player.displayClientMessage(
					Component.translatable("message.sre.knife.broken").withStyle(ChatFormatting.DARK_RED), true);
		}

		// 与原版刀同源：创造模式与两个特殊亡命角色不吃冷却，时长读服务器配置的刀冷却
		if (!player.isCreative()
				&& !world.isRole(player, TMMRoles.LOOSE_END)
				&& !world.isRole(player, SpecialGameModeRoles.SUPER_LOOSE_END)) {
			player.getCooldowns().addCooldown(ModItems.SPIKE_BAYONET,
					GameConstants.ITEM_COOLDOWNS.getOrDefault(TMMItems.KNIFE, 600));
		}
	}
}
