package app.snowcode.zombies.system;

import app.snowcode.zombies.ZombiesPlugin;
import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathSystems;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;
import java.util.logging.Level;

/**
 * System that tracks zombie deaths to update round progress.
 * Uses Hytale's DeathComponent and DeathSystems to detect when zombies die.
 */
public class ZombieDeathSystem extends DeathSystems.OnDeathSystem {
    
    private ZombiesPlugin plugin;
    private ZombieAggroSystem aggroSystem;
    
    public void initialize(ZombiesPlugin plugin, ZombieAggroSystem aggroSystem) {
        this.plugin = plugin;
        this.aggroSystem = aggroSystem;
    }
    
    @Override
    public void onComponentAdded(@Nonnull Ref<EntityStore> ref, 
                                @Nonnull DeathComponent component,
                                @Nonnull Store<EntityStore> store, 
                                @Nonnull CommandBuffer<EntityStore> commandBuffer) {
        
        // Get the UUID of the dead entity
        UUIDComponent uuidComponent = commandBuffer.getComponent(ref, UUIDComponent.getComponentType());
        if (uuidComponent == null) {
            return;
        }
        
        UUID entityUuid = uuidComponent.getUuid();
        
        // Check if this entity belongs to a Zombies game
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        String gameName = manager.getGameForZombie(entityUuid);
        
        if (gameName == null) {
            return; // Not a game zombie
        }
        
        // Update game state
        manager.onZombieKilled(entityUuid, gameName);
        
        // Clean up tracking data
        if (aggroSystem != null) {
            aggroSystem.cleanupZombie(entityUuid);
        }
        
        log(Level.INFO, "Zombie killed in game " + gameName + 
            " - Remaining: " + manager.getGame(gameName).getZombiesAlive());
        
        // Check if round is complete
        if (manager.isRoundComplete(gameName)) {
            onRoundComplete(gameName);
        }
    }
    
    /**
     * Called when a round is complete.
     */
    private void onRoundComplete(String gameName) {
        log(Level.INFO, "Round complete for game " + gameName + "!");
        
        // Broadcast to players (implement based on your needs)
        // You could use the event system to notify other parts of the plugin
    }
    
    @Override
    @Nullable
    public Query<EntityStore> getQuery() {
        // Only track deaths of NPCs with UUIDs (our zombies)
        return Query.and(NPCEntity.getComponentType(), UUIDComponent.getComponentType());
    }
    
    private void log(Level level, String message) {
        if (plugin != null) {
            plugin.getLogger().at(level).log("[ZombieDeath] " + message);
        } else {
            System.out.println("[ZombieDeath] " + message);
        }
    }
}
