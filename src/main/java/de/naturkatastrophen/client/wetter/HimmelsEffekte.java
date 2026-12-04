package de.naturkatastrophen.client.wetter;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Was am Himmel passiert: die anschwellende und explodierende Sonne, Polarlichter beim Sonnensturm, der rote
 * Blutmond der Zombie-Invasion - und der Heuschreckenschwarm als tausende Teilchen.
 */
public final class HimmelsEffekte {
    private static final Identifier GLANZ = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/glanz.png");
    private static final Identifier POLAR = new Identifier(Naturkatastrophen.MOD_ID, "textures/umwelt/polarlicht.png");
    private static final Identifier MOND = new Identifier(Naturkatastrophen.MOD_ID, "textures/umwelt/blutmond.png");
    private static final Identifier NEBEL = new Identifier(Naturkatastrophen.MOD_ID, "textures/umwelt/supernova.png");
    private static final Identifier SCHEIBE = new Identifier(Naturkatastrophen.MOD_ID, "textures/umwelt/sonnenscheibe.png");
    private static final Identifier WEISS = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/weiss.png");
    private static final Identifier SCHWEIF = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/meteor_schweif.png");
    private static final int HELL = 15 << 20 | 15 << 4;
    private static final float WEIT = 420f;

    private HimmelsEffekte() {}

    public static void render(Matrix4f m, Vec3d k, float zeit, ClientWorld world, float tickDelta) {
        float nebelStart = RenderSystem.getShaderFogStart(), nebelEnde = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(5000f);
        RenderSystem.setShaderFogEnd(9000f);
        for (WetterClient.Zelle z : WetterClient.zellen()) {
            if (z.staerke <= 0.01f) continue;
            if (z.typ == WetterTyp.SONNE) sonne(m, z, world, tickDelta);
            else if (z.typ == WetterTyp.POLARLICHT) polarlicht(m, k, zeit, z.staerke);
            else if (z.typ == WetterTyp.BLUTMOND) blutmond(m, WetterClient.einfluss(z, k.x, k.z));
        }
        riesenmeteore(m, k, world, tickDelta);
        RenderSystem.setShaderFogStart(nebelStart);
        RenderSystem.setShaderFogEnd(nebelEnde);
        RenderSystem.defaultBlendFunc();
    }

    private static void additiv() {
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
    }

    /** Ein zur Kamera gedrehtes Quadrat in Richtung dir, Groesse als Winkel (Grad). */
    private static void scheibe(BufferBuilder bb, Matrix4f m, Vector3f dir, float winkelGrad, float r, float g, float b, float a) {
        Vector3f c = new Vector3f(dir).mul(WEIT);
        Vector3f rechts = new Vector3f(dir).cross(0, 1, 0);
        if (rechts.lengthSquared() < 1e-4f) rechts.set(1, 0, 0);
        rechts.normalize();
        Vector3f hoch = new Vector3f(rechts).cross(dir).normalize();
        float s = WEIT * (float) Math.tan(Math.toRadians(Math.min(80, winkelGrad)));
        rechts.mul(s);
        hoch.mul(s);
        bb.vertex(m, c.x - rechts.x - hoch.x, c.y - rechts.y - hoch.y, c.z - rechts.z - hoch.z).texture(0, 1).color(r, g, b, a).light(HELL).next();
        bb.vertex(m, c.x + rechts.x - hoch.x, c.y + rechts.y - hoch.y, c.z + rechts.z - hoch.z).texture(1, 1).color(r, g, b, a).light(HELL).next();
        bb.vertex(m, c.x + rechts.x + hoch.x, c.y + rechts.y + hoch.y, c.z + rechts.z + hoch.z).texture(1, 0).color(r, g, b, a).light(HELL).next();
        bb.vertex(m, c.x - rechts.x + hoch.x, c.y - rechts.y + hoch.y, c.z - rechts.z + hoch.z).texture(0, 0).color(r, g, b, a).light(HELL).next();
    }

    private static void sonne(Matrix4f m, WetterClient.Zelle z, ClientWorld world, float tickDelta) {
        float e = z.extra;
        float w = world.getSkyAngleRadians(tickDelta);
        Vector3f dir = new Vector3f(-MathHelper.sin(w), MathHelper.cos(w), 0).normalize();
        BufferBuilder bb = Tessellator.getInstance().getBuffer();
        if (e < 2f) {
            // Sonne blaeht sich auf: weiss -> gelb -> orange -> tiefrot, dann der Riesenblitz
            float t = e < 1 ? e : 1 + (e - 1);
            float groesse = e < 1 ? MathHelper.lerp(e * e, 4f, 26f) : MathHelper.lerp(e - 1, 26f, 75f);
            float r = 1f, g = e < 1 ? MathHelper.lerp(e, 0.95f, 0.45f) : MathHelper.lerp(e - 1, 0.45f, 0.9f);
            float b = e < 1 ? MathHelper.lerp(e, 0.8f, 0.12f) : MathHelper.lerp(e - 1, 0.12f, 0.7f);
            RenderSystem.setShaderTexture(0, GLANZ);
            additiv();
            bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
            float flacker = 0.9f + 0.1f * MathHelper.sin(world.getTime() * 0.7f + tickDelta);
            scheibe(bb, m, dir, groesse * 2.6f * flacker, r, g * 0.8f, b * 0.6f, 0.5f * z.staerke);
            scheibe(bb, m, dir, groesse * flacker, r, g, b, z.staerke);
            Tessellator.getInstance().draw();
            // runde, gleissende Sonnenscheibe (deckt die eckige Minecraft-Sonne ab)
            RenderSystem.setShaderTexture(0, SCHEIBE);
            bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
            scheibe(bb, m, dir, Math.max(14f, groesse * 0.5f), 1f, MathHelper.lerp(Math.min(1, e), 0.97f, 0.8f),
                    MathHelper.lerp(Math.min(1, e), 0.85f, 0.5f), z.staerke);
            Tessellator.getInstance().draw();
        } else {
            // die Sonne ist weg: schwarzer Fleck, darum ein expandierender roter Gasnebel
            float t = e - 2;
            float nebel = MathHelper.lerp(Math.min(1, t), 14f, 42f);
            float a = z.staerke * (e < 3 ? 1f : Math.max(0, 1 - (e - 3)));
            RenderSystem.defaultBlendFunc();
            // die Minecraft-Sonne verschwindet hinter einem schwarzen Fleck
            RenderSystem.setShaderTexture(0, SCHEIBE);
            bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
            scheibe(bb, m, dir, 16f, 0.02f, 0f, 0.01f, Math.min(1f, a * 1.5f));
            Tessellator.getInstance().draw();
            RenderSystem.setShaderTexture(0, NEBEL);
            additiv();
            bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
            scheibe(bb, m, dir, nebel, 1f, 0.45f, 0.35f, 0.9f * a);
            scheibe(bb, m, dir, nebel * 0.6f, 0.6f, 0.5f, 1f, 0.5f * a);
            Tessellator.getInstance().draw();
        }
    }

    private static void polarlicht(Matrix4f m, Vec3d k, float zeit, float staerke) {
        RenderSystem.setShaderTexture(0, POLAR);
        additiv();
        BufferBuilder bb = Tessellator.getInstance().getBuffer();
        bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
        float y0 = (float) (Math.max(150, k.y + 70) - k.y), y1 = y0 + 110;
        int baender = 5, teile = 48;
        for (int i = 0; i < baender; i++) {
            float abstand = 150 + i * 55;
            float laenge = 520 + i * 60;
            float phase = i * 1.7f;
            float hell = staerke * (i % 2 == 0 ? 0.85f : 0.6f);
            for (int j = 0; j < teile; j++) {
                float s0 = j / (float) teile, s1 = (j + 1) / (float) teile;
                float x0 = (s0 - 0.5f) * laenge, x1 = (s1 - 0.5f) * laenge;
                float z0 = -abstand + 38 * MathHelper.sin(s0 * 7 + zeit * 0.006f + phase) + 14 * MathHelper.sin(s0 * 19 - zeit * 0.011f);
                float z1 = -abstand + 38 * MathHelper.sin(s1 * 7 + zeit * 0.006f + phase) + 14 * MathHelper.sin(s1 * 19 - zeit * 0.011f);
                float rand0 = MathHelper.sin(s0 * (float) Math.PI), rand1 = MathHelper.sin(s1 * (float) Math.PI);
                float f0 = hell * rand0 * (0.6f + 0.4f * MathHelper.sin(s0 * 23 + zeit * 0.03f + phase));
                float f1 = hell * rand1 * (0.6f + 0.4f * MathHelper.sin(s1 * 23 + zeit * 0.03f + phase));
                float u0 = s0 * 6 + i * 0.3f, u1 = s1 * 6 + i * 0.3f;
                float h0 = y1 + 25 * MathHelper.sin(s0 * 5 + phase), h1 = y1 + 25 * MathHelper.sin(s1 * 5 + phase);
                bb.vertex(m, x0, y0, z0).texture(u0, 1).color(1f, 1f, 1f, f0).light(HELL).next();
                bb.vertex(m, x1, y0, z1).texture(u1, 1).color(1f, 1f, 1f, f1).light(HELL).next();
                bb.vertex(m, x1, h1, z1 - 20).texture(u1, 0).color(1f, 1f, 1f, f1).light(HELL).next();
                bb.vertex(m, x0, h0, z0 - 20).texture(u0, 0).color(1f, 1f, 1f, f0).light(HELL).next();
            }
        }
        Tessellator.getInstance().draw();
    }

    private static void blutmond(Matrix4f m, float staerke) {
        if (staerke < 0.02f) return;
        Vector3f dir = new Vector3f(0.55f, 0.42f, -0.72f).normalize();
        BufferBuilder bb = Tessellator.getInstance().getBuffer();
        RenderSystem.setShaderTexture(0, GLANZ);
        additiv();
        bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
        scheibe(bb, m, dir, 16f, 0.8f, 0.12f, 0.05f, 0.6f * staerke);
        Tessellator.getInstance().draw();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, MOND);
        bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
        scheibe(bb, m, dir, 5.5f, 1f, 1f, 1f, staerke);
        Tessellator.getInstance().draw();
    }

    /** Der Riesenmeteor: gleissender Feuerball mit Schweif, der auch durch Dunst und Nebel hindurch zu sehen ist. */
    private static void riesenmeteore(Matrix4f m, Vec3d k, ClientWorld world, float tickDelta) {
        for (net.minecraft.entity.Entity e : world.getEntities()) {
            if (!(e instanceof de.naturkatastrophen.entity.MeteorEntity me) || me.getGroesse() < 3f) continue;
            Vec3d p = me.getLerpedPos(tickDelta).subtract(k);
            double d = p.length();
            if (d < 1) continue;
            float g = 1.5f + me.getGroesse() * 3f;
            Vector3f c = new Vector3f((float) p.x, (float) p.y, (float) p.z);
            float s = (float) Math.max(g * 3.6, d * 0.07);
            float flacker = 0.92f + 0.08f * MathHelper.sin((me.age + tickDelta) * 1.3f);
            additiv();
            // Schweif entgegen der Flugrichtung
            Vec3d v = me.getVelocity();
            Vector3f hinten = v.lengthSquared() < 1e-6 ? new Vector3f(0, 1, 0)
                    : new Vector3f((float) -v.x, (float) -v.y, (float) -v.z).normalize();
            Vector3f blick = new Vector3f(c).negate().normalize();
            Vector3f seite = new Vector3f(hinten).cross(blick);
            if (seite.lengthSquared() < 1e-6f) seite.set(1, 0, 0);
            seite.normalize();
            BufferBuilder bb = Tessellator.getInstance().getBuffer();
            RenderSystem.setShaderTexture(0, SCHWEIF);
            bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
            float laenge = Math.max(g * 30f, s * 9f);
            int teile = 12;
            for (int lage = 0; lage < 2; lage++)
            for (int i = 0; i < teile; i++) {
                float t0 = i / (float) teile, t1 = (i + 1) / (float) teile;
                float b0 = s * 0.9f * (1 - 0.55f * t0), b1 = s * 0.9f * (1 - 0.55f * t1);
                Vector3f a0 = new Vector3f(hinten).mul(laenge * t0).add(c), a1 = new Vector3f(hinten).mul(laenge * t1).add(c);
                bandEcke(bb, m, a0, seite, -b0, 0, t0);
                bandEcke(bb, m, a0, seite, b0, 1, t0);
                bandEcke(bb, m, a1, seite, b1, 1, t1);
                bandEcke(bb, m, a1, seite, -b1, 0, t1);
            }
            Tessellator.getInstance().draw();
            // Feuerball
            RenderSystem.setShaderTexture(0, GLANZ);
            bb.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_LIGHT);
            punkt(bb, m, c, s * 3.2f * flacker, 1f, 0.45f, 0.15f, 0.55f);
            punkt(bb, m, c, s * 1.4f * flacker, 1f, 0.75f, 0.4f, 1f);
            punkt(bb, m, c, s * 0.6f, 1f, 1f, 0.9f, 1f);
            Tessellator.getInstance().draw();
            RenderSystem.defaultBlendFunc();
        }
    }

    private static void bandEcke(BufferBuilder bb, Matrix4f m, Vector3f a, Vector3f seite, float b, float u, float v) {
        bb.vertex(m, a.x + seite.x * b, a.y + seite.y * b, a.z + seite.z * b).texture(u, v).color(1f, 0.9f, 0.7f, 1f).light(HELL).next();
    }

    /** Zur Kamera gedrehtes Quadrat an einer Stelle (relativ zur Kamera). */
    private static void punkt(BufferBuilder bb, Matrix4f m, Vector3f c, float s, float r, float g, float b, float a) {
        Vector3f dir = new Vector3f(c).normalize();
        Vector3f rechts = new Vector3f(dir).cross(0, 1, 0);
        if (rechts.lengthSquared() < 1e-4f) rechts.set(1, 0, 0);
        rechts.normalize().mul(s);
        Vector3f hoch = new Vector3f(rechts).cross(dir).normalize().mul(s);
        bb.vertex(m, c.x - rechts.x - hoch.x, c.y - rechts.y - hoch.y, c.z - rechts.z - hoch.z).texture(0, 1).color(r, g, b, a).light(HELL).next();
        bb.vertex(m, c.x + rechts.x - hoch.x, c.y + rechts.y - hoch.y, c.z + rechts.z - hoch.z).texture(1, 1).color(r, g, b, a).light(HELL).next();
        bb.vertex(m, c.x + rechts.x + hoch.x, c.y + rechts.y + hoch.y, c.z + rechts.z + hoch.z).texture(1, 0).color(r, g, b, a).light(HELL).next();
        bb.vertex(m, c.x - rechts.x + hoch.x, c.y - rechts.y + hoch.y, c.z - rechts.z + hoch.z).texture(0, 0).color(r, g, b, a).light(HELL).next();
    }

    /** Heuschreckenschwarm: tausende Insekten um die Kamera, wenn sie im Schwarm ist. */
    public static void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        if (world == null || client.isPaused() || client.gameRenderer == null) return;
        Vec3d k = client.gameRenderer.getCamera().getPos();
        Random r = world.getRandom();
        int stufe = client.options.getParticles().getValue().getId();
        float menge = stufe == 0 ? 1f : stufe == 1 ? 0.5f : 0.15f;
        for (WetterClient.Zelle z : WetterClient.zellen()) {
            if (z.typ != WetterTyp.SCHWARM || z.staerke < 0.02f) continue;
            double dx = k.x - z.x, dz = k.z - z.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > z.radius + 140) continue;
            int n = Math.round(70 * z.staerke * menge);
            for (int i = 0; i < n; i++) {
                double x, y, zz;
                if (d < z.radius && i % 2 == 0) {
                    // dicht um die Kamera
                    x = k.x + r.nextGaussian() * 9;
                    zz = k.z + r.nextGaussian() * 9;
                    y = k.y + r.nextGaussian() * 4;
                } else {
                    double a = r.nextDouble() * Math.PI * 2, rr = Math.sqrt(r.nextDouble()) * z.radius;
                    x = z.x + Math.cos(a) * rr;
                    zz = z.z + Math.sin(a) * rr;
                    int boden = world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(x), MathHelper.floor(zz));
                    double kern = 1 - rr / z.radius;
                    y = boden + 1 + r.nextDouble() * (6 + 18 * kern);
                }
                world.addParticle(ModPartikel.HEUSCHRECKE, true, x, y, zz, z.windX * 0.6 + r.nextGaussian() * 0.15,
                        r.nextGaussian() * 0.05, z.windZ * 0.6 + r.nextGaussian() * 0.15);
            }
        }
    }
}
