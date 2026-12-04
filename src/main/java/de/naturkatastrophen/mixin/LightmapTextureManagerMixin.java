package de.naturkatastrophen.mixin;

import de.naturkatastrophen.client.wetter.WetterClient;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Unter Unwetterwolken wird das Licht grau statt mondlichtblau. */
@Mixin(LightmapTextureManager.class)
public abstract class LightmapTextureManagerMixin {
    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lorg/joml/Vector3f;<init>(FFF)V", ordinal = 0),
            index = 2, require = 0)
    private float naturkatastrophen$keinBlau(float r, float g, float b) {
        return WetterClient.lichtBlau(r, b);
    }
}
