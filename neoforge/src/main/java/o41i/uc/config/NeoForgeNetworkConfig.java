package o41i.uc.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import o41i.uc.api.network.NetworkSettings;

public final class NeoForgeNetworkConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue MAX_PATH_HOPS;
    private static final ModConfigSpec.IntValue MAX_VISITED;
    private static final ModConfigSpec.IntValue STATS_FLUSH_TICKS;
    private static final ModConfigSpec.BooleanValue EXPERIMENTAL_TRANSFERS;
    public static final NetworkSettings INSTANCE=new Settings();

    static {
        var builder=new ModConfigSpec.Builder();
        builder.comment("Universal Conduits network settings").push("network");
        MAX_PATH_HOPS=builder.comment("Maximum conduit-to-conduit route length")
                .defineInRange("maxPathHops",NetworkSettings.DEFAULT_MAX_PATH_HOPS,1,65536);
        MAX_VISITED=builder.comment("Maximum graph nodes considered during route searches")
                .defineInRange("maxVisited",NetworkSettings.DEFAULT_MAX_VISITED,1,262144);
        STATS_FLUSH_TICKS=builder.comment("Ticks between network statistics saves")
                .defineInRange("statsFlushTicks",NetworkSettings.DEFAULT_STATS_FLUSH_TICKS,1,Integer.MAX_VALUE);
        EXPERIMENTAL_TRANSFERS=builder.comment("Enable experimental resource transfers")
                .define("enableExperimentalTransfers",NetworkSettings.DEFAULT_ENABLE_EXPERIMENTAL_TRANSFERS);
        builder.pop();
        SPEC=builder.build();
    }

    private NeoForgeNetworkConfig(){}

    private static final class Settings implements NetworkSettings {
        @Override public int maxPathHops(){return MAX_PATH_HOPS.get();}
        @Override public int maxVisited(){return MAX_VISITED.get();}
        @Override public int flushTicks(){return STATS_FLUSH_TICKS.get();}
        @Override public boolean enableExperimentalTransfers(){return EXPERIMENTAL_TRANSFERS.get();}
        @Override public void setMaxPathHops(int value){MAX_PATH_HOPS.set(value);}
        @Override public void setMaxVisited(int value){MAX_VISITED.set(value);}
        @Override public void setFlushTicks(int value){STATS_FLUSH_TICKS.set(value);}
        @Override public void setEnableExperimentalTransfers(boolean value){EXPERIMENTAL_TRANSFERS.set(value);}
    }
}
