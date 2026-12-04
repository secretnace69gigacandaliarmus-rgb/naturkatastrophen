package de.naturkatastrophen.client;

import de.naturkatastrophen.katastrophe.Typ;
import de.naturkatastrophen.registry.ModEffekte;
import de.naturkatastrophen.registry.ModItems;
import de.naturkatastrophen.registry.ModNetz;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

/** Bildschirm-Anzeigen: Blendung (Lichtblitz) und die Vorahnung des Nutellabrots (naechste Katastrophe + Countdown). */
public final class HudAnzeige {
    private static float blendung;
    private static int blendFarbe = 0xFFFFFF;
    private static int vTyp = -1;
    private static int vTicks;
    private static boolean vLaeuft;
    private static int seitPaket = 1000;
    private static int uhr;

    private HudAnzeige() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(ModNetz.BLENDUNG, (client, handler, buf, sender) -> {
            float s = buf.readFloat();
            int farbe = buf.readInt();
            client.execute(() -> {
                if (s >= blendung) blendFarbe = farbe;
                blendung = Math.max(blendung, Math.min(1.2f, s));
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(ModNetz.VORAHNUNG, (client, handler, buf, sender) -> {
            int typ = buf.readInt();
            int ticks = buf.readInt();
            boolean laeuft = buf.readBoolean();
            client.execute(() -> {
                vTyp = typ;
                vTicks = ticks;
                vLaeuft = laeuft;
                seitPaket = 0;
            });
        });
        HudRenderCallback.EVENT.register(HudAnzeige::zeichnen);
    }

    public static void tick(MinecraftClient client) {
        uhr++;
        if (blendung > 0) blendung = Math.max(0, blendung - (blendung > 0.6f ? 0.012f : 0.03f));
        seitPaket++;
        if (!vLaeuft && vTicks > 0) vTicks--;
    }

    private static void zeichnen(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        if (blendung > 0.004f) {
            int a = (int) (MathHelper.clamp(blendung, 0f, 1f) * 255);
            ctx.fill(0, 0, w, h, (a << 24) | (blendFarbe & 0xFFFFFF));
        }
        if (mc.player == null || mc.options.hudHidden || seitPaket > 60 || !mc.player.hasStatusEffect(ModEffekte.VORAHNUNG)) return;
        TextRenderer tr = mc.textRenderer;
        String titel = "Vorahnung";
        String name;
        String zeit;
        if (vTyp < 0) {
            name = "Die Zukunft ist ungewiss ...";
            zeit = "";
        } else {
            Typ typ = Typ.von(vTyp);
            name = typ != null ? typ.anzeigename : "???";
            int sek = vTicks / 20;
            String uhrzeit = String.format("%d:%02d", sek / 60, sek % 60);
            zeit = vLaeuft ? "nach der laufenden Katastrophe (+" + uhrzeit + ")" : "in " + uhrzeit;
        }
        int breite = Math.max(tr.getWidth(name), tr.getWidth(zeit)) + 34;
        breite = Math.max(breite, 120);
        int x = 6, y = 6, hoehe = zeit.isEmpty() ? 30 : 40;
        float puls = 0.5f + 0.5f * MathHelper.sin((uhr + tickDelta) * 0.12f);
        int rand = 0xFF000000 | ((int) (0xC0 + 0x3F * puls) << 16) | ((int) (0x80 + 0x30 * puls) << 8) | 0x30;
        ctx.fill(x, y, x + breite, y + hoehe, 0xB0140C06);
        ctx.fill(x, y, x + breite, y + 1, rand);
        ctx.fill(x, y + hoehe - 1, x + breite, y + hoehe, rand);
        ctx.fill(x, y, x + 1, y + hoehe, rand);
        ctx.fill(x + breite - 1, y, x + breite, y + hoehe, rand);
        ctx.drawItem(new ItemStack(ModItems.NUTELLABROT), x + 6, y + (hoehe - 16) / 2);
        ctx.drawTextWithShadow(tr, "✦ " + titel, x + 28, y + 5, 0xFFD27A);
        ctx.drawTextWithShadow(tr, name, x + 28, y + 16, 0xFFFFFF);
        if (!zeit.isEmpty()) {
            boolean bald = !vLaeuft && vTicks < 20 * 30;
            int farbe = bald ? ((uhr / 8) % 2 == 0 ? 0xFF5544 : 0xFFAA88) : 0xFFB060;
            ctx.drawTextWithShadow(tr, zeit, x + 28, y + 27, farbe);
        }
    }
}
