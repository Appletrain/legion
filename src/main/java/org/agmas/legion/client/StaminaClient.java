package org.agmas.legion.client;

import io.wifi.starrailexpress.util.PlayerStaminaGetter;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.agmas.legion.net.StaminaSyncPayload;

/**
 * 体力值的客户端副本
 * 服务端扣完体力后推一次，这里改本地玩家那份字段，体力条随即刷新
 */
public final class StaminaClient {

	private StaminaClient() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(StaminaSyncPayload.TYPE, (payload, ctx) ->
				ctx.client().execute(() -> {
					if (ctx.client().player instanceof PlayerStaminaGetter getter) {
						getter.starrailexpress$setStamina(payload.stamina());
					}
				}));
	}
}
