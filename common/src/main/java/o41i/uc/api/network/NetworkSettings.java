package o41i.uc.api.network;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

/** Server-side, loader-neutral settings. Loaded once per level manager. */
public record NetworkSettings(int maxPathHops, int maxVisited, int refreshTicks, int flushTicks, boolean enableExperimentalTransfers) {
    public static final NetworkSettings DEFAULT = new NetworkSettings(2048, 65536, 20, 200, false);
    public NetworkSettings {
        if (maxPathHops < 1 || maxPathHops > 65536 || maxVisited < 1 || maxVisited > 262144
                || refreshTicks < 1 || flushTicks < 1) throw new IllegalArgumentException("invalid network settings");
    }
    public static NetworkSettings load(Path file) throws IOException {
        var props = new Properties();
        if (Files.notExists(file)) {
            if (file.getParent()!=null) Files.createDirectories(file.getParent());
            props.setProperty("maxPathHops","2048"); props.setProperty("maxVisited","65536");
            props.setProperty("enableExperimentalTransfers","false"); props.setProperty("endpointRefreshTicks","20"); props.setProperty("statsFlushTicks","200");
            try (var out=Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)) { props.store(out,"Universal Conduits server network configuration"); }
            catch (FileAlreadyExistsException ignored) { /* Another manager created it. */ }
        }
        try (var in=Files.newInputStream(file)) { props.load(in); }
        return new NetworkSettings(integer(props,"maxPathHops",2048),integer(props,"maxVisited",65536),integer(props,"endpointRefreshTicks",20),integer(props,"statsFlushTicks",200), Boolean.parseBoolean(props.getProperty("enableExperimentalTransfers","false")));
    }
    private static int integer(Properties p,String key,int fallback) { return Integer.parseInt(p.getProperty(key,Integer.toString(fallback))); }
}
