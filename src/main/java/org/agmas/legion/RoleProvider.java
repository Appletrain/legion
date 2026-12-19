package org.agmas.legion;

import com.habitrain.core.api.role.v3.RoleBehaviorBootstrap;
import com.habitrain.core.api.role.v3.RoleBindings;
import io.wifi.starrailexpress.api.TMMRoles;
import org.agmas.legion.cca.LegionComponents;
import org.agmas.legion.game.roles.killer.LegionRole;
import org.agmas.legion.game.roles.vigilante.FakeGirlRole;
import org.agmas.legion.logic.FakeGirlHandler;
import org.agmas.legion.logic.LegionRoleHandler;
import org.agmas.legion.logic.RampageHandler;

public final class RoleProvider implements RoleBehaviorBootstrap {
    @Override public boolean requiresClient() { return true; }

    @Override
    public void register(RoleBindings registrar) {
        registrar.bind(LegionRole.LEGION);
        registrar.bind(FakeGirlRole.FAKE_GIRL);
    }

    @Override
    public void onCommitted() {
        LegionRole.registerSkill();
        FakeGirlHandler.registerAbilities();
        // Register both CCA keys for the engine's per-round init and cleanup.
        TMMRoles.addRoleComponents(LegionComponents.FAKE_GIRL_KEY);
        TMMRoles.addRoleComponents(LegionComponents.MANA_KEY);
        LegionRules.registerManaProtection();
        LegionRoleHandler.init();
        RampageHandler.init();
    }
}
