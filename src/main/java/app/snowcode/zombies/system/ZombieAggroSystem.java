package app.snowcode.zombies.system;

import app.snowcode.zombies.ZombiesPlugin;
import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.component.*;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.DelayedEntitySystem;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Entity Event System that monitors zombie movement and handles aggro management.
 * 
 * Since Hytale doesn't have a raw "move" event, this system polls the TransformComponent
 * of all active zombies to detect stuck zombies and re-aggro logic.
 * 
 * Key responsibilities:
 * - Track zombie positions over time
 * - Detect when zombies are stuck (position hasn't changed significantly)
 * - Force pathfinding toward nearest player when stuck
 * - Log aggro range issues
 */
public class ZombieAggroSystem extends DelayedEntitySystem<EntityStore> {

    private static final String LOCKED_TARGET_SLOT = "LockedTarget";
    
    // How often to check positions (in seconds)
    private static final float CHECK_INTERVAL = 1.0f;
    
    // Minimum movement threshold to consider a zombie "moving"
    private static final double MOVEMENT_THRESHOLD = 0.5;
    
    // Maximum distance for aggro
    private static final double MAX_AGGRO_DISTANCE = 40.0;
    
    // Number of checks before considering zombie stuck
    private static final int STUCK_CHECK_COUNT = 5;
    
    // Track previous positions for stuck detection
    private final Map<UUID, PositionHistory> positionHistories;
    
    // Plugin reference for logging
    private ZombiesPlugin plugin;
    
    public ZombieAggroSystem() {
        super(CHECK_INTERVAL);
        this.positionHistories = new ConcurrentHashMap<>();
    }
    
    public void initialize(ZombiesPlugin plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public void tick(float dt, int index, @Nonnull ArchetypeChunk<EntityStore> archetypeChunk,
                    @Nonnull Store<EntityStore> store, @Nonnull CommandBuffer<EntityStore> commandBuffer) {
        
        // Get zombie UUID
        UUIDComponent uuidComponent = archetypeChunk.getComponent(index, UUIDComponent.getComponentType());
        if (uuidComponent == null) {
            return;
        }
        
        UUID zombieUuid = uuidComponent.getUuid();
        
        // Check if this zombie belongs to a Zombies game
        String gameName = ZombiesGameManager.getInstance().getGameForZombie(zombieUuid);
        if (gameName == null) {
            return; // Not a game zombie
        }
        
        // Get current position
        TransformComponent transform = archetypeChunk.getComponent(index, TransformComponent.getComponentType());
        if (transform == null) {
            return;
        }
        
        Vector3d currentPos = transform.getPosition();

        // Keep zombies permanently focused on the nearest player.
        enforceAggroTarget(index, archetypeChunk, currentPos, store);
        
        // Update position history
        PositionHistory history = positionHistories.computeIfAbsent(zombieUuid, k -> new PositionHistory());
        history.addPosition(currentPos);
        
        // Check if zombie is stuck
        if (history.isStuck()) {
            handleStuckZombie(zombieUuid, gameName, store, index, archetypeChunk);
            history.reset(); // Reset after handling
        }
        
        // Check aggro range
        checkAggroRange(zombieUuid, gameName, currentPos, store);
    }
    
    /**
     * Handles a stuck zombie by attempting to re-pathfind to nearest player.
     */
    private void handleStuckZombie(UUID zombieUuid, String gameName,
                                   Store<EntityStore> store,
                                   int index, ArchetypeChunk<EntityStore> archetypeChunk) {

        TransformComponent transform = archetypeChunk.getComponent(index, TransformComponent.getComponentType());
        if (transform == null) {
            return;
        }
        
        Vector3d zombiePos = transform.getPosition();
        Vector3d nearestPlayerPos = findNearestPlayerPosition(zombiePos, store);
        if (nearestPlayerPos == null) {
            log(Level.FINE, "Stuck zombie " + zombieUuid + " - no players found");
            return;
        }
        double distanceToPlayer = distance(zombiePos, nearestPlayerPos);
        
        log(Level.INFO, "Stuck zombie detected in game " + gameName + 
            " - Distance to player: " + String.format("%.1f", distanceToPlayer) + " blocks");
        
        // If zombie is too far from player, log it for debugging
        if (distanceToPlayer > MAX_AGGRO_DISTANCE) {
            log(Level.WARNING, "Zombie " + zombieUuid + " is outside aggro range (" + 
                String.format("%.1f", distanceToPlayer) + " > " + MAX_AGGRO_DISTANCE + ")");
            
            // Option: Teleport zombie closer to maintain game flow
            // This is a design decision - uncomment if desired
            // teleportZombieCloser(commandBuffer, index, archetypeChunk, nearestPlayerPos);
        }
        
        // Force re-aggro by explicitly locking nearest player as target.
        enforceAggroTarget(index, archetypeChunk, zombiePos, store);
    }
    
    /**
     * Checks if a zombie is within aggro range and logs issues.
     */
    private void checkAggroRange(UUID zombieUuid, String gameName,
                                Vector3d zombiePos, Store<EntityStore> store) {
        
        Vector3d nearestPlayerPos = findNearestPlayerPosition(zombiePos, store);
        if (nearestPlayerPos == null) {
            return;
        }
        
        double distance = distance(zombiePos, nearestPlayerPos);
        
        // Get position history for trend analysis
        PositionHistory history = positionHistories.get(zombieUuid);
        if (history != null && history.getPositionCount() >= 2) {
            double previousDistance = history.getDistanceToTarget(nearestPlayerPos);
            
            // If zombie is not getting closer despite being in range, log it
            if (distance < MAX_AGGRO_DISTANCE && distance >= previousDistance - MOVEMENT_THRESHOLD) {
                log(Level.FINE, "Zombie " + zombieUuid + " not approaching player - " +
                    "Distance: " + String.format("%.1f", distance) + " blocks");
            }
        }
    }
    
    private void enforceAggroTarget(int index,
                                    ArchetypeChunk<EntityStore> archetypeChunk,
                                    Vector3d zombiePos,
                                    Store<EntityStore> store) {
        NPCEntity npcEntity = archetypeChunk.getComponent(index, NPCEntity.getComponentType());
        if (npcEntity == null) {
            return;
        }

        Ref<EntityStore> nearestPlayerRef = findNearestPlayerRef(zombiePos, store);
        if (nearestPlayerRef == null || !nearestPlayerRef.isValid()) {
            return;
        }

        try {
            npcEntity.onFlockSetTarget(LOCKED_TARGET_SLOT, nearestPlayerRef);
        } catch (Exception e) {
            log(Level.FINE, "Failed to enforce aggro target: " + e.getMessage());
        }
    }
    
    /**
     * Finds the nearest player position in the store.
     */
    @Nullable
    private Vector3d findNearestPlayerPosition(@Nonnull Vector3d referencePosition, Store<EntityStore> store) {
        Ref<EntityStore> nearestPlayerRef = findNearestPlayerRef(referencePosition, store);
        if (nearestPlayerRef == null) {
            return null;
        }

        TransformComponent transform = store.getComponent(nearestPlayerRef, TransformComponent.getComponentType());
        return transform != null ? transform.getPosition() : null;
    }

    @Nullable
    private Ref<EntityStore> findNearestPlayerRef(@Nonnull Vector3d referencePosition, Store<EntityStore> store) {
        final Ref<EntityStore>[] nearestRef = new Ref[]{null};
        final double[] nearestDist = {Double.MAX_VALUE};
        final Object lock = new Object();

        store.forEachEntityParallel(Player.getComponentType(), (id, chunk, buffer) -> {
            TransformComponent transform = chunk.getComponent(id, TransformComponent.getComponentType());
            if (transform == null) {
                return;
            }

            double dist = distance(referencePosition, transform.getPosition());
            synchronized (lock) {
                if (dist < nearestDist[0]) {
                    nearestDist[0] = dist;
                    nearestRef[0] = chunk.getReferenceTo(id);
                }
            }
        });

        return nearestRef[0];
    }
    
    /**
     * Calculates 3D distance between two points.
     */
    private double distance(Vector3d a, Vector3d b) {
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
    
    @Override
    @Nullable
    public Query<EntityStore> getQuery() {
        // Query for entities with NPC and UUID components (our zombies)
        return Query.and(NPCEntity.getComponentType(), UUIDComponent.getComponentType());
    }
    
    /**
     * Cleans up position history for removed zombies.
     */
    public void cleanupZombie(UUID zombieUuid) {
        positionHistories.remove(zombieUuid);
    }
    
    private void log(Level level, String message) {
        if (plugin != null) {
            plugin.getLogger().at(level).log("[ZombieAggro] " + message);
        } else {
            System.out.println("[ZombieAggro] " + message);
        }
    }
    
    /**
     * Tracks position history for stuck detection.
     */
    private static class PositionHistory {
        private final LinkedList<Vector3d> positions = new LinkedList<>();
        private static final int MAX_HISTORY = 10;
        
        public void addPosition(Vector3d pos) {
            positions.addLast(pos);
            while (positions.size() > MAX_HISTORY) {
                positions.removeFirst();
            }
        }
        
        public boolean isStuck() {
            if (positions.size() < STUCK_CHECK_COUNT) {
                return false;
            }
            
            // Check if all recent positions are very close
            Vector3d first = positions.get(positions.size() - STUCK_CHECK_COUNT);
            for (int i = positions.size() - STUCK_CHECK_COUNT + 1; i < positions.size(); i++) {
                Vector3d pos = positions.get(i);
                double dx = pos.getX() - first.getX();
                double dy = pos.getY() - first.getY();
                double dz = pos.getZ() - first.getZ();
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                
                if (dist > MOVEMENT_THRESHOLD * STUCK_CHECK_COUNT) {
                    return false; // Zombie has moved
                }
            }
            
            return true; // Zombie hasn't moved significantly
        }
        
        public void reset() {
            positions.clear();
        }
        
        public int getPositionCount() {
            return positions.size();
        }
        
        public double getDistanceToTarget(Vector3d target) {
            if (positions.isEmpty()) {
                return Double.MAX_VALUE;
            }
            Vector3d last = positions.getLast();
            double dx = last.getX() - target.getX();
            double dy = last.getY() - target.getY();
            double dz = last.getZ() - target.getZ();
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }
}
