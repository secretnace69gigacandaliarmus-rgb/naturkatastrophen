package de.naturkatastrophen.mixin;

import de.naturkatastrophen.client.wetter.WetterClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unter einer eigenen Wolkendecke (oder vor einer Sturmfront) keine kloetzchenfoermigen Vanilla-Wolken zeichnen. */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "renderClouds(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;FDDD)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void naturkatastrophen$wolken(MatrixStack matrices, Matrix4f projection, float tickDelta,
                                          double x, double y, double z, CallbackInfo ci) {
        if (WetterClient.vanillaWolkenAus()) ci.cancel();
    }
}
