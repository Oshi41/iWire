package o41i.uc.api.block;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import o41i.uc.Constants;
import o41i.uc.api.conduit.ConnectionMode;
import org.junit.jupiter.api.Test;

import java.util.*;

import static o41i.uc.api.block.ConduitLayout.*;
import static org.junit.jupiter.api.Assertions.*;

class ConduitThicknessTest {
    private static final List<ResourceLocation> TYPES = List.of("ae2", "chemical", "energy",
            "essence", "fluids", "heat", "items", "mana", "rs").stream()
            .map(path -> ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path)).toList();
    private static final Connection IMPORT = new Connection(Link.MACHINE, ConnectionMode.IMPORT);
    private static final Connection EXPORT = new Connection(Link.MACHINE, ConnectionMode.EXPORT);
    private static final double EPS = 1e-10;

    @Test void exactDiameterThresholdsAndEmptyGuard() {
        assertThrows(IllegalArgumentException.class, () -> targetDiameter(0));
        for (int n = 1; n <= 9; n++) {
            double diameter = (n <= 3 ? 3 : n <= 7 ? 1.5 : 1.125) / 16.0;
            assertEquals(diameter, targetDiameter(n), EPS);
            var g = build(TYPES, TYPES.subList(0, n), (type, side) -> Connection.CONDUIT);
            assertTrue(g.adapters().isEmpty());
            for (var parts : g.pipes().values()) {
                var hub = parts.getFirst();
                for (var axis : Direction.Axis.values()) assertEquals(diameter, width(hub, axis), EPS);
            }
        }
    }

    @Test void everySingleTypeIsCenteredEvenIfAllOptionalIntegrationsAreRegistered() {
        for (var type : TYPES) {
            var g = build(TYPES, List.of(type), (t, d) -> Connection.CONDUIT);
            var c = g.pipes().get(type).getFirst().getCenter();
            assertEquals(.5, c.x, EPS); assertEquals(.5, c.y, EPS); assertEquals(.5, c.z, EPS);
            assertTrue(g.adapters().isEmpty());
            for (var side : Direction.values()) {
                var section = boundaryBox(g, type, side);
                assertEquals(3.0/16, width(section, transverse(side).getFirst()), EPS);
            }
        }
    }

    @Test void commonFaceUsesSameSectionRegardlessOfOtherInstalledTypes() {
        for (var side : Direction.values()) {
            for (int leftCount : List.of(1, 3, 4, 7, 8, 9)) {
                for (int rightCount : List.of(1, 3, 4, 7, 8, 9)) {
                    var left = TYPES.subList(0, leftCount);
                    var right = TYPES.subList(TYPES.size()-rightCount, TYPES.size());
                    var common = new HashSet<>(left); common.retainAll(right);
                    if (common.isEmpty()) continue;
                    var a = face(left, common, side);
                    var b = face(right, common, side.getOpposite());
                    for (var id : common) {
                        AABB A = boundaryBox(a, id, side), B = boundaryBox(b, id, side.getOpposite());
                        assertSameCrossSection(A, B, side);
                        for (var axis : transverse(side)) assertEquals(targetDiameter(common.size()), width(A, axis), EPS);
                    }
                    assertDisjoint(solids(a)); assertDisjoint(solids(b));
                }
            }
        }
    }

    @Test void denseToSingleUsesAdapterAndReachesCenteredLargePipeOnAllSixFaces() {
        for (var side : Direction.values()) for (var type : TYPES) {
            var g = face(TYPES, Set.of(type), side);
            assertEquals(1, g.adapters().size());
            var adapter = g.adapters().getFirst();
            assertEquals(type, adapter.type()); assertEquals(side, adapter.side());
            assertEquals(.125, depth(adapter.inner(), side, false), EPS);
            assertEquals(0, depth(adapter.outer(), side, true), EPS);
            assertSameCrossSection(adapter.outer(), boundaryBox(face(List.of(type), Set.of(type),
                    side.getOpposite()), type, side.getOpposite()), side);
            for (var axis : transverse(side)) assertEquals(3.0/16, width(adapter.outer(), axis), EPS);
            assertEquals(new Selection(type, null), select(g, adapter.outer().getCenter()));
            assertEquals(new Selection(type, null), select(g, adapter.inner().getCenter()));
            assertDisjoint(solids(g));
        }
    }

    @Test void everyNonemptyCommonSubsetMatchesItsIndependentFaceProfileOnThreeAxes() {
        // 3^9 - 2^9 possible installed/common pairs (common nonempty).
        // Opposite signs share the same transverse axes; all six signs are also
        // exercised by the mixed-tier test and the single-pipe adapter test.
        for (int mask = 1; mask < (1 << TYPES.size()); mask++) {
            var installed = subset(mask);
            for (int commonMask = mask; commonMask != 0; commonMask = (commonMask-1)&mask) {
                var common = subset(commonMask);
                for (var side : List.of(Direction.EAST, Direction.UP, Direction.SOUTH)) {
                    var a = face(installed, common, side);
                    var b = face(common, common, side.getOpposite());
                    for (var type : common) assertSameCrossSection(boundaryBox(a, type, side),
                            boundaryBox(b, type, side.getOpposite()), side);
                    // Every individual face has exact, non-intersecting solid boxes.
                    assertDisjoint(solids(a));
                }
            }
        }
    }

    @Test void multipleDifferentFacesFitWithoutIntersectingOtherAxesOrMachinePorts() {
        var g = build(TYPES, TYPES, (t, d) -> switch (d) {
            case UP -> IMPORT;
            case NORTH -> EXPORT;
            case EAST -> TYPES.indexOf(t) < 3 ? Connection.CONDUIT : Connection.NONE;
            case WEST -> TYPES.indexOf(t) >= 3 ? Connection.CONDUIT : Connection.NONE;
            case SOUTH -> TYPES.indexOf(t) % 2 == 0 ? Connection.CONDUIT : Connection.NONE;
            case DOWN -> TYPES.indexOf(t) == 1 ? Connection.CONDUIT : Connection.NONE;
        });
        assertEquals(2, g.connectors().size());
        assertTrue(g.adapters().size() > 0);
        assertDisjoint(solids(g));
        for (var adapter : g.adapters()) {
            var a = adapter.inner().getCenter(); var b = adapter.outer().getCenter();
            // Every swept box is also reachable by the selection logic.
            for (var box : adapter.hitboxes()) assertEquals(new Selection(adapter.type(), null), select(g, box.getCenter()));
            assertTrue(Math.abs(a.x-b.x) + Math.abs(a.y-b.y) + Math.abs(a.z-b.z) > 0);
        }
    }

    @Test void sweptCollisionCoversContinuousRenderedCrossSectionAtManySamples() {
        var local = TYPES;
        var common = List.of(TYPES.get(0), TYPES.get(4), TYPES.get(7));
        for (var side : Direction.values()) {
            var g = face(local, common, side);
            var shape = shape(g);
            for (var adapter : g.adapters()) {
                assertTrue(adapter.hitboxes().size() >= 6);
                for (int i = 0; i <= 24; i++) {
                    double t = i/24.0;
                    Vec3 center = interpolate(adapter, t, .5, .5);
                    assertTrue(adapter.hitboxes().stream().anyMatch(b -> b.inflate(1e-8).contains(center)));
                    assertTrue(shape.toAabbs().stream().anyMatch(b -> b.inflate(1e-8).contains(center)));
                    assertEquals(new Selection(adapter.type(), null), select(g, center));
                    for (double u : List.of(.05,.95)) for (double v : List.of(.05,.95)) {
                        Vec3 sample = interpolate(adapter,t,u,v);
                        assertTrue(adapter.hitboxes().stream().anyMatch(b -> b.inflate(1e-8).contains(sample)));
                    }
                }
            }
        }
    }

    @Test void changingSharedSubsetInvalidatesCachedShapeButIdenticalQueryReusesIt() {
        var cache = new LayoutCache();
        var a = snapshot(TYPES,TYPES,(t,d)->d==Direction.EAST && t.equals(TYPES.getFirst())
                ? Connection.CONDUIT : Connection.NONE);
        var b = snapshot(TYPES,TYPES,(t,d)->d==Direction.EAST && TYPES.indexOf(t)<3
                ? Connection.CONDUIT : Connection.NONE);
        var first = cache.shape(a);
        var original = cache.geometry(a);
        assertTrue(first == cache.shape(a));
        assertFalse(first == cache.shape(b));
        assertFalse(original == cache.geometry(b));
        assertTrue(cache.shape(b) == cache.shape(b));
        assertSameCrossSection(boundaryBox(cache.geometry(b), TYPES.getFirst(),Direction.EAST),
                boundaryBox(face(TYPES.subList(0,3),TYPES.subList(0,3),Direction.WEST),
                        TYPES.getFirst(),Direction.WEST),Direction.EAST);
    }

    @Test void changingMachineModePreservesTransitionAndCachedCollision() {
        var cache = new LayoutCache();
        var a = snapshot(TYPES,TYPES,(t,d)->d==Direction.UP ? IMPORT : d==Direction.EAST && TYPES.indexOf(t)<2
                ? Connection.CONDUIT : Connection.NONE);
        var b = snapshot(TYPES,TYPES,(t,d)->d==Direction.UP ? EXPORT : d==Direction.EAST && TYPES.indexOf(t)<2
                ? Connection.CONDUIT : Connection.NONE);
        var old = cache.geometry(a);
        var shape = cache.shape(a);
        assertTrue(shape == cache.shape(b));
        assertEquals(old.adapters(),cache.geometry(b).adapters());
        assertEquals(old.pipes(),cache.geometry(b).pipes());
    }

    @Test void largeAddonBundleShrinksSafelyAndDoesNotExceedBlockBounds() {
        var ids = new ArrayList<>(TYPES);
        for (int i = 0; i < 32; i++) ids.add(ResourceLocation.fromNamespaceAndPath("addon","pipe_"+i));
        var subset = ids.stream().filter(t -> ids.indexOf(t)%3==0).toList();
        var g = build(ids,ids,(t,d)->d==Direction.UP && subset.contains(t) ? Connection.CONDUIT : Connection.NONE);
        assertDisjoint(solids(g));
        for (var box : solids(g)) {
            for (var axis : Direction.Axis.values()) {
                assertTrue(min(box,axis)>=-EPS && max(box,axis)<=1+EPS);
                assertTrue(width(box,axis)>0);
            }
        }
        for (var type : subset) assertSameCrossSection(boundaryBox(g,type,Direction.UP),
                boundaryBox(build(ids,subset,(t,d)->d==Direction.DOWN ? Connection.CONDUIT : Connection.NONE),type,Direction.DOWN),Direction.UP);
    }

    @Test void adapterListAndCollisionBoxesAreImmutable() {
        var g=face(TYPES,List.of(TYPES.getFirst()),Direction.EAST);
        assertThrows(UnsupportedOperationException.class,()->g.adapters().clear());
        assertThrows(UnsupportedOperationException.class,()->g.adapters().getFirst().hitboxes().clear());
    }

    private static List<ResourceLocation> subset(int mask) {
        var result = new ArrayList<ResourceLocation>();
        for (int i=0;i<TYPES.size();i++) if ((mask&(1<<i))!=0) result.add(TYPES.get(i));
        return result;
    }
    private static Geometry face(Collection<ResourceLocation> installed,Collection<ResourceLocation> common,Direction side) {
        return build(TYPES,installed,(t,d)->d==side && common.contains(t) ? Connection.CONDUIT : Connection.NONE);
    }
    private static List<Direction.Axis> transverse(Direction side) {
        return Arrays.stream(Direction.Axis.values()).filter(a->a!=side.getAxis()).toList();
    }
    private static double min(AABB b,Direction.Axis a) { return switch(a){case X->b.minX;case Y->b.minY;case Z->b.minZ;}; }
    private static double max(AABB b,Direction.Axis a) { return switch(a){case X->b.maxX;case Y->b.maxY;case Z->b.maxZ;}; }
    private static double width(AABB b,Direction.Axis a) { return max(b,a)-min(b,a); }
    private static double depth(AABB b,Direction side,boolean nearFace) {
        boolean pos=side.getAxisDirection()==Direction.AxisDirection.POSITIVE;
        return pos ? 1-(nearFace?max(b,side.getAxis()):min(b,side.getAxis()))
                : nearFace?min(b,side.getAxis()):max(b,side.getAxis());
    }
    private static AABB boundaryBox(Geometry g,ResourceLocation type,Direction side) {
        for(var adapter:g.adapters()) if(adapter.type().equals(type)&&adapter.side()==side) return adapter.outer();
        return g.pipes().get(type).stream().filter(b->Math.abs(depth(b,side,true))<EPS).findFirst().orElseThrow();
    }
    private static void assertSameCrossSection(AABB a,AABB b,Direction side) {
        for(var axis:transverse(side)) {
            assertEquals(min(a,axis),min(b,axis),EPS);
            assertEquals(max(a,axis),max(b,axis),EPS);
        }
    }
    private static List<AABB> solids(Geometry g) {
        var boxes=new ArrayList<AABB>();g.pipes().values().forEach(boxes::addAll);
        for(var a:g.adapters())boxes.addAll(a.hitboxes());
        for(var c:g.connectors()) { boxes.addAll(c.housing()); for(var p:c.ports()) {
            boxes.add(p.socket());boxes.add(p.collar());boxes.addAll(p.supports());
        }}return boxes;
    }
    private static void assertDisjoint(List<AABB> boxes) {
        for(int i=0;i<boxes.size();i++)for(int j=i+1;j<boxes.size();j++) {
            var a=boxes.get(i);var b=boxes.get(j);
            if(Math.min(a.maxX,b.maxX)-Math.max(a.minX,b.minX)>EPS
                    &&Math.min(a.maxY,b.maxY)-Math.max(a.minY,b.minY)>EPS
                    &&Math.min(a.maxZ,b.maxZ)-Math.max(a.minZ,b.minZ)>EPS)
                fail("Overlapping solids: "+a+" and "+b);
        }
    }
    private static Vec3 interpolate(Adapter a,double t,double u,double v) {
        var axes=transverse(a.side());var inner=a.inner();var outer=a.outer();
        var result=new double[3];
        for(var axis:Direction.Axis.values()) {
            int i=switch(axis){case X->0;case Y->1;case Z->2;};
            if(axis==a.side().getAxis()) {
                boolean positive=a.side().getAxisDirection()==Direction.AxisDirection.POSITIVE;
                double from=positive?max(inner,axis):min(inner,axis);
                double to=positive?min(outer,axis):max(outer,axis);
                result[i]=from+(to-from)*t;
            } else {
                double q=axis==axes.getFirst()?u:v;
                double from=min(inner,axis)+q*width(inner,axis);
                double to=min(outer,axis)+q*width(outer,axis);
                result[i]=from+(to-from)*t;
            }
        }
        return new Vec3(result[0],result[1],result[2]);
    }
}
