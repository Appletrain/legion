package org.agmas.legion.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import org.agmas.legion.Legion;

public class ModSounds {
	public static final SoundEvent PSYCHO_MUSIC = SoundEvent.createVariableRangeEvent(Legion.id("music.psycho"));
	public static final SoundEvent MANA_BLAST = SoundEvent.createVariableRangeEvent(Legion.id("item.mana_blast"));

	public static void init() {
		Registry.register(BuiltInRegistries.SOUND_EVENT, Legion.id("music.psycho"), PSYCHO_MUSIC);
		Registry.register(BuiltInRegistries.SOUND_EVENT, Legion.id("item.mana_blast"), MANA_BLAST);
	}
}
