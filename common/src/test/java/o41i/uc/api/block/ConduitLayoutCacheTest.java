package o41i.uc.api.block;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import o41i.uc.Constants;
import o41i.uc.api.conduit.ConnectionMode;
import org.junit.jupiter.api.Test;

import java.util.*;

import static o41i.uc.api.block.ConduitLayout.*;
import static org.junit.jupiter.api.Assertions.*;

class ConduitLayoutCacheTest {
    private static final List<ResourceLocation> TYPES = List.of("ae2", "chemical", "energy",
            "essence", "fluids", "heat", "items", "mana", "rs").stream()
            .map(path -> ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path)).toList();
    private static final Connection IMPORT = new Connection(Link.MACHINE, ConnectionMode.IMPORT);
    private static final Connection EXPORT = new Connection(Link.MACHINE, ConnectionMode.EXPORT);
    private static final Connection OFF = new Connection(Link.MACHINE, ConnectionMode.NONE);

    @Test void repeatedQueriesReuseGeometryAndShape() {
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

    @Test void modeChangesRefreshArrowsWithoutRebuildingCollision() {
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

    @Test void addingOrRemovingTypeInvalidatesGeometryAndCollision() {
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

    @Test void changingNeighborOrAvailabilityInvalidatesCollision() {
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

    @Test void registryChangesInvalidateEvenIfInstalledTypesStayTheSame() {
        var cache = new LayoutCache();
        var first = snapshot(TYPES, TYPES, (t, d) -> Connection.CONDUIT);
        var extra = new ArrayList<>(TYPES);
        extra.add(ResourceLocation.fromNamespaceAndPath("addon", "pipe"));
        var second = snapshot(extra, TYPES, (t, d) -> Connection.CONDUIT);
        assertFalse(cache.shape(first) == cache.shape(second));
    }

    @Test void iterationOrderDoesNotInvalidateCache() {
        var cache = new LayoutCache();
        var reversed = new ArrayList<>(TYPES);
        Collections.reverse(reversed);
        var a = snapshot(TYPES, TYPES, (t, d) -> IMPORT);
        var b = snapshot(reversed, reversed, (t, d) -> IMPORT);
        assertTrue(cache.geometry(a) == cache.geometry(b));
    }

    @Test void snapshotsDoNotRetainMutableCollections() {
        var installed = new ArrayList<>(TYPES);
        var state = snapshot(TYPES, installed, (t, d) -> Connection.NONE);
        installed.clear();
        assertEquals(9, new LayoutCache().geometry(state).pipes().size());
    }

    @Test void shapeIsLazyAndEmptyStateDoesNotRetainPreviousSolids() {
        var cache = new LayoutCache();
        var full = snapshot(TYPES, TYPES, (t, d) -> d == Direction.EAST ? IMPORT : Connection.NONE);
        var empty = snapshot(TYPES, List.of(), (t, d) -> Connection.NONE);
        assertFalse(cache.shape(full).isEmpty());
        assertTrue(cache.geometry(empty).pipes().isEmpty());
        assertTrue(cache.shape(empty).isEmpty());
        assertFalse(cache.shape(full).isEmpty());
    }

    @Test void denseShapeIncludesEveryPortAndArm() {
        var cache = new LayoutCache();
        var state = snapshot(TYPES, TYPES, (t, d) -> IMPORT);
        var geometry = cache.geometry(state);
        var boxes = cache.shape(state).toAabbs();
        for (var parts : geometry.pipes().values()) for (var part : parts)
            assertTrue(boxes.stream().anyMatch(b -> b.contains(part.getCenter())));
        for (var c : geometry.connectors()) for (var port : c.ports()) {
            assertTrue(boxes.stream().anyMatch(b -> b.contains(port.collar().getCenter())));
            assertEquals(new Selection(port.type(), c.side()), select(geometry, port.collar().getCenter()));
        }
        assertTrue(boxes.stream().noneMatch(b -> b.contains(new Vec3(.001,.001,.001))));
    }
}
