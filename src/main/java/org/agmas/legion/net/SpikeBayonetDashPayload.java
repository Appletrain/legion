package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

/**
 * 军团右键冲刺请求（客户端到服务端）
 * 只带方向，不带距离：距离是服务端的常量，改包也冲不远
 */
public record SpikeBayonetDashPayload(double dirX, double dirZ) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<SpikeBayonetDashPayload> TYPE =
			new CustomPacketPayload.Type<>(Legion.id("spike_bayonet_dash"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SpikeBayonetDashPayload> CODEC =
			StreamCodec.of(SpikeBayonetDashPayload::write, SpikeBayonetDashPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, SpikeBayonetDashPayload p) {
		buf.writeDouble(p.dirX);
		buf.writeDouble(p.dirZ);
	}

	private static SpikeBayonetDashPayload read(RegistryFriendlyByteBuf buf) {
		return new SpikeBayonetDashPayload(buf.readDouble(), buf.readDouble());
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
