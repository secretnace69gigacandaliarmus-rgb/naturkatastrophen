package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

/** Eigene Statuseffekte. */
public final class ModEffekte {
    /** Vorahnung (vom Nutellabrot): zeigt an, welche Katastrophe als naechstes kommt und wann. */
    public static final StatusEffect VORAHNUNG = Registry.register(Registries.STATUS_EFFECT,
            new Identifier(Naturkatastrophen.MOD_ID, "vorahnung"), new Vorahnung());

    private ModEffekte() {}

    public static void init() {}

    private static final class Vorahnung extends StatusEffect {
        Vorahnung() {
            super(StatusEffectCategory.BENEFICIAL, 0x8A5A32);
        }
    }
}
