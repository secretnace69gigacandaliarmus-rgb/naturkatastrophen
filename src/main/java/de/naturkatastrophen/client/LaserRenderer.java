package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.LaserEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Alien-Laser: gruen gluehender Strahl mit weissem Kern, immer zur Kamera gedreht. */
public class LaserRenderer extends EntityRenderer<LaserEntity> {
    private static final Identifier STRAHL = SchwarzesLochRenderer.tex("strahl");
    private static final Identifier GLANZ = SchwarzesLochRenderer.tex("glanz");
    private static final int HELL = LightmapTextureManager.MAX_LIGHT_COORDINATE;

    public LaserRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(LaserEntity e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light) {
        Vec3d v = e.getVelocity();
        if (v.lengthSquared() < 1e-6) return;
        Vec3d hinten = v.normalize().multiply(-1);
        Vec3d blick = this.dispatcher.camera.getPos().subtract(e.getLerpedPos(tickDelta)).normalize();
        Vec3d seite = hinten.crossProduct(blick);
        if (seite.lengthSquared() < 1e-6) seite = new Vec3d(1, 0, 0);
        seite = seite.normalize();
        float laenge = (float) Math.min(4.0, v.length() * 1.6);
        MatrixStack.Entry en = m.peek();
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEyes(STRAHL));
        band(vc, en.getPositionMatrix(), en.getNormalMatrix(), hinten, seite, laenge, 0.32f, 0.1f, 0.9f, 0.3f);
        band(vc, en.getPositionMatrix(), en.getNormalMatrix(), hinten, seite, laenge * 0.9f, 0.09f, 0.85f, 1f, 0.85f);
        m.push();
        m.multiply(this.dispatcher.getRotation());
        en = m.peek();
        Zeichnen.billboard(vcp.getBuffer(RenderLayer.getEyes(GLANZ)), en.getPositionMatrix(), en.getNormalMatrix(), 0.7f,
                0.25f, 0.9f, 0.35f, 1f, HELL);
        m.pop();
        super.render(e, yaw, tickDelta, m, vcp, light);
    }

    private static void band(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, Vec3d hinten, Vec3d seite, float laenge, float b,
                             float r, float g, float bl) {
        float sx = (float) seite.x * b, sy = (float) seite.y * b, sz = (float) seite.z * b;
        float hx = (float) hinten.x * laenge, hy = (float) hinten.y * laenge, hz = (float) hinten.z * laenge;
        Zeichnen.ecke(vc, pos, nrm, -sx, -sy, -sz, 0, 0, r, g, bl, 1, HELL, 0, 1, 0);
        Zeichnen.ecke(vc, pos, nrm, sx, sy, sz, 1, 0, r, g, bl, 1, HELL, 0, 1, 0);
        Zeichnen.ecke(vc, pos, nrm, hx + sx, hy + sy, hz + sz, 1, 1, r * 0.3f, g * 0.3f, bl * 0.3f, 1, HELL, 0, 1, 0);
        Zeichnen.ecke(vc, pos, nrm, hx - sx, hy - sy, hz - sz, 0, 1, r * 0.3f, g * 0.3f, bl * 0.3f, 1, HELL, 0, 1, 0);
    }

    @Override
    public boolean shouldRender(LaserEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(LaserEntity entity) {
        return STRAHL;
    }
}
