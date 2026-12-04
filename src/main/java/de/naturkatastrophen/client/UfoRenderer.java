package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.UfoEntity;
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
import net.minecraft.world.Heightmap;
import org.joml.Vector3f;

/**
 * Fliegende Untertasse: linsenfoermiger Metallrumpf mit Glaskuppel, umlaufende Positionslichter, leuchtender
 * Antriebsring an der Unterseite und - beim Entfuehren - ein gruener Traktorstrahl bis zum Boden.
 */
public class UfoRenderer extends EntityRenderer<UfoEntity> {
    private static final Identifier RUMPF = SchwarzesLochRenderer.tex("ufo");
    private static final Identifier KUPPEL = SchwarzesLochRenderer.tex("ufo_kuppel");
    private static final Identifier WEISS = SchwarzesLochRenderer.tex("weiss");
    private static final Identifier GLANZ = SchwarzesLochRenderer.tex("glanz");
    private static final Identifier KEGEL = SchwarzesLochRenderer.tex("traktorstrahl");
    private static final int HELL = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private static final float[] RUMPF_R = {0f, 1.3f, 2.3f, 3.05f, 3.2f, 3.05f, 2.6f, 1.8f, 1.55f};
    private static final float[] RUMPF_Y = {0.05f, 0f, 0.25f, 0.58f, 0.7f, 0.82f, 1.0f, 1.18f, 1.22f};
    private static final float[] KUPPEL_R = {1.55f, 1.5f, 1.3f, 0.95f, 0.5f, 0f};
    private static final float[] KUPPEL_Y = {1.2f, 1.55f, 1.85f, 2.08f, 2.2f, 2.24f};

    public UfoRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.shadowRadius = 2f;
        this.shadowOpacity = 0.4f;
    }

    @Override
    public void render(UfoEntity e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        float zeit = e.age + tickDelta;
        float wackeln = MathHelper.sin(zeit * 0.11f) * 4f;
        m.push();
        m.translate(0, 0.1 + MathHelper.sin(zeit * 0.08f) * 0.12, 0);
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(wackeln));
        m.multiply(RotationAxis.POSITIVE_Y.rotation(e.drehung(tickDelta)));
        MatrixStack.Entry en = m.peek();
        int l = Math.max(light, LightmapTextureManager.pack(6, 6));
        boolean getroffen = e.hurtTime > 0;
        float rot = getroffen ? 1f : 0.82f, gruen = getroffen ? 0.5f : 0.85f, blau = getroffen ? 0.5f : 0.9f;
        Zeichnen.drehkoerper(vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(RUMPF)), en.getPositionMatrix(), en.getNormalMatrix(),
                RUMPF_R, RUMPF_Y, 40, 4, 0, 1, rot, gruen, blau, 1f, l);
        // Positionslichter am Rand (Lauflicht)
        VertexConsumer lichter = vcp.getBuffer(RenderLayer.getEyes(WEISS));
        int anzahl = 16;
        for (int i = 0; i < anzahl; i++) {
            float w = i * Zeichnen.ZWEI_PI / anzahl;
            float x = MathHelper.cos(w) * 3.17f, z = MathHelper.sin(w) * 3.17f;
            boolean an = ((i + (int) (zeit / 3)) % 4) == 0;
            float h = an ? 1f : 0.25f;
            float lr = i % 2 == 0 ? 0.3f : 1f, lg = i % 2 == 0 ? 1f : 0.55f, lb = i % 2 == 0 ? 0.45f : 0.15f;
            Zeichnen.quader(lichter, en.getPositionMatrix(), en.getNormalMatrix(), x - 0.12f, 0.6f, z - 0.12f, x + 0.12f, 0.8f, z + 0.12f,
                    0, 0, 1, 1, lr * h, lg * h, lb * h, 1f, HELL);
        }
        // Antriebsring unten
        float puls = 0.7f + 0.3f * MathHelper.sin(zeit * 0.4f);
        Zeichnen.ring(lichter, en.getPositionMatrix(), en.getNormalMatrix(), 0.9f, 1.6f, -0.02f, 32, 1, 0, 0.2f * puls, 0.9f * puls, 0.7f * puls, 1f, HELL);
        // Kuppel aus Glas, innen schwaches Leuchten
        Zeichnen.drehkoerper(vcp.getBuffer(RenderLayer.getEntityTranslucent(KUPPEL)), en.getPositionMatrix(), en.getNormalMatrix(),
                KUPPEL_R, KUPPEL_Y, 32, 2, 0, 1, 0.75f, 1f, 0.85f, 0.7f, HELL);
        m.pop();

        // Traktorstrahl
        if (e.traktorAn()) {
            int boden = e.getWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(e.getX()), MathHelper.floor(e.getZ()));
            float tief = (float) MathHelper.clamp(e.getY() - boden, 2, 60);
            en = m.peek();
            VertexConsumer kegel = vcp.getBuffer(RenderLayer.getEyes(KEGEL));
            float a = 0.55f + 0.15f * MathHelper.sin(zeit * 0.5f);
            Zeichnen.kegel(kegel, en.getPositionMatrix(), en.getNormalMatrix(), new Vector3f(0, 0f, 0), new Vector3f(0, -tief, 0),
                    1.3f, 3.6f, 24, 2, -zeit * 0.03f, 0.25f * a, 0.95f * a, 0.45f * a, 1f, 1f, HELL);
            Zeichnen.kegel(kegel, en.getPositionMatrix(), en.getNormalMatrix(), new Vector3f(0, 0f, 0), new Vector3f(0, -tief, 0),
                    0.6f, 1.4f, 16, 3, -zeit * 0.05f, 0.4f * a, 1f * a, 0.6f * a, 1f, 1f, HELL);
            m.push();
            m.translate(0, -tief + 0.05f, 0);
            en = m.peek();
            Zeichnen.ring(vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(GLANZ)), en.getPositionMatrix(), en.getNormalMatrix(), 0f, 4.2f, 0, 32,
                    1, 0, 0.3f, 1f, 0.5f, 0.6f * a, HELL);
            m.pop();
        }
        super.render(e, yaw, tickDelta, m, vcp, light);
    }

    @Override
    public boolean shouldRender(UfoEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(UfoEntity entity) {
        return RUMPF;
    }
}
