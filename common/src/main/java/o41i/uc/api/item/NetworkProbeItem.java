package o41i.uc.api.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import o41i.uc.api.block.ConduitLayout;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.capability.INetworkLevel;
import java.time.Instant;
import java.util.Locale;

/** Read-only server-side network diagnostics. */
public final class NetworkProbeItem extends Item {
    public NetworkProbeItem(Properties properties) { super(properties); }
    @Override public InteractionResult useOn(UseOnContext context) {
        var level=context.getLevel(); var pos=context.getClickedPos(); var player=context.getPlayer();
        if(player==null||!(level.getBlockEntity(pos) instanceof ConduitBlockEntity host))return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(level instanceof ServerLevel server)||!level.mayInteract(player,pos)||!player.getAbilities().mayBuild)return InteractionResult.FAIL;
        var selection=ConduitLayout.select(level,pos,host.types(),context.getClickLocation().subtract(pos.getX(),pos.getY(),pos.getZ()));
        var types=player.isShiftKeyDown()||selection==null?host.types():java.util.Set.of(selection.type());
        var manager=((INetworkLevel)server).getNetworkManager();
        for(var type:types) {
            var t=manager.networkStats(pos,type);
            if(!t.hasUUID("id")){player.displayClientMessage(Component.literal(type+": network pending discovery"),false);continue;}
            player.displayClientMessage(Component.literal(type+" · "+t.getUUID("id")+(t.getBoolean("experimentalTransfers")?" · experimental transfer enabled":" · discovery only")),false);
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,"Members %d/%d loaded · %d slot connections · max path %d",t.getInt("loadedMembers"),t.getInt("members"),t.getInt("connections"),t.getInt("maxPathHops"))),false);
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,"Routing: %d calls, %d cache hits, %d searches, %d visited, %.3f ms total",t.getLong("routeCalls"),t.getLong("routeCacheHits"),t.getLong("routeSearches"),t.getLong("visited"),t.getLong("routeNanos")/1_000_000.0)),false);
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,"Transfer: %d calls, %d units moved, %.3f ms total · %d topology updates",t.getLong("transferCalls"),t.getLong("transferred"),t.getLong("transferNanos")/1_000_000.0,t.getLong("topologyChanges"))),false);
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,"Endpoint scans: %d · %.3f ms total · BFS-only %.3f ms",t.getLong("endpointCalls"),t.getLong("endpointNanos")/1_000_000.0,t.getLong("pathSearchNanos")/1_000_000.0)),false);
            player.displayClientMessage(Component.literal("Created: "+Instant.ofEpochMilli(t.getLong("createdMs"))+" · Last activity: "+(t.getLong("lastActivityMs")==0?"none":Instant.ofEpochMilli(t.getLong("lastActivityMs")))),false);
        }
        return InteractionResult.CONSUME;
    }
}
