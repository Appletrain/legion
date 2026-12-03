package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

/**
 * 棱刺刀出手请求（客户端到服务端）
 * 原版刀的接收器写死 noellesroles 的挥刀音效与 KNIFE 死因，两处都改不了，
 * 要一把不出声的刀只能自建包绕开它
 */
public record SpikeBayonetStabPayload(int targetId) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<SpikeBayonetStabPayload> TYPE =
			new CustomPacketPayload.Type<>(Legion.id("spike_bayonet_stab"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SpikeBayonetStabPayload> CODEC =
			StreamCodec.of(SpikeBayonetStabPayload::write, SpikeBayonetStabPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, SpikeBayonetStabPayload p) {
		buf.writeVarInt(p.targetId);
	}

	private static SpikeBayonetStabPayload read(RegistryFriendlyByteBuf buf) {
		return new SpikeBayonetStabPayload(buf.readVarInt());
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
