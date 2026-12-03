package org.agmas.legion.init;

import org.agmas.legion.game.roles.killer.LegionRole;
import org.agmas.legion.game.roles.vigilante.FakeGirlRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ModRoles {
	private static final Logger LOGGER = LoggerFactory.getLogger("Legion-Roles");

	public static void init() {
		FakeGirlRole.init();
		LegionRole.init();
		LOGGER.info("Registered roles: FAKE_GIRL={}, LEGION={}", FakeGirlRole.FAKE_GIRL_ID, LegionRole.LEGION_ID);
	}
}
