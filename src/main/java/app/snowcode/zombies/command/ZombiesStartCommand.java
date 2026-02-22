package app.snowcode.zombies.command;

import app.snowcode.zombies.config.ZombiesGameConfig;
import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.awt.Color;

/**
 * Command to start the next round of a Zombies game.
 * Usage: /zombie-start <name>
 */
public class ZombiesStartCommand extends AbstractPlayerCommand {
    
    private final RequiredArg<String> nameArg;

    public ZombiesStartCommand() {
        super("zombie-start", "Starts the next round of a Zombies game");
        this.nameArg = withRequiredArg("name", "Game name", ArgTypes.STRING);
    }

    @Override
    protected void execute(@Nonnull CommandContext ctx, 
                          @Nonnull Store<EntityStore> store, 
                          @Nonnull Ref<EntityStore> ref, 
                          @Nonnull PlayerRef playerRef, 
                          @Nonnull World world) {
        
        String name = nameArg.get(ctx);
        ZombiesGameManager manager = ZombiesGameManager.getInstance();
        
        ZombiesGameConfig config = manager.getGame(name);
        if (config == null) {
            ctx.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        if (config.getSpawnPointCount() == 0) {
            ctx.sendMessage(Message.raw("No spawn points configured! Use /zombie-addspawn " + name).color(Color.RED));
            return;
        }
        
        manager.startNextRound(name);
        
        int round = config.getCurrentRound();
        int zombies = config.getZombiesForCurrentRound();
        String zombieType = config.getZombieTypeForCurrentRound();
        
        ctx.sendMessage(Message.raw("═══════ ROUND " + round + " ═══════").color(new Color(255, 69, 0)).bold(true));
        ctx.sendMessage(Message.raw("  Zombies: " + zombies + " (" + zombieType + ")").color(Color.YELLOW));
        ctx.sendMessage(Message.raw("  Spawn Points: " + config.getSpawnPointCount()).color(Color.GRAY));
    }
}
