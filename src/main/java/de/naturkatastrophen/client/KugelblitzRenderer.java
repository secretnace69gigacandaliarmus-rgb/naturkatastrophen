package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.KugelblitzEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** Kugelblitz: flackernder, blauweiss gluehender Plasmaball mit zuckenden Entladungen. */
public class KugelblitzRenderer extends EntityRenderer<KugelblitzEntity> {
    private static final Identifier GLANZ = SchwarzesLochRenderer.tex("glanz");
    private static final Identifier WEISS = SchwarzesLochRenderer.tex("weiss");
    private static final int HELL = LightmapTextureManager.MAX_LIGHT_COORDINATE;

    public KugelblitzRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(KugelblitzEntity e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        float g = e.getGroesse();
        float zeit = e.age + tickDelta;
        long takt = e.getId() * 7919L + e.age / 2;
        float flacker = 0.75f + 0.25f * MathHelper.sin(zeit * 2.7f) * MathHelper.sin(zeit * 1.3f + e.getId());
        m.push();
        m.translate(0, 0.4, 0);
        // Entladungen in Weltrichtung
        Vec3d zk = this.dispatcher.camera.getPos().subtract(e.getLerpedPos(tickDelta).add(0, 0.4, 0));
        Vector3f blick = new Vector3f((float) zk.x, (float) zk.y, (float) zk.z).normalize();
        MatrixStack.Entry en = m.peek();
        VertexConsumer bogen = vcp.getBuffer(RenderLayer.getEyes(WEISS));
        java.util.Random rnd = new java.util.Random(takt);
        int boegen = 2 + rnd.nextInt(3);
        for (int i = 0; i < boegen; i++) {
            Vector3f ziel = new Vector3f(rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.5f, rnd.nextFloat() - 0.5f).normalize()
                    .mul(g * (1.6f + rnd.nextFloat() * 2.2f));
            Zeichnen.blitzbogen(bogen, en.getPositionMatrix(), en.getNormalMatrix(), new Vector3f(), ziel, blick,
                    0.035f + g * 0.03f, takt * 31 + i, 0.55f, 0.75f, 1f, 1f, HELL);
        }
        // Leuchtkugel zur Kamera
        m.multiply(this.dispatcher.getRotation());
        en = m.peek();
        VertexConsumer glanz = vcp.getBuffer(RenderLayer.getEyes(GLANZ));
        Zeichnen.billboard(glanz, en.getPositionMatrix(), en.getNormalMatrix(), g * 5.5f, 0.12f * flacker, 0.18f * flacker, 0.4f * flacker, 1f, HELL);
        Zeichnen.billboard(glanz, en.getPositionMatrix(), en.getNormalMatrix(), g * 2.2f, 0.45f * flacker, 0.65f * flacker, 1f * flacker, 1f, HELL);
        Zeichnen.billboard(glanz, en.getPositionMatrix(), en.getNormalMatrix(), g * 0.9f, 1f, 1f, 1f, 1f, HELL);
        m.pop();
        super.render(e, yaw, tickDelta, m, vcp, light);
    }

    @Override
    public boolean shouldRender(KugelblitzEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(KugelblitzEntity entity) {
        return GLANZ;
    }
}
