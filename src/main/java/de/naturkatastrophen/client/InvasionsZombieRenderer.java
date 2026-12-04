package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.InvasionsZombieEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.util.Identifier;

/** Invasionszombies: eigene Haut je nach Rolle (Graeber, Baumeister, Sprengmeister, Springer). */
public class InvasionsZombieRenderer extends ZombieEntityRenderer {
    private static final Identifier[] HAUT = {
            SchwarzesLochRenderer.tex("zombie_graeber"), SchwarzesLochRenderer.tex("zombie_baumeister"),
            SchwarzesLochRenderer.tex("zombie_sprengmeister"), SchwarzesLochRenderer.tex("zombie_springer")};

    public InvasionsZombieRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public Identifier getTexture(ZombieEntity e) {
        if (e instanceof InvasionsZombieEntity z) return HAUT[Math.floorMod(z.getArt(), HAUT.length)];
        return super.getTexture(e);
    }

    @Override
    protected float getAnimationCounter(ZombieEntity e, float tickDelta) {
        // der Sprengmeister blinkt weiss wie ein Creeper, sobald die Lunte brennt
        if (e instanceof InvasionsZombieEntity z && z.getZuender() > 0) {
            int t = z.getZuender();
            return (t / (t < 15 ? 2 : 4)) % 2 == 0 ? 0.7f : 0f;
        }
        return 0f;
    }

    @Override
    protected void scale(ZombieEntity e, MatrixStack matrices, float amount) {
        if (e instanceof InvasionsZombieEntity z) {
            float s = switch (z.getArt()) {
                case InvasionsZombieEntity.BAUMEISTER -> 1.08f;
                case InvasionsZombieEntity.SPRINGER -> 0.92f;
                default -> 1f;
            };
            if (z.getZuender() > 0) s *= 1f + 0.06f * (40 - z.getZuender()) / 40f;
            matrices.scale(s, s, s);
        }
        super.scale(e, matrices, amount);
    }
}
