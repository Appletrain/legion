package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

/**
 * 魔法杖攻击请求（客户端到服务端）
 * SRE 原版刀的接收器写死 3.0 格校验，魔法杖 6 格，故自建包
 */
public record MagicalStaffStabPayload(int targetId) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<MagicalStaffStabPayload> TYPE =
			new CustomPacketPayload.Type<>(Legion.id("magical_staff_stab"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MagicalStaffStabPayload> CODEC =
			StreamCodec.of(MagicalStaffStabPayload::write, MagicalStaffStabPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, MagicalStaffStabPayload p) {
		buf.writeVarInt(p.targetId);
	}

	private static MagicalStaffStabPayload read(RegistryFriendlyByteBuf buf) {
		return new MagicalStaffStabPayload(buf.readVarInt());
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
