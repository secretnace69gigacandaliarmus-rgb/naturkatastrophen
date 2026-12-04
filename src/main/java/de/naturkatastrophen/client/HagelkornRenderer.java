package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.HagelkornEntity;
import de.naturkatastrophen.registry.ModBloecke;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Zeichnet ein Hagelkorn als kleinen, taumelnden Eisbrocken. */
public class HagelkornRenderer extends EntityRenderer<HagelkornEntity> {
    private final BlockRenderManager bloecke;

    public HagelkornRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.bloecke = ctx.getBlockRenderManager();
        this.shadowRadius = 0.1f;
    }

    @Override
    public void render(HagelkornEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        float g = entity.getGroesse();
        float zeit = entity.age + tickDelta;
        matrices.push();
        matrices.translate(0, g * 0.5, 0);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(zeit * 31f + entity.getId() * 50f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(zeit * 27f));
        matrices.scale(g, g, g);
        matrices.translate(-0.5, -0.5, -0.5);
        bloecke.renderBlockAsEntity(ModBloecke.HAGELEIS.getDefaultState(), matrices, vertexConsumers, light, OverlayTexture.DEFAULT_UV);
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override
    public Identifier getTexture(HagelkornEntity entity) {
        return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE;
    }
}
