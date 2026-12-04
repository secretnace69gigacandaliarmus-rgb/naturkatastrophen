package de.naturkatastrophen.client;

import de.naturkatastrophen.client.modell.AlienModell;
import de.naturkatastrophen.entity.AlienEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Alien mit eigenem Modell und Textur; die riesigen Augen leuchten im Dunkeln gruen. */
public class AlienRenderer extends MobEntityRenderer<AlienEntity, BipedEntityModel<AlienEntity>> {
    private static final Identifier HAUT = SchwarzesLochRenderer.tex("alien");
    private static final RenderLayer AUGEN = RenderLayer.getEyes(SchwarzesLochRenderer.tex("alien_augen"));

    public AlienRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new BipedEntityModel<>(ctx.getPart(AlienModell.SCHICHT)), 0.4f);
        this.addFeature(new EyesFeatureRenderer<>(this) {
            @Override
            public RenderLayer getEyesTexture() {
                return AUGEN;
            }
        });
    }

    @Override
    protected void scale(AlienEntity entity, MatrixStack matrices, float amount) {
        matrices.scale(0.95f, 0.95f, 0.95f);
    }

    @Override
    public Identifier getTexture(AlienEntity entity) {
        return HAUT;
    }
}
