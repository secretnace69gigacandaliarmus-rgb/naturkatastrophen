package de.naturkatastrophen.client;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.TornadoEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Zeichnet den Tornado als 3D-Trichter aus mehreren, gegeneinander rotierenden Wolkenhuellen, je nach Form:
 * Seil, Kegel, Keil, Mehrfachwirbel (mit kreisenden Saugwirbeln), Wasserhose oder Feuerwirbel.
 */
public class TornadoRenderer extends EntityRenderer<TornadoEntity> {
    private static final Identifier TRICHTER = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/tornado.png");
    private static final Identifier FEUER = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/feuer.png");
    private static final Identifier DECKE = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/wolkendecke.png");
    private static final int RINGE = 34;
    private static final int SEGMENTE = 40;
    private static final float ZWEI_PI = (float) (Math.PI * 2);
    private static final int VOLL_HELL = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    // Kamera relativ zum Tornado (fuer weiche Silhouetten); der Renderer laeuft nur im Render-Thread
    private float kx, ky, kz;

    /** Eine Huelle: Radiusfaktor, Deckkraft, Farbe, Drehtempo, Texturwiederholung, sichtbar bis Hoehe t. */
    private record Huelle(float faktor, float alpha, float r, float g, float b, float dreh, int uWdh, float bis) {}

    private interface Achse {
        void versatz(float t, float[] aus);
    }

    private interface Radius {
        float r(float t);
    }

    public TornadoRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.shadowRadius = 0f;
    }

    @Override
    public boolean shouldRender(TornadoEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(TornadoEntity entity) {
        return TRICHTER;
    }

    private static Huelle[] huellen(int form) {
        return switch (form) {
            case TornadoEntity.SEIL -> new Huelle[]{
                    new Huelle(0.85f, 1.0f, 0.55f, 0.55f, 0.58f, 0.07f, 2, 1f),
                    new Huelle(1.35f, 0.42f, 0.68f, 0.68f, 0.71f, 0.05f, 2, 1f)};
            case TornadoEntity.KEIL -> new Huelle[]{
                    new Huelle(0.86f, 1.0f, 0.21f, 0.21f, 0.23f, 0.035f, 3, 1f),
                    new Huelle(1.0f, 0.93f, 0.29f, 0.29f, 0.31f, 0.026f, 4, 1f),
                    new Huelle(1.16f, 0.6f, 0.38f, 0.37f, 0.38f, 0.018f, 4, 1f)};
            case TornadoEntity.MEHRFACH -> new Huelle[]{
                    new Huelle(1.0f, 0.55f, 0.40f, 0.40f, 0.43f, 0.03f, 3, 1f),
                    new Huelle(1.2f, 0.35f, 0.48f, 0.48f, 0.50f, 0.02f, 3, 1f)};
            case TornadoEntity.WASSERHOSE -> new Huelle[]{
                    new Huelle(0.85f, 0.9f, 0.74f, 0.78f, 0.84f, 0.07f, 2, 1f),
                    new Huelle(1.35f, 0.4f, 0.84f, 0.87f, 0.92f, 0.05f, 2, 1f)};
            case TornadoEntity.STAUBTEUFEL -> new Huelle[]{
                    new Huelle(0.9f, 0.62f, 0.74f, 0.60f, 0.44f, 0.06f, 2, 1f),
                    new Huelle(1.35f, 0.3f, 0.80f, 0.67f, 0.50f, 0.045f, 2, 1f)};
            case TornadoEntity.FEUER -> new Huelle[]{
                    new Huelle(1.3f, 0.22f, 0.24f, 0.21f, 0.2f, 0.03f, 2, 1f)};
            default -> new Huelle[]{
                    new Huelle(0.80f, 1.0f, 0.30f, 0.30f, 0.32f, 0.05f, 2, 1f),
                    new Huelle(1.0f, 0.88f, 0.40f, 0.40f, 0.42f, 0.034f, 3, 1f),
                    new Huelle(1.25f, 0.5f, 0.52f, 0.52f, 0.54f, 0.022f, 3, 1f)};
        };
    }

    @Override
    public void render(TornadoEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        float s = entity.getStaerke(tickDelta);
        if (s < 0.01f) return;
        int form = entity.getForm();
        float g = entity.getGroesse();
        float zeit = entity.age + tickDelta;
        float hoehe = TornadoEntity.hoehe(form);
        float unten = 1f - MathHelper.clamp(s * 1.5f, 0f, 1f); // Trichter senkt sich aus der Wolke

        net.minecraft.util.math.Vec3d kam = this.dispatcher.camera.getPos().subtract(entity.getLerpedPos(tickDelta));
        kx = (float) kam.x;
        ky = (float) kam.y;
        kz = (float) kam.z;
        MatrixStack.Entry eintrag = matrices.peek();
        Matrix4f pos = eintrag.getPositionMatrix();
        Matrix3f nrm = eintrag.getNormalMatrix();
        Achse hauptachse = (t, aus) -> {
            aus[0] = TornadoEntity.versatzX(t, zeit, form);
            aus[1] = TornadoEntity.versatzZ(t, zeit, form);
        };
        Radius hauptradius = t -> TornadoEntity.trichterRadius(t, s, form, g);

        // Feuerwirbel: leuchtende Flammenhuellen
        if (form == TornadoEntity.FEUER) {
            VertexConsumer feuer = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(FEUER));
            huelle(feuer, pos, nrm, zeit, unten, hoehe, hauptachse, hauptradius,
                    new Huelle(0.42f, 1.0f, 1.0f, 0.95f, 0.7f, 0.13f, 2, 0.7f), VOLL_HELL);
            huelle(feuer, pos, nrm, zeit, unten, hoehe, hauptachse, hauptradius,
                    new Huelle(0.7f, 0.95f, 1.0f, 0.85f, 0.45f, 0.10f, 2, 0.85f), VOLL_HELL);
            huelle(feuer, pos, nrm, zeit, unten, hoehe, hauptachse, hauptradius,
                    new Huelle(1.0f, 0.75f, 1.0f, 0.5f, 0.15f, 0.07f, 3, 0.7f), VOLL_HELL);
        }

        VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(TRICHTER));
        for (Huelle h : huellen(form)) huelle(vc, pos, nrm, zeit, unten, hoehe, hauptachse, hauptradius, h, light);

        // Mehrfachwirbel: Saugwirbel kreisen um das Zentrum
        if (form == TornadoEntity.MEHRFACH) {
            int anzahl = 4;
            for (int i = 0; i < anzahl; i++) {
                final int n = i;
                Achse sub = (t, aus) -> {
                    float w = zeit * 0.07f + n * ZWEI_PI / anzahl + t * 1.3f;
                    float r = TornadoEntity.trichterRadius(t, s, form, g) * 0.55f;
                    aus[0] = TornadoEntity.versatzX(t, zeit, form) + MathHelper.cos(w) * r;
                    aus[1] = TornadoEntity.versatzZ(t, zeit, form) + MathHelper.sin(w) * r;
                };
                Radius subR = t -> (0.6f + 0.9f * s) * g * (1f + t * 2.2f);
                huelle(vc, pos, nrm, zeit, unten, hoehe, sub, subR, new Huelle(1f, 0.95f, 0.33f, 0.33f, 0.35f, 0.09f, 2, 0.75f), light);
            }
        }

        if (unten < 0.05f) staubkragen(vertexConsumers, pos, nrm, zeit, s, form, g, light);
        if (form != TornadoEntity.FEUER && form != TornadoEntity.STAUBTEUFEL) { // Feuerwirbel und Staubteufel haengen nicht an einer Gewitterwolke
            VertexConsumer dc = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(DECKE));
            double tornadoY = MathHelper.lerp(tickDelta, entity.prevY, entity.getY());
            wolkendecke(dc, pos, zeit, s, form, g, hoehe, tornadoY, this.dispatcher.camera.getPos().y, light);
        }
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    private void huelle(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float zeit, float unten, float hoehe,
                        Achse achse, Radius radius, Huelle h, int licht) {
        float[] a0 = new float[2], a1 = new float[2];
        for (int i = 0; i < RINGE; i++) {
            float t0 = i / (float) RINGE, t1 = (i + 1) / (float) RINGE;
            if (t1 < unten || t0 > h.bis()) continue;
            achse.versatz(t0, a0);
            achse.versatz(t1, a1);
            float r0 = radius.r(t0), r1 = radius.r(t1);
            for (int j = 0; j < SEGMENTE; j++) {
                float w0 = j / (float) SEGMENTE * ZWEI_PI, w1 = (j + 1) / (float) SEGMENTE * ZWEI_PI;
                ecke(vc, pos, nrm, t0, w0, a0, r0, zeit, unten, hoehe, h, licht);
                ecke(vc, pos, nrm, t1, w0, a1, r1, zeit, unten, hoehe, h, licht);
                ecke(vc, pos, nrm, t1, w1, a1, r1, zeit, unten, hoehe, h, licht);
                ecke(vc, pos, nrm, t0, w1, a0, r0, zeit, unten, hoehe, h, licht);
            }
        }
    }

    private void ecke(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float t, float w, float[] achse, float radius,
                      float zeit, float unten, float hoehe, Huelle h, int licht) {
        float beule = 1f + 0.07f * MathHelper.sin(w * 3f + zeit * 0.11f + t * 9f)
                + 0.04f * MathHelper.sin(w * 5f - zeit * 0.07f + t * 4f);
        float r = radius * h.faktor() * beule;
        float x = achse[0] + MathHelper.cos(w) * r;
        float z = achse[1] + MathHelper.sin(w) * r;
        float y = t * hoehe;
        float u = w / ZWEI_PI * h.uWdh() - zeit * h.dreh() * (1f + (1f - t) * 1.8f);
        float v = t * 2.5f - zeit * 0.006f;
        float a = h.alpha() * MathHelper.clamp((t - unten) / 0.08f, 0f, 1f) * (1f - glatt(0.72f, 1f, t))
                * (h.bis() < 1f ? 1f - glatt(h.bis() - 0.15f, h.bis(), t) : 1f);
        a *= 0.18f + 0.82f * frontal(x, y, z, MathHelper.cos(w), 0f, MathHelper.sin(w));
        float braun = 1f - glatt(0.02f, 0.2f, t);
        float rr = h.r() * (1f + 0.15f * braun), gg = h.g() * (1f + 0.04f * braun), bb = h.b() * (1.04f - 0.12f * braun);
        vc.vertex(pos, x, y, z).color(Math.min(1f, rr), Math.min(1f, gg), Math.min(1f, bb), a).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(licht).normal(nrm, MathHelper.cos(w), 0f, MathHelper.sin(w)).next();
    }

    /** Breiter, wirbelnder Truemmer-, Gischt- oder Glutkragen am Boden. */
    private void staubkragen(VertexConsumerProvider vcp, Matrix4f pos, Matrix3f nrm, float zeit, float s, int form, float g, int licht) {
        float skala = switch (form) {
            case TornadoEntity.KEIL -> 1.9f;
            case TornadoEntity.MEHRFACH -> 1.4f;
            case TornadoEntity.SEIL -> 0.6f;
            case TornadoEntity.WASSERHOSE -> 0.9f;
            default -> 1f;
        } * g;
        float cr, cg, cb;
        VertexConsumer vc;
        int l = licht;
        if (form == TornadoEntity.FEUER) {
            vc = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(FEUER));
            cr = 1f; cg = 0.55f; cb = 0.2f;
            l = VOLL_HELL;
        } else {
            vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(TRICHTER));
            if (form == TornadoEntity.WASSERHOSE) { cr = 0.9f; cg = 0.93f; cb = 0.97f; }
            else if (form == TornadoEntity.STAUBTEUFEL) { cr = 0.78f; cg = 0.64f; cb = 0.46f; }
            else { cr = 0.50f; cg = 0.44f; cb = 0.37f; }
        }
        int ringe = 6;
        float hoehe = 7f * s * Math.max(1f, skala * 0.8f);
        for (int lage = 0; lage < 2; lage++) {
            float rBasis = (5.5f + 3.5f * s) * skala * (lage == 0 ? 0.8f : 1.15f);
            float alphaBasis = lage == 0 ? 0.62f : 0.35f;
            for (int i = 0; i < ringe; i++) {
                float t0 = i / (float) ringe, t1 = (i + 1) / (float) ringe;
                for (int j = 0; j < SEGMENTE; j++) {
                    float w0 = j / (float) SEGMENTE * ZWEI_PI, w1 = (j + 1) / (float) SEGMENTE * ZWEI_PI;
                    kragenEcke(vc, pos, nrm, t0, w0, zeit, rBasis, hoehe, alphaBasis, lage, l, cr, cg, cb);
                    kragenEcke(vc, pos, nrm, t1, w0, zeit, rBasis, hoehe, alphaBasis, lage, l, cr, cg, cb);
                    kragenEcke(vc, pos, nrm, t1, w1, zeit, rBasis, hoehe, alphaBasis, lage, l, cr, cg, cb);
                    kragenEcke(vc, pos, nrm, t0, w1, zeit, rBasis, hoehe, alphaBasis, lage, l, cr, cg, cb);
                }
            }
        }
    }

    private void kragenEcke(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float t, float w, float zeit, float rBasis,
                            float hoehe, float alphaBasis, int lage, int licht, float cr, float cg, float cb) {
        float beule = 1f + 0.12f * MathHelper.sin(w * 4f + zeit * 0.13f + lage) + 0.06f * MathHelper.sin(w * 7f - zeit * 0.2f);
        float r = rBasis * (1f - 0.35f * t) * beule;
        float x = MathHelper.cos(w) * r, z = MathHelper.sin(w) * r, y = t * hoehe;
        float u = w / ZWEI_PI * 3f - zeit * 0.07f;
        float v = t * 0.8f + lage * 0.5f - zeit * 0.01f;
        float a = alphaBasis * (1f - glatt(0.4f, 1f, t)) * MathHelper.clamp(t / 0.1f, 0.3f, 1f);
        vc.vertex(pos, x, y, z).color(cr, cg, cb, a).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(licht).normal(nrm, MathHelper.cos(w), 0f, MathHelper.sin(w)).next();
    }

    /**
     * Wandwolke und Mesozyklone: eine dunkle, langsam rotierende Wolkenglocke, die den Trichter oben mit der
     * Gewitterwolkendecke verbindet (die Decke liegt bei y = max(168, Kamera + 55), siehe WetterRenderer).
     */
    private void wolkendecke(VertexConsumer vc, Matrix4f pos, float zeit, float s, int form, float g, float hoehe,
                             double tornadoY, double kameraY, int licht) {
        int ringe = 12;
        float maxR = (62f + 10f * s) * (form == TornadoEntity.KEIL ? 1.3f : 1f) * Math.max(1f, g);
        float oben = (float) (Math.max(168.0, kameraY + 55.0) - tornadoY);
        float ox = TornadoEntity.versatzX(1f, zeit, form), oz = TornadoEntity.versatzZ(1f, zeit, form);
        float rTop = TornadoEntity.trichterRadius(1f, s, form, g);
        float hell = form == TornadoEntity.FEUER ? 0.16f : form == TornadoEntity.WASSERHOSE ? 0.34f : 0.24f;
        for (int k = 0; k < ringe; k++) {
            float r0 = k / (float) ringe, r1 = (k + 1) / (float) ringe;
            for (int j = 0; j < SEGMENTE; j++) {
                float w0 = j / (float) SEGMENTE * ZWEI_PI, w1 = (j + 1) / (float) SEGMENTE * ZWEI_PI;
                deckenEcke(vc, pos, r0, w0, rTop, maxR, ox, oz, zeit, s, hoehe, oben, hell, licht);
                deckenEcke(vc, pos, r0, w1, rTop, maxR, ox, oz, zeit, s, hoehe, oben, hell, licht);
                deckenEcke(vc, pos, r1, w1, rTop, maxR, ox, oz, zeit, s, hoehe, oben, hell, licht);
                deckenEcke(vc, pos, r1, w0, rTop, maxR, ox, oz, zeit, s, hoehe, oben, hell, licht);
            }
        }
    }

    private void deckenEcke(VertexConsumer vc, Matrix4f pos, float rel, float w, float rTop, float maxR, float ox, float oz,
                            float zeit, float s, float hoehe, float oben, float hell, int licht) {
        float r = rTop * 0.9f + (maxR - rTop * 0.9f) * rel;
        float wulst = 1f + 0.06f * MathHelper.sin(w * 5f + zeit * 0.01f + rel * 4f);
        float x = ox + MathHelper.cos(w) * r * wulst;
        float z = oz + MathHelper.sin(w) * r * wulst;
        // Glockenform: innen tief (Trichteransatz), nach aussen steigt sie zur Wolkendecke auf
        float y = hoehe - 3f + (oben - hoehe + 3f) * glatt(0f, 1f, rel) * (0.55f + 0.45f * rel);
        float dreh = zeit * 0.006f;
        float u = (MathHelper.cos(w + dreh) * r) / 45f;
        float v = (MathHelper.sin(w + dreh) * r) / 45f;
        float a = 0.95f * (1f - glatt(0.55f, 1f, rel)) * MathHelper.clamp(s * 2.5f, 0f, 1f);
        // Neigung der Glocke -> Flaechennormale; wo man flach darauf schaut, weich ausblenden
        float rel2 = Math.min(1f, rel + 0.02f);
        float y2 = hoehe - 3f + (oben - hoehe + 3f) * glatt(0f, 1f, rel2) * (0.55f + 0.45f * rel2);
        float steig = (y2 - y) / Math.max(0.01f, (maxR - rTop * 0.9f) * (rel2 - rel));
        a *= 0.15f + 0.85f * frontal(x, y, z, -steig * MathHelper.cos(w), 1f, -steig * MathHelper.sin(w));
        float h = hell * (0.85f + 0.3f * rel);
        vc.vertex(pos, x, y, z).color(h, h * 1.02f, h * 1.04f, a).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(licht).normal(0f, -1f, 0f).next();
    }

    /** 1 = man schaut senkrecht auf die Flaeche, 0 = man sieht sie genau von der Kante. */
    private float frontal(float x, float y, float z, float nx, float ny, float nz) {
        float vx = x - kx, vy = y - ky, vz = z - kz;
        float vl = MathHelper.sqrt(vx * vx + vy * vy + vz * vz);
        float nl = MathHelper.sqrt(nx * nx + ny * ny + nz * nz);
        if (vl < 1e-3f || nl < 1e-3f) return 1f;
        return glatt(0.04f, 0.55f, Math.abs(vx * nx + vy * ny + vz * nz) / (vl * nl));
    }

    private static float glatt(float a, float b, float x) {
        float t = MathHelper.clamp((x - a) / (b - a), 0f, 1f);
        return t * t * (3 - 2 * t);
    }
}
