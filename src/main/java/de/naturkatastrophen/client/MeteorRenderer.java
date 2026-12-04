package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.MeteorEntity;
import de.naturkatastrophen.registry.ModBloecke;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Zeichnet den Meteor als taumelnden, gluehenden Gesteinsbrocken (Glut und Rauch kommen als Partikel dazu). */
public class MeteorRenderer extends EntityRenderer<MeteorEntity> {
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
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(zeit * 9f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(zeit * 13f));
        // Kern aus gluehendem Gestein, aussen dunkle Meteoritenkruste
        matrices.push();
        matrices.scale(g, g * 0.9f, g * 0.95f);
        matrices.translate(-0.5, -0.5, -0.5);
        bloecke.renderBlockAsEntity(ModBloecke.METEORITENGESTEIN.getDefaultState(), matrices, vertexConsumers,
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
        matrices.pop();
        matrices.scale(g * 1.08f, g * 0.7f, g * 1.02f);
        matrices.translate(-0.5, -0.5, -0.5);
        bloecke.renderBlockAsEntity(ModBloecke.GLUEHENDES_LAVAGESTEIN.getDefaultState(), matrices, vertexConsumers,
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override
    public boolean shouldRender(MeteorEntity entity, net.minecraft.client.render.Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public Identifier getTexture(MeteorEntity entity) {
        return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE;
    }
}
