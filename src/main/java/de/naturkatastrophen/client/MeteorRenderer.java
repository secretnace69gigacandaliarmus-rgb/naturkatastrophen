package de.naturkatastrophen.client;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.MeteorEntity;
import de.naturkatastrophen.registry.ModBloecke;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Zeichnet den Meteor: taumelnder Gesteinsbrocken in einem gleissenden Feuerball, dahinter ein langer
 * Feuerschweif und eine Rauchfahne (immer zur Kamera gedreht, damit sie von jeder Seite voll aussehen).
 */
public class MeteorRenderer extends EntityRenderer<MeteorEntity> {
    private static final Identifier GLUT = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/meteor_glut.png");
    private static final Identifier SCHWEIF = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/meteor_schweif.png");
    private static final Identifier RAUCH = new Identifier(Naturkatastrophen.MOD_ID, "textures/entity/tornado.png");
    private static final int HELL = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private final BlockRenderManager bloecke;

    public MeteorRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.bloecke = ctx.getBlockRenderManager();
    }

    @Override
    public void render(MeteorEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        float g = 1.5f + entity.getGroesse() * 3f;
        float zeit = entity.age + tickDelta;

        // Flugrichtung und Blick zur Kamera (im Koordinatensystem des Meteors)
        Vec3d v = entity.getVelocity();
        Vec3d hinten = v.lengthSquared() < 1e-6 ? new Vec3d(0, 1, 0) : v.normalize().multiply(-1);
        Vec3d zurKamera = this.dispatcher.camera.getPos().subtract(entity.getLerpedPos(tickDelta));
        double abstand = Math.max(1, zurKamera.length());
        Vec3d blick = zurKamera.multiply(1 / abstand);

        MatrixStack.Entry e = matrices.peek();
        Matrix4f pos = e.getPositionMatrix();
        Matrix3f nrm = e.getNormalMatrix();

        // Rauchfahne (dunkel, breit, lang)
        VertexConsumer rauch = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(RAUCH));
        band(rauch, pos, nrm, hinten, blick, g * 1.6f, g * 7f, 34f * g, 0.22f, 0.2f, 0.19f, 0.75f, zeit * 0.01f, light);
        // Feuerschweif (leuchtend) aussen orange, innen weissgelb
        VertexConsumer feuer = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(SCHWEIF));
        band(feuer, pos, nrm, hinten, blick, g * 1.9f, g * 1.2f, 22f * g, 1f, 0.75f, 0.45f, 1f, zeit * 0.04f, HELL);
        band(feuer, pos, nrm, hinten, blick, g * 0.9f, g * 0.4f, 13f * g, 1f, 1f, 0.85f, 1f, zeit * 0.06f, HELL);

        // Gesteinskern
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(zeit * 9f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(zeit * 13f));
        matrices.scale(g * 0.7f, g * 0.62f, g * 0.66f);
        matrices.translate(-0.5, -0.5, -0.5);
        bloecke.renderBlockAsEntity(ModBloecke.GLUEHENDES_LAVAGESTEIN.getDefaultState(), matrices, vertexConsumers,
                HELL, OverlayTexture.DEFAULT_UV);
        matrices.pop();

        // gleissender Feuerball (zur Kamera gedreht), pulsiert leicht
        matrices.push();
        matrices.multiply(this.dispatcher.getRotation());
        float puls = 1f + 0.08f * MathHelper.sin(zeit * 0.9f) + 0.05f * MathHelper.sin(zeit * 2.3f);
        float s = g * 2.6f * puls;
        MatrixStack.Entry b = matrices.peek();
        VertexConsumer glut = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(GLUT));
        quad(glut, b.getPositionMatrix(), b.getNormalMatrix(), s, 1f, 0.9f, 0.7f, 1f);
        quad(glut, b.getPositionMatrix(), b.getNormalMatrix(), s * 2.4f, 1f, 0.55f, 0.25f, 0.45f);
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    /** Ein zur Kamera gedrehtes Band entlang {@code hinten}: vorne breiteVorne, am Ende breiteHinten. */
    private static void band(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, Vec3d hinten, Vec3d blick,
                             float breiteVorne, float breiteHinten, float laenge, float r, float g, float b, float a,
                             float fluss, int licht) {
        Vec3d seite = hinten.crossProduct(blick);
        if (seite.lengthSquared() < 1e-6) seite = new Vec3d(1, 0, 0);
        seite = seite.normalize();
        int teile = 12;
        for (int i = 0; i < teile; i++) {
            float t0 = i / (float) teile, t1 = (i + 1) / (float) teile;
            ecke(vc, pos, nrm, hinten, seite, t0, -1, breiteVorne, breiteHinten, laenge, r, g, b, a, fluss, licht);
            ecke(vc, pos, nrm, hinten, seite, t0, 1, breiteVorne, breiteHinten, laenge, r, g, b, a, fluss, licht);
            ecke(vc, pos, nrm, hinten, seite, t1, 1, breiteVorne, breiteHinten, laenge, r, g, b, a, fluss, licht);
            ecke(vc, pos, nrm, hinten, seite, t1, -1, breiteVorne, breiteHinten, laenge, r, g, b, a, fluss, licht);
        }
    }

    private static void ecke(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, Vec3d hinten, Vec3d seite, float t, int s,
                             float breiteVorne, float breiteHinten, float laenge, float r, float g, float b, float a,
                             float fluss, int licht) {
        float w = MathHelper.lerp(t, breiteVorne, breiteHinten);
        double x = hinten.x * laenge * t + seite.x * w * s;
        double y = hinten.y * laenge * t + seite.y * w * s;
        double z = hinten.z * laenge * t + seite.z * w * s;
        float alpha = a * MathHelper.clamp(t / 0.04f, 0.4f, 1f);
        vc.vertex(pos, (float) x, (float) y, (float) z).color(r, g, b, alpha).texture(s < 0 ? 0f : 1f, t)
                .overlay(OverlayTexture.DEFAULT_UV).light(licht).normal(nrm, 0f, 1f, 0f).next();
    }

    private static void quad(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, float s, float r, float g, float b, float a) {
        vc.vertex(pos, -s, -s, 0).color(r, g, b, a).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(HELL).normal(nrm, 0, 0, 1).next();
        vc.vertex(pos, s, -s, 0).color(r, g, b, a).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(HELL).normal(nrm, 0, 0, 1).next();
        vc.vertex(pos, s, s, 0).color(r, g, b, a).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(HELL).normal(nrm, 0, 0, 1).next();
        vc.vertex(pos, -s, s, 0).color(r, g, b, a).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(HELL).normal(nrm, 0, 0, 1).next();
    }

    @Override
    public boolean shouldRender(MeteorEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(MeteorEntity entity) {
        return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE;
    }
}
