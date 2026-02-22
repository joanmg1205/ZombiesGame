package app.snowcode.zombies.event;

import app.snowcode.zombies.config.ZombiesGameConfig;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.awt.Color;

/**
 * Handles broadcasting game events to players.
 */
public class ZombiesEventBroadcaster {
    
    /**
     * Broadcasts round start to all players in the world.
     */
    public static void broadcastRoundStart(World world, ZombiesGameConfig config) {
        int round = config.getCurrentRound();
        int zombies = config.getZombiesForCurrentRound();
        String zombieType = config.getZombieTypeForCurrentRound();
        
        Message title = Message.raw("══ ROUND " + round + " ══").color(new Color(255, 69, 0)).bold(true);
        Message subtitle = Message.raw(zombies + " " + zombieType + (zombies > 1 ? "s" : "") + " incoming!").color(Color.YELLOW);
        
        broadcastToWorld(world, title);
        broadcastToWorld(world, subtitle);
    }
    
    /**
     * Broadcasts round complete to all players in the world.
     */
    public static void broadcastRoundComplete(World world, ZombiesGameConfig config) {
        int round = config.getCurrentRound();
        int killed = config.getZombiesKilledThisRound();
        
        Message title = Message.raw("✓ ROUND " + round + " COMPLETE!").color(Color.GREEN).bold(true);
        Message subtitle = Message.raw("Zombies slain: " + killed).color(Color.GRAY);
        
        broadcastToWorld(world, title);
        broadcastToWorld(world, subtitle);
    }

    /**
     * Broadcasts an intermission message between rounds.
     */
    public static void broadcastNextRoundCountdown(World world, ZombiesGameConfig config, int secondsRemaining) {
        int nextRound = config.getCurrentRound() + 1;
        Message message = Message.raw("Next round (" + nextRound + ") starts in " + secondsRemaining + "s...")
            .color(Color.YELLOW);
        broadcastToWorld(world, message);
    }

    /**
     * Broadcasts an arbitrary message to all players in a world.
     */
    public static void broadcastMessage(World world, Message message) {
        broadcastToWorld(world, message);
    }
    
    /**
     * Broadcasts game over message.
     */
    public static void broadcastGameOver(World world, ZombiesGameConfig config) {
        int finalRound = config.getCurrentRound();
        
        Message title = Message.raw("☠ GAME OVER ☠").color(Color.RED).bold(true);
        Message subtitle = Message.raw("You survived " + finalRound + " round" + (finalRound > 1 ? "s" : "")).color(Color.GRAY);
        
        broadcastToWorld(world, title);
        broadcastToWorld(world, subtitle);
    }
    
    /**
     * Broadcasts zombie kill count update.
     */
    public static void broadcastZombieKilled(World world, ZombiesGameConfig config) {
        int remaining = config.getZombiesAlive();
        
        if (remaining <= 5 && remaining > 0) {
            Message message = Message.raw(remaining + " zombie" + (remaining > 1 ? "s" : "") + " remaining!").color(Color.ORANGE);
            broadcastToWorld(world, message);
        }
    }
    
    /**
     * Sends a message to all players in a world.
     */
    private static void broadcastToWorld(World world, Message message) {
        world.getEntityStore().getStore().forEachEntityParallel(Player.getComponentType(), (id, chunk, buffer) -> {
            PlayerRef playerRef = chunk.getComponent(id, PlayerRef.getComponentType());
            if (playerRef != null) {
                playerRef.sendMessage(message);
            }
        });
    }
}
