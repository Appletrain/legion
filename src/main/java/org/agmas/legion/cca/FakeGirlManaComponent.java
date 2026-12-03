package org.agmas.legion.cca;

import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

/**
 * 魔法少女魔力值：上限 1000，左键开火每次消耗 100，每秒回复 1
 * 走 RoleComponent 自带的同步通道（只对本人同步），不另做网络包
 * 每 tick 把商店余额转成魔力（与巫师同款），残局清空由 SRE 统一分发器调 clear()
 */
public class FakeGirlManaComponent implements RoleComponent, ServerTickingComponent {

	public static final float MAX_MANA = 1000f;
	public static final float BLAST_COST = 100f;
	public static final float REGEN_PER_SECOND = 1f;
	/** 每点金币折算的魔力，与巫师 wizardManaPerCoin 默认值一致 */
	public static final int MANA_PER_COIN = 1;
	private static final int REGEN_INTERVAL = 20;

	public static final ResourceLocation GIRL_ID =
			ResourceLocation.fromNamespaceAndPath("legion", "fake_girl");

	private final Player player;
	private float mana = 0f;
	private int regenTimer = 0;

	public FakeGirlManaComponent(Player player) {
		this.player = player;
	}

	@Override
	public Player getPlayer() {
		return player;
	}

	@Override
	public boolean shouldSyncWith(ServerPlayer target) {
		return target == player;
	}

	public float mana() {
		return mana;
	}

	public boolean hasMana(float amount) {
		return mana >= amount;
	}

	public void spendMana(float amount) {
		mana = Math.max(0f, mana - amount);
		sync();
	}

	public void addMana(float amount) {
		mana = Math.min(MAX_MANA, mana + amount);
		sync();
	}

	/**
	 * 传承转出：砍掉一半并返回被拿走的那一半，剩下的一半留给原持有者。
	 * 原持有者此时通常已死亡或已被换成别的角色，这一半对他已无用处，
	 * 但语义上算「给出去了」，所以这里真的从原持有者身上扣。
	 */
	public float takeHalf() {
		float half = mana * 0.5f;
		mana = mana - half;
		sync();
		return half;
	}

	/** 传承转入：直接置值并夹上限，不做加法（金币部分在外面算好，避免与 serverTick 的折算重复） */
	public void setMana(float value) {
		mana = Math.max(0f, Math.min(MAX_MANA, value));
		sync();
	}

	public void sync() {
		try {
			LegionComponents.MANA_KEY.sync(player);
		} catch (Exception ignored) {
			// 假玩家（embedded）没有真实连接，同步发不出去是正常的
		}
	}

	@Override
	public void serverTick() {
		if (player.level().isClientSide()) return;
		if (!(player instanceof ServerPlayer sp)) return;
		SREGameWorldComponent world = SREGameWorldComponent.getInstance(sp);
		if (world == null || !world.isRunning()) {
			// 局外归零：组件从存档读回来，上一局的魔力会残留到下一局
			if (mana != 0f || regenTimer != 0) clear();
			return;
		}
		SRERole role = world.getRole(sp);
		if (role == null || !GIRL_ID.equals(role.identifier())) return;

		// 金币转魔力：读完即清零，负余额直接抹掉不折算
		SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(sp);
		if (shop != null && shop.balance != 0) {
			if (shop.balance > 0) addMana(shop.balance * MANA_PER_COIN);
			shop.balance = 0;
			shop.sync();
		}

		if (mana >= MAX_MANA) return;
		regenTimer++;
		if (regenTimer < REGEN_INTERVAL) return;
		regenTimer = 0;
		addMana(REGEN_PER_SECOND);
	}

	@Override
	public void init() {
		mana = 0f;
		regenTimer = 0;
	}

	@Override
	public void clear() {
		init();
		sync();
	}

	@Override
	public void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putFloat("Mana", mana);
	}

	@Override
	public void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registries) {
		mana = tag.getFloat("Mana");
	}

	@Override
	public void writeToNbt(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putFloat("Mana", mana);
	}

	@Override
	public void readFromNbt(CompoundTag tag, HolderLookup.Provider registries) {
		mana = tag.getFloat("Mana");
	}
}
