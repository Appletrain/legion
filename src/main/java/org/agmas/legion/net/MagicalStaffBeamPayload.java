package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

/**
* 魔法杖粒子束（服务端到客户端）
* 只带光束起止坐标，客户端按固定节奏沿线铺粒子
*/
public record MagicalStaffBeamPayload(double sx, double sy, double sz, double ex, double ey, double ez) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<MagicalStaffBeamPayload> TYPE =
			new CustomPacketPayload.Type<>(Legion.id("magical_staff_beam"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MagicalStaffBeamPayload> CODEC =
			StreamCodec.of(MagicalStaffBeamPayload::write, MagicalStaffBeamPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, MagicalStaffBeamPayload p) {
		buf.writeDouble(p.sx);
		buf.writeDouble(p.sy);
		buf.writeDouble(p.sz);
		buf.writeDouble(p.ex);
		buf.writeDouble(p.ey);
		buf.writeDouble(p.ez);
	}

	private static MagicalStaffBeamPayload read(RegistryFriendlyByteBuf buf) {
		return new MagicalStaffBeamPayload(buf.readDouble(), buf.readDouble(), buf.readDouble(),
				buf.readDouble(), buf.readDouble(), buf.readDouble());
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
