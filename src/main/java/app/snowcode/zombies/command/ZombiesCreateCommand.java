package app.snowcode.zombies.command;

import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;

import javax.annotation.Nonnull;
import java.awt.Color;

/**
 * Command to create a new Zombies game instance.
 * Usage: /zombie-create <name>
 */
public class ZombiesCreateCommand extends CommandBase {
    
    private final RequiredArg<String> nameArg;

    public ZombiesCreateCommand() {
        super("zombie-create", "Creates a new Zombies game instance");
        this.nameArg = withRequiredArg("name", "Game name", ArgTypes.STRING);
    }

    @Override
    protected void executeSync(@Nonnull CommandContext ctx) {
        String name = nameArg.get(ctx);
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        
        if (manager.gameExists(name)) {
            ctx.sendMessage(Message.raw("A game with name '" + name + "' already exists!").color(Color.RED));
            return;
        }
        
        if (manager.createGame(name)) {
            ctx.sendMessage(Message.raw("✓ Created Zombies game '" + name + "'").color(Color.GREEN));
            ctx.sendMessage(Message.raw("  Use /zombie-addspawn " + name + " to add spawn points").color(Color.YELLOW));
        } else {
            ctx.sendMessage(Message.raw("Failed to create game '" + name + "'").color(Color.RED));
        }
    }
}
