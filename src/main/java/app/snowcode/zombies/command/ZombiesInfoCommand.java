package app.snowcode.zombies.command;

import app.snowcode.zombies.config.ZombiesGameConfig;
import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;

import javax.annotation.Nonnull;
import java.awt.Color;

/**
 * Command to display information about a Zombies game.
 * Usage: /zombie-info <name>
 */
public class ZombiesInfoCommand extends CommandBase {
    
    private final RequiredArg<String> nameArg;

    public ZombiesInfoCommand() {
        super("zombie-info", "Shows information about a Zombies game");
        this.nameArg = withRequiredArg("name", "Game name", ArgTypes.STRING);
    }

    @Override
    protected void executeSync(@Nonnull CommandContext ctx) {
        String name = nameArg.get(ctx);
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        
        ZombiesGameConfig config = manager.getGame(name);
        if (config == null) {
            ctx.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        ctx.sendMessage(Message.raw("════════ Game: " + name + " ════════").color(new Color(255, 215, 0)).bold(true));
        ctx.sendMessage(Message.raw("  Status: " + (config.isGameActive() ? "Active" : "Inactive")).color(config.isGameActive() ? Color.GREEN : Color.GRAY));
        ctx.sendMessage(Message.raw("  Current Round: " + config.getCurrentRound()).color(Color.WHITE));
        ctx.sendMessage(Message.raw("  Zombies Alive: " + config.getZombiesAlive()).color(Color.WHITE));
        ctx.sendMessage(Message.raw("  Base Zombie Count: " + config.getBaseZombieCount()).color(Color.WHITE));
        ctx.sendMessage(Message.raw("  Multiplier: " + config.getZombieMultiplierPerRound() + "x per round").color(Color.WHITE));
        ctx.sendMessage(Message.raw("  Spawn Points: " + config.getSpawnPointCount()).color(Color.WHITE));
        ctx.sendMessage(Message.raw("  Proximity Radius: " + config.getPlayerProximityRadius() + " blocks").color(Color.WHITE));
        
        if (config.getCurrentRound() > 0) {
            ctx.sendMessage(Message.raw("  Current Zombie Type: " + config.getZombieTypeForCurrentRound()).color(Color.WHITE));
            ctx.sendMessage(Message.raw("  Killed This Round: " + config.getZombiesKilledThisRound()).color(Color.WHITE));
        }
    }
}
