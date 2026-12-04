package de.naturkatastrophen.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import de.naturkatastrophen.client.wetter.WetterClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nebelfarbe und Nebeldichte fuer das eigene Wetter (Whiteout, Sandsturm, Aschewolke ...). */
@Mixin(BackgroundRenderer.class)
public abstract class BackgroundRendererMixin {
    @Shadow private static float red;
    @Shadow private static float green;
    @Shadow private static float blue;

    @Inject(method = "render", at = @At("TAIL"))
    private static void naturkatastrophen$nebelFarbe(Camera camera, float tickDelta, ClientWorld world, int viewDistance,
                                                    float skyDarkness, CallbackInfo ci) {
        if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;
        float[] f = WetterClient.nebelFarbe(red, green, blue);
        if (f == null) return;
        red = f[0];
        green = f[1];
        blue = f[2];
        RenderSystem.clearColor(red, green, blue, 0.0f);
    }

    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void naturkatastrophen$nebelDichte(Camera camera, BackgroundRenderer.FogType fogType, float viewDistance,
                                                     boolean thickFog, float tickDelta, CallbackInfo ci) {
        if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;
        WetterClient.nebelAnwenden(fogType == BackgroundRenderer.FogType.FOG_SKY);
    }
}
