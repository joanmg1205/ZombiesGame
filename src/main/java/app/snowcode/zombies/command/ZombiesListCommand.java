package app.snowcode.zombies.command;

import app.snowcode.zombies.config.ZombiesGameConfig;
import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.util.Set;

/**
 * Command to list all Zombies games.
 * Usage: /zombie-list
 */
public class ZombiesListCommand extends CommandBase {

    public ZombiesListCommand() {
        super("zombie-list", "Lists all Zombies games");
    }

    @Override
    protected void executeSync(@Nonnull CommandContext ctx) {
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        Set<String> games = manager.getActiveGameNames();
        
        if (games.isEmpty()) {
            ctx.sendMessage(Message.raw("No Zombies games. Create one with /zombie-create <name>").color(Color.YELLOW));
            return;
        }
        
        ctx.sendMessage(Message.raw("════════ Zombies Games ════════").color(new Color(255, 215, 0)).bold(true));
        for (String gameName : games) {
            ZombiesGameConfig config = manager.getGame(gameName);
            if (config != null) {
                String status = config.isGameActive() ? "§a[Active]" : "§7[Inactive]";
                ctx.sendMessage(Message.raw("  • " + gameName + " " + status + " §7- Round " + config.getCurrentRound()).color(Color.WHITE));
            }
        }
    }
}
