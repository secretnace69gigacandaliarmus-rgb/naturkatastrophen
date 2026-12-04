package de.naturkatastrophen.client.modell;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.HubschrauberEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Rumpf des Zombie-Hubschraubers (die Rotoren zeichnet der Renderer, weil sie viel zu lang fuer die Textur waeren). */
public class HubschrauberModell extends EntityModel<HubschrauberEntity> {
    public static final EntityModelLayer SCHICHT = new EntityModelLayer(new Identifier(Naturkatastrophen.MOD_ID, "zombie_hubschrauber"), "main");
    private final ModelPart wurzel;

    public HubschrauberModell(ModelPart wurzel) {
        this.wurzel = wurzel;
    }

    public static TexturedModelData daten() {
        ModelData md = new ModelData();
        ModelPartData w = md.getRoot();
        w.addChild("rumpf", ModelPartBuilder.create().uv(0, 0).cuboid(-6f, 6f, -10f, 12, 12, 22), ModelTransform.NONE);
        w.addChild("kanzel", ModelPartBuilder.create().uv(68, 0).cuboid(-5f, 7f, -16f, 10, 10, 6), ModelTransform.NONE);
        w.addChild("heck", ModelPartBuilder.create().uv(0, 34).cuboid(-2f, 9f, 12f, 4, 4, 26), ModelTransform.NONE);
        w.addChild("finne", ModelPartBuilder.create().uv(100, 0).cuboid(-0.5f, 2f, 34f, 1, 9, 5), ModelTransform.NONE);
        w.addChild("mast", ModelPartBuilder.create().uv(112, 0).cuboid(-1.5f, 3f, -1.5f, 3, 3, 3), ModelTransform.NONE);
        w.addChild("kufen", ModelPartBuilder.create()
                .uv(60, 34).cuboid(-8f, 22f, -13f, 1, 1, 26)
                .uv(60, 34).cuboid(7f, 22f, -13f, 1, 1, 26)
                .uv(112, 8).cuboid(-7.5f, 18f, -7f, 1, 4, 1)
                .uv(112, 8).cuboid(-7.5f, 18f, 6f, 1, 4, 1)
                .uv(112, 8).cuboid(6.5f, 18f, -7f, 1, 4, 1)
                .uv(112, 8).cuboid(6.5f, 18f, 6f, 1, 4, 1), ModelTransform.NONE);
        return TexturedModelData.of(md, 128, 64);
    }

    @Override
    public void setAngles(HubschrauberEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, float red, float green, float blue, float alpha) {
        wurzel.render(matrices, vertices, light, overlay, red, green, blue, alpha);
    }
}
