package app.snowcode.zombies;

import app.snowcode.zombies.command.*;
import app.snowcode.zombies.manager.ZombiesGameManager;
import app.snowcode.zombies.spawner.ZombieSpawner;
import app.snowcode.zombies.system.ZombieAggroSystem;
import app.snowcode.zombies.system.ZombieDeathSystem;
import app.snowcode.zombies.system.ZombieSpawnTickSystem;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.events.AllWorldsLoadedEvent;

import javax.annotation.Nonnull;
import java.nio.file.Path;
import java.util.logging.Level;

/**
 * Main plugin class for the Zombies game mode.
 * 
 * Implements a round-based zombie survival game with:
 * - Configurable spawn points
 * - Round progression with increasing difficulty
 * - Proximity-based spawn point activation
 * - Zombie aggro/stuck detection
 * - Multiple zombie types per round
 * 
 * Commands:
 *   /zombie-create <name>       - Create a new game
 *   /zombie-addspawn <name>     - Add spawn point at player location
 *   /zombie-setamount <name> <amount> - Set base zombie count
 *   /zombie-start <name>        - Start next round
 *   /zombie-stop <name>         - Stop game
 *   /zombie-info <name>         - Show game info
 *   /zombie-list                - List all games
 */
public class ZombiesPlugin extends JavaPlugin {
    
    private static ZombiesPlugin instance;
    
    // Systems
    private ZombieAggroSystem aggroSystem;
    private ZombieDeathSystem deathSystem;
    private ZombieSpawnTickSystem spawnTickSystem;
    
    // Data folder for configuration
    private Path dataFolder;
    
    public ZombiesPlugin(@Nonnull JavaPluginInit init) {
        super(init);
    }
    
    /**
     * Gets the singleton plugin instance.
     */
    public static ZombiesPlugin getInstance() {
        return instance;
    }
    
    @Override
    protected void setup() {
        instance = this;
        
        // Initialize data folder
        Path pluginJar = this.getFile();
        Path pluginsFolder = pluginJar.getParent();
        this.dataFolder = pluginsFolder.resolve("ZombiesGame");
        
        try {
            // Initialize managers
            ZombiesGameManager.getInstance().initialize(this, dataFolder);
            ZombieSpawner.getInstance().initialize(this);
            
            // Initialize systems
            initializeSystems();
            
            // Register commands
            registerCommands();
            
            // Register events
            registerEvents();
            
            this.getLogger().at(Level.INFO).log("╔════════════════════════════════════════╗");
            this.getLogger().at(Level.INFO).log("║     Zombies Game Plugin Loaded!        ║");
            this.getLogger().at(Level.INFO).log("║     Use /zombie help for commands      ║");
            this.getLogger().at(Level.INFO).log("╚════════════════════════════════════════╝");
            
        } catch (Exception e) {
            this.getLogger().at(Level.SEVERE).log("Failed to initialize ZombiesPlugin: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Initializes ECS systems for zombie management.
     */
    private void initializeSystems() {
        // Create systems
        this.aggroSystem = new ZombieAggroSystem();
        this.aggroSystem.initialize(this);
        
        this.deathSystem = new ZombieDeathSystem();
        this.deathSystem.initialize(this, aggroSystem);
        
        this.spawnTickSystem = new ZombieSpawnTickSystem();
        this.spawnTickSystem.initialize(this);
        
        // Register ALL systems with the entity store registry
        this.getEntityStoreRegistry().registerSystem(aggroSystem);
        this.getEntityStoreRegistry().registerSystem(deathSystem);
        this.getEntityStoreRegistry().registerSystem(spawnTickSystem);
        
        this.getLogger().at(Level.INFO).log("Registered ECS systems for zombie tracking");
    }
    
    /**
     * Registers all plugin commands.
     */
    private void registerCommands() {
        // Main help command
        this.getCommandRegistry().registerCommand(new ZombiesHelpCommand());
        
        // Game management commands
        this.getCommandRegistry().registerCommand(new ZombiesCreateCommand());
        this.getCommandRegistry().registerCommand(new ZombiesRemoveCommand());
        this.getCommandRegistry().registerCommand(new ZombiesListCommand());
        this.getCommandRegistry().registerCommand(new ZombiesInfoCommand());
        
        // Setup commands
        this.getCommandRegistry().registerCommand(new ZombiesAddSpawnCommand());
        this.getCommandRegistry().registerCommand(new ZombiesSetAmountCommand());
        
        // Game control commands
        this.getCommandRegistry().registerCommand(new ZombiesStartCommand());
        this.getCommandRegistry().registerCommand(new ZombiesStopCommand());
        this.getCommandRegistry().registerCommand(new ZombiesResetCommand());
        
        this.getLogger().at(Level.INFO).log("Registered zombie commands");
    }
    
    /**
     * Registers event handlers and initializes world-dependent systems.
     */
    private void registerEvents() {
        // Worlds may not be available during plugin setup; hook the world lifecycle.
        this.getEventRegistry().registerGlobal(AllWorldsLoadedEvent.class, this::onAllWorldsLoaded);

        // Best-effort initialization in case worlds are already loaded.
        initializeWorldSystems();
        
        this.getLogger().at(Level.INFO).log("Registered event handlers");
    }

    private void onAllWorldsLoaded(AllWorldsLoadedEvent event) {
        initializeWorldSystems();
    }
    
    /**
     * Initializes systems that need world references.
     */
    private void initializeWorldSystems() {
        // Spawn tick system now runs per-world using the Store passed into its tick.
        // We keep this hook as a convenient place for future world-scoped init.
    }
    
    /**
     * Gets the data folder for this plugin.
     */
    public Path getDataFolder() {
        return dataFolder;
    }
    
    /**
     * Gets the aggro system for external access.
     */
    public ZombieAggroSystem getAggroSystem() {
        return aggroSystem;
    }
    
    /**
     * Gets the death tracking system.
     */
    public ZombieDeathSystem getDeathSystem() {
        return deathSystem;
    }
    
    /**
     * Called by the server when the plugin is being disabled/shutdown.
     */
    @Override
    protected void shutdown() {
        // Save all active games
        ZombiesGameManager.getInstance().shutdown();
        
        this.getLogger().at(Level.INFO).log("Zombies Game Plugin disabled - saved all games");
    }

    /**
     * Backwards-compatible alias (in case anything calls it manually).
     */
    public void onShutdown() {
        shutdown();
    }
}
