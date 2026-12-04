package de.naturkatastrophen.client.wetter;

import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;

/** Dauergeraeusch des Wetters (Wind, Starkregen, Hagel ...), dessen Lautstaerke dem Wetter folgt. */
public class WetterSound extends MovingSoundInstance {
    private final SoundEvent ereignis;
    private float aktuell;
    private int leise;

    public WetterSound(SoundEvent ereignis) {
        super(ereignis, SoundCategory.WEATHER, SoundInstance.createRandom());
        this.ereignis = ereignis;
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

    public void beenden() {
        setDone();
    }

    @Override
    public void tick() {
        float ziel = WetterClient.lautstaerke(ereignis);
        aktuell += (ziel - aktuell) * 0.05f;
        volume = MathHelper.clamp(aktuell, 0.001f, 1f);
        if (aktuell < 0.01f) {
            if (++leise > 60) setDone();
        } else {
            leise = 0;
        }
    }
}
