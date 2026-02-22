package app.snowcode.zombies.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hypixel.hytale.math.vector.Vector3d;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Configuration class for a Zombies game instance.
 * Stores spawn points, round settings, and game state.
 */
public class ZombiesGameConfig {
    
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();
    
    // Game identification
    private String gameName;
    
    // Spawn points for zombies
    private List<SpawnPoint> spawnPoints;
    
    // Round configuration
    private int currentRound;
    private int baseZombieCount;
    private double zombieMultiplierPerRound;
    
    // Game settings
    private double playerProximityRadius;
    private String defaultZombieType;
    private List<RoundConfig> roundConfigs;
    
    // Game state
    private boolean gameActive;
    private int zombiesAlive;
    private int zombiesKilledThisRound;

    // Runtime-only (not persisted) round transition state
    private transient boolean intermissionActive;
    private transient float intermissionSecondsRemaining;
    private transient boolean intermissionAnnounced;
    
    /**
     * Creates a new ZombiesGameConfig with default settings.
     */
    public ZombiesGameConfig(String gameName) {
        this.gameName = gameName;
        this.spawnPoints = new ArrayList<>();
        this.currentRound = 0;
        this.baseZombieCount = 5;
        this.zombieMultiplierPerRound = 1.5;
        this.playerProximityRadius = 30.0;
        this.defaultZombieType = "Zombie";
        this.roundConfigs = new ArrayList<>();
        this.gameActive = false;
        this.zombiesAlive = 0;
        this.zombiesKilledThisRound = 0;

        this.intermissionActive = false;
        this.intermissionSecondsRemaining = 0.0f;
        this.intermissionAnnounced = false;
        
        // Initialize default round configs
        initializeDefaultRoundConfigs();
    }
    
    private void initializeDefaultRoundConfigs() {
        // Rounds 1-5: Normal Zombies
        for (int i = 1; i <= 5; i++) {
            roundConfigs.add(new RoundConfig(i, "Zombie", 1.0));
        }
        // Rounds 6-10: Mix of Zombies and Aberrant
        for (int i = 6; i <= 10; i++) {
            roundConfigs.add(new RoundConfig(i, "Zombie_Aberrant", 1.2));
        }
        // Rounds 11-15: Harder variants
        for (int i = 11; i <= 15; i++) {
            roundConfigs.add(new RoundConfig(i, "Zombie_Burnt", 1.5));
        }
        // Round 16+: Mix of all
        for (int i = 16; i <= 20; i++) {
            roundConfigs.add(new RoundConfig(i, "Zombie_Frost", 2.0));
        }
    }
    
    // ==================== SPAWN POINTS ====================
    
    public void addSpawnPoint(Vector3d position) {
        spawnPoints.add(new SpawnPoint(position.getX(), position.getY(), position.getZ()));
    }
    
    public void addSpawnPoint(double x, double y, double z) {
        spawnPoints.add(new SpawnPoint(x, y, z));
    }
    
    public List<SpawnPoint> getSpawnPoints() {
        return spawnPoints;
    }
    
    public void clearSpawnPoints() {
        spawnPoints.clear();
    }
    
    public int getSpawnPointCount() {
        return spawnPoints.size();
    }
    
    // ==================== ROUND MANAGEMENT ====================
    
    public int getCurrentRound() {
        return currentRound;
    }
    
    public void setCurrentRound(int round) {
        this.currentRound = round;
    }
    
    public void nextRound() {
        this.currentRound++;
        this.zombiesKilledThisRound = 0;
    }

    // ==================== INTERMISSION (RUNTIME) ====================

    public boolean isIntermissionActive() {
        return intermissionActive;
    }

    public float getIntermissionSecondsRemaining() {
        return intermissionSecondsRemaining;
    }

    public boolean isIntermissionAnnounced() {
        return intermissionAnnounced;
    }

    public void beginIntermission(float seconds) {
        this.intermissionActive = true;
        this.intermissionSecondsRemaining = Math.max(0.0f, seconds);
        this.intermissionAnnounced = false;
    }

    public void tickIntermission(float dtSeconds) {
        if (!intermissionActive) {
            return;
        }
        this.intermissionSecondsRemaining = Math.max(0.0f, this.intermissionSecondsRemaining - dtSeconds);
    }

    public void markIntermissionAnnounced() {
        this.intermissionAnnounced = true;
    }

    public void clearIntermission() {
        this.intermissionActive = false;
        this.intermissionSecondsRemaining = 0.0f;
        this.intermissionAnnounced = false;
    }

    /**
     * Resets runtime-only state after loading from disk.
     *
     * After a server restart we cannot assume zombies are still spawned/alive,
     * so we always resume in an "inactive" and "clean" state.
     */
    public void resetRuntimeState() {
        this.gameActive = false;
        this.zombiesAlive = 0;
        this.zombiesKilledThisRound = 0;
        clearIntermission();
    }
    
    public int getBaseZombieCount() {
        return baseZombieCount;
    }
    
    public void setBaseZombieCount(int count) {
        this.baseZombieCount = count;
    }
    
    /**
     * Calculates the total number of zombies for the current round.
     */
    public int getZombiesForCurrentRound() {
        return (int) Math.ceil(baseZombieCount * Math.pow(zombieMultiplierPerRound, currentRound - 1));
    }
    
    /**
     * Gets the zombie type for the current round.
     */
    public String getZombieTypeForCurrentRound() {
        for (RoundConfig config : roundConfigs) {
            if (config.round == currentRound) {
                return config.zombieType;
            }
        }
        // Default to last configured type or base type
        if (!roundConfigs.isEmpty()) {
            return roundConfigs.get(roundConfigs.size() - 1).zombieType;
        }
        return defaultZombieType;
    }
    
    // ==================== GAME STATE ====================
    
    public String getGameName() {
        return gameName;
    }
    
    public boolean isGameActive() {
        return gameActive;
    }
    
    public void setGameActive(boolean active) {
        this.gameActive = active;
    }
    
    public int getZombiesAlive() {
        return zombiesAlive;
    }
    
    public void setZombiesAlive(int count) {
        this.zombiesAlive = count;
    }
    
    public void decrementZombiesAlive() {
        if (zombiesAlive > 0) {
            zombiesAlive--;
            zombiesKilledThisRound++;
        }
    }
    
    public int getZombiesKilledThisRound() {
        return zombiesKilledThisRound;
    }

    public void setZombiesKilledThisRound(int count) {
        this.zombiesKilledThisRound = count;
    }
    
    public double getPlayerProximityRadius() {
        return playerProximityRadius;
    }
    
    public void setPlayerProximityRadius(double radius) {
        this.playerProximityRadius = radius;
    }
    
    public double getZombieMultiplierPerRound() {
        return zombieMultiplierPerRound;
    }
    
    public void setZombieMultiplierPerRound(double multiplier) {
        this.zombieMultiplierPerRound = multiplier;
    }
    
    // ==================== PERSISTENCE ====================
    
    /**
     * Saves the configuration to a JSON file.
     */
    public void save(Path dataFolder) throws IOException {
        Files.createDirectories(dataFolder);
        Path configFile = dataFolder.resolve(gameName + ".json");
        
        String json = GSON.toJson(this);
        Files.writeString(configFile, json);
    }
    
    /**
     * Loads a configuration from a JSON file.
     */
    public static ZombiesGameConfig load(Path dataFolder, String gameName) throws IOException {
        Path configFile = dataFolder.resolve(gameName + ".json");
        
        if (!Files.exists(configFile)) {
            return null;
        }
        
        String json = Files.readString(configFile);
        ZombiesGameConfig config = GSON.fromJson(json, ZombiesGameConfig.class);
        
        // Ensure lists are not null after deserialization
        if (config.spawnPoints == null) {
            config.spawnPoints = new ArrayList<>();
        }
        if (config.roundConfigs == null) {
            config.roundConfigs = new ArrayList<>();
            config.initializeDefaultRoundConfigs();
        }
        
        return config;
    }
    
    /**
     * Checks if a config file exists for the given game name.
     */
    public static boolean exists(Path dataFolder, String gameName) {
        return Files.exists(dataFolder.resolve(gameName + ".json"));
    }
    
    /**
     * Deletes the configuration file for this game.
     */
    public boolean delete(Path dataFolder) throws IOException {
        Path configFile = dataFolder.resolve(gameName + ".json");
        return Files.deleteIfExists(configFile);
    }
    
    // ==================== INNER CLASSES ====================
    
    /**
     * Represents a spawn point in 3D space.
     */
    public static class SpawnPoint {
        private double x;
        private double y;
        private double z;
        
        public SpawnPoint(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
        
        public double getX() { return x; }
        public double getY() { return y; }
        public double getZ() { return z; }
        
        public Vector3d toVector3d() {
            return new Vector3d(x, y, z);
        }
        
        /**
         * Calculates the distance to another point.
         */
        public double distanceTo(Vector3d other) {
            double dx = x - other.getX();
            double dy = y - other.getY();
            double dz = z - other.getZ();
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        
        /**
         * Calculates horizontal (XZ) distance to another point.
         */
        public double horizontalDistanceTo(Vector3d other) {
            double dx = x - other.getX();
            double dz = z - other.getZ();
            return Math.sqrt(dx * dx + dz * dz);
        }
    }
    
    /**
     * Configuration for a specific round.
     */
    public static class RoundConfig {
        private int round;
        private String zombieType;
        private double healthMultiplier;
        
        public RoundConfig(int round, String zombieType, double healthMultiplier) {
            this.round = round;
            this.zombieType = zombieType;
            this.healthMultiplier = healthMultiplier;
        }
        
        public int getRound() { return round; }
        public String getZombieType() { return zombieType; }
        public double getHealthMultiplier() { return healthMultiplier; }
    }
}
