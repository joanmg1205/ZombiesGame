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
 * Command to set the base zombie count for a game.
 * Usage: /zombie-setamount <name> <amount>
 */
public class ZombiesSetAmountCommand extends CommandBase {
    
    private final RequiredArg<String> nameArg;
    private final RequiredArg<Integer> amountArg;

    public ZombiesSetAmountCommand() {
        super("zombie-setamount", "Sets the base zombie count for round 1");
        this.nameArg = withRequiredArg("name", "Game name", ArgTypes.STRING);
        this.amountArg = withRequiredArg("amount", "Base zombie count", ArgTypes.INTEGER);
    }

    @Override
    protected void executeSync(@Nonnull CommandContext ctx) {
        String name = nameArg.get(ctx);
        Integer amount = amountArg.get(ctx);
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        
        ZombiesGameConfig config = manager.getGame(name);
        if (config == null) {
            ctx.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        if (amount < 1) {
            ctx.sendMessage(Message.raw("Amount must be at least 1!").color(Color.RED));
            return;
        }
        
        config.setBaseZombieCount(amount);
        ctx.sendMessage(Message.raw("✓ Set base zombie count to " + amount + " for game '" + name + "'").color(Color.GREEN));
        ctx.sendMessage(Message.raw("  Round 1 will spawn " + config.getZombiesForCurrentRound() + " zombies").color(Color.GRAY));
    }
}
