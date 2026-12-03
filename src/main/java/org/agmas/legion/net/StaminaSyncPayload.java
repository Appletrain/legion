package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

/**
 * 体力值同步（服务端到客户端）
 *
 * SRE 的体力是两端各自模拟的同一个字段（sprintingTicks），中间没有同步包。
 * 服务端扣了，客户端读自己那份画体力条，看起来就是没变化。
 * 这里在扣完之后把服务端算出的值推给目标客户端，客户端改本地那份。
 */
public record StaminaSyncPayload(float stamina) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<StaminaSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(Legion.id("stamina_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, StaminaSyncPayload> CODEC =
			StreamCodec.of(StaminaSyncPayload::write, StaminaSyncPayload::read);

	private static void write(RegistryFriendlyByteBuf buf, StaminaSyncPayload p) {
		buf.writeFloat(p.stamina);
	}

	private static StaminaSyncPayload read(RegistryFriendlyByteBuf buf) {
		return new StaminaSyncPayload(buf.readFloat());
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
