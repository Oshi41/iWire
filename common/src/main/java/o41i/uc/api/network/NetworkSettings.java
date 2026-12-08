package o41i.uc.api.network;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

/** Server-side network configuration. Loader modules supply the config directory. */
public interface NetworkSettings {
    int DEFAULT_MAX_PATH_HOPS = 2048;
    int DEFAULT_MAX_VISITED = 65536;
    int DEFAULT_STATS_FLUSH_TICKS = 200;
    boolean DEFAULT_ENABLE_EXPERIMENTAL_TRANSFERS = false;

    int maxPathHops();
    int maxVisited();
    int flushTicks();
    boolean enableExperimentalTransfers();
    void setMaxPathHops(int value);
    void setMaxVisited(int value);
    void setFlushTicks(int value);
    void setEnableExperimentalTransfers(boolean value);

    static NetworkSettings defaults() {
        return new Config(DEFAULT_MAX_PATH_HOPS, DEFAULT_MAX_VISITED,
                DEFAULT_STATS_FLUSH_TICKS, DEFAULT_ENABLE_EXPERIMENTAL_TRANSFERS);
    }

    static NetworkSettings load(Path file) throws IOException {
        var props = new Properties();
        if (Files.notExists(file)) {
            if (file.getParent()!=null) Files.createDirectories(file.getParent());
            props.setProperty("maxPathHops",Integer.toString(DEFAULT_MAX_PATH_HOPS));
            props.setProperty("maxVisited",Integer.toString(DEFAULT_MAX_VISITED));
            props.setProperty("enableExperimentalTransfers",Boolean.toString(DEFAULT_ENABLE_EXPERIMENTAL_TRANSFERS));
            props.setProperty("statsFlushTicks",Integer.toString(DEFAULT_STATS_FLUSH_TICKS));
            try (var out=Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)) { props.store(out,"Universal Conduits server network configuration"); }
            catch (FileAlreadyExistsException ignored) { /* Another manager created it. */ }
        }

        try (var in=Files.newInputStream(file)) { props.load(in); }
        return new Config(integer(props,"maxPathHops",DEFAULT_MAX_PATH_HOPS),
                integer(props,"maxVisited",DEFAULT_MAX_VISITED),
                integer(props,"statsFlushTicks",DEFAULT_STATS_FLUSH_TICKS),
                Boolean.parseBoolean(props.getProperty("enableExperimentalTransfers",
                        Boolean.toString(DEFAULT_ENABLE_EXPERIMENTAL_TRANSFERS))));
    }

    static void save(Path file,NetworkSettings settings) throws IOException {
        if(file.getParent()!=null)Files.createDirectories(file.getParent());
        var props=new Properties();
        props.setProperty("maxPathHops",Integer.toString(settings.maxPathHops()));
        props.setProperty("maxVisited",Integer.toString(settings.maxVisited()));
        props.setProperty("statsFlushTicks",Integer.toString(settings.flushTicks()));
        props.setProperty("enableExperimentalTransfers",Boolean.toString(settings.enableExperimentalTransfers()));
        try(var out=Files.newOutputStream(file)){props.store(out,"Universal Conduits server network configuration");}
    }

    final class Config implements NetworkSettings {
        private int maxPathHops;
        private int maxVisited;
        private int flushTicks;
        private boolean enableExperimentalTransfers;
        public Config(int maxPathHops,int maxVisited,int flushTicks,boolean enableExperimentalTransfers) {
            if (maxPathHops < 1 || maxPathHops > 65536
                    || maxVisited < 1 || maxVisited > 262144
                    || flushTicks < 1) throw new IllegalArgumentException("invalid network settings");
            this.maxPathHops=maxPathHops;this.maxVisited=maxVisited;this.flushTicks=flushTicks;
            this.enableExperimentalTransfers=enableExperimentalTransfers;
        }
        @Override public int maxPathHops(){return maxPathHops;}
        @Override public int maxVisited(){return maxVisited;}
        @Override public int flushTicks(){return flushTicks;}
        @Override public boolean enableExperimentalTransfers(){return enableExperimentalTransfers;}
        @Override public void setMaxPathHops(int value){validateRange(value,1,65536);maxPathHops=value;}
        @Override public void setMaxVisited(int value){validateRange(value,1,262144);maxVisited=value;}
        @Override public void setFlushTicks(int value){validateRange(value,1,Integer.MAX_VALUE);flushTicks=value;}
        @Override public void setEnableExperimentalTransfers(boolean value){enableExperimentalTransfers=value;}
        private static void validateRange(int value,int min,int max){if(value<min||value>max)throw new IllegalArgumentException("invalid network settings");}
    }

    static int integer(Properties p,String key,int fallback) {
        return Integer.parseInt(p.getProperty(key,Integer.toString(fallback)));
    }
}
