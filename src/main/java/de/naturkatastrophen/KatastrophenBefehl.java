package de.naturkatastrophen;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.katastrophe.Katastrophe;
import de.naturkatastrophen.katastrophe.Typ;
import java.util.List;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/**
 * /katastrophe &lt;typ&gt;                      alle 30 Katastrophen
 * /katastrophe tornado &lt;form&gt;              seil | kegel | keil | mehrfach | wasserhose | staubteufel
 * /katastrophe meteor schauer               Meteoritenschauer
 * /katastrophe zufall                       passende Katastrophe zur Umgebung
 * /katastrophe stopp | liste
 */
public final class KatastrophenBefehl {
    private KatastrophenBefehl() {}

    public static void registrieren(CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> wurzel = CommandManager.literal("katastrophe")
                .requires(quelle -> quelle.hasPermissionLevel(2));

        for (Typ typ : Typ.values()) {
            LiteralArgumentBuilder<ServerCommandSource> zweig = CommandManager.literal(typ.befehl)
                    .executes(ctx -> starten(ctx.getSource(), typ, null));
            if (typ == Typ.TORNADO) {
                for (int i = 0; i < TornadoEntity.FORM_NAMEN.length; i++) {
                    String form = TornadoEntity.FORM_NAMEN[i];
                    if (i == TornadoEntity.FEUER) continue;
                    zweig.then(CommandManager.literal(form).executes(ctx -> starten(ctx.getSource(), typ, form)));
                }
            }
            if (typ == Typ.METEOR) {
                zweig.then(CommandManager.literal("schauer").executes(ctx -> starten(ctx.getSource(), typ, "schauer")));
            }
            wurzel.then(zweig);
        }

        wurzel.then(CommandManager.literal("zufall").executes(ctx -> {
            ServerPlayerEntity sp = ctx.getSource().getPlayer();
            if (sp == null) return 0;
            Katastrophe k = KatastrophenManager.zufallJetzt(ctx.getSource().getWorld(), sp);
            if (k == null) return 0;
            ctx.getSource().sendFeedback(() -> Text.literal(k.getTyp().anzeigename + " gestartet."), true);
            return 1;
        }));

        wurzel.then(CommandManager.literal("stopp").executes(ctx -> {
            int n = KatastrophenManager.anzahl();
            KatastrophenManager.stoppeAlle();
            ctx.getSource().sendFeedback(() -> Text.literal(n + " Katastrophe(n) gestoppt."), true);
            return n;
        }));

        wurzel.then(CommandManager.literal("liste").executes(ctx -> {
            List<Katastrophe> liste = KatastrophenManager.liste();
            if (liste.isEmpty()) ctx.getSource().sendFeedback(() -> Text.literal("Keine aktiven Katastrophen."), false);
            for (Katastrophe k : liste) {
                Vec3d p = k.getPosition();
                String zeile = String.format("%s bei %d, %d, %d", k.getTyp().anzeigename, (int) p.x, (int) p.y, (int) p.z);
                ctx.getSource().sendFeedback(() -> Text.literal(zeile), false);
            }
            return liste.size();
        }));

        dispatcher.register(wurzel);
    }

    private static int starten(ServerCommandSource quelle, Typ typ, @Nullable String option) {
        ServerPlayerEntity spieler = quelle.getPlayer();
        Katastrophe k = KatastrophenManager.starte(quelle.getWorld(), typ, quelle.getPosition(), spieler, true, option);
        if (k == null) {
            String grund = switch (typ) {
                case BERGSTURZ -> " (kein Hang oder Berg in der Nähe)";
                case STURZFLUT -> " (kein Fluss oder See in der Nähe)";
                case TSUNAMI -> " (keine Küste in der Nähe)";
                case SCHWARZES_LOCH, SCHWERKRAFT, SPALTENERUPTION, RIESENMETEOR -> " (Gebiet nicht geladen - näher heran oder Sichtweite erhöhen)";
                default -> " (zu viele aktive Katastrophen oder Gebiet nicht geladen)";
            };
            quelle.sendError(Text.literal(typ.anzeigename + " konnte hier nicht gestartet werden" + grund + "."));
            return 0;
        }
        quelle.sendFeedback(() -> Text.literal(typ.anzeigename + (option != null ? " (" + option + ")" : "") + " gestartet."), true);
        return 1;
    }
}
