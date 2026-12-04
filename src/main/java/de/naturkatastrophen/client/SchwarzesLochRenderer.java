package de.naturkatastrophen.client;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.SchwarzesLochEntity;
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
import net.minecraft.util.math.RotationAxis;

/**
 * Schwarzes Loch: pechschwarzer Ereignishorizont, gleissender Photonenring, eine schnell rotierende
 * Akkretionsscheibe und - wie im Film - das ueber und unter dem Loch abgelenkte Licht der Scheibenrueckseite.
 */
public class SchwarzesLochRenderer extends EntityRenderer<SchwarzesLochEntity> {
    private static final Identifier WEISS = tex("weiss");
    private static final Identifier GLANZ = tex("glanz");
    private static final Identifier SCHEIBE = tex("akkretion");
    private static final int HELL = LightmapTextureManager.MAX_LIGHT_COORDINATE;

    public SchwarzesLochRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    static Identifier tex(String name) {
        return new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/" + name + ".png");
    }

    @Override
    public void render(SchwarzesLochEntity e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        float r = e.getRadius();
        if (r < 0.05f) return;
        float zeit = e.age + tickDelta;

        // 1) Ereignishorizont: schwarze Kugel
        m.push();
        VertexConsumer schwarz = vcp.getBuffer(RenderLayer.getEntitySolid(WEISS));
        int n = 14;
        float[] rad = new float[n + 1], hoe = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float phi = (float) Math.PI * i / n;
            rad[i] = r * MathHelper.sin(phi);
            hoe[i] = -r * MathHelper.cos(phi);
        }
        MatrixStack.Entry en = m.peek();
        Zeichnen.drehkoerper(schwarz, en.getPositionMatrix(), en.getNormalMatrix(), rad, hoe, 24, 1, 0, 1, 0f, 0f, 0f, 1f, 0);
        m.pop();

        // 2) Akkretionsscheibe (leicht gekippt, dreht schnell)
        m.push();
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(14f));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(6f));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(zeit * 4f));
        en = m.peek();
        VertexConsumer scheibe = vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(SCHEIBE));
        Zeichnen.ring(scheibe, en.getPositionMatrix(), en.getNormalMatrix(), r * 1.5f, r * 7f, 0, 72, 3, 0, 1f, 0.92f, 0.8f, 1f, HELL);
        VertexConsumer leuchten = vcp.getBuffer(RenderLayer.getEyes(SCHEIBE));
        Zeichnen.ring(leuchten, en.getPositionMatrix(), en.getNormalMatrix(), r * 1.45f, r * 4.5f, 0.02f, 72, 3, 0.37f, 0.8f, 0.55f, 0.3f, 1f, HELL);
        m.pop();

        // 3) zur Kamera gedreht: dunkler Linsenhof, Photonenring und das abgelenkte Scheibenlicht
        m.push();
        m.multiply(this.dispatcher.getRotation());
        en = m.peek();
        VertexConsumer hof = vcp.getBuffer(RenderLayer.getEntityTranslucent(GLANZ));
        Zeichnen.billboard(hof, en.getPositionMatrix(), en.getNormalMatrix(), r * 3.2f, 0f, 0f, 0f, 0.85f, HELL);
        VertexConsumer glanz = vcp.getBuffer(RenderLayer.getEyes(WEISS));
        float puls = 0.85f + 0.15f * MathHelper.sin(zeit * 0.3f);
        Zeichnen.ringXY(glanz, en.getPositionMatrix(), en.getNormalMatrix(), r * 1.02f, r * 1.12f, 64, 1f * puls, 0.85f * puls, 0.6f * puls, 1f, 1f, HELL);
        Zeichnen.ringXY(glanz, en.getPositionMatrix(), en.getNormalMatrix(), r * 1.12f, r * 1.5f, 64, 0.9f * puls, 0.55f * puls, 0.25f * puls, 1f, 0.45f, HELL);
        Zeichnen.ringXY(glanz, en.getPositionMatrix(), en.getNormalMatrix(), r * 1.5f, r * 2.6f, 64, 0.9f * puls, 0.45f * puls, 0.16f * puls, 0.45f, 0f, HELL);
        m.pop();
        super.render(e, yaw, tickDelta, m, vcp, light);
    }

    @Override
    public boolean shouldRender(SchwarzesLochEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(SchwarzesLochEntity entity) {
        return WEISS;
    }
}
