package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 创伤名单同步（服务端到客户端）
 *
 * 为什么需要它：创伤本身是个效果，MC 靠目标玩家自己的连接把效果推给观察者。
 * 假玩家（embedded）没有真实连接，效果挂得上、包发不出去，客户端永远读不到。
 * 所以服务端自己维护名单，定期整体推给所有客户端，客户端只信这张表。
 */
public record TraumaSyncPayload(List<UUID> victims) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<TraumaSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Legion.id("trauma_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, TraumaSyncPayload> CODEC =
			StreamCodec.of(TraumaSyncPayload::write, TraumaSyncPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, TraumaSyncPayload p) {
		buf.writeVarInt(p.victims.size());
		for (UUID u : p.victims) {
			buf.writeUUID(u);
		}
	}

	private static TraumaSyncPayload read(RegistryFriendlyByteBuf buf) {
		int n = buf.readVarInt();
		List<UUID> list = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			list.add(buf.readUUID());
		}
		return new TraumaSyncPayload(list);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
