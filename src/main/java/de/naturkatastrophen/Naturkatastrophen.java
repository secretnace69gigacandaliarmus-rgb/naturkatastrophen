package de.naturkatastrophen;

import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Naturkatastrophen implements ModInitializer {
    public static final String MOD_ID = "naturkatastrophen";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModRegeln.init();
        ModBloecke.init();
        ModPartikel.init();
        ModSounds.init();
        ModEntities.init();
        de.naturkatastrophen.registry.ModEffekte.init();
        de.naturkatastrophen.registry.ModItems.init();

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> KatastrophenBefehl.registrieren(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(KatastrophenManager::tick);

        // Beim Beenden aufraeumen (z. B. das Tsunami-Wasser wieder entfernen)
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> KatastrophenManager.stoppeAlle());

        Selbsttest.init();
        LOGGER.info("Naturkatastrophen geladen: 30 Katastrophen");
    }
}
