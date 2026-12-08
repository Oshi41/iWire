package o41i.uc.config;

import net.minecraftforge.common.ForgeConfigSpec;
import o41i.uc.api.network.NetworkSettings;

public final class ForgeNetworkConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue MAX_PATH_HOPS;
    private static final ForgeConfigSpec.IntValue MAX_VISITED;
    private static final ForgeConfigSpec.IntValue STATS_FLUSH_TICKS;
    private static final ForgeConfigSpec.BooleanValue EXPERIMENTAL_TRANSFERS;
    public static final NetworkSettings INSTANCE=new Settings();
    private static final int DEFAULT_MAX_PATH_HOPS=NetworkSettings.DEFAULT_MAX_PATH_HOPS;
    private static final int DEFAULT_MAX_VISITED=NetworkSettings.DEFAULT_MAX_VISITED;
    private static final int DEFAULT_STATS_FLUSH_TICKS=NetworkSettings.DEFAULT_STATS_FLUSH_TICKS;
    private static final boolean DEFAULT_ENABLE_EXPERIMENTAL_TRANSFERS=NetworkSettings.DEFAULT_ENABLE_EXPERIMENTAL_TRANSFERS;

    static {
        var builder=new ForgeConfigSpec.Builder();
        builder.comment("Universal Conduits network settings").push("network");
        MAX_PATH_HOPS=builder.comment("Maximum conduit-to-conduit route length")
                .defineInRange("maxPathHops",DEFAULT_MAX_PATH_HOPS,1,65536);
        MAX_VISITED=builder.comment("Maximum graph nodes considered during route searches")
                .defineInRange("maxVisited",DEFAULT_MAX_VISITED,1,262144);
        STATS_FLUSH_TICKS=builder.comment("Ticks between network statistics saves")
                .defineInRange("statsFlushTicks",DEFAULT_STATS_FLUSH_TICKS,1,Integer.MAX_VALUE);
        EXPERIMENTAL_TRANSFERS=builder.comment("Enable experimental resource transfers")
                .define("enableExperimentalTransfers",DEFAULT_ENABLE_EXPERIMENTAL_TRANSFERS);
        builder.pop();
        SPEC=builder.build();
    }

    private ForgeNetworkConfig(){}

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
