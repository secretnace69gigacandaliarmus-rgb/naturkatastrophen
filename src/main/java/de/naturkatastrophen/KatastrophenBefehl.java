package de.naturkatastrophen;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.naturkatastrophen.katastrophe.Katastrophe;
import de.naturkatastrophen.katastrophe.Typ;
import java.util.List;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/**
 * /katastrophe tornado | tsunami | erdbeben | vulkan
 * /katastrophe stopp
 * /katastrophe liste
 * (benoetigt Operator-Rechte bzw. Cheats im Einzelspieler)
 */
public final class KatastrophenBefehl {
    private KatastrophenBefehl() {}

    public static void registrieren(CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> wurzel = CommandManager.literal("katastrophe")
                .requires(quelle -> quelle.hasPermissionLevel(2));

        for (Typ typ : Typ.values()) {
            wurzel.then(CommandManager.literal(typ.befehl).executes(ctx -> starten(ctx.getSource(), typ)));
        }

        wurzel.then(CommandManager.literal("stopp").executes(ctx -> {
            int n = KatastrophenManager.anzahl();
            KatastrophenManager.stoppeAlle();
            ctx.getSource().sendFeedback(() -> Text.literal(n + " Katastrophe(n) gestoppt."), true);
            return n;
        }));

        wurzel.then(CommandManager.literal("liste").executes(ctx -> {
            List<Katastrophe> liste = KatastrophenManager.liste();
            if (liste.isEmpty()) {
                ctx.getSource().sendFeedback(() -> Text.literal("Keine aktiven Katastrophen."), false);
            }
            for (Katastrophe k : liste) {
                Vec3d p = k.getPosition();
                String zeile = String.format("%s bei %d, %d, %d", k.getTyp().anzeigename,
                        (int) p.x, (int) p.y, (int) p.z);
                ctx.getSource().sendFeedback(() -> Text.literal(zeile), false);
            }
            return liste.size();
        }));

        dispatcher.register(wurzel);
    }

    private static int starten(ServerCommandSource quelle, Typ typ) {
        ServerPlayerEntity spieler = quelle.getPlayer();
        Katastrophe k = KatastrophenManager.starte(quelle.getWorld(), typ, quelle.getPosition(), spieler, true);
        if (k == null) {
            quelle.sendError(Text.literal(typ.anzeigename
                    + " konnte hier nicht gestartet werden (zu viele aktive Katastrophen oder Gebiet nicht geladen)."));
            return 0;
        }
        quelle.sendFeedback(() -> Text.literal(typ.anzeigename + " gestartet."), true);
        return 1;
    }
}
