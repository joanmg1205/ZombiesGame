package app.snowcode.zombies.command;

import app.snowcode.zombies.config.ZombiesGameConfig;
import app.snowcode.zombies.manager.ZombiesGameManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.awt.Color;

/**
 * Command to add a spawn point at the player's current position.
 * Usage: /zombie-addspawn <name>
 */
public class ZombiesAddSpawnCommand extends AbstractPlayerCommand {
    
    private final RequiredArg<String> nameArg;

    public ZombiesAddSpawnCommand() {
        super("zombie-addspawn", "Adds a spawn point at your current position");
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
        
        if (!manager.gameExists(name)) {
            ctx.sendMessage(Message.raw("Game '" + name + "' does not exist!").color(Color.RED));
            return;
        }
        
        // Get player's current position from TransformComponent
        TransformComponent transform = store.getComponent(ref, TransformComponent.getComponentType());
        if (transform == null) {
            ctx.sendMessage(Message.raw("Could not get your position!").color(Color.RED));
            return;
        }
        
        Vector3d position = transform.getPosition();
        
        if (manager.addSpawnPoint(name, position)) {
            ZombiesGameConfig config = manager.getGame(name);
            int count = config != null ? config.getSpawnPointCount() : 0;
            
            ctx.sendMessage(Message.raw("✓ Added spawn point at (" + 
                String.format("%.1f, %.1f, %.1f", position.getX(), position.getY(), position.getZ()) + 
                ")").color(Color.GREEN));
            ctx.sendMessage(Message.raw("  Game '" + name + "' now has " + count + " spawn point(s)").color(Color.GRAY));
        } else {
            ctx.sendMessage(Message.raw("Failed to add spawn point!").color(Color.RED));
        }
    }
}
