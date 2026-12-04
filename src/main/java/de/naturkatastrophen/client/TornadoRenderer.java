package de.naturkatastrophen.client;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.TornadoEntity;
import net.minecraft.client.render.Frustum;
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
 * Zeichnet den Tornado als 3D-Trichter: drei ineinanderliegende, gegeneinander rotierende
 * Wolkenhuellen mit eigener Textur, die nach oben in eine Wolkenbasis (Wall Cloud) uebergehen.
 */
public class TornadoRenderer extends EntityRenderer<TornadoEntity> {
    private static final Identifier TRICHTER = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/tornado.png");
    private static final Identifier DECKE = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/wolkendecke.png");
    private static final int RINGE = 32;
    private static final int SEGMENTE = 40;
    private static final float ZWEI_PI = (float) (Math.PI * 2);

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

    @Override
    public void render(TornadoEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        float s = entity.getStaerke(tickDelta);
        if (s < 0.01f) return;
        float zeit = entity.age + tickDelta;
        // Beim Entstehen senkt sich der Trichter aus der Wolke herab
        float unten = 1f - MathHelper.clamp(s * 1.5f, 0f, 1f);

        MatrixStack.Entry eintrag = matrices.peek();
        Matrix4f pos = eintrag.getPositionMatrix();
        Matrix3f nrm = eintrag.getNormalMatrix();

        VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(TRICHTER));
        huelle(vc, pos, nrm, zeit, s, unten, 0.80f, 1.00f, 0.30f, 0.050f, 2, light);
        huelle(vc, pos, nrm, zeit, s, unten, 1.00f, 0.88f, 0.40f, 0.034f, 3, light);
        huelle(vc, pos, nrm, zeit, s, unten, 1.25f, 0.50f, 0.52f, 0.022f, 3, light);
        if (unten < 0.05f) staubkragen(vc, pos, nrm, zeit, s, light);

        VertexConsumer dc = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(DECKE));
        wolkendecke(dc, pos, zeit, s, light);

        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    private void huelle(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float zeit, float s, float unten,
                        float faktor, float alpha, float hell, float drehTempo, int uWdh, int licht) {
        for (int i = 0; i < RINGE; i++) {
            float t0 = i / (float) RINGE, t1 = (i + 1) / (float) RINGE;
            if (t1 < unten) continue;
            for (int j = 0; j < SEGMENTE; j++) {
                float w0 = j / (float) SEGMENTE * ZWEI_PI, w1 = (j + 1) / (float) SEGMENTE * ZWEI_PI;
                ecke(vc, pos, nrm, t0, w0, zeit, s, unten, faktor, alpha, hell, drehTempo, uWdh, licht);
                ecke(vc, pos, nrm, t1, w0, zeit, s, unten, faktor, alpha, hell, drehTempo, uWdh, licht);
                ecke(vc, pos, nrm, t1, w1, zeit, s, unten, faktor, alpha, hell, drehTempo, uWdh, licht);
                ecke(vc, pos, nrm, t0, w1, zeit, s, unten, faktor, alpha, hell, drehTempo, uWdh, licht);
            }
        }
    }

    private void ecke(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float t, float w, float zeit, float s,
                      float unten, float faktor, float alpha, float hell, float drehTempo, int uWdh, int licht) {
        float beule = 1f + 0.07f * MathHelper.sin(w * 3f + zeit * 0.11f + t * 9f)
                + 0.04f * MathHelper.sin(w * 5f - zeit * 0.07f + t * 4f);
        float r = TornadoEntity.trichterRadius(t, s) * faktor * beule;
        float x = TornadoEntity.versatzX(t, zeit) + MathHelper.cos(w) * r;
        float z = TornadoEntity.versatzZ(t, zeit) + MathHelper.sin(w) * r;
        float y = t * TornadoEntity.HOEHE;

        // unten schneller (Drehimpuls), Textur steigt langsam nach oben
        float u = w / ZWEI_PI * uWdh - zeit * drehTempo * (1f + (1f - t) * 1.8f);
        float v = t * 2.5f - zeit * 0.006f;

        float a = alpha * MathHelper.clamp((t - unten) / 0.08f, 0f, 1f) * (1f - 0.55f * smooth(0.82f, 1f, t));
        // unten vom Staub braeunlich, oben grau
        float braun = 1f - smooth(0.02f, 0.2f, t);
        float rr = hell * (1f + 0.15f * braun), gg = hell * (1f + 0.04f * braun), bb = hell * (1.04f - 0.12f * braun);

        vc.vertex(pos, x, y, z).color(rr, gg, bb, a).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(licht).normal(nrm, MathHelper.cos(w), 0f, MathHelper.sin(w)).next();
    }

    /** Breiter, wirbelnder Staub- und Truemmerkragen am Boden. */
    private void staubkragen(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float zeit, float s, int licht) {
        int ringe = 6;
        float hoehe = 7f * s;
        for (int lage = 0; lage < 2; lage++) {
            float rBasis = (5.5f + 3.5f * s) * (lage == 0 ? 0.8f : 1.15f);
            float alphaBasis = lage == 0 ? 0.62f : 0.35f;
            for (int i = 0; i < ringe; i++) {
                float t0 = i / (float) ringe, t1 = (i + 1) / (float) ringe;
                for (int j = 0; j < SEGMENTE; j++) {
                    float w0 = j / (float) SEGMENTE * ZWEI_PI, w1 = (j + 1) / (float) SEGMENTE * ZWEI_PI;
                    kragenEcke(vc, pos, nrm, t0, w0, zeit, rBasis, hoehe, alphaBasis, lage, licht);
                    kragenEcke(vc, pos, nrm, t1, w0, zeit, rBasis, hoehe, alphaBasis, lage, licht);
                    kragenEcke(vc, pos, nrm, t1, w1, zeit, rBasis, hoehe, alphaBasis, lage, licht);
                    kragenEcke(vc, pos, nrm, t0, w1, zeit, rBasis, hoehe, alphaBasis, lage, licht);
                }
            }
        }
    }

    private void kragenEcke(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float t, float w, float zeit,
                            float rBasis, float hoehe, float alphaBasis, int lage, int licht) {
        float beule = 1f + 0.12f * MathHelper.sin(w * 4f + zeit * 0.13f + lage) + 0.06f * MathHelper.sin(w * 7f - zeit * 0.2f);
        float r = rBasis * (1f - 0.35f * t) * beule;
        float x = MathHelper.cos(w) * r, z = MathHelper.sin(w) * r, y = t * hoehe;
        float u = w / ZWEI_PI * 3f - zeit * 0.07f;
        float v = t * 0.8f + lage * 0.5f - zeit * 0.01f;
        float a = alphaBasis * (1f - smooth(0.4f, 1f, t)) * MathHelper.clamp(t / 0.1f, 0.3f, 1f);
        vc.vertex(pos, x, y, z).color(0.50f, 0.44f, 0.37f, a).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(licht).normal(nrm, MathHelper.cos(w), 0f, MathHelper.sin(w)).next();
    }

    private void wolkendecke(VertexConsumer vc, Matrix4f pos, float zeit, float s, int licht) {
        int ringe = 9;
        float maxR = 30f + 12f * s;
        float ox = TornadoEntity.versatzX(1f, zeit), oz = TornadoEntity.versatzZ(1f, zeit);
        for (int k = 0; k < ringe; k++) {
            float r0 = k / (float) ringe * maxR, r1 = (k + 1) / (float) ringe * maxR;
            for (int j = 0; j < SEGMENTE; j++) {
                float w0 = j / (float) SEGMENTE * ZWEI_PI, w1 = (j + 1) / (float) SEGMENTE * ZWEI_PI;
                deckenEcke(vc, pos, r0, w0, maxR, ox, oz, zeit, s, licht);
                deckenEcke(vc, pos, r0, w1, maxR, ox, oz, zeit, s, licht);
                deckenEcke(vc, pos, r1, w1, maxR, ox, oz, zeit, s, licht);
                deckenEcke(vc, pos, r1, w0, maxR, ox, oz, zeit, s, licht);
            }
        }
    }

    private void deckenEcke(VertexConsumer vc, Matrix4f pos, float r, float w, float maxR, float ox, float oz,
                            float zeit, float s, int licht) {
        float rel = r / maxR;
        float x = ox + MathHelper.cos(w) * r;
        float z = oz + MathHelper.sin(w) * r;
        // Wall Cloud: in der Mitte abgesenkt, aussen flach
        float y = TornadoEntity.HOEHE + 3f - 5f * (1f - rel) * (1f - rel) * s;
        float dreh = zeit * 0.004f;
        float u = (MathHelper.cos(w + dreh) * r) / 40f;
        float v = (MathHelper.sin(w + dreh) * r) / 40f;
        float a = 0.92f * (1f - rel * rel * rel) * MathHelper.clamp(s * 2.5f, 0f, 1f);
        float hell = 0.32f + 0.1f * rel;
        vc.vertex(pos, x, y, z).color(hell, hell, hell * 1.05f, a).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(licht).normal(0f, -1f, 0f).next();
    }

    private static float smooth(float a, float b, float x) {
        float t = MathHelper.clamp((x - a) / (b - a), 0f, 1f);
        return t * t * (3 - 2 * t);
    }
}
