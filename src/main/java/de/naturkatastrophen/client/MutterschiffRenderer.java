package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.MutterschiffEntity;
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
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * Das Mutterschiff: eine ueber 90 Bloecke breite, gestufte Scheibe mit Panzerplatten, Lichterketten, einem
 * pulsierenden Portal an der Unterseite und zwei Strahlen: dem gruenen Absetzstrahl und dem Todesstrahl.
 */
public class MutterschiffRenderer extends EntityRenderer<MutterschiffEntity> {
    private static final Identifier RUMPF = SchwarzesLochRenderer.tex("mutterschiff");
    private static final Identifier WEISS = SchwarzesLochRenderer.tex("weiss");
    private static final Identifier GLANZ = SchwarzesLochRenderer.tex("glanz");
    private static final Identifier KEGEL = SchwarzesLochRenderer.tex("traktorstrahl");
    private static final int HELL = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private static final float[] R = {0f, 7f, 9f, 20f, 36f, 46f, 47.5f, 46f, 38f, 30f, 19f, 13f, 9f, 5f, 0f};
    private static final float[] Y = {-4f, -4f, -3f, -2.6f, -1.3f, -0.2f, 0.8f, 1.9f, 2.8f, 3.6f, 5.6f, 8.2f, 9.6f, 10.4f, 10.7f};

    public MutterschiffRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(MutterschiffEntity e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        float zeit = e.age + tickDelta;
        m.push();
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(zeit * 0.08f));
        MatrixStack.Entry en = m.peek();
        int l = Math.max(light, LightmapTextureManager.pack(4, 8));
        Zeichnen.drehkoerper(vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(RUMPF)), en.getPositionMatrix(), en.getNormalMatrix(),
                R, Y, 96, 12, 0, 1, 0.78f, 0.8f, 0.84f, 1f, l);
        VertexConsumer lichter = vcp.getBuffer(RenderLayer.getEyes(WEISS));
        // Lichterkette am Rand: laeuft orange-rot um
        int anzahl = 72;
        for (int i = 0; i < anzahl; i++) {
            float w = i * Zeichnen.ZWEI_PI / anzahl;
            float x = MathHelper.cos(w) * 47.6f, z = MathHelper.sin(w) * 47.6f;
            float h = 0.35f + 0.65f * MathHelper.clamp(MathHelper.sin(w * 3 - zeit * 0.15f), 0f, 1f);
            Zeichnen.quader(lichter, en.getPositionMatrix(), en.getNormalMatrix(), x - 0.45f, 0.3f, z - 0.45f, x + 0.45f, 1.2f, z + 0.45f,
                    0, 0, 1, 1, 1f * h, 0.45f * h, 0.12f * h, 1f, HELL);
        }
        // Leuchtringe an der Unterseite
        float puls = 0.6f + 0.4f * MathHelper.sin(zeit * 0.12f);
        Zeichnen.ring(lichter, en.getPositionMatrix(), en.getNormalMatrix(), 19.5f, 21f, -2.65f, 96, 1, 0, 0.15f * puls, 0.8f * puls, 0.6f * puls, 1f, HELL);
        Zeichnen.ring(lichter, en.getPositionMatrix(), en.getNormalMatrix(), 33.5f, 34.5f, -1.5f, 96, 1, 0, 0.1f, 0.55f, 0.45f, 1f, HELL);
        // Portal: gluehende Scheibe in der Mitte
        Zeichnen.ring(vcp.getBuffer(RenderLayer.getEyes(GLANZ)), en.getPositionMatrix(), en.getNormalMatrix(), 0f, 8.5f, -4.05f, 48, 1, 0,
                0.3f * puls + 0.2f, 1f * puls, 0.55f * puls + 0.2f, 1f, HELL);
        m.pop();

        // Strahlen
        int art = e.getStrahl();
        if (art > 0) {
            Vec3d ziel = e.getStrahlZiel().subtract(e.getLerpedPos(tickDelta));
            Vector3f von = new Vector3f(0, -4f, 0), bis = new Vector3f((float) ziel.x, (float) ziel.y, (float) ziel.z);
            en = m.peek();
            VertexConsumer kegel = vcp.getBuffer(RenderLayer.getEyes(KEGEL));
            if (art == 1) {
                float a = 0.5f + 0.1f * MathHelper.sin(zeit * 0.4f);
                Zeichnen.kegel(kegel, en.getPositionMatrix(), en.getNormalMatrix(), von, bis, 5f, 3.5f, 32, 6, -zeit * 0.02f,
                        0.2f * a, 0.9f * a, 0.45f * a, 1f, 1f, HELL);
                Zeichnen.kegel(kegel, en.getPositionMatrix(), en.getNormalMatrix(), von, bis, 2f, 1.5f, 24, 8, -zeit * 0.04f,
                        0.35f * a, 1f * a, 0.6f * a, 1f, 1f, HELL);
            } else {
                // Todesstrahl: gleissender Kern, cyanfarbene Huelle, Flackern
                float f = 0.85f + 0.15f * MathHelper.sin(zeit * 3.1f);
                VertexConsumer kern = vcp.getBuffer(RenderLayer.getEyes(WEISS));
                Zeichnen.kegel(kern, en.getPositionMatrix(), en.getNormalMatrix(), von, bis, 0.9f, 0.7f, 16, 1, 0, f, f, f, 1f, 1f, HELL);
                Zeichnen.kegel(kegel, en.getPositionMatrix(), en.getNormalMatrix(), von, bis, 3.2f, 2.4f, 24, 10, -zeit * 0.15f,
                        0.3f * f, 0.85f * f, 1f * f, 1f, 1f, HELL);
                Zeichnen.kegel(kegel, en.getPositionMatrix(), en.getNormalMatrix(), von, bis, 6.5f, 5f, 24, 4, -zeit * 0.08f,
                        0.08f * f, 0.25f * f, 0.35f * f, 1f, 1f, HELL);
                // Gluehpunkt am Einschlag und am Schiff
                for (Vector3f p : new Vector3f[]{bis, von}) {
                    m.push();
                    m.translate(p.x, p.y, p.z);
                    m.multiply(this.dispatcher.getRotation());
                    MatrixStack.Entry b = m.peek();
                    VertexConsumer g = vcp.getBuffer(RenderLayer.getEyes(GLANZ));
                    Zeichnen.billboard(g, b.getPositionMatrix(), b.getNormalMatrix(), 14f * f, 0.35f, 0.8f, 1f, 1f, HELL);
                    Zeichnen.billboard(g, b.getPositionMatrix(), b.getNormalMatrix(), 5f * f, 1f, 1f, 1f, 1f, HELL);
                    m.pop();
                }
            }
        }
        super.render(e, yaw, tickDelta, m, vcp, light);
    }

    @Override
    public boolean shouldRender(MutterschiffEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(MutterschiffEntity entity) {
        return RUMPF;
    }
}
