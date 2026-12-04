package de.naturkatastrophen.client;

import de.naturkatastrophen.registry.ModNetz;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

/**
 * Kamerawackeln: der Server schickt die Staerke, der Client verschiebt die Blickrichtung
 * mit unregelmaessigen Schwingungen. Bei Erdbeben laeuft dazu das Grollen.
 */
public final class KameraWackeln {
    private static float puffer, pufferRumpeln;
    private static float ziel, zielRumpeln;
    private static float aktuell, rumpeln;
    private static int seitEmpfang = 100;
    private static float altYaw, altPitch;
    private static int zeit;
    private static ErdbebenSound sound;

    private KameraWackeln() {}

    public static void empfangen(float staerke, byte art) {
        puffer = Math.max(puffer, staerke);
        if (art == ModNetz.ART_ERDBEBEN) pufferRumpeln = Math.max(pufferRumpeln, staerke);
        seitEmpfang = 0;
    }

    public static float rumpeln() {
        return rumpeln;
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity spieler = client.player;
        if (spieler == null) {
            aktuell = rumpeln = ziel = zielRumpeln = 0;
            altYaw = altPitch = 0;
            return;
        }
        if (client.isPaused()) return;
        zeit++;
        seitEmpfang++;
        if (puffer > 0 || pufferRumpeln > 0) {
            ziel = puffer;
            zielRumpeln = pufferRumpeln;
            puffer = 0;
            pufferRumpeln = 0;
        } else if (seitEmpfang > 4) {
            ziel *= 0.8f;
            zielRumpeln *= 0.8f;
        }
        aktuell += (ziel - aktuell) * 0.3f;
        rumpeln += (zielRumpeln - rumpeln) * 0.1f;

        float zufallA = spieler.getRandom().nextFloat() - 0.5f;
        float zufallB = spieler.getRandom().nextFloat() - 0.5f;
        float yaw = aktuell * (float) (Math.sin(zeit * 1.9) * 0.55 + Math.sin(zeit * 3.7 + 1.3) * 0.3 + zufallA * 0.6) * 2.4f;
        float pitch = aktuell * (float) (Math.sin(zeit * 2.3 + 0.7) * 0.5 + Math.sin(zeit * 4.1) * 0.3 + zufallB * 0.5) * 1.8f;
        spieler.setYaw(spieler.getYaw() - altYaw + yaw);
        spieler.setPitch(MathHelper.clamp(spieler.getPitch() - altPitch + pitch, -90f, 90f));
        altYaw = yaw;
        altPitch = pitch;

        if (rumpeln > 0.03f && (sound == null || sound.isDone())) {
            sound = new ErdbebenSound();
            client.getSoundManager().play(sound);
        }
    }
}
