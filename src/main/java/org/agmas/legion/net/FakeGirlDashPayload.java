package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

/**
 * 魔法少女冲刺方向（客户端到服务端）
 * MC 服务端拿不到原始按键，只有移动结果 deltaMovement，故由客户端算出世界方向后随包发出。
 * x 与 z 为已归一化的水平方向；零向量表示当前没按方向键，服务端回退视线。
 */
public record FakeGirlDashPayload(float x, float z) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<FakeGirlDashPayload> TYPE =
			new CustomPacketPayload.Type<>(Legion.id("fake_girl_dash"));

	public static final StreamCodec<RegistryFriendlyByteBuf, FakeGirlDashPayload> CODEC =
			StreamCodec.of(FakeGirlDashPayload::write, FakeGirlDashPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, FakeGirlDashPayload p) {
		buf.writeFloat(p.x);
		buf.writeFloat(p.z);
	}

	private static FakeGirlDashPayload read(RegistryFriendlyByteBuf buf) {
		return new FakeGirlDashPayload(buf.readFloat(), buf.readFloat());
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
