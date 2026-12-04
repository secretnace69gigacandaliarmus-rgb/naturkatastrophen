package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Eigene, synthetisch erzeugte Sounds (siehe tools/sounds.py). */
public final class ModSounds {
    public static final SoundEvent TORNADO = registrieren("tornado");
    public static final SoundEvent ERDBEBEN = registrieren("erdbeben");
    public static final SoundEvent TSUNAMI = registrieren("tsunami");
    public static final SoundEvent VULKAN_AUSBRUCH = registrieren("vulkan_ausbruch");
    public static final SoundEvent VULKAN_GROLLEN = registrieren("vulkan_grollen");

    private ModSounds() {}

    private static SoundEvent registrieren(String name) {
        Identifier id = new Identifier(Naturkatastrophen.MOD_ID, name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void init() {}
}
