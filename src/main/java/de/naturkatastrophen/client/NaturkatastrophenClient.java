package de.naturkatastrophen.client;

import de.naturkatastrophen.client.partikel.KleinPartikel;
import de.naturkatastrophen.client.partikel.VogelPartikel;
import de.naturkatastrophen.client.partikel.WolkenPartikel;
import de.naturkatastrophen.client.wetter.WetterClient;
import de.naturkatastrophen.client.wetter.WetterRenderer;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public class NaturkatastrophenClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.TORNADO, TornadoRenderer::new);
        EntityRendererRegistry.register(ModEntities.LAVABOMBE, LavabombeRenderer::new);
        EntityRendererRegistry.register(ModEntities.METEOR, MeteorRenderer::new);
        EntityRendererRegistry.register(ModEntities.HAGELKORN, HagelkornRenderer::new);

        ParticleFactoryRegistry p = ParticleFactoryRegistry.getInstance();
        p.register(ModPartikel.STAUB, WolkenPartikel::staub);
        p.register(ModPartikel.ASCHEWOLKE, WolkenPartikel::aschewolke);
        p.register(ModPartikel.DAMPF, WolkenPartikel::dampf);
        p.register(ModPartikel.WASSERNEBEL, WolkenPartikel::wassernebel);
        p.register(ModPartikel.RAUCH, WolkenPartikel::rauch);
        p.register(ModPartikel.SCHNEESTAUB, WolkenPartikel::schneestaub);
        p.register(ModPartikel.RAUCHSAEULE, WolkenPartikel::rauchsaeule);
        p.register(ModPartikel.TORNADOWOLKE, sprites -> {
            TornadoEffekte.wolkenSprites = sprites;
            return WolkenPartikel.tornadowolke(sprites);
        });
        p.register(ModPartikel.GISCHT, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.GISCHT));
        p.register(ModPartikel.GLUT, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.GLUT));
        p.register(ModPartikel.ASCHEFLOCKE, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.FLOCKE));
        p.register(ModPartikel.BLATT, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.BLATT));
        p.register(ModPartikel.EISSPLITTER, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.EIS));
        p.register(ModPartikel.SPRITZER, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.SPRITZER));
        p.register(ModPartikel.FLAMME, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.FLAMME));
        p.register(ModPartikel.VOGEL, VogelPartikel.Fabrik::new);
        p.register(ModPartikel.TRUEMMER, sprites -> {
            TornadoEffekte.truemmerSprites = sprites;
            return new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.TRUEMMER);
        });

        ClientPlayNetworking.registerGlobalReceiver(ModNetz.WACKELN, (client, handler, buf, responseSender) -> {
            float staerke = buf.readFloat();
            byte art = buf.readByte();
            client.execute(() -> KameraWackeln.empfangen(staerke, art));
        });
        ClientPlayNetworking.registerGlobalReceiver(ModNetz.WETTER,
                (client, handler, buf, responseSender) -> WetterClient.empfangen(client, buf));

        WorldRenderEvents.AFTER_TRANSLUCENT.register(WetterRenderer::render);

        Demo.init();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KameraWackeln.tick(client);
            TornadoEffekte.tick(client);
            WetterClient.tick(client);
        });
    }
}
