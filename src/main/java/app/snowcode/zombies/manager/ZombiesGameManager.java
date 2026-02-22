package app.snowcode.zombies.manager;

import app.snowcode.zombies.ZombiesPlugin;
import app.snowcode.zombies.config.ZombiesGameConfig;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Singleton manager for handling all Zombies game instances.
 * Manages game state, round progression, and spawning coordination.
 */
public class ZombiesGameManager {
    
    private static ZombiesGameManager instance;
    
    // Active game instances by name
    private final Map<String, ZombiesGameConfig> activeGames;
    
    // Track zombies per game (zombie UUID -> game name)
    private final Map<UUID, String> zombieToGame;
    
    // Track active zombie refs per game
    private final Map<String, Set<Ref<EntityStore>>> activeZombieRefs;
    
    // Data folder for persistence
    private Path dataFolder;
    
    // Plugin reference for logging
    private ZombiesPlugin plugin;
    
    private ZombiesGameManager() {
        this.activeGames = new ConcurrentHashMap<>();
        this.zombieToGame = new ConcurrentHashMap<>();
        this.activeZombieRefs = new ConcurrentHashMap<>();
    }
    
    /**
     * Gets the singleton instance of the manager.
     */
    public static synchronized ZombiesGameManager getInstance() {
        if (instance == null) {
            instance = new ZombiesGameManager();
        }
        return instance;
    }
    
    /**
     * Initializes the manager with plugin reference and data folder.
     */
    public void initialize(ZombiesPlugin plugin, Path dataFolder) {
        this.plugin = plugin;
        this.dataFolder = dataFolder;

        // Support hot-reload scenarios and keep startup deterministic.
        this.activeGames.clear();
        this.zombieToGame.clear();
        this.activeZombieRefs.clear();

        // Load persisted games so commands work after server restart.
        loadGamesFromDisk();
    }
    
    // ==================== GAME LIFECYCLE ====================
    
    /**
     * Creates a new Zombies game instance.
     */
    public boolean createGame(String name) {
        String key = name.toLowerCase();
        if (activeGames.containsKey(key)) {
            return false; // Game already exists
        }

        // Avoid silently reusing an existing config file (that should be loaded at startup).
        if (dataFolder != null && ZombiesGameConfig.exists(dataFolder, key)) {
            // Ensure it's available in-memory for follow-up commands.
            getGame(key);
            return false;
        }
        
        // Create new game
        ZombiesGameConfig config = new ZombiesGameConfig(key);
        activeGames.put(key, config);
        activeZombieRefs.put(key, ConcurrentHashMap.newKeySet());
        
        // Save to disk
        try {
            config.save(dataFolder);
            log(Level.INFO, "Created new game: " + name);
        } catch (IOException e) {
            log(Level.SEVERE, "Failed to save game config: " + e.getMessage());
        }
        
        return true;
    }
    
    /**
     * Gets a game by name.
     */
    @Nullable
    public ZombiesGameConfig getGame(String name) {
        String key = name.toLowerCase();
        ZombiesGameConfig config = activeGames.get(key);
        if (config != null) {
            return config;
        }

        // Lazy-load for safety (e.g., if a config was created while the server was running).
        if (dataFolder == null) {
            return null;
        }
        try {
            ZombiesGameConfig loaded = ZombiesGameConfig.load(dataFolder, key);
            if (loaded != null) {
                loaded.resetRuntimeState();
                activeGames.put(key, loaded);
                activeZombieRefs.putIfAbsent(key, ConcurrentHashMap.newKeySet());
            }
            return loaded;
        } catch (IOException e) {
            log(Level.WARNING, "Failed to lazy-load game '" + key + "': " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Checks if a game exists.
     */
    public boolean gameExists(String name) {
        String key = name.toLowerCase();
        if (activeGames.containsKey(key)) {
            return true;
        }
        return dataFolder != null && ZombiesGameConfig.exists(dataFolder, key);
    }

    /**
     * Loads all persisted game configs from disk.
     */
    private void loadGamesFromDisk() {
        if (dataFolder == null) {
            return;
        }

        try {
            Files.createDirectories(dataFolder);
        } catch (IOException e) {
            log(Level.WARNING, "Failed to create data folder: " + e.getMessage());
            return;
        }

        int loadedCount = 0;
        try (Stream<Path> paths = Files.list(dataFolder)) {
            for (Path path : (Iterable<Path>) paths::iterator) {
                String fileName = path.getFileName().toString();
                if (!fileName.toLowerCase().endsWith(".json")) {
                    continue;
                }

                String baseName = fileName.substring(0, fileName.length() - ".json".length()).toLowerCase();
                try {
                    ZombiesGameConfig config = ZombiesGameConfig.load(dataFolder, baseName);
                    if (config == null) {
                        continue;
                    }
                    config.resetRuntimeState();
                    activeGames.put(baseName, config);
                    activeZombieRefs.putIfAbsent(baseName, ConcurrentHashMap.newKeySet());
                    loadedCount++;
                } catch (Exception e) {
                    log(Level.WARNING, "Failed to load game config '" + fileName + "': " + e.getMessage());
                }
            }
        } catch (IOException e) {
            log(Level.WARNING, "Failed to list data folder: " + e.getMessage());
            return;
        }

        if (loadedCount > 0) {
            log(Level.INFO, "Loaded " + loadedCount + " Zombies game(s) from disk");
        }
    }
    
    /**
     * Gets all active game names.
     */
    public Set<String> getActiveGameNames() {
        return new HashSet<>(activeGames.keySet());
    }
    
    /**
     * Resets a game back to round 0 (pre-wave-1 state), clearing all runtime state.
     */
    public boolean resetGame(String name) {
        String key = name.toLowerCase();
        ZombiesGameConfig config = getGame(key);
        if (config == null) {
            return false;
        }

        config.setGameActive(false);
        config.setCurrentRound(0);
        config.setZombiesAlive(0);
        config.setZombiesKilledThisRound(0);
        config.clearIntermission();

        // Clean up tracked zombie refs / mappings for this game
        Set<Ref<EntityStore>> refs = activeZombieRefs.get(key);
        if (refs != null) {
            refs.clear();
        }
        zombieToGame.entrySet().removeIf(entry -> entry.getValue().equals(key));

        saveGame(key);
        log(Level.INFO, "Reset game '" + name + "' to wave 1");
        return true;
    }

    /**
     * Removes a game instance.
     */
    public boolean removeGame(String name) {
        String key = name.toLowerCase();
        ZombiesGameConfig config = activeGames.remove(key);
        if (config != null) {
            // Clean up zombies
            activeZombieRefs.remove(key);
            zombieToGame.entrySet().removeIf(entry -> entry.getValue().equals(key));
            
            // Delete config file
            try {
                config.delete(dataFolder);
            } catch (IOException e) {
                log(Level.WARNING, "Failed to delete config file: " + e.getMessage());
            }
            return true;
        }
        return false;
    }
    
    // ==================== SPAWN POINT MANAGEMENT ====================
    
    /**
     * Adds a spawn point to a game.
     */
    public boolean addSpawnPoint(String gameName, Vector3d position) {
        ZombiesGameConfig config = getGame(gameName);
        if (config == null) {
            return false;
        }
        
        config.addSpawnPoint(position);
        saveGame(gameName);
        return true;
    }
    
    /**
     * Gets spawn points near any player within the proximity radius.
     */
    public List<ZombiesGameConfig.SpawnPoint> getActiveSpawnPoints(
            String gameName, 
            Store<EntityStore> store) {
        
        ZombiesGameConfig config = getGame(gameName);
        if (config == null || config.getSpawnPoints().isEmpty()) {
            return Collections.emptyList();
        }
        
        List<ZombiesGameConfig.SpawnPoint> activePoints = new ArrayList<>();
        double proximityRadius = config.getPlayerProximityRadius();
        
        // Get all player positions
        List<Vector3d> playerPositions = getPlayerPositions(store);
        
        // Filter spawn points that are near at least one player
        for (ZombiesGameConfig.SpawnPoint spawnPoint : config.getSpawnPoints()) {
            for (Vector3d playerPos : playerPositions) {
                if (spawnPoint.distanceTo(playerPos) <= proximityRadius) {
                    activePoints.add(spawnPoint);
                    break; // This spawn point is active, move to next
                }
            }
        }
        
        return activePoints;
    }
    
    /**
     * Gets a random active spawn point (near players).
     */
    @Nullable
    public ZombiesGameConfig.SpawnPoint getRandomActiveSpawnPoint(
            String gameName, 
            Store<EntityStore> store) {
        
        List<ZombiesGameConfig.SpawnPoint> activePoints = getActiveSpawnPoints(gameName, store);
        if (activePoints.isEmpty()) {
            return null;
        }
        
        Random random = new Random();
        return activePoints.get(random.nextInt(activePoints.size()));
    }
    
    // ==================== ROUND MANAGEMENT ====================
    
    /**
     * Starts the next round for a game.
     */
    public void startNextRound(String gameName) {
        ZombiesGameConfig config = getGame(gameName);
        if (config == null) {
            return;
        }
        
        // Starting a round cancels any pending intermission countdown.
        config.clearIntermission();

        config.nextRound();
        config.setGameActive(true);
        
        int zombiesToSpawn = config.getZombiesForCurrentRound();
        // Alive should represent zombies currently spawned and alive in-world.
        // The spawn tick system uses (killed + alive) as "spawned so far".
        // So at the start of a round, nothing has spawned yet.
        config.setZombiesAlive(0);
        
        log(Level.INFO, "Starting round " + config.getCurrentRound() + 
            " for game " + gameName + " with " + zombiesToSpawn + " zombies");
        
        saveGame(gameName);
    }
    
    /**
     * Called when a zombie is killed.
     */
    public void onZombieKilled(UUID zombieUuid, String gameName) {
        ZombiesGameConfig config = getGame(gameName);
        if (config == null) {
            return;
        }
        
        config.decrementZombiesAlive();
        zombieToGame.remove(zombieUuid);
        
        log(Level.FINE, "Zombie killed in " + gameName + ". Remaining: " + config.getZombiesAlive());
        
        // A round is only complete once everything for the round has spawned AND all of it is dead.
        if (config.getZombiesAlive() <= 0 && getZombiesToSpawnThisRound(gameName) <= 0) {
            onRoundComplete(gameName);
        }
    }
    
    /**
     * Called when a round is complete.
     */
    private void onRoundComplete(String gameName) {
        ZombiesGameConfig config = getGame(gameName);
        if (config == null) {
            return;
        }
        
        log(Level.INFO, "Round " + config.getCurrentRound() + " complete for game " + gameName);
        
        // Save progress
        saveGame(gameName);
    }
    
    /**
     * Checks if the current round is complete.
     */
    public boolean isRoundComplete(String gameName) {
        ZombiesGameConfig config = getGame(gameName);
        if (config == null) {
            return false;
        }
        return config.getZombiesAlive() <= 0 && config.isGameActive();
    }
    
    // ==================== ZOMBIE TRACKING ====================
    
    /**
     * Registers a spawned zombie.
     */
    public void registerZombie(String gameName, UUID zombieUuid, Ref<EntityStore> zombieRef) {
        zombieToGame.put(zombieUuid, gameName.toLowerCase());
        
        Set<Ref<EntityStore>> refs = activeZombieRefs.get(gameName.toLowerCase());
        if (refs != null) {
            refs.add(zombieRef);
        }

        ZombiesGameConfig config = getGame(gameName);
        if (config != null && config.isGameActive()) {
            config.setZombiesAlive(config.getZombiesAlive() + 1);
        }
    }
    
    /**
     * Gets the game name for a zombie.
     */
    @Nullable
    public String getGameForZombie(UUID zombieUuid) {
        return zombieToGame.get(zombieUuid);
    }
    
    /**
     * Gets all active zombie refs for a game.
     */
    public Set<Ref<EntityStore>> getActiveZombieRefs(String gameName) {
        Set<Ref<EntityStore>> refs = activeZombieRefs.get(gameName.toLowerCase());
        if (refs == null) {
            return Collections.emptySet();
        }
        
        // Clean up invalid refs
        refs.removeIf(ref -> !ref.isValid());
        return refs;
    }
    
    /**
     * Gets how many zombies still need to be spawned this round.
     */
    public int getZombiesToSpawnThisRound(String gameName) {
        ZombiesGameConfig config = getGame(gameName);
        if (config == null) {
            return 0;
        }
        
        int totalForRound = config.getZombiesForCurrentRound();
        int killed = config.getZombiesKilledThisRound();
        int alive = config.getZombiesAlive();
        
        // Already spawned = killed + alive
        int spawned = killed + alive;
        return Math.max(0, totalForRound - spawned);
    }
    
    // ==================== HELPER METHODS ====================
    
    /**
     * Gets all player positions in the world.
     */
    private List<Vector3d> getPlayerPositions(Store<EntityStore> store) {
        List<Vector3d> positions = new ArrayList<>();
        
        store.forEachEntityParallel(Player.getComponentType(), (id, chunk, buffer) -> {
            TransformComponent transform = chunk.getComponent(id, TransformComponent.getComponentType());
            if (transform != null) {
                synchronized (positions) {
                    positions.add(transform.getPosition());
                }
            }
        });
        
        return positions;
    }
    
    /**
     * Saves a game configuration to disk.
     */
    private void saveGame(String gameName) {
        ZombiesGameConfig config = getGame(gameName);
        if (config != null) {
            try {
                config.save(dataFolder);
            } catch (IOException e) {
                log(Level.WARNING, "Failed to save game " + gameName + ": " + e.getMessage());
            }
        }
    }
    
    /**
     * Logs a message using the plugin logger.
     */
    private void log(Level level, String message) {
        if (plugin != null) {
            plugin.getLogger().at(level).log("[ZombiesManager] " + message);
        } else {
            System.out.println("[ZombiesManager] " + message);
        }
    }
    
    // ==================== CLEANUP ====================
    
    /**
     * Saves all active games on shutdown.
     */
    public void shutdown() {
        for (String gameName : activeGames.keySet()) {
            saveGame(gameName);
        }
        log(Level.INFO, "Saved all active games on shutdown");
    }
}
