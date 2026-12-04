package de.naturkatastrophen.mixin;

import de.naturkatastrophen.client.wetter.WetterClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Faerbt Himmel und Wolken und dunkelt das Licht ab, wenn eigenes Wetter herrscht. */
@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void naturkatastrophen$himmel(Vec3d cameraPos, float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        cir.setReturnValue(WetterClient.himmelFarbe(cir.getReturnValue()));
    }

    @Inject(method = "getCloudsColor", at = @At("RETURN"), cancellable = true)
    private void naturkatastrophen$wolken(float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        cir.setReturnValue(WetterClient.wolkenFarbe(cir.getReturnValue()));
    }

    @Inject(method = "getSkyBrightness", at = @At("RETURN"), cancellable = true)
    private void naturkatastrophen$licht(float tickDelta, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(WetterClient.himmelHelligkeit(cir.getReturnValue()));
    }
}
