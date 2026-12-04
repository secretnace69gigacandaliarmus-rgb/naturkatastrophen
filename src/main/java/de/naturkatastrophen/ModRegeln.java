package de.naturkatastrophen;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.GameRules;

/**
 * Spielregeln, einstellbar per /gamerule:
 *   /gamerule katastrophenAktiv true|false       - zufaellige Katastrophen an/aus
 *   /gamerule katastrophenAbstand <Minuten>      - Abstand zwischen zufaelligen Katastrophen
 *   /gamerule katastrophenZerstoerung true|false - duerfen Bloecke veraendert werden?
 */
public final class ModRegeln {
    public static final GameRules.Key<GameRules.BooleanRule> AKTIV = GameRuleRegistry.register(
            "katastrophenAktiv", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

    /** Minuten zwischen zwei zufaelligen Katastrophen (neue Regel, damit auch alte Welten auf 4 Minuten kommen). */
    public static final GameRules.Key<GameRules.IntRule> INTERVALL = GameRuleRegistry.register(
            "katastrophenAbstand", GameRules.Category.MISC, GameRuleFactory.createIntRule(4, 1));

    public static final GameRules.Key<GameRules.BooleanRule> ZERSTOERUNG = GameRuleRegistry.register(
            "katastrophenZerstoerung", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

    private ModRegeln() {}

    /** Erzwingt das Laden der Klasse, damit die Regeln registriert werden. */
    public static void init() {}
}
