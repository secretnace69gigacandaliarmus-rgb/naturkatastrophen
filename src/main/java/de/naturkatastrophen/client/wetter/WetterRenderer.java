package de.naturkatastrophen.client.wetter;

import com.mojang.blaze3d.systems.RenderSystem;
import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.wetter.WetterTyp;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;

/**
 * Zeichnet das eigene Wetter: Sturmwolkendecken (Hurrikan als drehende Spirale mit Auge, Superzelle mit
 * abgesenkter Wolkenbasis), die Staubwand des Sandsturms und schraeg wehenden Niederschlag um die Kamera.
 */
public final class WetterRenderer {
    private static final Identifier WOLKEN = id("sturmwolken");
    private static final Identifier STAUBWAND = id("staubwand");
    private static final Identifier VORHANG = id("regenvorhang");
    private static final Identifier[] NIEDERSCHLAG = {null, id("regen"), id("hagel"), id("schnee"), id("sand"), id("asche"), id("regen")};
    // je Art: Fallgeschwindigkeit der Textur, Schraeglage durch Wind, Alpha, seitliches Treiben, Farbe
    private static final float[] FALL = {0, 0.09f, 0.16f, 0.010f, 0.004f, 0.008f, 0.09f};
    private static final float[] SCHRAEG = {0, 1.6f, 0.9f, 4.0f, 6.0f, 2.0f, 1.6f};
    private static final float[] ALPHA = {0, 0.34f, 0.5f, 0.6f, 0.45f, 0.3f, 0.42f};
    // Anteil der Saeulen, in denen es sichtbar faellt (Grundwert, Zuwachs mit der Staerke)
    private static final float[] DICHTE = {0, 0.25f, 0.3f, 0.45f, 0.5f, 0.25f, 0.3f};
    private static final float[] TREIBEN = {0, 0, 0, 0.03f, 0.07f, 0.01f, 0};
    private static final int HIMMEL_LICHT = 15 << 20;

    private WetterRenderer() {}

    private static Identifier id(String name) {
        return new Identifier(Naturkatastrophen.MOD_ID, "textures/umwelt/" + name + ".png");
    }

    public static void render(WorldRenderContext ctx) {
        ClientWorld world = ctx.world();
        if (world == null || WetterClient.zellen().isEmpty()) return;
        Vec3d k = ctx.camera().getPos();
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        float zeit = (world.getTime() % 240000L) + ctx.tickDelta();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        ctx.lightmapTextureManager().enable();
        RenderSystem.setShader(GameRenderer::getParticleProgram);

        decken(m, k, zeit);
        vorhaenge(m, k, zeit);
        // die Staubwand ist viele hundert Bloecke breit: sie soll nicht im normalen Sichtweiten-Nebel verschwinden
        float nebelStart = RenderSystem.getShaderFogStart(), nebelEnde = RenderSystem.getShaderFogEnd();
        if (!WetterClient.nebelAktiv()) {
            RenderSystem.setShaderFogStart(Math.max(nebelStart, 400f));
            RenderSystem.setShaderFogEnd(Math.max(nebelEnde, 900f));
        }
        waende(m, k, zeit);
        HimmelsEffekte.render(m, k, zeit, world, ctx.tickDelta());
        RenderSystem.setShader(GameRenderer::getParticleProgram);
        RenderSystem.setShaderFogStart(nebelStart);
        RenderSystem.setShaderFogEnd(nebelEnde);
        niederschlag(m, k, zeit, world);

        ctx.lightmapTextureManager().disable();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static float glatt(float a, float b, float x) {
        float t = MathHelper.clamp((x - a) / (b - a), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    // ------------------------------------------------------------ Wolkendecken

    private static void decken(Matrix4f m, Vec3d k, float zeit) {
        boolean etwas = false;
        for (WetterClient.Zelle z : WetterClient.zellen()) {
            if (WetterOptik.fuer(z.typ, z.extra).hatDecke() && z.staerke > 0.01f) etwas = true;
        }
        if (!etwas) return;
        RenderSystem.setShaderTexture(0, WOLKEN);
        BufferBuilder bb = Tessellator.getInstance().getBuffer();
        bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
        for (WetterClient.Zelle z : WetterClient.zellen()) {
            WetterOptik o = WetterOptik.fuer(z.typ, z.extra);
            if (!o.hatDecke() || z.staerke <= 0.01f) continue;
            for (int lage = 0; lage < 2; lage++) deckeLage(bb, m, k, z, o, zeit, lage);
        }
        Tessellator.getInstance().draw();
    }

    private static void deckeLage(BufferBuilder bb, Matrix4f m, Vec3d k, WetterClient.Zelle z, WetterOptik o, float zeit, int lage) {
        float radius = z.radius * 1.15f;
        int ringe = 16, segmente = 56;
        for (int i = 0; i < ringe; i++) {
            float r0 = radius * i / ringe, r1 = radius * (i + 1) / ringe;
            for (int j = 0; j < segmente; j++) {
                float w0 = (float) (j * Math.PI * 2 / segmente), w1 = (float) ((j + 1) * Math.PI * 2 / segmente);
                deckPunkt(bb, m, k, z, o, zeit, lage, r0, w0, radius);
                deckPunkt(bb, m, k, z, o, zeit, lage, r1, w0, radius);
                deckPunkt(bb, m, k, z, o, zeit, lage, r1, w1, radius);
                deckPunkt(bb, m, k, z, o, zeit, lage, r0, w1, radius);
            }
        }
    }

    private static void deckPunkt(BufferBuilder bb, Matrix4f m, Vec3d k, WetterClient.Zelle z, WetterOptik o, float zeit,
                                  int lage, float r, float w, float radius) {
        double wx = z.x + MathHelper.cos(w) * r, wz = z.z + MathHelper.sin(w) * r;
        float basis = (float) Math.max(lage == 0 ? 168 : 150, k.y + (lage == 0 ? 55 : 38));
        float y = basis;
        float rel = r / radius;
        boolean hurrikan = z.typ == WetterTyp.HURRIKAN;
        if (z.typ == WetterTyp.SUPERZELLE && rel < 0.3f) {
            float t = 1 - rel / 0.3f;
            y -= 22 * t * t; // tief haengende, rotierende Wolkenbasis (Mesozyklone)
        }
        float a = o.deckAlpha() * z.staerke * (1 - glatt(0.72f, 1f, rel)) * (lage == 0 ? 1f : 0.55f);
        float u, v;
        if (hurrikan) {
            float auge = Math.max(8, z.extra);
            a *= glatt(auge * 0.7f, auge * 1.25f, r);
            y += 10 * glatt(auge * 1.1f, auge * 1.7f, r) * (1 - glatt(auge * 2f, auge * 4f, r)); // Augenwand
            double phi = w - zeit * 0.0012 * (lage + 1) + Math.log(r + 8) * 1.7;
            u = (float) (phi / (Math.PI * 2) * 6);
            v = r / 75f + lage * 0.37f;
        } else {
            float skala = lage == 0 ? 120f : 70f;
            u = (float) ((wx - zeit * z.windX * 0.5 * (lage + 1)) / skala);
            v = (float) ((wz - zeit * z.windZ * 0.5 * (lage + 1)) / skala);
            if (z.typ == WetterTyp.SUPERZELLE) {
                // die Wolkenbasis dreht sich langsam
                double phi = w - zeit * 0.002;
                u = (float) (u * 0.5 + Math.cos(phi) * r / skala);
                v = (float) (v * 0.5 + Math.sin(phi) * r / skala);
            }
        }
        float hell = lage == 0 ? 1f : 1.18f;
        float[] f = WetterClient.deckFarbe();
        float cr = MathHelper.lerp(0.5f, o.deckR(), f[0]) * hell, cg = MathHelper.lerp(0.5f, o.deckG(), f[1]) * hell,
                cb = MathHelper.lerp(0.5f, o.deckB(), f[2]) * hell;
        bb.vertex(m, (float) (wx - k.x), (float) (y - k.y), (float) (wz - k.z)).texture(u, v).color(cr, cg, cb, a)
                .light(HIMMEL_LICHT).next();
    }

    // ------------------------------------------------------------ Regenvorhaenge (ferne Schauer)

    private static boolean hatVorhang(WetterTyp t) {
        return t == WetterTyp.SUPERZELLE || t == WetterTyp.GEWITTER || t == WetterTyp.HURRIKAN
                || t == WetterTyp.HAGEL || t == WetterTyp.STARKREGEN;
    }

    private static float zufall(int h) {
        h ^= h >>> 16;
        h *= 0x7feb352d;
        h ^= h >>> 15;
        h *= 0x846ca68b;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65535f;
    }

    /** Graue Niederschlagsschleier, die aus der Wolkenbasis haengen: man sieht Schauer schon von weitem. */
    private static void vorhaenge(Matrix4f m, Vec3d k, float zeit) {
        boolean etwas = false;
        for (WetterClient.Zelle z : WetterClient.zellen()) if (hatVorhang(z.typ) && z.staerke > 0.05f) etwas = true;
        if (!etwas) return;
        RenderSystem.setShaderTexture(0, VORHANG);
        BufferBuilder bb = Tessellator.getInstance().getBuffer();
        bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
        float oben = (float) Math.max(168, k.y + 55) - 3;
        float unten = (float) k.y - 45;
        for (WetterClient.Zelle z : WetterClient.zellen()) {
            if (!hatVorhang(z.typ) || z.staerke <= 0.05f) continue;
            int n = z.typ == WetterTyp.HURRIKAN ? 12 : 7;
            double wl = Math.sqrt(z.windX * z.windX + z.windZ * z.windZ);
            double zug = wl > 1e-4 ? Math.atan2(z.windZ, z.windX) : 0;
            for (int i = 0; i < n; i++) {
                int h = z.id * 7919 + i * 104729;
                float r1 = zufall(h), r2 = zufall(h + 1), r3 = zufall(h + 2);
                double a;
                if (z.typ == WetterTyp.SUPERZELLE) a = zug - Math.PI / 2 + (r1 - 0.5) * 2.2; // Vorderflanke
                else a = i * Math.PI * 2 / n + r1 * 0.7 + zeit * (z.typ == WetterTyp.HURRIKAN ? 0.0004 : 0.0001);
                double rad = z.radius * (0.28 + 0.55 * r2);
                if (z.typ == WetterTyp.HURRIKAN && rad < z.extra * 1.6) rad = z.extra * 1.6 + r2 * 40; // nicht im Auge
                double cx = z.x + Math.cos(a) * rad, cz = z.z + Math.sin(a) * rad;
                float breite = 20f + 34f * r3;
                float hell = z.typ == WetterTyp.HAGEL ? 0.78f : 0.6f;
                vorhang(bb, m, k, cx, cz, breite, unten, oben, z.staerke, hell, zeit, r1);
            }
        }
        Tessellator.getInstance().draw();
    }

    private static void vorhang(BufferBuilder bb, Matrix4f m, Vec3d k, double cx, double cz, float breite, float unten,
                                float oben, float staerke, float hell, float zeit, float phase) {
        double dx = cx - k.x, dz = cz - k.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < breite * 0.6) return; // mittendrin: dann regnet es um die Kamera herum
        float naehe = glatt(breite * 0.6f, breite * 1.6f, (float) d);
        double sx = -dz / d, sz = dx / d;
        int quer = 8, hoch = 6;
        for (int i = 0; i < quer; i++) {
            for (int j = 0; j < hoch; j++) {
                vorhangPunkt(bb, m, k, cx, cz, sx, sz, breite, unten, oben, i / (float) quer, j / (float) hoch, staerke, hell, zeit, phase, naehe);
                vorhangPunkt(bb, m, k, cx, cz, sx, sz, breite, unten, oben, i / (float) quer, (j + 1) / (float) hoch, staerke, hell, zeit, phase, naehe);
                vorhangPunkt(bb, m, k, cx, cz, sx, sz, breite, unten, oben, (i + 1) / (float) quer, (j + 1) / (float) hoch, staerke, hell, zeit, phase, naehe);
                vorhangPunkt(bb, m, k, cx, cz, sx, sz, breite, unten, oben, (i + 1) / (float) quer, j / (float) hoch, staerke, hell, zeit, phase, naehe);
            }
        }
    }

    private static void vorhangPunkt(BufferBuilder bb, Matrix4f m, Vec3d k, double cx, double cz, double sx, double sz,
                                     float breite, float unten, float oben, float u, float t, float staerke, float hell,
                                     float zeit, float phase, float naehe) {
        float q = u * 2 - 1;
        // unten etwas breiter (der Schauer faechert auf) und leicht im Wind geneigt
        float b = breite * (1f + 0.25f * (1 - t));
        double x = cx + sx * q * b, z = cz + sz * q * b;
        float y = unten + (oben - unten) * t;
        float profil = MathHelper.cos(q * (float) Math.PI / 2);
        profil *= profil;
        float a = 0.5f * staerke * naehe * profil * (0.75f + 0.25f * t) * (1 - glatt(0.9f, 1f, t) * 0.5f);
        float tu = u * breite / 10f + phase * 3, tv = y / 14f + zeit * 0.035f;
        bb.vertex(m, (float) (x - k.x), y - (float) k.y, (float) (z - k.z)).texture(tu, tv)
                .color(hell, hell * 1.02f, hell * 1.05f, a).light(HIMMEL_LICHT).next();
    }

    // ------------------------------------------------------------ Staubwand (Haboob)

    private static void waende(Matrix4f m, Vec3d k, float zeit) {
        waende(m, k, zeit, WetterTyp.SANDSTURM, STAUBWAND);
        waende(m, k, zeit, WetterTyp.BOEENWALZE, WOLKEN);
    }

    private static void waende(Matrix4f m, Vec3d k, float zeit, WetterTyp typ, Identifier textur) {
        boolean etwas = false;
        for (WetterClient.Zelle z : WetterClient.zellen()) if (z.typ == typ && z.staerke > 0.01f) etwas = true;
        if (!etwas) return;
        RenderSystem.setShaderTexture(0, textur);
        BufferBuilder bb = Tessellator.getInstance().getBuffer();
        bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
        for (WetterClient.Zelle z : WetterClient.zellen()) {
            if (z.typ != typ || z.staerke <= 0.01f) continue;
            double richtung = Math.atan2(z.windZ, z.windX);
            for (int lage = 0; lage < 2; lage++) {
                float r = z.radius - lage * 14;
                int seg = 64, hoehen = 10;
                float y0 = (float) k.y - 40, y1 = 235;
                for (int j = 0; j < seg; j++) {
                    for (int i = 0; i < hoehen; i++) {
                        wandPunkt(bb, m, k, z, zeit, lage, r, richtung, j / (float) seg, i / (float) hoehen, y0, y1);
                        wandPunkt(bb, m, k, z, zeit, lage, r, richtung, j / (float) seg, (i + 1) / (float) hoehen, y0, y1);
                        wandPunkt(bb, m, k, z, zeit, lage, r, richtung, (j + 1) / (float) seg, (i + 1) / (float) hoehen, y0, y1);
                        wandPunkt(bb, m, k, z, zeit, lage, r, richtung, (j + 1) / (float) seg, i / (float) hoehen, y0, y1);
                    }
                }
            }
        }
        Tessellator.getInstance().draw();
    }

    private static void wandPunkt(BufferBuilder bb, Matrix4f m, Vec3d k, WetterClient.Zelle z, float zeit, int lage,
                                  float r, double richtung, float s, float t, float y0, float y1) {
        double spanne = Math.toRadians(105);
        double w = richtung - spanne + s * spanne * 2;
        // die Wand ist oben vorgewoelbt und brodelt
        float wulst = 1 + 0.025f * MathHelper.sin((float) (w * 11 + zeit * 0.01)) + 0.03f * t * t;
        double wx = z.x + Math.cos(w) * r * wulst, wz = z.z + Math.sin(w) * r * wulst;
        float y = y0 + (y1 - y0) * t;
        float rand = Math.min(glatt(0f, 0.38f, s), glatt(1f, 0.62f, s));
        float kuppe = 1 - glatt(0.45f + 0.25f * (float) Math.sin(w * 7 + lage * 2) * 0.5f + 0.12f, 1f, t);
        // wo man die Wand von der Seite sieht, wird sie durchsichtig (sonst sieht man harte Glaskanten)
        double vx = wx - k.x, vy = y - k.y, vz = wz - k.z;
        double vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
        float frontal = vl < 1e-3 ? 1f : (float) Math.abs((vx * Math.cos(w) + vz * Math.sin(w)) / vl);
        float a = z.staerke * (lage == 0 ? 1f : 0.8f) * kuppe * rand * glatt(0.08f, 0.5f, frontal);
        float u = (float) (s * spanne * 2 * r / 60.0) + lage * 0.31f;
        float v = y / 55f - zeit * 0.0035f;
        float hell = 0.5f + 0.42f * t + (lage == 1 ? 0.08f : 0f);
        float cr = 0.86f, cg = 0.60f, cb = 0.36f;
        if (z.typ == WetterTyp.BOEENWALZE) {
            // Boeenwalze: dunkelblaugrau, unten heller Regenschleier
            cr = 0.34f + 0.2f * (1 - t);
            cg = 0.38f + 0.2f * (1 - t);
            cb = 0.45f + 0.18f * (1 - t);
            a *= 0.85f + 0.15f * t;
        }
        bb.vertex(m, (float) (wx - k.x), y - (float) k.y, (float) (wz - k.z)).texture(u, v)
                .color(cr * hell, cg * hell, cb * hell, a).light(HIMMEL_LICHT).next();
    }

    // ------------------------------------------------------------ Niederschlag

    private static void niederschlag(Matrix4f m, Vec3d k, float zeit, ClientWorld world) {
        float n = WetterClient.niederschlag();
        int art = WetterClient.niederschlagArt();
        if (n < 0.02f || art <= 0 || art >= NIEDERSCHLAG.length) return;
        MinecraftClient client = MinecraftClient.getInstance();
        int radius = client.options.getGraphicsMode().getValue() == GraphicsMode.FAST ? 7 : 12;
        float wx = WetterClient.windX(), wz = WetterClient.windZ();
        float windLaenge = (float) Math.sqrt(wx * wx + wz * wz);

        RenderSystem.setShaderTexture(0, NIEDERSCHLAG[art]);
        BufferBuilder bb = Tessellator.getInstance().getBuffer();
        bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
        int kx = MathHelper.floor(k.x), ky = MathHelper.floor(k.y), kz = MathHelper.floor(k.z);
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int lage = 0; lage < (art == WetterOptik.REGEN || art == WetterOptik.SAND ? 2 : 1); lage++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 > radius * radius) continue;
                    int x = kx + dx, z = kz + dz;
                    int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                    int yUnten = Math.max(top, ky - radius), yOben = Math.max(top, ky + radius);
                    if (yUnten >= yOben) continue;
                    double cx = x + 0.5 - k.x, cz = z + 0.5 - k.z;
                    double laenge = Math.sqrt(cx * cx + cz * cz);
                    int hash2 = (x * 73856093) ^ (z * 19349663) ^ (lage * 83492791);
                    float auswahl = ((hash2 * hash2 * 15731 + hash2 * 789221) >>> 9 & 0xFFFF) / 65535f;
                    if (auswahl > DICHTE[art] + 0.35f * n) continue;
                    double nx = laenge > 0.01 ? -cz / laenge * 0.5 : 0.5, nz = laenge > 0.01 ? cx / laenge * 0.5 : 0;
                    int hash = (x * 3129871) ^ (z * 116129781) ^ (lage * 7919);
                    float zufall = ((hash * hash * 42317861 + hash * 11) >>> 8 & 0xFFFF) / 65535f;
                    float h = yOben - yUnten;
                    float versatz = Math.min(h * 0.9f, h * windLaenge * SCHRAEG[art]);
                    double ox = windLaenge > 0.001 ? wx / windLaenge * versatz : 0, oz = windLaenge > 0.001 ? wz / windLaenge * versatz : 0;
                    float tempo = FALL[art] * (0.8f + zufall * 0.5f) * (lage == 0 ? 1f : 1.35f);
                    // Texturkoordinate waechst nach oben: damit die Tropfen FALLEN, muss der Versatz mit der Zeit wachsen
                    float vVersatz = zeit * tempo + zufall * 3;
                    float u0 = zufall + zeit * TREIBEN[art] * windLaenge * 3, u1 = u0 + 1;
                    float v0 = yUnten * 0.25f + vVersatz, v1 = yOben * 0.25f + vVersatz;
                    float nah = glatt(1.0f, 4.5f, (float) laenge);
                    float a = ALPHA[art] * n * (1 - d2 / (float) (radius * radius)) * (lage == 0 ? 1f : 0.6f) * (0.2f + 0.8f * nah);
                    pos.set(x, Math.max(top, ky), z);
                    int licht = WorldRenderer.getLightmapCoordinates(world, pos);
                    float rf = art == WetterOptik.SAEURE ? 0.70f : art == WetterOptik.SAND ? 0.95f : art == WetterOptik.ASCHE ? 0.45f : art == WetterOptik.REGEN ? 0.78f : 0.92f;
                    float gf = art == WetterOptik.SAEURE ? 0.86f : art == WetterOptik.SAND ? 0.78f : art == WetterOptik.ASCHE ? 0.43f : art == WetterOptik.REGEN ? 0.80f : 0.94f;
                    float bf = art == WetterOptik.SAEURE ? 0.30f : art == WetterOptik.SAND ? 0.55f : art == WetterOptik.ASCHE ? 0.42f : art == WetterOptik.REGEN ? 0.83f : 0.97f;
                    float yu = (float) (yUnten - k.y), yo = (float) (yOben - k.y);
                    bb.vertex(m, (float) (cx - nx), yu, (float) (cz - nz)).texture(u0, v0).color(rf, gf, bf, a).light(licht).next();
                    bb.vertex(m, (float) (cx + nx), yu, (float) (cz + nz)).texture(u1, v0).color(rf, gf, bf, a).light(licht).next();
                    bb.vertex(m, (float) (cx + nx + ox), yo, (float) (cz + nz + oz)).texture(u1, v1).color(rf, gf, bf, a).light(licht).next();
                    bb.vertex(m, (float) (cx - nx + ox), yo, (float) (cz - nz + oz)).texture(u0, v1).color(rf, gf, bf, a).light(licht).next();
                }
            }
        }
        Tessellator.getInstance().draw();
    }
}
