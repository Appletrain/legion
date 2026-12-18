package org.agmas.legion.content.item;

import io.wifi.starrailexpress.api.ChargeableItem;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.compat.CrosshairaddonsCompat;
import io.wifi.starrailexpress.content.item.api.SREItemProperties.TrainWeapon;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.legion.logic.LegionKnifeDurability;
import org.agmas.legion.net.SpikeBayonetDashPayload;
import org.agmas.legion.net.SpikeBayonetStabPayload;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 棱刺刀 —— 军团角色的初始武器
 *
 * 手感与原版刀逐项对齐：同一个使用时长（110 刻）、同一套松手出手判定（releaseUsing）、
 * 同一个蓄力阈值（2D 视角 4 刻，否则 8 刻）、同一个 4 格客户端射线、同样的蓄力条 UI。
 * 区别只在不出声：原版的两处音效分别写在 KnifeItem.use 与 KnifeStabPayload 接收器里，
 * 自建物品加自建包天然绕过它们，不需要 mixin 去屏蔽
 *
 * 注意不能继承 SkinableItem：SRE 的 GeneralModelLoadingPlugin 会把 SkinableItem 的模型
 * 接管成皮肤渲染器取默认模型，默认模型走 MODEL_IDS 里同 skinType 的注册者。这把刀的
 * skinType 若填 knife，默认模型就会变成原版刀，自己的模型与贴图都不会被读
 */
public class SpikeBayonetItem extends Item implements TrainWeapon, ChargeableItem {

	/** 与原版刀一致：可用时长 110 刻 */
	public static final int USE_DURATION = 110;
	/** 服务端的距离校验取 3.0 格，客户端射线 4 格，与原版刀的两端不一致设计保持一致 */
	public static final double SERVER_REACH = 3.0;
	public static final float CLIENT_REACH = 4f;

	public SpikeBayonetItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this)) {
			return InteractionResultHolder.pass(stack);
		}
		// 与原版刀同源：服务端判耐久模式，客户端判原版耐久条
		if (!level.isClientSide()) {
			if (LegionKnifeDurability.isDurabilityModeEnabled(level)
					&& LegionKnifeDurability.isMarked(stack)
					&& LegionKnifeDurability.isDepleted(stack)) {
				player.displayClientMessage(
						Component.translatable("message.sre.knife.depleted").withStyle(ChatFormatting.DARK_RED), true);
				return InteractionResultHolder.fail(stack);
			}
		} else {
			if (stack.getMaxDamage() > 0 && stack.getDamageValue() >= stack.getMaxDamage()) {
				return InteractionResultHolder.fail(stack);
			}
		}
		// 原版刀在这一行播 ITEM_KNIFE_PREPARE，即举刀音。这里不播
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	/**
	 * 松手才出手，与原版刀同一条判定链：旁观者出局、蓄力未满出局、非客户端出局、角色门禁出局、
	 * 射线没命中出局。原版在这一段还有一处回放记录，军团刀不参与回放，不抄
	 */
	@Override
	public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingUseTicks) {
		if (user.isSpectator()) return;
		int chargeTicks = user.hasEffect(ModEffects.TWO_DIMENSIONAL_CAMERA) ? 4 : 8;
		if (remainingUseTicks >= this.getUseDuration(stack, user) - chargeTicks) return;
		if (!(user instanceof Player player)) return;
		if (!level.isClientSide()) return;

		SREGameWorldComponent world = SREGameWorldComponent.KEY.get(level);
		if (world == null) return;
		var role = world.getRole(player);

		HitResult hit = getBayonetTarget(player);
		if (hit instanceof EntityHitResult ehr) {
			if (role != null && !role.onUseKnife(player)) return;
			ClientPlayNetworking.send(new SpikeBayonetStabPayload(ehr.getEntity().getId()));
			CrosshairaddonsCompat.onAttack(ehr.getEntity());
		} else {
			// 没命中就冲出去：纯位移，距离由服务端定，这里只发方向
			Vec3 look = player.getLookAngle();
			double len = Math.sqrt(look.x * look.x + look.z * look.z);
			if (len > 1.0E-4) {
				ClientPlayNetworking.send(new SpikeBayonetDashPayload(look.x / len, look.z / len));
			}
		}
	}

	/** 原版刀同款：视线上 4 格内的参战玩家 */
	public static HitResult getBayonetTarget(Player user) {
		return ProjectileUtil.getHitResultOnViewVector(user,
				entity -> entity instanceof Player p && PlayerParticipation.isActive(p), CLIENT_REACH);
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.SPEAR;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return USE_DURATION;
	}

	// ==================== ChargeableItem（蓄力条 UI） ====================
	// 原版刀是通过 ChargeableItemRegistry.register(TMMItems.KNIFE, ...) 注册的；
	// 注册表取实现时 instanceof 优先于 map，所以直接实现接口即可，不必再注册一次。
	// 原版的 onFullyCharged 会触发屏幕边缘白光，那需要引用客户端类，这里不抄

	@Override
	public int getMaxChargeTime(ItemStack stack, Player player) {
		return player.hasEffect(ModEffects.TWO_DIMENSIONAL_CAMERA) ? 4 : 8;
	}

	@Override
	public float getChargePercentage(ItemStack stack, Player player, int ticksUsingItem) {
		return Math.min((float) ticksUsingItem / getMaxChargeTime(stack, player), 1f);
	}

	@Override
	public float getMaxStamina(ItemStack stack, Player player) {
		return getMaxChargeTime(stack, player);
	}

	@Override
	public boolean hasSpecialVisualEffects(ItemStack stack, Player player) {
		return true;
	}
}
