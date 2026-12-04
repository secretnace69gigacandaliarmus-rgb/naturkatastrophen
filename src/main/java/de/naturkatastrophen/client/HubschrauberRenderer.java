package de.naturkatastrophen.client;

import de.naturkatastrophen.client.modell.HubschrauberModell;
import de.naturkatastrophen.entity.HubschrauberEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Zombie-Hubschrauber: Rumpf als Modell, dazu Haupt- und Heckrotor mit Bewegungsunschaerfe und Blinklichtern. */
public class HubschrauberRenderer extends MobEntityRenderer<HubschrauberEntity, HubschrauberModell> {
    private static final Identifier HAUT = SchwarzesLochRenderer.tex("zombie_hubschrauber");
    private static final Identifier WEISS = SchwarzesLochRenderer.tex("weiss");
    private static final float SKALA = 3f;

    public HubschrauberRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new HubschrauberModell(ctx.getPart(HubschrauberModell.SCHICHT)), 2.2f);
    }

    @Override
    protected void scale(HubschrauberEntity entity, MatrixStack matrices, float amount) {
        matrices.scale(SKALA, SKALA, SKALA);
    }

    @Override
    public void render(HubschrauberEntity e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        // leichte Schraeglage beim Fliegen
        m.push();
        float kippen = MathHelper.sin((e.age + tickDelta) * 0.05f) * 3f;
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(kippen));
        super.render(e, yaw, tickDelta, m, vcp, light);

        float drehY = 180f - MathHelper.lerpAngleDegrees(tickDelta, e.prevBodyYaw, e.bodyYaw);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(drehY));
        if (e.deathTime > 0) m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((e.deathTime + tickDelta) * 25f));
        float winkel = e.rotor(tickDelta);
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(HAUT));
        // Hauptrotor
        m.push();
        m.translate(0, (24 - 2.6f) / 16f * SKALA, 0);
        m.multiply(RotationAxis.POSITIVE_Y.rotation(winkel));
        MatrixStack.Entry en = m.peek();
        for (int i = 0; i < 4; i++) {
            float w = i * Zeichnen.ZWEI_PI / 4;
            blatt(vc, en.getPositionMatrix(), en.getNormalMatrix(), w, 6.6f, 0.28f, light);
        }
        Zeichnen.quader(vc, en.getPositionMatrix(), en.getNormalMatrix(), -0.3f, -0.15f, -0.3f, 0.3f, 0.12f, 0.3f,
                0.92f, 0.14f, 0.98f, 0.2f, 1f, 1f, 1f, 1f, light);
        // Unschaerfescheibe des Rotors
        VertexConsumer blur = vcp.getBuffer(RenderLayer.getEntityTranslucent(WEISS));
        Zeichnen.ring(blur, en.getPositionMatrix(), en.getNormalMatrix(), 0.5f, 6.6f, 0.02f, 40, 1, 0, 0.12f, 0.12f, 0.11f, 0.22f, light);
        m.pop();
        // Heckrotor
        m.push();
        m.translate(0.25f, (24 - 5f) / 16f * SKALA, 36.5f / 16f * SKALA);
        m.multiply(RotationAxis.POSITIVE_X.rotation(winkel * 1.7f));
        en = m.peek();
        Matrix4f p = en.getPositionMatrix();
        Matrix3f n = en.getNormalMatrix();
        Zeichnen.quader(vc, p, n, -0.05f, -1.3f, -0.12f, 0.05f, 1.3f, 0.12f, 0.92f, 0.14f, 0.98f, 0.2f, 1f, 1f, 1f, 1f, light);
        Zeichnen.quader(vc, p, n, -0.05f, -0.12f, -1.3f, 0.05f, 0.12f, 1.3f, 0.92f, 0.14f, 0.98f, 0.2f, 1f, 1f, 1f, 1f, light);
        m.pop();
        // Blinklichter (rot am Heck, weiss unten)
        float zeit = e.age + tickDelta;
        if (((int) zeit / 10) % 2 == 0) {
            VertexConsumer licht = vcp.getBuffer(RenderLayer.getEyes(WEISS));
            en = m.peek();
            float zh = 38f / 16f * SKALA, yh = (24 - 11f) / 16f * SKALA;
            Zeichnen.quader(licht, en.getPositionMatrix(), en.getNormalMatrix(), -0.15f, yh - 0.15f, zh - 0.15f, 0.15f, yh + 0.15f, zh + 0.15f,
                    0, 0, 1, 1, 1f, 0.1f, 0.05f, 1f, LightmapTextureManager.MAX_LIGHT_COORDINATE);
            float yu = (24 - 18f) / 16f * SKALA - 0.1f;
            Zeichnen.quader(licht, en.getPositionMatrix(), en.getNormalMatrix(), -0.15f, yu - 0.2f, -0.15f, 0.15f, yu, 0.15f,
                    0, 0, 1, 1, 1f, 1f, 1f, 1f, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        }
        m.pop();
    }

    private static void blatt(VertexConsumer vc, Matrix4f p, Matrix3f n, float w, float laenge, float breite, int licht) {
        float c = MathHelper.cos(w), s = MathHelper.sin(w);
        float qx = -s * breite, qz = c * breite;
        float ex = c * laenge, ez = s * laenge;
        float u0 = 0.92f, v0 = 0.14f, u1 = 0.98f, v1 = 0.2f;
        // oben
        Zeichnen.ecke(vc, p, n, -qx, 0.03f, -qz, u0, v0, 1, 1, 1, 1, licht, 0, 1, 0);
        Zeichnen.ecke(vc, p, n, qx, 0.03f, qz, u1, v0, 1, 1, 1, 1, licht, 0, 1, 0);
        Zeichnen.ecke(vc, p, n, ex + qx, 0.0f, ez + qz, u1, v1, 1, 1, 1, 1, licht, 0, 1, 0);
        Zeichnen.ecke(vc, p, n, ex - qx, 0.0f, ez - qz, u0, v1, 1, 1, 1, 1, licht, 0, 1, 0);
    }

    @Override
    public boolean shouldRender(HubschrauberEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(HubschrauberEntity entity) {
        return HAUT;
    }
}
