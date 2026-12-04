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

    /** Herumwirbelndes Laub im Sturm. */
    public static final DefaultParticleType BLATT = registrieren("blatt");
    /** Fliehende Voegel (Schwaerme). */
    public static final DefaultParticleType VOGEL = registrieren("vogel");
    /** Eissplitter von zerspringendem Hagel. */
    public static final DefaultParticleType EISSPLITTER = registrieren("eissplitter");
    /** Weisse Schneestaubwolke (Lawine, Blizzard). */
    public static final DefaultParticleType SCHNEESTAUB = registrieren("schneestaub");
    /** Grosse Rauchwolke von Braenden. */
    public static final DefaultParticleType RAUCHSAEULE = registrieren("rauchsaeule");
    /** Regentropfen-Spritzer am Boden. */
    public static final DefaultParticleType SPRITZER = registrieren("spritzer");
    /** Leuchtende Flamme (Feuerwirbel, Waldbrand, Meteor). */
    public static final DefaultParticleType FLAMME = registrieren("flamme");
    /** Heuschrecke im Schwarm. */
    public static final DefaultParticleType HEUSCHRECKE = registrieren("heuschrecke");
    /** Gluehender Lavatropfen (Lavafontaene). */
    public static final DefaultParticleType LAVATROPFEN = registrieren("lavatropfen");
    /** Elektrischer Funke (Kugelblitz, Sonnensturm, Laser). */
    public static final DefaultParticleType FUNKE = registrieren("funke");
    /** Gruenes Leuchten im Traktorstrahl der Aliens. */
    public static final DefaultParticleType STRAHL = registrieren("strahl");
    /** Violettes Flimmern der Schwerkraftanomalie. */
    public static final DefaultParticleType ANOMALIE = registrieren("anomalie");
    /** Grosser Feuerball (Druckwelle, Explosionen). */
    public static final DefaultParticleType FEUERBALL = registrieren("feuerball");

    private ModPartikel() {}

    private static DefaultParticleType registrieren(String name) {
        return Registry.register(Registries.PARTICLE_TYPE, new Identifier(Naturkatastrophen.MOD_ID, name),
                FabricParticleTypes.simple(true));
    }

    public static void init() {}
}
