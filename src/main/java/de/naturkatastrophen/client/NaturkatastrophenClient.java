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
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public class NaturkatastrophenClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.TORNADO, TornadoRenderer::new);
        EntityRendererRegistry.register(ModEntities.LAVABOMBE, LavabombeRenderer::new);
        EntityRendererRegistry.register(ModEntities.METEOR, MeteorRenderer::new);
        EntityRendererRegistry.register(ModEntities.HAGELKORN, HagelkornRenderer::new);
        EntityRendererRegistry.register(ModEntities.TRUEMMER, TruemmerRenderer::new);
        EntityRendererRegistry.register(ModEntities.TSUNAMI, TsunamiRenderer::new);
        EntityRendererRegistry.register(ModEntities.SCHWARZES_LOCH, SchwarzesLochRenderer::new);
        EntityRendererRegistry.register(ModEntities.KUGELBLITZ, KugelblitzRenderer::new);
        EntityRendererRegistry.register(ModEntities.MUTTERSCHIFF, MutterschiffRenderer::new);
        EntityRendererRegistry.register(ModEntities.UFO, UfoRenderer::new);
        EntityRendererRegistry.register(ModEntities.ALIEN, AlienRenderer::new);
        EntityRendererRegistry.register(ModEntities.LASER, LaserRenderer::new);
        EntityRendererRegistry.register(ModEntities.INVASIONS_ZOMBIE, InvasionsZombieRenderer::new);
        EntityRendererRegistry.register(ModEntities.HUBSCHRAUBER, HubschrauberRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(de.naturkatastrophen.client.modell.AlienModell.SCHICHT,
                de.naturkatastrophen.client.modell.AlienModell::daten);
        EntityModelLayerRegistry.registerModelLayer(de.naturkatastrophen.client.modell.HubschrauberModell.SCHICHT,
                de.naturkatastrophen.client.modell.HubschrauberModell::daten);
        BlockRenderLayerMap.INSTANCE.putBlock(de.naturkatastrophen.registry.ModBloecke.GLATTEIS, RenderLayer.getTranslucent());
        BlockRenderLayerMap.INSTANCE.putBlock(de.naturkatastrophen.registry.ModBloecke.EISZAPFEN, RenderLayer.getTranslucent());
        BlockRenderLayerMap.INSTANCE.putBlock(de.naturkatastrophen.registry.ModBloecke.VERDORRTES_LAUB, RenderLayer.getCutoutMipped());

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
        p.register(ModPartikel.HEUSCHRECKE, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.HEUSCHRECKE));
        p.register(ModPartikel.LAVATROPFEN, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.LAVATROPFEN));
        p.register(ModPartikel.FUNKE, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.FUNKE));
        p.register(ModPartikel.STRAHL, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.STRAHL));
        p.register(ModPartikel.ANOMALIE, sprites -> new KleinPartikel.Fabrik(sprites, KleinPartikel.Art.ANOMALIE));
        p.register(ModPartikel.FEUERBALL, WolkenPartikel::feuerball);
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

        HudAnzeige.init();
        Demo.init();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KameraWackeln.tick(client);
            TornadoEffekte.tick(client);
            WetterClient.tick(client);
            HudAnzeige.tick(client);
            de.naturkatastrophen.client.wetter.HimmelsEffekte.tick(client);
        });
    }
}
