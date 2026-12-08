package o41i.uc.api.block;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import o41i.uc.Constants;
import o41i.uc.api.conduit.ConnectionMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.ArrayList;
import java.util.List;

import static o41i.uc.api.block.ConduitLayout.*;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Conduit lane sizing, spacing, and block-boundary geometry")
class ConduitThicknessTest {
    private static final double PIPE_DIAMETER = 1.6 / 16;
    private static final int SLOT_COUNT = 9;
    private static final double LANE_EDGE = PIPE_DIAMETER * 0.6;
    private static final double LANE_STEP = (1 - 2 * LANE_EDGE) / (SLOT_COUNT - 1);
    private static final List<ResourceLocation> TYPES = List.of("ae2", "chemical", "energy",
            "essence", "fluids", "heat", "items", "mana", "rs").stream()
            .map(path -> ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path)).toList();
    private static final Connection LINK = new Connection(Link.CONDUIT, ConnectionMode.NONE);
    private static final double EPS = 1e-10;

    @Test
    @DisplayName("Every supported registry size uses the same fixed pipe diameter for each conduit hub")
    void everyConduitUsesTheSameFixedDiameter() {
        assertThrows(IllegalArgumentException.class, () -> targetDiameter(0));
        for (int count = 1; count <= 81; count++) {
            var registered = allTypes(count);
            var installed = registered.subList(0, count);
            var geometry = build(registered, installed, (type, side) -> Connection.NONE);
            assertEquals(PIPE_DIAMETER, targetDiameter(count), EPS);
            for (var type : installed) {
                AABB hub = geometry.pipes().get(type).getFirst();
                for (Direction.Axis axis : Direction.Axis.values()) {
                    assertEquals(PIPE_DIAMETER, width(hub, axis), EPS, type + " " + axis);
                }
            }
        }
    }

    @Test
    @DisplayName("Lane centers are evenly recalculated over the full block and every hub remains in bounds")
    void laneCentersAreRecalculatedAcrossTheFullBlockWithoutLeavingTheBlock() {
        var types = allTypes(81);
        var geometry = build(types, types, (type, side) -> Connection.NONE);
        for (var parts : geometry.pipes().values()) {
            AABB hub = parts.getFirst();
            for (Direction.Axis axis : Direction.Axis.values()) {
                double center = center(hub, axis);
                double slot = (center - LANE_EDGE) / LANE_STEP;
                assertEquals(Math.rint(slot), slot, EPS);
                assertTrue(center >= LANE_EDGE - EPS);
                assertTrue(center <= 1 - LANE_EDGE + EPS);
                assertTrue(min(hub, axis) >= -EPS);
                assertTrue(max(hub, axis) <= 1 + EPS);
            }
        }
    }

    @Test
    @DisplayName("All 81 reserved lanes have distinct, adequately spaced cross-sections with no volume overlap")
    void allEightyOneReservedLanesHaveUniqueSeparatedCrossSections() {
        var types = allTypes(81);
        var geometry = build(types, types, (type, side) -> Connection.NONE);
        var lanes = new ArrayList<>(geometry.pipes().entrySet());
        assertEquals(81, lanes.size());
        for (int i = 0; i < lanes.size(); i++) {
            AABB first = lanes.get(i).getValue().getFirst();
            for (int j = i + 1; j < lanes.size(); j++) {
                AABB second = lanes.get(j).getValue().getFirst();
                int matchingAxes = 0;
                for (Direction.Axis axis : Direction.Axis.values()) {
                    double distance = Math.abs(center(first, axis) - center(second, axis));
                    if (distance < EPS) matchingAxes++;
                    else assertTrue(distance >= LANE_STEP - EPS,
                            "Lanes are too close on " + axis + ": " + lanes.get(i).getKey()
                                    + " and " + lanes.get(j).getKey());
                }
                assertTrue(matchingAxes <= 1,
                        "Lanes share a cross-section: " + lanes.get(i).getKey()
                                + " and " + lanes.get(j).getKey());
            }
        }
        var hubs = lanes.stream().map(entry -> entry.getValue().getFirst()).toList();
        assertDisjoint(hubs);
    }

    @Test
    @DisplayName("At maximum registry capacity, connected pipe arms remain separated on each of the six faces")
    void fullCapacityRunsStaySeparatedOnEveryFace() {
        var types = allTypes(81);
        for (Direction connectedSide : Direction.values()) {
            var geometry = build(types, types, (type, side) -> side == connectedSide ? LINK : Connection.NONE);
            assertTrue(geometry.adapters().isEmpty());
            var runs = new ArrayList<AABB>();
            for (var parts : geometry.pipes().values()) {
                assertEquals(2, parts.size());
                AABB arm = parts.get(1);
                runs.addAll(parts);
                for (Direction.Axis axis : Direction.Axis.values()) {
                    if (axis != connectedSide.getAxis()) assertEquals(PIPE_DIAMETER, width(arm, axis), EPS);
                }
                assertEquals(connectedSide.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0,
                        boundary(arm, connectedSide), EPS);
            }
            assertDisjoint(runs);
        }
    }

    @Test
    @DisplayName("Built-in lane locations remain stable when other conduit types are absent from registration")
    void builtInLanePositionsDoNotDependOnInstalledOrRegisteredTypes() {
        var fullRegistry = build(TYPES, TYPES, (type, side) -> Connection.NONE);
        for (var type : TYPES) {
            var partialRegistry = build(List.of(type), List.of(type), (ignored, side) -> Connection.NONE);
            assertEquals(fullRegistry.pipes().get(type).getFirst(),
                    partialRegistry.pipes().get(type).getFirst());
        }
    }

    @Test
    @DisplayName("Each built-in conduit hub is centered at its documented reserved three-axis slot")
    void builtInLaneCentersMatchTheirReservedSlotCoordinates() {
        var geometry = build(TYPES, TYPES, (type, side) -> Connection.NONE);
        for (int i = 0; i < TYPES.size(); i++) {
            int[] slot = { i, i * 4 % SLOT_COUNT, i * 5 % SLOT_COUNT };
            AABB hub = geometry.pipes().get(TYPES.get(i)).getFirst();
            for (Direction.Axis axis : Direction.Axis.values()) {
                int index = switch (axis) {
                    case X -> 0;
                    case Y -> 1;
                    case Z -> 2;
                };
                assertEquals(LANE_EDGE + slot[index] * LANE_STEP, center(hub, axis), EPS);
            }
        }
    }

    @Test
    @DisplayName("Connecting or disconnecting any face does not resize or shift the conduit lane")
    void connectedAndDisconnectedFacesNeverResizeOrMoveLanes() {
        for (Direction side : Direction.values()) {
            var disconnected = build(TYPES, TYPES, (type, face) -> Connection.NONE);
            var connected = build(TYPES, TYPES, (type, face) -> face == side ? LINK : Connection.NONE);
            assertTrue(connected.adapters().isEmpty());
            for (var type : TYPES) {
                AABB before = disconnected.pipes().get(type).getFirst();
                AABB after = connected.pipes().get(type).getFirst();
                assertEquals(before, after);
                assertEquals(PIPE_DIAMETER, width(after, side.getAxis()), EPS);
                assertEquals(side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0,
                    boundary(connected.pipes().get(type).get(1), side), EPS);
            }
        }
    }

    @Test
    @DisplayName("Maximum-capacity machine-port housings, arms, sockets, collars, and supports stay inside the block")
    void allReservedMachinePortGeometryRemainsInsideItsBlock() {
        var types = allTypes(81);
        var machineLink = new Connection(Link.MACHINE, ConnectionMode.IMPORT);
        var geometry = build(types, types, (type, side) -> machineLink);
        for (var parts : geometry.pipes().values()) {
            for (AABB box : parts) assertInsideBlock(box);
        }
        for (var connector : geometry.connectors()) {
            for (AABB box : connector.housing()) assertInsideBlock(box);
            for (var port : connector.ports()) {
                assertInsideBlock(port.arm());
                assertInsideBlock(port.socket());
                assertInsideBlock(port.collar());
                for (AABB support : port.supports()) assertInsideBlock(support);
            }
        }
    }

    @Test
    @DisplayName("Opposite conduit endpoints use identical transverse lane coordinates and meet the correct block boundary")
    void oppositeConduitEndsUseMatchingFixedLanes() {
        for (Direction side : Direction.values()) {
            var left = build(TYPES, TYPES, (type, face) -> face == side ? LINK : Connection.NONE);
            var right = build(TYPES, TYPES, (type, face) -> face == side.getOpposite() ? LINK : Connection.NONE);
            for (var type : TYPES) {
                AABB a = left.pipes().get(type).get(1);
                AABB b = right.pipes().get(type).get(1);
                for (Direction.Axis axis : Direction.Axis.values()) {
                    if (axis == side.getAxis()) continue;
                    assertEquals(min(a, axis), min(b, axis), EPS);
                    assertEquals(max(a, axis), max(b, axis), EPS);
                }
                for (Direction.Axis axis : Direction.Axis.values()) {
                    if (axis == side.getAxis()) continue;
                    assertEquals(PIPE_DIAMETER, width(a, axis), EPS);
                    assertEquals(PIPE_DIAMETER, width(b, axis), EPS);
                }
                assertEquals(side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0,
                        boundary(a, side), EPS);
                assertEquals(side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 0 : 1,
                        boundary(b, side.getOpposite()), EPS);
            }
        }
    }

    @Test
    @DisplayName("Third-party lanes have stable registry-order-independent slots and remain disjoint")
    void addonLanesUseStableReservedSlotsAndRemainDisjoint() {
        var first = ResourceLocation.fromNamespaceAndPath("aaa", "pipe");
        var second = ResourceLocation.fromNamespaceAndPath("zzz", "pipe");
        var registered = new ArrayList<>(TYPES);
        registered.add(second);
        registered.add(first);
        var geometry = build(registered, registered, (type, side) -> Connection.NONE);
        var reordered = new ArrayList<>(registered);
        java.util.Collections.reverse(reordered);
        assertEquals(geometry, build(reordered, reordered, (type, side) -> Connection.NONE));
        var boxes = new ArrayList<AABB>();
        geometry.pipes().values().forEach(parts -> boxes.addAll(parts));
        assertDisjoint(boxes);
        geometry.pipes().values().forEach(parts -> {
            AABB hub = parts.getFirst();
            assertEquals(PIPE_DIAMETER, width(hub, Direction.Axis.X), EPS);
            assertEquals(PIPE_DIAMETER, width(hub, Direction.Axis.Y), EPS);
            assertEquals(PIPE_DIAMETER, width(hub, Direction.Axis.Z), EPS);
        });
    }

    @Test
    @DisplayName("Registration beyond the 81 available fixed lanes is rejected rather than creating overlapping geometry")
    void fixedSlotsRejectMoreTypesThanCanFitWithoutOverlap() {
        var registered = new ArrayList<ResourceLocation>();
        for (int i = 0; i <= 81; i++) {
            registered.add(ResourceLocation.fromNamespaceAndPath("addon", "pipe_" + i));
        }
        assertThrows(IllegalArgumentException.class,
                () -> build(registered, registered, (type, side) -> Connection.NONE));
    }

    private static double width(AABB box, Direction.Axis axis) {
        return max(box, axis) - min(box, axis);
    }

    private static double center(AABB box, Direction.Axis axis) {
        return (min(box, axis) + max(box, axis)) / 2;
    }

    private static double min(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.minX;
            case Y -> box.minY;
            case Z -> box.minZ;
        };
    }

    private static double max(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.maxX;
            case Y -> box.maxY;
            case Z -> box.maxZ;
        };
    }

    private static double boundary(AABB box, Direction side) {
        return switch (side) {
            case WEST -> box.minX;
            case EAST -> box.maxX;
            case DOWN -> box.minY;
            case UP -> box.maxY;
            case NORTH -> box.minZ;
            case SOUTH -> box.maxZ;
        };
    }

    private static void assertDisjoint(List<AABB> boxes) {
        for (int i = 0; i < boxes.size(); i++) {
            for (int j = i + 1; j < boxes.size(); j++) {
                AABB a = boxes.get(i), b = boxes.get(j);
                assertFalse(Math.min(a.maxX, b.maxX) - Math.max(a.minX, b.minX) > EPS
                                && Math.min(a.maxY, b.maxY) - Math.max(a.minY, b.minY) > EPS
                                && Math.min(a.maxZ, b.maxZ) - Math.max(a.minZ, b.minZ) > EPS,
                        "Overlapping lanes: " + a + " and " + b);
            }
        }
    }

    private static void assertInsideBlock(AABB box) {
        assertTrue(box.minX >= -EPS && box.minY >= -EPS && box.minZ >= -EPS, box.toString());
        assertTrue(box.maxX <= 1 + EPS && box.maxY <= 1 + EPS && box.maxZ <= 1 + EPS, box.toString());
    }

    private static List<ResourceLocation> allTypes(int count) {
        var types = new ArrayList<>(TYPES);
        for (int i = 0; types.size() < count; i++) {
            types.add(ResourceLocation.fromNamespaceAndPath("addon", "pipe_" + i));
        }
        return List.copyOf(types.subList(0, count));
    }
}
