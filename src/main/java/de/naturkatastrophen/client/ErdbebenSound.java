package de.naturkatastrophen.client;

import de.naturkatastrophen.registry.ModSounds;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;

/** Tiefes Grollen, dessen Lautstaerke der aktuellen Erdbebenstaerke folgt. */
public class ErdbebenSound extends MovingSoundInstance {
    private int leise;

    public ErdbebenSound() {
        super(ModSounds.ERDBEBEN, SoundCategory.WEATHER, SoundInstance.createRandom());
        this.repeat = true;
        this.repeatDelay = 0;
        this.relative = true;
        this.attenuationType = SoundInstance.AttenuationType.NONE;
        this.volume = 0.01f;
        this.x = 0;
        this.y = 0;
        this.z = 0;
    }

    @Override
    public boolean shouldAlwaysPlay() {
        return true;
    }

    @Override
    public void tick() {
        float r = KameraWackeln.rumpeln();
        volume = MathHelper.clamp(r * 1.4f, 0.001f, 1f);
        pitch = 0.85f + 0.2f * r;
        if (r < 0.01f) {
            if (++leise > 40) setDone();
        } else {
            leise = 0;
        }
    }
}
