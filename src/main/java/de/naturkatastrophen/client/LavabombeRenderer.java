package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.LavabombeEntity;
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

/** Zeichnet eine Lavabombe als taumelnden, selbst leuchtenden Gluehgesteinsbrocken. */
public class LavabombeRenderer extends EntityRenderer<LavabombeEntity> {
    private final BlockRenderManager bloecke;

    public LavabombeRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.bloecke = ctx.getBlockRenderManager();
        this.shadowRadius = 0.25f;
    }

    @Override
    public void render(LavabombeEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        float g = entity.getGroesse();
        float zeit = entity.age + tickDelta;
        matrices.push();
        matrices.translate(0, g * 0.5, 0);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(zeit * 17f + entity.getId() * 40f));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(zeit * 23f));
        matrices.scale(g, g * 0.85f, g * 0.95f);
        matrices.translate(-0.5, -0.5, -0.5);
        bloecke.renderBlockAsEntity(ModBloecke.GLUEHENDES_LAVAGESTEIN.getDefaultState(), matrices, vertexConsumers,
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override
    public Identifier getTexture(LavabombeEntity entity) {
        return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE;
    }
}
