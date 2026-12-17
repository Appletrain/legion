package org.agmas.legion.logic;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeath;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import pro.fazeclan.river.stupid_express.modifier.refugee.cca.RefugeeComponent;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.legion.Legion;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.cca.FakeGirlComponent;
import org.agmas.legion.cca.FakeGirlManaComponent;
import org.agmas.legion.content.item.MagicalStaffItem;
import org.agmas.legion.game.roles.vigilante.FakeGirlRole;
import org.agmas.legion.init.ModItems;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.net.MagicalStaffBeamPayload;
import org.agmas.legion.net.MagicalStaffStabPayload;
import org.agmas.legion.net.FakeGirlDashPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 魔法少女：技能（向前冲刺）、初始物品、传承、死亡减冷却
 * 不给护盾、不给无限体力；有护盾时发光由 FakeGirlComponent.syncShieldGlow 负责
 */
public class FakeGirlHandler {
	private static final Logger LOGGER = LoggerFactory.getLogger("Legion-MG");

	public static final int COOLDOWN_TICKS = 1800;   // 90 秒
	public static final int REFUND_TICKS = 200;     // 死亡减 10 秒
	public static final int STAFF_COOLDOWN_TICKS = 400; // 魔法杖命中冷却 20 秒
	public static final int STAFF_EMPTY_COOLDOWN_TICKS = 200; // 魔法杖空放冷却 10 秒
	public static final double REFUND_RADIUS = 10.0;
	public static final double DASH_SPEED = 1.25;

	/** 客户端上报方向的保鲜时长（tick）。客户端每 20 tick 强制重发，这里留余量 */
	private static final int DIR_TTL_TICKS = 30;
	private static final Map<UUID, DashDir> DASH_DIRS = new HashMap<>();

	private static final ResourceLocation SKILL_ID = Legion.id("fake_dash");
	private static final String TEXT_KEY = "skill.legion.fake_dash";

	public static void init() {
		RoleSkill.Definition def = RoleSkill.skill(SKILL_ID, TEXT_KEY, FakeGirlHandler::activeUse)
				.cooldownTicks(COOLDOWN_TICKS)
				.noAnnouncement()
				.build();
		RoleSkill.register(FakeGirlRole.FAKE_GIRL, def);

		ServerPlayNetworking.registerGlobalReceiver(MagicalStaffStabPayload.TYPE,
				(payload, context) -> context.player().server.execute(() -> handleStaffStab(context.player(), payload.targetId())));
		ModdedRoleAssigned.EVENT.register(FakeGirlHandler::onRoleAssigned);
		OnPlayerDeath.EVENT.register(FakeGirlHandler::onPlayerDeath);
		ServerPlayNetworking.registerGlobalReceiver(FakeGirlDashPayload.TYPE,
				(payload, context) -> context.player().server.execute(() -> {
					long now = context.player().server.getTickCount();
					DASH_DIRS.put(context.player().getUUID(),
							new DashDir(payload.x(), payload.z(), now));
					// 顺手清掉过期的方向快照，表大小只跟活跃上报者挂钩
					DASH_DIRS.entrySet().removeIf(e -> now - e.getValue().tick() > DIR_TTL_TICKS);
				}));
		LOGGER.info("FakeGirl abilities registered");
	}

	/** 开局分配到魔法少女时发魔法杖 */
	private static void onRoleAssigned(ServerPlayer player, SRERole role) {
		if (player == null || role == null) return;
		if (!FakeGirlRole.FAKE_GIRL_ID.equals(role.identifier())) return;
		FakeGirlComponent comp = LegionComponents.getFakeGirl(player);
		if (comp != null) comp.markGirl();
		boolean has = false;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack st = player.getInventory().getItem(i);
			if (!st.isEmpty() && st.getItem() == ModItems.MAGICAL_STAFF) { has = true; break; }
		}
		if (!has) player.addItem(new ItemStack(ModItems.MAGICAL_STAFF));
	}

	/** 向前冲刺 3 格 */
	private static boolean activeUse(RoleSkill.RoleSkillContext ctx) {
		ServerPlayer sp = ctx.player();
		if (sp.isSpectator()) return false;
		Vec3 dir = dashDirection(sp);
		if (dir.lengthSqr() < 1e-4) return false;

		Vec3 delta = sp.getDeltaMovement();
		Vec3 push = new Vec3(dir.x * DASH_SPEED, delta.y, dir.z * DASH_SPEED);
		sp.setDeltaMovement(push);
		sp.setSprinting(true);
		sp.connection.send(new ClientboundSetEntityMotionPacket(sp.getId(), push));
		sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
				SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.4f);

		return true;
	}

	/**
	 * 方向：按键方向优先（客户端上报的世界水平向量），没按方向键则回退视线
	 * MC 服务端读不到 WASD，按键意图只能由客户端算好传来
	 */
	private static Vec3 dashDirection(ServerPlayer sp) {
		long now = sp.server.getTickCount();
		DashDir c = DASH_DIRS.get(sp.getUUID());
		if (c != null && now - c.tick() <= DIR_TTL_TICKS) {
			Vec3 v = new Vec3(c.x(), 0.0, c.z());
			if (v.lengthSqr() >= 1e-4) return v.normalize();
		}
		Vec3 look = sp.getLookAngle();
		Vec3 dir = new Vec3(look.x, 0.0, look.z);
		return dir.lengthSqr() < 1e-4 ? Vec3.ZERO : dir.normalize();
	}

	/** 客户端上报的一条方向快照，tick 为服务端收到时的游戏时间 */
	public record DashDir(float x, float z, long tick) {
	}

	/**
	* 魔法杖攻击（6 格，绕开原版刀 3 格的硬校验）
	* targetId 为 -1 表示未命中：仍广播光束，但不结算、不扣冷却
	*/
	private static void handleStaffStab(ServerPlayer player, int targetId) {
		if (player == null || player.isSpectator() || !player.isAlive()) return;
		if (player.getMainHandItem().getItem() != ModItems.MAGICAL_STAFF) return;
		if (player.getCooldowns().isOnCooldown(ModItems.MAGICAL_STAFF)) return;

		SREGameWorldComponent world = SREGameWorldComponent.getInstance(player);
		if (world == null || !world.isRunning()) return;
		SRERole role = world.getRole(player);
		if (role == null) return;

		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 start = eye.add(look.scale(0.75));

		Entity target = targetId >= 0 ? player.serverLevel().getEntity(targetId) : null;
		if (target == player) target = null;
		if (target != null && player.distanceTo(target) > 6.5) target = null;

		Vec3 end;
		if (target != null) {
			end = target.getBoundingBox().getCenter();
			if (target instanceof ServerPlayer victim) {
				role.onUseKnifeHit(player, victim);
				GameUtils.killPlayer(victim, true, player, Legion.id("general_attack"));
			} else {
				target.hurt(player.damageSources().playerAttack(player), 20.0f);
			}
			// 冷却写物品表，原版遮罩自己读表绘制
			player.getCooldowns().addCooldown(ModItems.MAGICAL_STAFF, STAFF_COOLDOWN_TICKS);
		} else {
			end = eye.add(look.scale(MagicalStaffItem.RANGE));
			// 空放也要进冷却，否则可以无限刷光束
			player.getCooldowns().addCooldown(ModItems.MAGICAL_STAFF, STAFF_EMPTY_COOLDOWN_TICKS);
		}

		broadcastBeam(player, start, end);

		// 出刀瞬间：重生锚耗尽音（原版）
		var lvl = player.serverLevel();
		lvl.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
	}

	/** 把光束广播给能看到射手的玩家（含射手自己） */
	private static void broadcastBeam(ServerPlayer shooter, Vec3 start, Vec3 end) {
		MagicalStaffBeamPayload payload = new MagicalStaffBeamPayload(
				start.x, start.y, start.z, end.x, end.y, end.z);
		for (ServerPlayer sp : PlayerLookup.tracking(shooter)) {
			ServerPlayNetworking.send(sp, payload);
		}
		ServerPlayNetworking.send(shooter, payload);
	}

	/** 死亡：本人在 10 格内则减冷却；死者若是魔法少女则传承 */
	private static void onPlayerDeath(Player dead, ResourceLocation reason) {
		if (dead == null || dead.level().isClientSide()) return;
		if (!(dead.level() instanceof net.minecraft.server.level.ServerLevel level)) return;

		SREGameWorldComponent world = SREGameWorldComponent.getInstance(level);
		if (world == null) return;

		for (ServerPlayer sp : level.players()) {
			if (!FakeGirlRole.FAKE_GIRL_ID.equals(roleId(world, sp))) continue;
			if (sp != dead && sp.distanceToSqr(dead) > REFUND_RADIUS * REFUND_RADIUS) continue;
			SREAbilityPlayerComponent ab = SREAbilityPlayerComponent.KEY.get(sp);
			if (ab == null) continue;
			int cur = ab.getSkillState(SKILL_ID).cooldown;
			if (cur > 0) {
				int next = Math.max(0, cur - REFUND_TICKS);
				// 走正规入口：setSkillCooldown 改字段后会 sync，否则客户端 HUD 与服务端脱节，玩家按不出来
				ab.setSkillCooldown(SKILL_ID, next);
			}
		}

		if (dead instanceof ServerPlayer sp && FakeGirlRole.FAKE_GIRL_ID.equals(roleId(world, sp))) {
			FakeGirlComponent comp = LegionComponents.getFakeGirl(sp);
			if (comp != null && comp.wasGirl()) {
				comp.dropGirl();
				// 亡命徒时刻进行中不传承
				RefugeeComponent refugee = RefugeeComponent.KEY.get(level);
				if (refugee != null && refugee.isAnyRevivals) return;
				FakeGirlRole.succeed(sp);
			}
		}
	}

	private static ResourceLocation roleId(SREGameWorldComponent world, Player p) {
		SRERole r = world.getRole(p);
		return r == null ? null : r.identifier();
	}

	/** 读冲刺技能剩余冷却（tick）。组件取不到、或这条技能还没建过记录，都返回 0 */
	public static int readDashCooldown(ServerPlayer p) {
		if (p == null) return 0;
		SREAbilityPlayerComponent ab = SREAbilityPlayerComponent.KEY.get(p);
		if (ab == null) return 0;
		SREAbilityPlayerComponent.SkillState st = ab.getSkillState(SKILL_ID);
		return st == null ? 0 : st.cooldown;
	}

	/** 读魔法杖剩余冷却（tick）。原版冷却表只给比例，用比例乘原时长反推 */
	public static int readStaffCooldown(ServerPlayer p) {
		if (p == null) return 0;
		float pct = p.getCooldowns().getCooldownPercent(ModItems.MAGICAL_STAFF, 0.0f);
		if (pct <= 0f) return 0;
		return Math.round(pct * STAFF_COOLDOWN_TICKS);
	}

	/** 传承时把魔法杖冷却一并带过去 */
	public static void transferStaffCooldown(ServerPlayer from, ServerPlayer to) {
		if (from == null || to == null) return;
		int remain = readStaffCooldown(from);
		if (remain <= 0) return;
		to.getCooldowns().addCooldown(ModItems.MAGICAL_STAFF, remain);
	}

	/**
	 * 传承时把冲刺冷却一并带过去
	 * 冷却存在玩家维度的 skillStates 里，换角色不会自动跟人走，必须手动抄一份
	 */
	public static void transferDashCooldown(ServerPlayer from, ServerPlayer to) {
		if (from == null || to == null) return;
		int remain = readDashCooldown(from);
		if (remain <= 0) return;
		SREAbilityPlayerComponent ab = SREAbilityPlayerComponent.KEY.get(to);
		if (ab == null) return;
		ab.setSkillCooldown(SKILL_ID, remain);
	}

	/** 读左键开火剩余冷却（tick）。走隐形效果，效果不在身上就是 0 */
	public static int readManaCooldown(ServerPlayer p) {
		if (p == null) return 0;
		MobEffectInstance e = p.getEffect(ModEffects.MANA_COOLDOWN);
		return e == null ? 0 : e.getDuration();
	}

	/** 传承时把左键开火冷却一并带过去 */
	public static void transferManaCooldown(ServerPlayer from, ServerPlayer to) {
		if (from == null || to == null) return;
		int remain = readManaCooldown(from);
		if (remain <= 0) return;
		MobEffectInstance oe = from.getEffect(ModEffects.MANA_COOLDOWN);
		to.addEffect(new MobEffectInstance(ModEffects.MANA_COOLDOWN, remain, oe == null ? 0 : oe.getAmplifier(), false, false, false));
	}
}
