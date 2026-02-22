package app.snowcode.zombies.command;

import app.snowcode.zombies.config.ZombiesGameConfig;
import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.util.Set;

/**
 * Main Zombies command with subcommands for game setup and management.
 * Usage:
 *   /zombie create <name>       - Create a new game instance
 *   /zombie addspawn <name>     - Add player's position as spawn point
 *   /zombie setamount <name> <amount> - Set base zombie count
 *   /zombie start <name>        - Start the next round
 *   /zombie stop <name>         - Stop the game
 *   /zombie info <name>         - Show game info
 *   /zombie list                - List all games
 */
public class ZombiesCommand extends AbstractPlayerCommand {
    
    @Nonnull
    private final RequiredArg<String> actionArg;
    
    @Nonnull
    private final OptionalArg<String> nameArg;
    
    @Nonnull
    private final OptionalArg<Integer> amountArg;
    
    public ZombiesCommand() {
        super("zombie", "Manages Zombies game instances");
        this.addAliases("zombies", "zg");
        
        this.actionArg = this.withRequiredArg("action", "The action to perform (create/addspawn/setamount/start/stop/info/list)", ArgTypes.STRING);
        this.nameArg = this.withOptionalArg("name", "The game name", ArgTypes.STRING);
        this.amountArg = this.withOptionalArg("amount", "The base zombie amount", ArgTypes.INTEGER);
    }
    
    @Override
    protected void execute(@Nonnull CommandContext context, 
                          @Nonnull Store<EntityStore> store, 
                          @Nonnull Ref<EntityStore> ref, 
                          @Nonnull PlayerRef playerRef, 
                          @Nonnull World world) {
        
        String action = actionArg.get(context).toLowerCase();
        String name = nameArg.get(context);
        Integer amount = amountArg.get(context);
        
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        
        switch (action) {
            case "create":
                handleCreate(context, manager, name);
                break;
                
            case "addspawn":
                handleAddSpawn(context, manager, name, store, ref);
                break;
                
            case "setamount":
                handleSetAmount(context, manager, name, amount);
                break;
                
            case "start":
                handleStart(context, manager, name, world);
                break;
                
            case "stop":
                handleStop(context, manager, name);
                break;
                
            case "info":
                handleInfo(context, manager, name);
                break;
                
            case "list":
                handleList(context, manager);
                break;
                
            case "reset":
                handleReset(context, manager, name);
                break;

            case "remove":
            case "delete":
                handleRemove(context, manager, name);
                break;
                
            default:
                sendHelp(context);
                break;
        }
    }
    
    private void handleCreate(CommandContext context, ZombiesGameManager manager, String name) {
        if (name == null || name.isEmpty()) {
            context.sendMessage(Message.raw("Usage: /zombie create <name>").color(Color.RED));
            return;
        }
        
        if (manager.gameExists(name)) {
            context.sendMessage(Message.raw("A game with name '" + name + "' already exists!").color(Color.RED));
            return;
        }
        
        if (manager.createGame(name)) {
            context.sendMessage(Message.raw("✓ Created Zombies game '" + name + "'").color(Color.GREEN));
            context.sendMessage(Message.raw("  Use /zombie addspawn " + name + " to add spawn points").color(Color.YELLOW));
        } else {
            context.sendMessage(Message.raw("Failed to create game '" + name + "'").color(Color.RED));
        }
    }
    
    private void handleAddSpawn(CommandContext context, ZombiesGameManager manager, 
                                String name, Store<EntityStore> store, Ref<EntityStore> ref) {
        if (name == null || name.isEmpty()) {
            context.sendMessage(Message.raw("Usage: /zombie addspawn <name>").color(Color.RED));
            return;
        }
        
        if (!manager.gameExists(name)) {
            context.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        // Get player's current position from TransformComponent
        TransformComponent transform = store.getComponent(ref, TransformComponent.getComponentType());
        if (transform == null) {
            context.sendMessage(Message.raw("Could not get your position!").color(Color.RED));
            return;
        }
        
        Vector3d position = transform.getPosition();
        
        if (manager.addSpawnPoint(name, position)) {
            ZombiesGameConfig config = manager.getGame(name);
            int count = config != null ? config.getSpawnPointCount() : 0;
            
            context.sendMessage(Message.raw("✓ Added spawn point at (" + 
                String.format("%.1f, %.1f, %.1f", position.getX(), position.getY(), position.getZ()) + 
                ")").color(Color.GREEN));
            context.sendMessage(Message.raw("  Game '" + name + "' now has " + count + " spawn point(s)").color(Color.GRAY));
        } else {
            context.sendMessage(Message.raw("Failed to add spawn point!").color(Color.RED));
        }
    }
    
    private void handleSetAmount(CommandContext context, ZombiesGameManager manager, 
                                 String name, Integer amount) {
        if (name == null || name.isEmpty()) {
            context.sendMessage(Message.raw("Usage: /zombie setamount <name> <baseAmount>").color(Color.RED));
            return;
        }
        
        if (amount == null || amount < 1) {
            context.sendMessage(Message.raw("Please provide a valid base amount (1 or more)").color(Color.RED));
            return;
        }
        
        ZombiesGameConfig config = manager.getGame(name);
        if (config == null) {
            context.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        config.setBaseZombieCount(amount);
        context.sendMessage(Message.raw("✓ Set base zombie count to " + amount + " for game '" + name + "'").color(Color.GREEN));
        context.sendMessage(Message.raw("  Round 1 will spawn " + config.getZombiesForCurrentRound() + " zombies").color(Color.GRAY));
    }
    
    private void handleStart(CommandContext context, ZombiesGameManager manager, 
                            String name, World world) {
        if (name == null || name.isEmpty()) {
            context.sendMessage(Message.raw("Usage: /zombie start <name>").color(Color.RED));
            return;
        }
        
        ZombiesGameConfig config = manager.getGame(name);
        if (config == null) {
            context.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        if (config.getSpawnPointCount() == 0) {
            context.sendMessage(Message.raw("No spawn points configured! Use /zombie addspawn " + name).color(Color.RED));
            return;
        }
        
        manager.startNextRound(name);
        
        int round = config.getCurrentRound();
        int zombies = config.getZombiesForCurrentRound();
        String zombieType = config.getZombieTypeForCurrentRound();
        
        context.sendMessage(Message.raw("═══════ ROUND " + round + " ═══════").color(new Color(255, 69, 0)).bold(true));
        context.sendMessage(Message.raw("  Zombies: " + zombies + " (" + zombieType + ")").color(Color.YELLOW));
        context.sendMessage(Message.raw("  Spawn Points: " + config.getSpawnPointCount()).color(Color.GRAY));
    }
    
    private void handleStop(CommandContext context, ZombiesGameManager manager, String name) {
        if (name == null || name.isEmpty()) {
            context.sendMessage(Message.raw("Usage: /zombie stop <name>").color(Color.RED));
            return;
        }
        
        ZombiesGameConfig config = manager.getGame(name);
        if (config == null) {
            context.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        config.setGameActive(false);
        config.setZombiesAlive(0);
        context.sendMessage(Message.raw("✓ Stopped game '" + name + "'").color(Color.GREEN));
    }
    
    private void handleInfo(CommandContext context, ZombiesGameManager manager, String name) {
        if (name == null || name.isEmpty()) {
            context.sendMessage(Message.raw("Usage: /zombie info <name>").color(Color.RED));
            return;
        }
        
        ZombiesGameConfig config = manager.getGame(name);
        if (config == null) {
            context.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        context.sendMessage(Message.raw("════════ Game: " + name + " ════════").color(new Color(255, 215, 0)).bold(true));
        context.sendMessage(Message.raw("  Status: " + (config.isGameActive() ? "Active" : "Inactive")).color(config.isGameActive() ? Color.GREEN : Color.GRAY));
        context.sendMessage(Message.raw("  Current Round: " + config.getCurrentRound()).color(Color.WHITE));
        context.sendMessage(Message.raw("  Zombies Alive: " + config.getZombiesAlive()).color(Color.WHITE));
        context.sendMessage(Message.raw("  Base Zombie Count: " + config.getBaseZombieCount()).color(Color.WHITE));
        context.sendMessage(Message.raw("  Multiplier: " + config.getZombieMultiplierPerRound() + "x per round").color(Color.WHITE));
        context.sendMessage(Message.raw("  Spawn Points: " + config.getSpawnPointCount()).color(Color.WHITE));
        context.sendMessage(Message.raw("  Proximity Radius: " + config.getPlayerProximityRadius() + " blocks").color(Color.WHITE));
        
        if (config.getCurrentRound() > 0) {
            context.sendMessage(Message.raw("  Current Zombie Type: " + config.getZombieTypeForCurrentRound()).color(Color.WHITE));
            context.sendMessage(Message.raw("  Killed This Round: " + config.getZombiesKilledThisRound()).color(Color.WHITE));
        }
    }
    
    private void handleList(CommandContext context, ZombiesGameManager manager) {
        Set<String> games = manager.getActiveGameNames();
        
        if (games.isEmpty()) {
            context.sendMessage(Message.raw("No active Zombies games. Create one with /zombie create <name>").color(Color.YELLOW));
            return;
        }
        
        context.sendMessage(Message.raw("════════ Zombies Games ════════").color(new Color(255, 215, 0)).bold(true));
        for (String gameName : games) {
            ZombiesGameConfig config = manager.getGame(gameName);
            if (config != null) {
                String status = config.isGameActive() ? "§a[Active]" : "§7[Inactive]";
                context.sendMessage(Message.raw("  • " + gameName + " " + status + " - Round " + config.getCurrentRound()));
            }
        }
    }
    
    private void handleReset(CommandContext context, ZombiesGameManager manager, String name) {
        if (name == null || name.isEmpty()) {
            context.sendMessage(Message.raw("Usage: /zombie reset <name>").color(Color.RED));
            return;
        }

        if (manager.resetGame(name)) {
            context.sendMessage(Message.raw("✓ Reset game '" + name + "' to wave 1. Use /zombie start " + name + " to begin.").color(Color.GREEN));
        } else {
            context.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
        }
    }

    private void handleRemove(CommandContext context, ZombiesGameManager manager, String name) {
        if (name == null || name.isEmpty()) {
            context.sendMessage(Message.raw("Usage: /zombie remove <name>").color(Color.RED));
            return;
        }
        
        if (manager.removeGame(name)) {
            context.sendMessage(Message.raw("✓ Removed game '" + name + "'").color(Color.GREEN));
        } else {
            context.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
        }
    }
    
    private void sendHelp(CommandContext context) {
        context.sendMessage(Message.raw("════════ Zombies Commands ════════").color(new Color(255, 215, 0)).bold(true));
        context.sendMessage(Message.raw("  /zombie create <name>").color(Color.WHITE));
        context.sendMessage(Message.raw("    Create a new game instance").color(Color.GRAY));
        context.sendMessage(Message.raw("  /zombie addspawn <name>").color(Color.WHITE));
        context.sendMessage(Message.raw("    Add your position as a spawn point").color(Color.GRAY));
        context.sendMessage(Message.raw("  /zombie setamount <name> <count>").color(Color.WHITE));
        context.sendMessage(Message.raw("    Set base zombie count for round 1").color(Color.GRAY));
        context.sendMessage(Message.raw("  /zombie start <name>").color(Color.WHITE));
        context.sendMessage(Message.raw("    Start the next round").color(Color.GRAY));
        context.sendMessage(Message.raw("  /zombie stop <name>").color(Color.WHITE));
        context.sendMessage(Message.raw("    Stop the current game").color(Color.GRAY));
        context.sendMessage(Message.raw("  /zombie info <name>").color(Color.WHITE));
        context.sendMessage(Message.raw("    Show game information").color(Color.GRAY));
        context.sendMessage(Message.raw("  /zombie list").color(Color.WHITE));
        context.sendMessage(Message.raw("    List all games").color(Color.GRAY));
        context.sendMessage(Message.raw("  /zombie reset <name>").color(Color.WHITE));
        context.sendMessage(Message.raw("    Reset a game back to wave 1").color(Color.GRAY));
        context.sendMessage(Message.raw("  /zombie remove <name>").color(Color.WHITE));
        context.sendMessage(Message.raw("    Remove a game").color(Color.GRAY));
    }
}
