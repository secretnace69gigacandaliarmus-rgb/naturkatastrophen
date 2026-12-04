package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.TruemmerEntity;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Fliegende Truemmer: der echte Block (Erde, Bretter, Stamm, Felsbrocken ...) taumelnd und skaliert. */
public class TruemmerRenderer extends EntityRenderer<TruemmerEntity> {
    private final BlockRenderManager bloecke;

    public TruemmerRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.bloecke = ctx.getBlockRenderManager();
        this.shadowRadius = 0.35f;
        this.shadowOpacity = 0.6f;
    }

    @Override
    public void render(TruemmerEntity e, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, int light) {
        BlockState s = e.getBlock();
        if (s == null || s.getRenderType() != BlockRenderType.MODEL) return;
        float g = e.getGroesse();
        int id = e.getId();
        // jede Scholle taumelt um ihre eigene Achse und mit eigenem Tempo
        Vector3f achse = new Vector3f(((id * 37) % 97) / 97f - 0.5f, ((id * 53) % 89) / 89f - 0.3f, ((id * 71) % 83) / 83f - 0.5f);
        if (achse.lengthSquared() < 1e-4f) achse.set(0, 1, 0);
        achse.normalize();
        float tempo = 0.08f + ((id * 13) % 17) / 17f * 0.22f;
        double v = e.getVelocity().length();
        float winkel = (e.age + tickDelta) * tempo * (float) Math.min(1.5, 0.35 + v * 1.5);
        matrices.push();
        matrices.translate(0, g * 0.5, 0);
        matrices.multiply(new Quaternionf().rotationAxis(winkel, achse));
        matrices.scale(g, g, g);
        matrices.translate(-0.5, -0.5, -0.5);
        bloecke.renderBlockAsEntity(s, matrices, vcp, light, OverlayTexture.DEFAULT_UV);
        matrices.pop();
        super.render(e, yaw, tickDelta, matrices, vcp, light);
    }

    @Override
    public Identifier getTexture(TruemmerEntity entity) {
        return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE;
    }
}
