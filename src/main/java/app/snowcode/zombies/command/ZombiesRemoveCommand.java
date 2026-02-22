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
 * Command to remove a Zombies game.
 * Usage: /zombie-remove <name>
 */
public class ZombiesRemoveCommand extends CommandBase {
    
    private final RequiredArg<String> nameArg;

    public ZombiesRemoveCommand() {
        super("zombie-remove", "Removes a Zombies game");
        this.addAliases("zombie-delete");
        this.nameArg = withRequiredArg("name", "Game name", ArgTypes.STRING);
    }

    @Override
    protected void executeSync(@Nonnull CommandContext ctx) {
        String name = nameArg.get(ctx);
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        
        if (manager.removeGame(name)) {
            ctx.sendMessage(Message.raw("✓ Removed game '" + name + "'").color(Color.GREEN));
        } else {
            ctx.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
        }
    }
}
