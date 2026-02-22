package app.snowcode.zombies.spawner;

import app.snowcode.zombies.ZombiesPlugin;
import app.snowcode.zombies.config.ZombiesGameConfig;
import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.npc.INonPlayerCharacter;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.NPCPlugin;
import it.unimi.dsi.fastutil.Pair;

import javax.annotation.Nonnull;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Handles spawning of zombies for the Zombies game mode.
 * Uses Hytale's ECS architecture with proper component setup.
 */
public class ZombieSpawner {
    
    private static ZombieSpawner instance;
    
    private ZombiesPlugin plugin;
    
    // Spawn delay between zombies (in ticks)
    private static final int SPAWN_DELAY_TICKS = 20; // 1 second
    
    private ZombieSpawner() {
    }
    
    public static synchronized ZombieSpawner getInstance() {
        if (instance == null) {
            instance = new ZombieSpawner();
        }
        return instance;
    }
    
    public void initialize(ZombiesPlugin plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Spawns a zombie entity at the specified position.
     * Uses world.execute() to ensure spawning on correct thread.
     * 
     * @param world The world to spawn in
     * @param gameName The game this zombie belongs to
     * @param position The spawn position
     * @param zombieType The type of zombie (e.g., "Zombie", "Zombie_Aberrant")
     */
    public void spawnZombie(@Nonnull World world, 
                           @Nonnull String gameName,
                           @Nonnull Vector3d position,
                           @Nonnull String zombieType) {
        
        // Execute on world thread for thread safety
        world.execute(() -> {
            try {
                doSpawnZombie(world.getEntityStore().getStore(), gameName, position, zombieType);
            } catch (Exception e) {
                log(Level.SEVERE, "Failed to spawn zombie: " + e.getMessage());
                e.printStackTrace();
            }
        });
    }
    
    /**
     * Internal spawn logic - must be called on world thread.
     * Based on Hytale spawning guide: creates holder, adds all required components
     * (model, transform, network, bounding box, etc.), then adds to store.
     */
    private void doSpawnZombie(@Nonnull Store<EntityStore> store,
                              @Nonnull String gameName,
                              @Nonnull Vector3d position,
                              @Nonnull String zombieType) {

        // NPCs must be spawned through the server's NPC pipeline so they receive a valid roleIndex/role.
        // Creating an entity with only an NPCEntity component results in role=null and an invalid ref.
        NPCPlugin npcPlugin = NPCPlugin.get();
        if (npcPlugin == null) {
            log(Level.SEVERE, "NPCPlugin is not available; cannot spawn zombies.");
            return;
        }

        Vector3f rotation = new Vector3f(0.0f, 0.0f, 0.0f);
        Pair<Ref<EntityStore>, INonPlayerCharacter> npcPair = npcPlugin.spawnNPC(store, zombieType, null, position, rotation);
        if (npcPair == null) {
            if (!"Zombie".equals(zombieType)) {
                log(Level.WARNING, "Unknown zombie NPC type: " + zombieType + " - falling back to Zombie");
                npcPair = npcPlugin.spawnNPC(store, "Zombie", null, position, rotation);
            }
        }

        if (npcPair == null || npcPair.first() == null || !npcPair.first().isValid()) {
            log(Level.WARNING, "Failed to spawn zombie NPC (invalid ref). Type=" + zombieType);
            return;
        }

        Ref<EntityStore> zombieRef = npcPair.first();

        // Get the UUID from the entity after it's added
        UUIDComponent uuidComp = store.getComponent(zombieRef, UUIDComponent.getComponentType());
        UUID actualUuid = uuidComp != null ? uuidComp.getUuid() : UUID.randomUUID();

        // Register with game manager
        ZombiesGameManager.getInstance().registerZombie(gameName, actualUuid, zombieRef);

        log(Level.INFO, "Spawned " + zombieType + " at " +
            String.format("(%.1f, %.1f, %.1f)", position.getX(), position.getY(), position.getZ()) +
            " for game " + gameName);
    }
    
    /**
     * Spawns zombies for the current round at active spawn points.
     * Call this after starting a round to begin spawning.
     * 
     * @param world The world to spawn in
     * @param gameName The game to spawn for
     * @param maxSpawnsPerTick Maximum zombies to spawn in one tick
     */
    public void spawnRoundZombies(@Nonnull World world, 
                                  @Nonnull String gameName,
                                  int maxSpawnsPerTick) {
        spawnRoundZombies(world.getEntityStore().getStore(), gameName, maxSpawnsPerTick);
    }

    /**
     * Store-thread-safe round spawning. Call this from an ECS system tick.
     */
    public void spawnRoundZombies(@Nonnull Store<EntityStore> store,
                                  @Nonnull String gameName,
                                  int maxSpawnsPerTick) {
        
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        ZombiesGameConfig config = manager.getGame(gameName);
        
        if (config == null || !config.isGameActive()) {
            return;
        }
        
        int toSpawn = manager.getZombiesToSpawnThisRound(gameName);
        if (toSpawn <= 0) {
            return;
        }
        
        // Limit spawns per call
        int spawnsThisTick = Math.min(toSpawn, maxSpawnsPerTick);
        String zombieType = config.getZombieTypeForCurrentRound();
        
        for (int i = 0; i < spawnsThisTick; i++) {
            // Get a random active spawn point (near players)
            ZombiesGameConfig.SpawnPoint spawnPoint = 
                manager.getRandomActiveSpawnPoint(gameName, store);
            
            if (spawnPoint == null) {
                // No active spawn points - players not near any
                log(Level.FINE, "No active spawn points available for " + gameName);
                break;
            }
            
            // Add slight randomization to prevent stacking
            Vector3d position = randomizePosition(spawnPoint.toVector3d(), 2.0);
            
            // Spawn the zombie
            doSpawnZombie(store, gameName, position, zombieType);
        }
    }
    
    /**
     * Adds random offset to a position to prevent entity stacking.
     */
    private Vector3d randomizePosition(Vector3d base, double maxOffset) {
        double offsetX = (Math.random() - 0.5) * 2 * maxOffset;
        double offsetZ = (Math.random() - 0.5) * 2 * maxOffset;
        return new Vector3d(
            base.getX() + offsetX,
            base.getY(),
            base.getZ() + offsetZ
        );
    }
    
    /**
     * Creates a zombie using the asset-based spawning approach.
     * This method should be used when you want to spawn a specific zombie
     * type defined in the game's assets.
     */
    public void spawnZombieFromAsset(@Nonnull World world,
                                     @Nonnull String gameName,
                                     @Nonnull Vector3d position,
                                     @Nonnull String assetId) {
        
        world.execute(() -> {
            try {
                Store<EntityStore> store = world.getEntityStore().getStore();
                doSpawnZombie(store, gameName, position, assetId);
                
            } catch (Exception e) {
                log(Level.SEVERE, "Failed to spawn zombie from asset: " + e.getMessage());
            }
        });
    }
    
    /**
     * Despawns all zombies for a specific game.
     */
    public void despawnAllZombies(@Nonnull World world, @Nonnull String gameName) {
        world.execute(() -> {
            Store<EntityStore> store = world.getEntityStore().getStore();
            
            for (Ref<EntityStore> zombieRef : ZombiesGameManager.getInstance().getActiveZombieRefs(gameName)) {
                if (zombieRef.isValid()) {
                    store.removeEntity(zombieRef, RemoveReason.REMOVE);
                }
            }
            
            log(Level.INFO, "Despawned all zombies for game " + gameName);
        });
    }
    
    private void log(Level level, String message) {
        if (plugin != null) {
            plugin.getLogger().at(level).log("[ZombieSpawner] " + message);
        } else {
            System.out.println("[ZombieSpawner] " + message);
        }
    }
}
