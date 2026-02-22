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
 * Command to reset a Zombies game back to wave 1.
 * Usage: /zombie-reset <name>
 */
public class ZombiesResetCommand extends CommandBase {

    private final RequiredArg<String> nameArg;

    public ZombiesResetCommand() {
        super("zombie-reset", "Resets a Zombies game back to wave 1");
        this.nameArg = withRequiredArg("name", "Game name", ArgTypes.STRING);
    }

    @Override
    protected void executeSync(@Nonnull CommandContext ctx) {
        String name = nameArg.get(ctx);
        ZombiesGameManager manager = ZombiesGameManager.getInstance();

        if (manager.resetGame(name)) {
            ctx.sendMessage(Message.raw("✓ Reset game '" + name + "' to wave 1. Use /zombie-start " + name + " to begin.").color(Color.GREEN));
        } else {
            ctx.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
        }
    }
}
