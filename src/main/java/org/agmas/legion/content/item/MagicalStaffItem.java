package org.agmas.legion.content.item;

import io.wifi.starrailexpress.api.ChargeableItem;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.item.SkinableItem;
import io.wifi.starrailexpress.content.item.api.SREItemProperties.HeldLikeBat;
import io.wifi.starrailexpress.content.item.api.SREItemProperties.TrainWeapon;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.legion.init.ModEffects;
import org.agmas.legion.net.MagicalStaffStabPayload;
import org.joml.Vector3f;

/**
 * 魔法杖 - 套用棒球式持握，右键蓄力，松开出手（与原版刀、简易长矛一致的 releaseUsing 判定）
 * 攻击范围 6 格（原版刀 4 格）；命中冷却 20 秒，空放冷却 10 秒
 * 左键走原版普通攻击（不可致死）
 */
public class MagicalStaffItem extends SkinableItem implements TrainWeapon, HeldLikeBat, ChargeableItem {
	public static final int CHARGE_TICKS = 20;
	public static final double RANGE = 6.0;
	public static final int USE_DURATION = 72000;

	public MagicalStaffItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this)) {
			return InteractionResultHolder.pass(stack);
		}
		// 物品表上压着左键开火冷却与开局安全时间，这两种都拦起手；右键自身冷却走 MANA_COOLDOWN 效果
		if (player.hasEffect(ModEffects.MANA_COOLDOWN)) {
			return InteractionResultHolder.pass(stack);
		}
		// 蓄力起手音：重生锚环境音（原版）
		player.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.75f, 1.0f);
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	/** 蓄力过程：满蓄音效 + 向内收拢的主题色粒子（纯客户端表现，无额外下发） */
	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingUseDuration) {
		if (!level.isClientSide()) return;
		int used = getUseDuration(stack, user) - remainingUseDuration;
		if (used == CHARGE_TICKS) {
			user.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 0.75f, 1.2f);
			spawnChargeBurst(level, user);
			return;
		}
		if (used > CHARGE_TICKS) return;
		spawnChargeParticles(level, user, used);
	}

	/** 魔法杖主题色：粉紫（与角色色 255,130,200 同源） */
	private static final Vector3f CHARGE_COLOR = new Vector3f(1.0f, 0.51f, 0.78f);

	/** 蓄力中：粒子从垂直于视线的圆环上生成，速度指向杖尖；圆环半径随进度收缩 */
	private static void spawnChargeParticles(Level level, LivingEntity user, int used) {
		float progress = Math.min((float) used / CHARGE_TICKS, 1f);
		double radius = 1.1 - 0.8 * progress;
		Vec3 eye = user.getEyePosition();
		Vec3 look = user.getLookAngle();
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		if (right.lengthSqr() < 1e-4) right = new Vec3(1, 0, 0);
		right = right.normalize();
		Vec3 up = right.cross(look).normalize();
		Vec3 center = eye.add(look.scale(1.0));
		RandomSource rand = level.random;
		int count = 2 + (int) (progress * 4);
		for (int i = 0; i < count; i++) {
			double angle = rand.nextDouble() * Math.PI * 2;
			double r = radius * (0.75 + rand.nextDouble() * 0.35);
			Vec3 pos = center.add(right.scale(Math.cos(angle) * r)).add(up.scale(Math.sin(angle) * r));
			Vec3 vel = center.subtract(pos).normalize().scale(0.10 + 0.12 * progress);
			level.addParticle(new DustParticleOptions(CHARGE_COLOR, 0.7f + progress * 0.5f),
					pos.x, pos.y, pos.z, vel.x, vel.y, vel.z);
		}
	}

	/** 蓄满那一下：一圈粒子同时向内收拢，给蓄满的反馈 */
	private static void spawnChargeBurst(Level level, LivingEntity user) {
		Vec3 center = user.getEyePosition().add(user.getLookAngle().scale(1.0));
		RandomSource rand = level.random;
		for (int i = 0; i < 14; i++) {
			double a = rand.nextDouble() * Math.PI * 2;
			double b = (rand.nextDouble() - 0.5) * Math.PI;
			double cb = Math.cos(b);
			Vec3 dir = new Vec3(Math.cos(a) * cb, Math.sin(b), Math.sin(a) * cb);
			Vec3 pos = center.add(dir.scale(1.3));
			Vec3 vel = center.subtract(pos).normalize().scale(0.42);
			level.addParticle(new DustParticleOptions(CHARGE_COLOR, 1.1f),
					pos.x, pos.y, pos.z, vel.x, vel.y, vel.z);
		}
	}

	@Override
	public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingUseDuration) {
		if (user.isSpectator()) return;
		// 蓄力未满则不出手（与原版刀一致）
		if (remainingUseDuration >= getUseDuration(stack, user) - CHARGE_TICKS) return;
		if (!(user instanceof Player player)) return;
		if (!level.isClientSide()) return;
		if (player.getCooldowns().isOnCooldown(this)) return;
		if (player.hasEffect(ModEffects.MANA_COOLDOWN)) return;

		SREGameWorldComponent world = SREGameWorldComponent.KEY.get(level);
		if (world == null) return;
		var role = world.getRole(player);
		if (role != null && !role.onUseKnife(player)) return;

		EntityHitResult hit = findTarget(player);
		// 未命中也要发一份（targetId 为 -1），服务端只广播光束、不结算不扣冷却
		Entity target = hit == null ? null : hit.getEntity();
		ClientPlayNetworking.send(new MagicalStaffStabPayload(target == null ? -1 : target.getId()));
		if (target != null) CrosshairaddonsCompat.onAttack(target);
	}

	/** 6 格射线找目标（原版刀为 4 格） */
	private static EntityHitResult findTarget(Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 end = eye.add(look.scale(RANGE));
		AABB box = player.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0);
		return ProjectileUtil.getEntityHitResult(player, eye, end, box,
				e -> e != player && e.isPickable() && !e.isSpectator(), RANGE * RANGE);
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.BOW;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return USE_DURATION;
	}

	@Override
	public String getItemSkinType() {
		return "magical_staff";
	}

	// ==================== ChargeableItem（蓄力进度条 UI） ====================

	@Override
	public int getMaxChargeTime(ItemStack stack, Player player) {
		return CHARGE_TICKS;
	}

	@Override
	public float getChargePercentage(ItemStack stack, Player player, int ticksUsingItem) {
		return Math.min((float) ticksUsingItem / CHARGE_TICKS, 1f);
	}

	@Override
	public float getMaxStamina(ItemStack stack, Player player) {
		return CHARGE_TICKS;
	}

	@Override
	public boolean hasSpecialVisualEffects(ItemStack stack, Player player) {
		return true;
	}
}
