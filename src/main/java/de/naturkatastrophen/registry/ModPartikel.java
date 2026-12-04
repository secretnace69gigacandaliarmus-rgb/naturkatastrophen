package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

/** Eigene Partikel (Texturen in assets/naturkatastrophen/textures/particle). */
public final class ModPartikel {
    /** Aufgewirbelter Staub (braungrau). */
    public static final DefaultParticleType STAUB = registrieren("staub");
    /** Dunkle Vulkan-Aschewolke, steigt hoch auf und breitet sich aus. */
    public static final DefaultParticleType ASCHEWOLKE = registrieren("aschewolke");
    /** Wasserdampf. */
    public static final DefaultParticleType DAMPF = registrieren("dampf");
    /** Feiner Wassernebel / Gischtwolke. */
    public static final DefaultParticleType WASSERNEBEL = registrieren("wassernebel");
    /** Spritzende Wassertropfen. */
    public static final DefaultParticleType GISCHT = registrieren("gischt");
    /** Leuchtende Glut / Lavaspritzer. */
    public static final DefaultParticleType GLUT = registrieren("glut");
    /** Herabrieselnde Ascheflocken. */
    public static final DefaultParticleType ASCHEFLOCKE = registrieren("ascheflocke");
    /** Dunkler Rauch (z. B. Schweif der Lavabomben). */
    public static final DefaultParticleType RAUCH = registrieren("rauch");
    /** Wolken, die um den Tornado kreisen (werden auf dem Client erzeugt). */
    public static final DefaultParticleType TORNADOWOLKE = registrieren("tornadowolke");
    /** Kleine Truemmerteile, die um den Tornado kreisen. */
    public static final DefaultParticleType TRUEMMER = registrieren("truemmer");

    private ModPartikel() {}

    private static DefaultParticleType registrieren(String name) {
        return Registry.register(Registries.PARTICLE_TYPE, new Identifier(Naturkatastrophen.MOD_ID, name),
                FabricParticleTypes.simple(true));
    }

    public static void init() {}
}
