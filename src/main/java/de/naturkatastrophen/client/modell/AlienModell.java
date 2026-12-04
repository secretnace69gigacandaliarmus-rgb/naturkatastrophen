package de.naturkatastrophen.client.modell;

import de.naturkatastrophen.Naturkatastrophen;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

/**
 * Modell der Aliens: riesiger, nach hinten gewoelbter Schaedel, duenner Hals und Rumpf, lange duenne Arme bis
 * zu den Knien und staksige Beine. Die Teile tragen die Namen des Menschenmodells, damit die Lauf- und
 * Kopfanimationen von Minecraft funktionieren.
 */
public final class AlienModell {
    public static final EntityModelLayer SCHICHT = new EntityModelLayer(new Identifier(Naturkatastrophen.MOD_ID, "alien"), "main");

    private AlienModell() {}

    public static TexturedModelData daten() {
        ModelData md = new ModelData();
        ModelPartData wurzel = md.getRoot();
        wurzel.addChild("head", ModelPartBuilder.create()
                        .uv(0, 0).cuboid(-4.5f, -10f, -4.5f, 9, 10, 9)
                        .uv(36, 0).cuboid(-3.5f, -13f, -2.5f, 7, 4, 7),
                ModelTransform.pivot(0, 0, 0));
        wurzel.addChild("hat", ModelPartBuilder.create(), ModelTransform.pivot(0, 0, 0));
        wurzel.addChild("body", ModelPartBuilder.create()
                        .uv(0, 20).cuboid(-3f, 0f, -1.5f, 6, 12, 3)
                        .uv(40, 20).cuboid(-1f, -1f, -1f, 2, 2, 2),
                ModelTransform.pivot(0, 0, 0));
        wurzel.addChild("right_arm", ModelPartBuilder.create().uv(18, 20).cuboid(-1f, -1f, -1f, 2, 15, 2),
                ModelTransform.pivot(-4.5f, 2f, 0));
        wurzel.addChild("left_arm", ModelPartBuilder.create().uv(18, 20).mirrored().cuboid(-1f, -1f, -1f, 2, 15, 2),
                ModelTransform.pivot(4.5f, 2f, 0));
        wurzel.addChild("right_leg", ModelPartBuilder.create().uv(26, 20).cuboid(-1f, 0f, -1f, 2, 12, 2),
                ModelTransform.pivot(-1.6f, 12f, 0));
        wurzel.addChild("left_leg", ModelPartBuilder.create().uv(26, 20).mirrored().cuboid(-1f, 0f, -1f, 2, 12, 2),
                ModelTransform.pivot(1.6f, 12f, 0));
        return TexturedModelData.of(md, 64, 64);
    }
}
