package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

/**
 * 魔法少女左键开火请求（客户端到服务端）
 * targetId 为 -1 表示未命中：只扣魔力、只放音效
 */
public record ManaBlastPayload(int targetId) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<ManaBlastPayload> TYPE =
			new CustomPacketPayload.Type<>(Legion.id("mana_blast"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ManaBlastPayload> CODEC =
			StreamCodec.of(ManaBlastPayload::write, ManaBlastPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, ManaBlastPayload p) {
		buf.writeVarInt(p.targetId);
	}

	private static ManaBlastPayload read(RegistryFriendlyByteBuf buf) {
		return new ManaBlastPayload(buf.readVarInt());
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
