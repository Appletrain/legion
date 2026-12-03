package org.agmas.legion.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.Entity;
import org.agmas.legion.net.TraumaSyncPayload;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 创伤名单的客户端副本
 * 服务端每 20 tick 整体推一次，这里只做整体替换不做增量，
 * 避免丢包之后长期不一致
 */
public final class TraumaClient {

	private static Set<UUID> victims = Set.of();

	private TraumaClient() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(TraumaSyncPayload.TYPE, (payload, ctx) ->
				victims = new HashSet<>(payload.victims()));
	}

	public static boolean has(Entity e) {
		return e != null && victims.contains(e.getUUID());
	}
}
