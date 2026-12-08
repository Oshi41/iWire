package o41i.uc.api.block;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import o41i.uc.Constants;
import o41i.uc.api.conduit.ConnectionMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.*;

import static o41i.uc.api.block.ConduitLayout.*;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Conduit geometry and collision cache invalidation")
class ConduitLayoutCacheTest {
    private static final List<ResourceLocation> TYPES = List.of("ae2", "chemical", "energy",
            "essence", "fluids", "heat", "items", "mana", "rs").stream()
            .map(path -> ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path)).toList();
    private static final Connection IMPORT = new Connection(Link.MACHINE, ConnectionMode.IMPORT);
    private static final Connection EXPORT = new Connection(Link.MACHINE, ConnectionMode.EXPORT);
    private static final Connection OFF = new Connection(Link.MACHINE, ConnectionMode.NONE);

    @Test
    @DisplayName("Repeated equivalent snapshots reuse the same computed geometry and collision shape")
    void repeatedQueriesReuseGeometryAndShape() {
        var cache = new LayoutCache();
        var state = snapshot(TYPES, TYPES, (t, d) -> d == Direction.NORTH ? IMPORT : Connection.NONE);
        var geometry = cache.geometry(state);
        var shape = cache.shape(state);
        for (int i = 0; i < 1000; i++) {
            var next = snapshot(TYPES, TYPES, (t, d) -> d == Direction.NORTH ? IMPORT : Connection.NONE);
            assertTrue(geometry == cache.geometry(next));
            assertTrue(shape == cache.shape(next));
        }
    }

    @Test
    @DisplayName("Changing import, export, or disabled mode updates connector state while reusing unchanged collision")
    void modeChangesRefreshArrowsWithoutRebuildingCollision() {
        for (var side : Direction.values()) {
            var cache = new LayoutCache();
            var start = snapshot(TYPES, TYPES, (t, d) -> d == side ? IMPORT : Connection.NONE);
            var shape = cache.shape(start);
            for (var mode : List.of(EXPORT, OFF, IMPORT)) {
                var next = snapshot(TYPES, TYPES, (t, d) -> d == side ? mode : Connection.NONE);
                assertTrue(shape == cache.shape(next));
                assertEquals(mode.mode(), cache.geometry(next).connectors().getFirst().ports().getFirst().mode());
            }
        }
    }

    @Test
    @DisplayName("Adding an installed conduit type invalidates geometry and collision while old snapshots remain unchanged")
    void addingOrRemovingTypeInvalidatesGeometryAndCollision() {
        var cache = new LayoutCache();
        var first = snapshot(TYPES, TYPES.subList(0, 3), (t, d) -> Connection.CONDUIT);
        var second = snapshot(TYPES, TYPES.subList(0, 4), (t, d) -> Connection.CONDUIT);
        var shape = cache.shape(first);
        var geometry = cache.geometry(first);
        assertFalse(shape == cache.shape(second));
        assertFalse(geometry == cache.geometry(second));
        assertEquals(4, cache.geometry(second).pipes().size());
        assertEquals(3, cache.geometry(first).pipes().size());
    }

    @Test
    @DisplayName("Changing conduit adjacency or machine-port availability invalidates collision only when geometry changes")
    void changingNeighborOrAvailabilityInvalidatesCollision() {
        for (var side : Direction.values()) {
            var cache = new LayoutCache();
            for (var oldLink : List.of(Connection.NONE, Connection.CONDUIT, IMPORT)) {
                for (var newLink : List.of(Connection.NONE, Connection.CONDUIT, IMPORT)) {
                    var a = snapshot(TYPES, TYPES, (t, d) -> d == side ? oldLink : Connection.NONE);
                    var b = snapshot(TYPES, TYPES, (t, d) -> d == side ? newLink : Connection.NONE);
                    assertEquals(oldLink.equals(newLink), cache.shape(a) == cache.shape(b));
                }
            }
        }
    }

    @Test
    @DisplayName("Registry membership changes invalidate the cached shape even when installed types are unchanged")
    void registryChangesInvalidateEvenIfInstalledTypesStayTheSame() {
        var cache = new LayoutCache();
        var first = snapshot(TYPES, TYPES, (t, d) -> Connection.CONDUIT);
        var extra = new ArrayList<>(TYPES);
        extra.add(ResourceLocation.fromNamespaceAndPath("addon", "pipe"));
        var second = snapshot(extra, TYPES, (t, d) -> Connection.CONDUIT);
        assertFalse(cache.shape(first) == cache.shape(second));
    }

    @Test
    @DisplayName("Equivalent registry contents in a different iteration order reuse the same cached geometry")
    void iterationOrderDoesNotInvalidateCache() {
        var cache = new LayoutCache();
        var reversed = new ArrayList<>(TYPES);
        Collections.reverse(reversed);
        var a = snapshot(TYPES, TYPES, (t, d) -> IMPORT);
        var b = snapshot(reversed, reversed, (t, d) -> IMPORT);
        assertTrue(cache.geometry(a) == cache.geometry(b));
    }

    @Test
    @DisplayName("A layout snapshot copies mutable installed-type collections before later caller mutation")
    void snapshotsDoNotRetainMutableCollections() {
        var installed = new ArrayList<>(TYPES);
        var state = snapshot(TYPES, installed, (t, d) -> Connection.NONE);
        installed.clear();
        assertEquals(9, new LayoutCache().geometry(state).pipes().size());
    }

    @Test
    @DisplayName("Collision shape is computed lazily and an empty layout cannot retain solids from an earlier state")
    void shapeIsLazyAndEmptyStateDoesNotRetainPreviousSolids() {
        var cache = new LayoutCache();
        var full = snapshot(TYPES, TYPES, (t, d) -> d == Direction.EAST ? IMPORT : Connection.NONE);
        var empty = snapshot(TYPES, List.of(), (t, d) -> Connection.NONE);
        assertFalse(cache.shape(full).isEmpty());
        assertTrue(cache.geometry(empty).pipes().isEmpty());
        assertTrue(cache.shape(empty).isEmpty());
        assertFalse(cache.shape(full).isEmpty());
    }

    @Test
    @DisplayName("A dense connected layout includes collision for every rendered conduit run and excludes unrelated block space")
    void denseShapeIncludesEveryConnectedConduitRun() {
        var cache = new LayoutCache();
        var state = snapshot(TYPES, TYPES, (t, d) -> Connection.CONDUIT);
        var geometry = cache.geometry(state);
        var boxes = cache.shape(state).toAabbs();
        for (var parts : geometry.pipes().values()) for (var part : parts)
            assertTrue(boxes.stream().anyMatch(b -> b.contains(part.getCenter())));
        assertTrue(geometry.connectors().isEmpty());
        assertTrue(boxes.stream().noneMatch(b -> b.contains(new Vec3(.001,.001,.001))));
    }
}
