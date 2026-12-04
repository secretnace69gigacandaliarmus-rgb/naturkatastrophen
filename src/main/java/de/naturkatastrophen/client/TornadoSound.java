package de.naturkatastrophen.client;

import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.registry.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;

/** Dauerhaftes Toesen, das dem Tornado folgt und mit der Entfernung leiser wird. */
public class TornadoSound extends MovingSoundInstance {
    private final TornadoEntity tornado;

    public TornadoSound(TornadoEntity tornado) {
        super(ModSounds.TORNADO, SoundCategory.WEATHER, SoundInstance.createRandom());
        this.tornado = tornado;
        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = 0.01f;
        this.attenuationType = SoundInstance.AttenuationType.NONE;
        this.x = tornado.getX();
        this.y = tornado.getY() + 6;
        this.z = tornado.getZ();
    }

    @Override
    public boolean shouldAlwaysPlay() {
        return true;
    }

    @Override
    public void tick() {
        PlayerEntity spieler = MinecraftClient.getInstance().player;
        if (tornado.isRemoved() || spieler == null) {
            setDone();
            return;
        }
        x = tornado.getX();
        y = tornado.getY() + 6;
        z = tornado.getZ();
        double d = Math.sqrt(spieler.squaredDistanceTo(x, y, z));
        float naehe = (float) MathHelper.clamp(1 - d / 220.0, 0, 1);
        float s = tornado.getStaerke(1f);
        volume = MathHelper.clamp(s * (float) Math.pow(naehe, 1.5) * 1.3f, 0.001f, 1f);
        pitch = 0.75f + 0.25f * s;
    }
}
