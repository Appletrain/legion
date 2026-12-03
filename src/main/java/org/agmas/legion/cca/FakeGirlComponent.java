package org.agmas.legion.cca;

import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.agmas.legion.game.roles.vigilante.FakeGirlRole;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

/**
 * 魔法少女组件：记录本玩家是否仍持有该身份
 * 身份被切换（运行中换角色）无事件可用，只能靠每 tick 比对当前角色检测
 */
public class FakeGirlComponent implements RoleComponent, ServerTickingComponent {

	private final Player player;
	/** 本次身份是否还在（仅本地状态，不落盘：跨局由 init/clear 重置） */
	private static final int GLOW_DURATION = 20;
	private static final int GLOW_REFRESH_THRESHOLD = 10;
	private boolean wasGirl = false;

	public FakeGirlComponent(Player player) {
		this.player = player;
	}

	public void markGirl() {
		this.wasGirl = true;
	}

	public boolean wasGirl() {
		return wasGirl;
	}

	public void dropGirl() {
		this.wasGirl = false;
	}

	@Override
	public void serverTick() {
		if (player.level().isClientSide()) return;
		if (!(player instanceof ServerPlayer sp)) return;
		SREGameWorldComponent world = SREGameWorldComponent.getInstance(sp);

		// 局外归零：wasGirl 从存档读回来，上一局残留会让下一局刚开局就误触发一次传承
		if (world != null && !world.isRunning()) {
			wasGirl = false;
			return;
		}

		if (!wasGirl) return;
		syncShieldGlow(sp);
		if (world == null) return;
		SRERole role = world.getRole(sp);
		boolean stillGirl = role != null && FakeGirlRole.FAKE_GIRL_ID.equals(role.identifier());
		if (!stillGirl) {
			wasGirl = false;
			FakeGirlRole.succeed(sp);
			// 失去身份后残留的魔力要抹掉：succeed 已经把一半给出去，剩下这份不该带走
			FakeGirlManaComponent leftover = LegionComponents.getMana(sp);
			if (leftover != null) leftover.setMana(0f);
		}
	}

	/** 有护盾期间给玩家挂发光，护盾消失即摘除（每 tick 续期，避免闪烁） */
	private void syncShieldGlow(ServerPlayer sp) {
		SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(sp);
		boolean hasShield = armor != null && (armor.armor > 0 || armor.timedArmorTicks > 0);
		MobEffectInstance cur = sp.getEffect(MobEffects.GLOWING);
		if (hasShield) {
			if (cur == null || cur.getDuration() <= GLOW_REFRESH_THRESHOLD) {
				sp.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_DURATION, 0, false, true, true));
			}
		} else if (cur != null && cur.getDuration() <= GLOW_REFRESH_THRESHOLD + 5) {
			sp.removeEffect(MobEffects.GLOWING);
		}
	}

	@Override public Player getPlayer() { return player; }

	@Override
	public void init() {
		wasGirl = false;
	}

	@Override public void clear() { init(); }

	@Override
	public void writeToNbt(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putBoolean("WasGirl", wasGirl);
	}

	@Override
	public void readFromNbt(CompoundTag tag, HolderLookup.Provider registries) {
		wasGirl = tag.getBoolean("WasGirl");
	}

	@Override public void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registries) { }

	@Override public void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registries) { }
}
