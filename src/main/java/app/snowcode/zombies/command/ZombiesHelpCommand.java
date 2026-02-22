package app.snowcode.zombies.command;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;

import javax.annotation.Nonnull;
import java.awt.Color;

/**
 * Help command for Zombies game.
 */
public class ZombiesHelpCommand extends CommandBase {

    public ZombiesHelpCommand() {
        super("zombie", "Shows Zombies game help");
        this.addAliases("zombies", "zg");
    }

    @Override
    protected void executeSync(@Nonnull CommandContext ctx) {
        ctx.sendMessage(Message.raw("════════ Zombies Commands ════════").color(new Color(255, 215, 0)).bold(true));
        ctx.sendMessage(Message.raw("  /zombie-create <name>").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    Create a new game instance").color(Color.GRAY));
        ctx.sendMessage(Message.raw("  /zombie-addspawn <name>").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    Add your position as a spawn point").color(Color.GRAY));
        ctx.sendMessage(Message.raw("  /zombie-setamount <name> <count>").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    Set base zombie count for round 1").color(Color.GRAY));
        ctx.sendMessage(Message.raw("  /zombie-start <name>").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    Start the next round").color(Color.GRAY));
        ctx.sendMessage(Message.raw("  /zombie-stop <name>").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    Stop the current game").color(Color.GRAY));
        ctx.sendMessage(Message.raw("  /zombie-info <name>").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    Show game information").color(Color.GRAY));
        ctx.sendMessage(Message.raw("  /zombie-list").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    List all games").color(Color.GRAY));
        ctx.sendMessage(Message.raw("  /zombie-reset <name>").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    Reset a game back to wave 1").color(Color.GRAY));
        ctx.sendMessage(Message.raw("  /zombie-remove <name>").color(Color.WHITE));
        ctx.sendMessage(Message.raw("    Remove a game").color(Color.GRAY));
    }
}
