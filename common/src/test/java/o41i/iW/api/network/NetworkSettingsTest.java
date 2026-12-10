package o41i.iW.api.network;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Network settings defaults, validation, and persistence")
class NetworkSettingsTest {
    @TempDir Path tempDir;

    @Test
    @DisplayName("Default values match the documented safe network configuration")
    void defaultsAreStable() {
        var settings=NetworkSettings.defaults();

        assertEquals(2048,settings.maxPathHops());
        assertEquals(65536,settings.maxVisited());
        assertEquals(200,settings.flushTicks());
        assertFalse(settings.enableExperimentalTransfers());
    }

    @Test
    @DisplayName("A missing Fabric settings file is created with defaults")
    void missingSettingsFileIsInitialized() throws IOException {
        var path=tempDir.resolve("network.properties");

        var loaded=NetworkSettings.load(path);

        assertTrue(Files.exists(path));
        assertEquals(2048,loaded.maxPathHops());
        assertEquals(65536,loaded.maxVisited());
        assertEquals(200,loaded.flushTicks());
        assertFalse(loaded.enableExperimentalTransfers());
    }

    @Test
    @DisplayName("Configured values override defaults and save back to disk")
    void valuesRoundTripThroughPropertiesFile() throws IOException {
        var path=tempDir.resolve("network.properties");
        Files.writeString(path,"maxPathHops=32\nmaxVisited=100\nstatsFlushTicks=7\nenableExperimentalTransfers=true\n");
        var loaded=NetworkSettings.load(path);

        assertEquals(32,loaded.maxPathHops());
        assertEquals(100,loaded.maxVisited());
        assertEquals(7,loaded.flushTicks());
        assertTrue(loaded.enableExperimentalTransfers());

        var updated=NetworkSettings.defaults();
        updated.setMaxPathHops(80);
        updated.setMaxVisited(200);
        updated.setFlushTicks(9);
        updated.setEnableExperimentalTransfers(true);
        NetworkSettings.save(path,updated);
        var reread=NetworkSettings.load(path);
        assertEquals(80,reread.maxPathHops());
        assertEquals(200,reread.maxVisited());
        assertEquals(9,reread.flushTicks());
        assertTrue(reread.enableExperimentalTransfers());
    }

    @Test
    @DisplayName("Missing individual properties retain their documented defaults")
    void omittedPropertiesUseDefaults() throws IOException {
        var path=tempDir.resolve("network.properties");
        Files.writeString(path,"maxPathHops=16\n");

        var loaded=NetworkSettings.load(path);

        assertEquals(16,loaded.maxPathHops());
        assertEquals(65536,loaded.maxVisited());
        assertEquals(200,loaded.flushTicks());
        assertFalse(loaded.enableExperimentalTransfers());
    }

    @Test
    @DisplayName("Invalid ranges and malformed integer values are rejected")
    void invalidSettingsAreRejected() throws IOException {
        assertThrows(IllegalArgumentException.class,()->new NetworkSettings.Config(0,1,1,false));
        assertThrows(IllegalArgumentException.class,()->new NetworkSettings.Config(65537,1,1,false));
        assertThrows(IllegalArgumentException.class,()->new NetworkSettings.Config(1,0,1,false));
        assertThrows(IllegalArgumentException.class,()->new NetworkSettings.Config(1,262145,1,false));
        assertThrows(IllegalArgumentException.class,()->new NetworkSettings.Config(1,1,0,false));

        var path=tempDir.resolve("network.properties");
        Files.writeString(path,"maxVisited=not-a-number\n");
        assertThrows(NumberFormatException.class,()->NetworkSettings.load(path));
    }

    @Test
    @DisplayName("Mutable settings enforce the same bounds as construction")
    void settersValidateRanges() {
        var settings=NetworkSettings.defaults();

        assertThrows(IllegalArgumentException.class,()->settings.setMaxPathHops(0));
        assertThrows(IllegalArgumentException.class,()->settings.setMaxPathHops(65537));
        assertThrows(IllegalArgumentException.class,()->settings.setMaxVisited(0));
        assertThrows(IllegalArgumentException.class,()->settings.setMaxVisited(262145));
        assertThrows(IllegalArgumentException.class,()->settings.setFlushTicks(0));
        settings.setEnableExperimentalTransfers(true);
        assertTrue(settings.enableExperimentalTransfers());
    }
}
