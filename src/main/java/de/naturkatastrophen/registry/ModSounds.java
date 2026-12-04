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

    public static final SoundEvent WIND = registrieren("wind");
    public static final SoundEvent STARKREGEN = registrieren("starkregen");
    public static final SoundEvent HAGEL = registrieren("hagel");
    public static final SoundEvent SCHNEESTURM = registrieren("schneesturm");
    public static final SoundEvent SANDSTURM = registrieren("sandsturm");
    public static final SoundEvent FEUER = registrieren("feuer");
    public static final SoundEvent SIRENE = registrieren("sirene");
    public static final SoundEvent DONNER = registrieren("donner");
    public static final SoundEvent METEOR_FLUG = registrieren("meteor_flug");
    public static final SoundEvent METEOR_EINSCHLAG = registrieren("meteor_einschlag");
    public static final SoundEvent LAWINE = registrieren("lawine");
    public static final SoundEvent ERDFALL = registrieren("erdfall");
    public static final SoundEvent HURRIKAN = registrieren("hurrikan");
    public static final SoundEvent UFO = registrieren("ufo");
    public static final SoundEvent LASER = registrieren("laser");
    public static final SoundEvent MUTTERSCHIFF = registrieren("mutterschiff");
    public static final SoundEvent HUBSCHRAUBER = registrieren("hubschrauber");
    public static final SoundEvent SCHWARZES_LOCH = registrieren("schwarzes_loch");
    public static final SoundEvent KUGELBLITZ = registrieren("kugelblitz");
    public static final SoundEvent HEUSCHRECKEN = registrieren("heuschrecken");
    public static final SoundEvent SONNENEXPLOSION = registrieren("sonnenexplosion");
    public static final SoundEvent DRUCKWELLE = registrieren("druckwelle");
    public static final SoundEvent EISREGEN = registrieren("eisregen");
    public static final SoundEvent POLARLICHT = registrieren("polarlicht");
    public static final SoundEvent HORDE = registrieren("horde");
    public static final SoundEvent HITZE = registrieren("hitze");

    private ModSounds() {}

    private static SoundEvent registrieren(String name) {
        Identifier id = new Identifier(Naturkatastrophen.MOD_ID, name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void init() {}
}
