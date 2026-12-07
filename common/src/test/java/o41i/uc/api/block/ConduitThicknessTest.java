package o41i.uc.api.block;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import o41i.uc.Constants;
import o41i.uc.api.conduit.ConnectionMode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static o41i.uc.api.block.ConduitLayout.*;
import static org.junit.jupiter.api.Assertions.*;

class ConduitThicknessTest {
    private static final List<ResourceLocation> TYPES = List.of("ae2", "chemical", "energy",
            "essence", "fluids", "heat", "items", "mana", "rs").stream()
            .map(path -> ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path)).toList();
    private static final Connection LINK = new Connection(Link.CONDUIT, ConnectionMode.NONE);
    private static final double EPS = 1e-10;

    @Test
    void everyConduitUsesTheSameFixedDiameter() {
        assertThrows(IllegalArgumentException.class, () -> targetDiameter(0));
        for (int count = 1; count <= TYPES.size(); count++) {
            var installed = TYPES.subList(0, count);
            var geometry = build(TYPES, installed, (type, side) -> Connection.NONE);
            for (var type : installed) {
                AABB hub = geometry.pipes().get(type).getFirst();
                for (Direction.Axis axis : Direction.Axis.values()) {
                    assertEquals(1.0 / 16, width(hub, axis), EPS);
                    assertEquals(targetDiameter(count), width(hub, axis), EPS);
                }
            }
        }
    }

    @Test
    void builtInLanePositionsDoNotDependOnInstalledOrRegisteredTypes() {
        var fullRegistry = build(TYPES, TYPES, (type, side) -> Connection.NONE);
        for (var type : TYPES) {
            var partialRegistry = build(List.of(type), List.of(type), (ignored, side) -> Connection.NONE);
            assertEquals(fullRegistry.pipes().get(type).getFirst(),
                    partialRegistry.pipes().get(type).getFirst());
        }
    }

    @Test
    void connectedAndDisconnectedFacesNeverResizeOrMoveLanes() {
        for (Direction side : Direction.values()) {
            var disconnected = build(TYPES, TYPES, (type, face) -> Connection.NONE);
            var connected = build(TYPES, TYPES, (type, face) -> face == side ? LINK : Connection.NONE);
            assertTrue(connected.adapters().isEmpty());
            for (var type : TYPES) {
                AABB before = disconnected.pipes().get(type).getFirst();
                AABB after = connected.pipes().get(type).getFirst();
                assertEquals(before, after);
                assertEquals(side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0,
                        boundary(connected.pipes().get(type).get(1), side), EPS);
            }
        }
    }

    @Test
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
            }
        }
    }

    @Test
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
            assertEquals(1.0 / 16, width(hub, Direction.Axis.X), EPS);
            assertEquals(1.0 / 16, width(hub, Direction.Axis.Y), EPS);
            assertEquals(1.0 / 16, width(hub, Direction.Axis.Z), EPS);
        });
    }

    @Test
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
}
