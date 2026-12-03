package org.agmas.legion.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.legion.Legion;

/**
 * 魔法少女左键开火的光束（服务端到客户端）
 * 只带开枪者实体 ID 与终点坐标，起点由客户端按枪口偏移自己算
 */
public record ManaBeamPayload(int shooterId, double toX, double toY, double toZ) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ManaBeamPayload> TYPE =
            new CustomPacketPayload.Type<>(Legion.id("mana_beam"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ManaBeamPayload> CODEC =
            StreamCodec.of(ManaBeamPayload::write, ManaBeamPayload::read);

    private static void write(RegistryFriendlyByteBuf buf, ManaBeamPayload p) {
        buf.writeVarInt(p.shooterId);
        buf.writeDouble(p.toX);
        buf.writeDouble(p.toY);
        buf.writeDouble(p.toZ);
    }

    private static ManaBeamPayload read(RegistryFriendlyByteBuf buf) {
        return new ManaBeamPayload(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
