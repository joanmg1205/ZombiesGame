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
 * Command to stop an active Zombies game.
 * Usage: /zombie-stop <name>
 */
public class ZombiesStopCommand extends CommandBase {
    
    private final RequiredArg<String> nameArg;

    public ZombiesStopCommand() {
        super("zombie-stop", "Stops an active Zombies game");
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
        
        config.setGameActive(false);
        config.setZombiesAlive(0);
        config.clearIntermission();
        ctx.sendMessage(Message.raw("✓ Stopped game '" + name + "'").color(Color.GREEN));
    }
}
