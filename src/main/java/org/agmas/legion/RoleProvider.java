package org.agmas.legion;

import com.habitrain.core.api.role.v2.RoleExtensionEntrypoint;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habitrain.core.api.role.v2.definition.RoleDefinition;
import org.agmas.legion.game.roles.killer.LegionRole;
import org.agmas.legion.game.roles.vigilante.FakeGirlRole;

public final class RoleProvider implements RoleExtensionEntrypoint {
    @Override public boolean requiresClient() { return true; }

    @Override
    public void register(RoleExtensionRegistrar registrar) {
        registrar.add(RoleDefinition.fromRole(LegionRole.LEGION));
        registrar.add(RoleDefinition.fromRole(FakeGirlRole.FAKE_GIRL));
    }
}
