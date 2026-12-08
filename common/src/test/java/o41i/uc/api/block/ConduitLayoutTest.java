package o41i.uc.api.block;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import o41i.uc.Constants;
import o41i.uc.api.conduit.ConnectionMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.*;
import java.util.stream.IntStream;

import static o41i.uc.api.block.ConduitLayout.*;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Conduit connectivity resolution, rendering geometry, selection, and collision")
class ConduitLayoutTest {
    private static final List<ResourceLocation> TYPES = List.of("ae2", "chemical", "energy",
            "essence", "fluids", "heat", "items", "mana", "rs").stream()
            .map(path -> ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path)).toList();
    private static final ResourceLocation ENERGY = TYPES.get(2);
    private static final ResourceLocation ITEMS = TYPES.get(6);
    private static final double EPS = 1e-10;
    private static final Connection IMPORT = new Connection(Link.MACHINE, ConnectionMode.IMPORT);
    private static final Connection EXPORT = new Connection(Link.MACHINE, ConnectionMode.EXPORT);
    private static final Connection DISABLED = new Connection(Link.MACHINE, ConnectionMode.NONE);

    @Test
    @DisplayName("An unloaded neighbor never creates a machine connector, even when cached capability data exists")
    void unloadedNeighborCannotCreateEvenACachedMachinePort() {
        for (var mode : ConnectionMode.values()) {
            assertEquals(Connection.NONE, resolveConnection(false, null, ENERGY, true, mode));
            assertEquals(Connection.NONE, resolveConnection(false, Set.of(ENERGY), ENERGY, true, mode));
        }
    }

    @Test
    @DisplayName("A matching adjacent conduit takes precedence over stale machine-capability availability")
    void matchingConduitTakesPrecedenceOverStaleMachineAvailability() {
        for (var mode : ConnectionMode.values()) {
            assertEquals(Connection.CONDUIT, resolveConnection(true, Set.of(ENERGY), ENERGY, true, mode));
            assertEquals(Connection.CONDUIT, resolveConnection(true, Set.of(ENERGY), ENERGY, false, mode));
        }
    }

    @Test
    @DisplayName("An adjacent conduit of another type or no matching type never becomes a fake machine port")
    void differentConduitTypeNeverCreatesAFakeMachinePort() {
        for (var mode : ConnectionMode.values()) {
            assertEquals(Connection.NONE, resolveConnection(true, Set.of(ITEMS), ENERGY, true, mode));
            assertEquals(Connection.NONE, resolveConnection(true, Set.of(), ENERGY, true, mode));
        }
    }

    @Test
    @DisplayName("Machine connectors require synchronized capability availability and preserve each configured connection mode")
    void machinePortRequiresSynchronizedCapabilityAndKeepsDisabledMode() {
        for (var mode : ConnectionMode.values()) {
            assertEquals(Connection.NONE, resolveConnection(true, null, ENERGY, false, mode));
            assertEquals(new Connection(Link.MACHINE, mode), resolveConnection(true, null, ENERGY, true, mode));
        }
    }

    @Test
    @DisplayName("A published machine connection renders a visible port with its configured mode")
    void publishedMachineAvailabilityCreatesRenderedPort() {
        for (var mode : ConnectionMode.values()) {
            var link = resolveConnection(true, null, ENERGY, true, mode);
            var geometry = build(TYPES, List.of(ENERGY), (type, side) ->
                    type.equals(ENERGY) && side == Direction.UP ? link : Connection.NONE);
            var port = connector(geometry, Direction.UP).ports().getFirst();
            assertEquals(ENERGY, port.type());
            assertEquals(mode, port.mode());
        }

        assertTrue(build(TYPES, List.of(ENERGY), (type, side) ->
                resolveConnection(true, null, type, false, ConnectionMode.IMPORT)).connectors().isEmpty());
    }

    @Test
    @DisplayName("A layout with no installed conduit parts has no pipes, connectors, collision shape, or selectable target")
    void noPartsMeansNoGeometryOrConnectors() {
        var geometry = build(TYPES, List.of(), (type, side) -> IMPORT);
        assertTrue(geometry.pipes().isEmpty());
        assertTrue(geometry.connectors().isEmpty());
        assertTrue(shape(geometry).isEmpty());
        assertNull(select(geometry, new Vec3(.5, .5, .5)));
    }

    @Test
    @DisplayName("Installed but isolated conduits render only their central hubs without machine connectors")
    void isolatedPipesDoNotCreateMachineConnectors() {
        var geometry = build(TYPES, TYPES, (type, side) -> Connection.NONE);
        assertEquals(TYPES, new ArrayList<>(geometry.pipes().keySet()));
        assertTrue(geometry.connectors().isEmpty());
        geometry.pipes().values().forEach(parts -> assertEquals(1, parts.size()));
    }

    @Test
    @DisplayName("Conduit-to-conduit links render continuous arms on all six faces without machine-port housings")
    void conduitToConduitRunsStayContinuousWithoutMachineHousing() {
        var geometry = build(TYPES, TYPES, (type, side) -> Connection.CONDUIT);
        assertTrue(geometry.connectors().isEmpty());
        for (var parts : geometry.pipes().values()) {
            assertEquals(7, parts.size());
            for (int i = 0; i < Direction.values().length; i++) {
                var side = Direction.values()[i];
                assertEquals(positive(side) ? 1 : 0, boundary(parts.get(i+1), side), EPS);
            }
        }
    }

    @Test
    @DisplayName("A disconnected face has no conduit arm while all other connected faces retain theirs")
    void disconnectedConduitFaceHasNoArm() {
        for (Direction disconnectedSide : Direction.values()) {
            var geometry = build(TYPES, List.of(ITEMS), (type, side) ->
                    side == disconnectedSide ? Connection.NONE : Connection.CONDUIT);
            var parts = geometry.pipes().get(ITEMS);
            assertEquals(6, parts.size());
        }
    }

    @Test
    @DisplayName("A single connected conduit type creates exactly one correctly oriented connector on each possible face")
    void oneConnectedTypeCreatesExactlyOneConnectorOnEveryPossibleFace() {
        for (Direction side : Direction.values()) {
            var geometry = build(TYPES, List.of(ITEMS), (type, face) -> face == side ? IMPORT : Connection.NONE);
            var connector = connector(geometry, side);
            assertEquals(1, geometry.connectors().size());
            assertEquals(1, connector.ports().size());
            assertEquals(ITEMS, connector.ports().getFirst().type());
            assertTrue(connector.housing().size() >= 3);
            assertEquals(2, geometry.pipes().get(ITEMS).size());
        }
    }

    @Test
    @DisplayName("All conduit types connected on one face share one housing and use deterministic type order")
    void allTypesOnSameFaceShareOneHousingAndKeepStrictOrder() {
        for (Direction side : Direction.values()) {
            var geometry = onFace(TYPES, side, IMPORT);
            var connector = connector(geometry, side);
            assertEquals(1, geometry.connectors().size());
            assertEquals(TYPES, connector.ports().stream().map(Port::type).toList());
        }
    }

    @Test
    @DisplayName("Every possible combination of six connected faces creates exactly the expected face-local connectors")
    void allSixtyFourFaceMasksCreateOnlyTheirOwnConnectors() {
        for (int mask = 0; mask < 64; mask++) {
            final int selected = mask;
            var geometry = build(TYPES, List.of(ENERGY), (type, side) ->
                    (selected & (1 << side.ordinal())) != 0 ? IMPORT : Connection.NONE);
            assertEquals(Integer.bitCount(mask), geometry.connectors().size());
            for (Direction side : Direction.values()) {
                boolean expected = (mask & (1 << side.ordinal())) != 0;
                assertEquals(expected, geometry.connectors().stream().anyMatch(c -> c.side() == side));
            }
        }
    }

    @Test
    @DisplayName("Reversing installation and registry iteration order does not change generated geometry")
    void installationAndRegistryIterationOrderHaveNoEffect() {
        var reversed = new ArrayList<>(TYPES);
        Collections.reverse(reversed);
        var original = build(TYPES, TYPES, (type, side) -> IMPORT);
        var reordered = build(reversed, reversed, (type, side) -> IMPORT);
        assertEquals(original, reordered);
    }

    @Test
    @DisplayName("Idle installed types reserve stable lane positions without adding visible machine ports")
    void installedButUnconnectedTypesKeepTheirReservedSizeAndPosition() {
        for (Direction side : Direction.values()) {
            var alone = onFace(List.of(ENERGY), side, IMPORT);
            var withIdle = build(TYPES, TYPES, (type, face) ->
                    type.equals(ENERGY) && face == side ? IMPORT : Connection.NONE);
            assertEquals(connector(alone, side).housing(), connector(withIdle, side).housing());
            assertEquals(List.of(ENERGY), connector(withIdle, side).ports().stream().map(Port::type).toList());
            AABB single = alone.pipes().get(ENERGY).getFirst();
            AABB bundle = withIdle.pipes().get(ENERGY).getFirst();
            assertEquals(single, bundle);
            assertEquals(targetDiameter(1), single.maxX-single.minX, EPS);
        }
    }

    @Test
    @DisplayName("Optional built-in conduit types keep identical reserved geometry whether or not they are registered")
    void optionalBuiltInsKeepTheirReservedSlotsEvenWhenNotRegistered() {
        var basic = List.of(ENERGY, ITEMS, TYPES.get(4));
        var fullRegistry = build(TYPES, basic, (type, side) -> IMPORT);
        var smallRegistry = build(basic, basic, (type, side) -> IMPORT);
        assertEquals(fullRegistry, smallRegistry);
    }

    @Test
    @DisplayName("An installed but unregistered built-in remains selectable while exposing no live machine port")
    void unregisteredBuiltInIsSelectableButHasNoLivePort() {
        var geometry = build(List.of(ENERGY), List.of(ENERGY, ITEMS), (type, side) -> IMPORT);
        var itemParts = geometry.pipes().get(ITEMS);
        assertEquals(1, itemParts.size());
        assertEquals(ITEMS, select(geometry, itemParts.getFirst().getCenter()).type());
        assertTrue(geometry.connectors().stream().flatMap(c -> c.ports().stream())
                .noneMatch(p -> p.type().equals(ITEMS)));
    }

    @Test
    @DisplayName("A missing add-on conduit keeps its reserved selectable lane without shifting registered conduit geometry")
    void missingAddonDoesNotShiftRegisteredLanes() {
        var missing = ResourceLocation.fromNamespaceAndPath("absent", "old_pipe");
        var existing = build(TYPES, List.of(ENERGY), (type, side) -> IMPORT);
        var restored = build(TYPES, List.of(ENERGY, missing), (type, side) -> IMPORT);
        assertEquals(existing.connectors(), restored.connectors());
        assertEquals(existing.pipes().get(ENERGY), restored.pipes().get(ENERGY));
        assertEquals(1, restored.pipes().get(missing).size());
        assertEquals(missing, select(restored, restored.pipes().get(missing).getFirst().getCenter()).type());
    }

    @Test
    @DisplayName("Third-party conduit types follow built-ins in deterministic identifier order regardless of registry iteration")
    void thirdPartyTypesUseDeterministicRegistryOrderAfterBuiltIns() {
        var first = ResourceLocation.fromNamespaceAndPath("aaa", "pipe");
        var last = ResourceLocation.fromNamespaceAndPath("zzz", "pipe");
        var registered = new ArrayList<>(List.of(last, first));
        registered.addAll(TYPES);
        var expected = new ArrayList<>(TYPES);
        expected.add(first);
        expected.add(last);
        var geometry = build(registered, registered, (type, side) -> IMPORT);
        assertEquals(expected, new ArrayList<>(geometry.pipes().keySet()));
        for (var c : geometry.connectors()) assertEquals(expected, c.ports().stream().map(Port::type).toList());
        Collections.reverse(registered);
        assertEquals(geometry, build(registered, registered, (type, side) -> IMPORT));
    }

    @Test
    @DisplayName("Import, export, and disabled modes share identical port geometry while retaining their distinct modes")
    void importExportAndDisabledModesNeverChangeGeometry() {
        for (Direction side : Direction.values()) {
            var incoming = onFace(TYPES, side, IMPORT);
            for (Connection mode : List.of(EXPORT, DISABLED)) {
                var other = onFace(TYPES, side, mode);
                assertEquals(incoming.pipes(), other.pipes());
                var first = connector(incoming, side);
                var second = connector(other, side);
                assertEquals(first.housing(), second.housing());
                for (int i = 0; i < first.ports().size(); i++) {
                    var a = first.ports().get(i);
                    var b = second.ports().get(i);
                    assertEquals(mode.mode(), b.mode());
                    assertEquals(a.arm(), b.arm());
                    assertEquals(a.collar(), b.collar());
                    assertEquals(a.socket(), b.socket());
                    assertEquals(a.supports(), b.supports());
                }
            }
        }
    }

    @Test
    @DisplayName("Connection modes are tracked independently for each conduit type on each face")
    void modesAreIndependentForEachTypeAndFace() {
        var geometry = build(TYPES, List.of(ENERGY, ITEMS), (type, side) -> {
            if (side == Direction.UP) return type.equals(ITEMS) ? IMPORT : EXPORT;
            if (side == Direction.NORTH) return type.equals(ITEMS) ? DISABLED : IMPORT;
            return Connection.NONE;
        });
        assertEquals(2, geometry.connectors().size());
        assertEquals(List.of(ConnectionMode.EXPORT, ConnectionMode.IMPORT),
                connector(geometry, Direction.UP).ports().stream().map(Port::mode).toList());
        assertEquals(List.of(ConnectionMode.IMPORT, ConnectionMode.NONE),
                connector(geometry, Direction.NORTH).ports().stream().map(Port::mode).toList());
    }

    @Test
    @DisplayName("A disabled machine port remains selectable so its connection can be re-enabled by the player")
    void disabledPortRemainsSelectableSoPlayerCanEnableItAgain() {
        for (Direction side : Direction.values()) {
            var geometry = onFace(List.of(ENERGY), side, DISABLED);
            var port = connector(geometry, side).ports().getFirst();
            assertEquals(new Selection(ENERGY, side), select(geometry, port.collar().getCenter()));
        }
    }

    @Test
    @DisplayName("Import and export arrows point in the transfer direction on every axis while disabled ports have no arrow")
    void arrowOrientationAgreesWithActualNetworkTransferSemanticsOnAllAxes() {
        for (Direction side : Direction.values()) {
            // Texture points towards decreasing V. Reversing V makes it point
            // towards positive world coordinate rather than negative coordinate.
            assertEquals(-side.getAxisDirection().getStep(),
                    reverseArrowV(side, ConnectionMode.IMPORT) ? 1 : -1);
            assertEquals(side.getAxisDirection().getStep(),
                    reverseArrowV(side, ConnectionMode.EXPORT) ? 1 : -1);
            assertFalse(reverseArrowV(side, ConnectionMode.NONE));
        }
    }

    @Test
    @DisplayName("Opposite conduit arms have exactly matching transverse lane bounds for every conduit type")
    void oppositeConduitFacesHaveExactlyMatchingTransverseLanes() {
        var geometry = build(TYPES, TYPES, (type, side) -> Connection.CONDUIT);
        for (var parts : geometry.pipes().values()) {
            for (Direction side : Direction.values()) {
                AABB arm = parts.get(side.ordinal()+1);
                AABB opposite = parts.get(side.getOpposite().ordinal()+1);
                for (Direction.Axis axis : Direction.Axis.values()) {
                    if (axis == side.getAxis()) continue;
                    assertEquals(min(arm, axis), min(opposite, axis), EPS);
                    assertEquals(max(arm, axis), max(opposite, axis), EPS);
                }
            }
        }
    }

    @Test
    @DisplayName("Machine ports occupy distinct coordinates across both face-local dimensions instead of one diagonal")
    void portsAreDistributedAcrossTwoDimensionsNotASingleDiagonal() {
        var geometry = build(TYPES, TYPES, (type, side) -> IMPORT);
        for (var c : geometry.connectors()) {
            var centers = c.ports().stream().map(p -> p.collar().getCenter()).toList();
            var axes = Arrays.stream(Direction.Axis.values()).filter(a -> a != c.side().getAxis()).toList();
            assertEquals(TYPES.size(), centers.stream().map(p -> coordinate(p, axes.get(0))).distinct().count());
            assertEquals(TYPES.size(), centers.stream().map(p -> coordinate(p, axes.get(1))).distinct().count());
            Vec3 a = centers.get(0), b = centers.get(1);
            double dx = coordinate(b, axes.get(0)) - coordinate(a, axes.get(0));
            double dy = coordinate(b, axes.get(1)) - coordinate(a, axes.get(1));
            assertTrue(centers.stream().anyMatch(p -> Math.abs(dx * (coordinate(p, axes.get(1)) - coordinate(a, axes.get(1)))
                    - dy * (coordinate(p, axes.get(0)) - coordinate(a, axes.get(0)))) > EPS));
        }
    }

    @Test
    @DisplayName("All six conduit arms for every installed type have valid bounds and no positive-volume intersections")
    void allSixConduitRunsFitWithoutVolumeIntersections() {
        var geometry = build(TYPES, TYPES, (type, side) -> Connection.CONDUIT);
        assertDisjoint(allBoxes(geometry));
        for (AABB box : allBoxes(geometry)) assertValidBox(box);
    }

    @Test
    @DisplayName("Every ordinary conduit run remains within the block and does not overlap another rendered volume")
    void allSixOrdinaryRunsForEveryTypeFitWithoutVolumeIntersections() {
        var geometry = build(TYPES, TYPES, (type, side) -> Connection.CONDUIT);
        assertDisjoint(allBoxes(geometry));
        for (AABB box : allBoxes(geometry)) assertValidBox(box);
    }

    @Test
    @DisplayName("Mixed connected and disconnected conduit faces coexist without invalid or overlapping geometry")
    void connectedAndDisconnectedConduitFacesCanCoexist() {
        var geometry = build(TYPES, TYPES, (type, side) ->
                side == Direction.UP || side == Direction.EAST || side == Direction.SOUTH
                        ? Connection.CONDUIT : Connection.NONE);
        assertTrue(geometry.connectors().isEmpty());
        assertDisjoint(allBoxes(geometry));
        for (AABB box : allBoxes(geometry)) assertValidBox(box);
    }

    @Test
    @DisplayName("Selecting an ordinary conduit hub preserves the fallback selection of that hub's conduit type")
    void ordinaryPipeHubSelectionPreservesExistingFallbackBehavior() {
        var geometry = build(TYPES, TYPES, (type, side) -> Connection.CONDUIT);
        for (var e : geometry.pipes().entrySet()) {
            assertEquals(new Selection(e.getKey(), null), select(geometry, e.getValue().getFirst().getCenter()));
        }
    }

    @Test
    @DisplayName("Collision covers every rendered solid part, stays within the block, and excludes unrelated empty space")
    void shapeIncludesAllRenderedSolidGeometryAndNothingOutsideBlock() {
        var geometry = build(TYPES, List.of(ENERGY, ITEMS), (type, side) ->
                side == Direction.UP || side == Direction.NORTH ? Connection.CONDUIT : Connection.NONE);
        var shape = shape(geometry);
        assertFalse(shape.isEmpty());
        var shapeBoxes = shape.toAabbs();
        for (AABB box : allBoxes(geometry)) assertTrue(shapeBoxes.stream()
                .anyMatch(b -> b.contains(box.getCenter())), "Missing collision for " + box);
        for (AABB box : shapeBoxes) assertValidBox(box);
        assertTrue(shapeBoxes.stream().noneMatch(b -> b.contains(new Vec3(.01,.01,.01))));
    }

    @Test
    @DisplayName("Face-local connector coordinates transform to the correct world-space bounds on all six directions")
    void faceLocalCoordinatesTransformCorrectlyOnEverySide() {
        for (Direction side : Direction.values()) {
            AABB b = faceBox(side, .2, .3, .04, .4, .6, .08);
            assertEquals(positive(side) ? .96 : .04, boundary(b, side), EPS);
            assertEquals(positive(side) ? .92 : .08, boundary(b, side.getOpposite()), EPS);
            var axes = Arrays.stream(Direction.Axis.values()).filter(a -> a != side.getAxis()).toList();
            assertEquals(.2, min(b, axes.get(0)), EPS);
            assertEquals(.4, max(b, axes.get(0)), EPS);
            assertEquals(.3, min(b, axes.get(1)), EPS);
            assertEquals(.6, max(b, axes.get(1)), EPS);
        }
    }

    @Test
    @DisplayName("Large add-on registries produce positive, bounded, non-overlapping lanes for every conduit face")
    void largeAddonRegistriesHavePositiveNonOverlappingLanesOnEachFace() {
        for (int count : List.of(1, 7, 23, 55)) {
            var registered = new ArrayList<>(TYPES);
            IntStream.range(0, count).mapToObj(i -> ResourceLocation.fromNamespaceAndPath("addon", "pipe_"+i))
                    .forEach(registered::add);
            for (Direction side : Direction.values()) {
                var geometry = build(registered, registered, (type, face) ->
                        face == side ? Connection.CONDUIT : Connection.NONE);
                var laneBoxes = geometry.pipes().values().stream().flatMap(Collection::stream).toList();
                assertDisjoint(laneBoxes);
                for (AABB box : laneBoxes) assertValidBox(box);
            }
        }
    }

    @Test
    @DisplayName("Returned geometry, connector, port, and support collections are immutable to renderers and consumers")
    void returnedGeometryCannotBeMutatedByRendererOrConsumers() {
        var geometry = onFace(List.of(ENERGY), Direction.NORTH, IMPORT);
        assertThrows(UnsupportedOperationException.class, () -> geometry.pipes().clear());
        assertThrows(UnsupportedOperationException.class, () -> geometry.pipes().get(ENERGY).clear());
        assertThrows(UnsupportedOperationException.class, () -> geometry.connectors().clear());
        assertThrows(UnsupportedOperationException.class, () -> geometry.adapters().clear());
        var connector = geometry.connectors().getFirst();
        assertThrows(UnsupportedOperationException.class, () -> connector.housing().clear());
        assertThrows(UnsupportedOperationException.class, () -> connector.ports().clear());
        assertThrows(UnsupportedOperationException.class, () -> connector.ports().getFirst().supports().clear());
    }

    private static Geometry onFace(Collection<ResourceLocation> installed, Direction side, Connection connection) {
        return build(TYPES, installed, (type, face) -> face == side ? connection : Connection.NONE);
    }

    private static Connector connector(Geometry geometry, Direction side) {
        return geometry.connectors().stream().filter(c -> c.side() == side).findFirst().orElseThrow();
    }

    private static boolean positive(Direction side) {
        return side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
    }

    private static double boundary(AABB box, Direction side) {
        return positive(side) ? max(box, side.getAxis()) : min(box, side.getAxis());
    }

    private static double min(AABB b, Direction.Axis a) {
        return switch (a) { case X -> b.minX; case Y -> b.minY; case Z -> b.minZ; };
    }

    private static double max(AABB b, Direction.Axis a) {
        return switch (a) { case X -> b.maxX; case Y -> b.maxY; case Z -> b.maxZ; };
    }

    private static double coordinate(Vec3 p, Direction.Axis a) {
        return switch (a) { case X -> p.x; case Y -> p.y; case Z -> p.z; };
    }

    private static List<AABB> allBoxes(Geometry geometry) {
        var boxes = new ArrayList<AABB>();
        geometry.pipes().values().forEach(boxes::addAll);
        for (var adapter : geometry.adapters()) boxes.addAll(adapter.hitboxes());
        for (var c : geometry.connectors()) {
            boxes.addAll(c.housing());
            for (var p : c.ports()) {
                boxes.add(p.socket());
                boxes.add(p.collar());
                boxes.addAll(p.supports());
            }
        }
        return boxes;
    }

    private static void assertValidBox(AABB b) {
        assertTrue(b.minX >= -EPS && b.minY >= -EPS && b.minZ >= -EPS);
        assertTrue(b.maxX <= 1+EPS && b.maxY <= 1+EPS && b.maxZ <= 1+EPS);
        assertTrue(b.maxX > b.minX && b.maxY > b.minY && b.maxZ > b.minZ);
    }

    private static void assertDisjoint(List<AABB> boxes) {
        for (int i = 0; i < boxes.size(); i++) {
            AABB a = boxes.get(i);
            for (int j = i+1; j < boxes.size(); j++) {
                AABB b = boxes.get(j);
                boolean overlaps = Math.min(a.maxX,b.maxX)-Math.max(a.minX,b.minX) > EPS
                        && Math.min(a.maxY,b.maxY)-Math.max(a.minY,b.minY) > EPS
                        && Math.min(a.maxZ,b.maxZ)-Math.max(a.minZ,b.minZ) > EPS;
                if (overlaps) fail("Overlapping solids: " + a + " and " + b);
            }
        }
    }
}
