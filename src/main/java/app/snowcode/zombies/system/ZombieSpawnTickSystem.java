package app.snowcode.zombies.system;

import app.snowcode.zombies.ZombiesPlugin;
import app.snowcode.zombies.config.ZombiesGameConfig;
import app.snowcode.zombies.event.ZombiesEventBroadcaster;
import app.snowcode.zombies.manager.ZombiesGameManager;
import app.snowcode.zombies.spawner.ZombieSpawner;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.component.system.DelayedSystem;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.Set;
import java.util.logging.Level;

/**
 * System that periodically spawns zombies for active games.
 * Runs at a configurable interval to gradually spawn zombies
 * rather than all at once.
 */
public class ZombieSpawnTickSystem extends DelayedSystem<EntityStore> {
    
    // How often to attempt spawning (in seconds)
    private static final float SPAWN_INTERVAL = 2.0f;
    
    // Maximum zombies to spawn per tick
    private static final int MAX_SPAWNS_PER_TICK = 3;

    // Delay between rounds (in seconds)
    private static final float INTERMISSION_SECONDS = 7.0f;
    
    private ZombiesPlugin plugin;
    private boolean initialized = false;
    
    public ZombieSpawnTickSystem() {
        super(SPAWN_INTERVAL);
    }
    
    public void initialize(ZombiesPlugin plugin) {
        this.plugin = plugin;
        this.initialized = true;
    }
    
    public boolean isInitialized() {
        return initialized;
    }
    
    @Override
    public void delayedTick(float dt, int systemIndex, @Nonnull Store<EntityStore> store) {
        if (!initialized) {
            return;
        }

        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        ZombieSpawner spawner = ZombieSpawner.getInstance();

        World world = store.getExternalData().getWorld();
        
        // Process all active games
        Set<String> activeGames = manager.getActiveGameNames();
        
        for (String gameName : activeGames) {
            ZombiesGameConfig config = manager.getGame(gameName);
            
            if (config == null || !config.isGameActive()) {
                continue;
            }

            // If we're between rounds, run countdown and start next round when it expires.
            if (config.isIntermissionActive()) {
                if (!config.isIntermissionAnnounced()) {
                    ZombiesEventBroadcaster.broadcastRoundComplete(world, config);
                    int seconds = (int)Math.ceil(config.getIntermissionSecondsRemaining());
                    ZombiesEventBroadcaster.broadcastNextRoundCountdown(world, config, seconds);
                    config.markIntermissionAnnounced();
                }

                config.tickIntermission(dt);
                if (config.getIntermissionSecondsRemaining() <= 0.0f) {
                    manager.startNextRound(gameName);
                    ZombiesEventBroadcaster.broadcastRoundStart(world, config);
                }
                continue;
            }
            
            // Check if there are zombies to spawn
            int toSpawn = manager.getZombiesToSpawnThisRound(gameName);
            
            if (toSpawn > 0) {
                // Spawn zombies for this game
                spawner.spawnRoundZombies(store, gameName, MAX_SPAWNS_PER_TICK);
                
                log(Level.FINE, "Spawning zombies for " + gameName + 
                    " - " + toSpawn + " remaining to spawn");
            } else if (config.getCurrentRound() > 0 && config.getZombiesAlive() <= 0) {
                // Round is complete: everything has spawned (toSpawn==0) and nothing is alive.
                config.beginIntermission(INTERMISSION_SECONDS);
            }
        }
    }
    
    private void log(Level level, String message) {
        if (plugin != null) {
            plugin.getLogger().at(level).log("[SpawnTick] " + message);
        } else {
            System.out.println("[SpawnTick] " + message);
        }
    }
}
