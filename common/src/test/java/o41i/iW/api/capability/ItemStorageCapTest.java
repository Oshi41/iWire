package o41i.iW.api.capability;

import net.minecraft.server.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Vanilla item storage adapter respects slots, components, and side permissions")
class ItemStorageCapTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    @DisplayName("Simulation reports insert and extract amounts without mutating a vanilla container")
    void simulationsAreNonMutating() {
        var container=new SimpleContainer(2);
        container.setItem(0,new ItemStack(Items.IRON_INGOT,60));
        var storage=new ItemStorageCap(container);
        var request=wrap(new ItemStack(Items.IRON_INGOT,10),10);

        assertEquals(4,storage.simulateInsert(0,request));
        assertEquals(10,storage.simulateExtract(0,request));
        assertEquals(60,container.getItem(0).getCount());
    }

    @Test
    @DisplayName("Insertion respects resource identity, available capacity, and requested amount")
    void insertionMergesOnlyMatchingStacksWithinCapacity() {
        var container=new SimpleContainer(2);
        container.setItem(0,new ItemStack(Items.IRON_INGOT,60));
        var storage=new ItemStorageCap(container);

        var inserted=storage.insert(0,wrap(new ItemStack(Items.IRON_INGOT,10),10));
        assertEquals(4,inserted.getAmount());
        assertEquals(64,container.getItem(0).getCount());

        assertTrue(storage.insert(0,wrap(new ItemStack(Items.GOLD_INGOT,1),1)).isEmpty());
        assertEquals(64,container.getItem(0).getCount());
        assertEquals(0,storage.simulateInsert(0,wrap(new ItemStack(Items.IRON_INGOT,1),1)));
    }

    @Test
    @DisplayName("Extraction requires the same item and removes no more than requested")
    void extractionChecksIdentityAndRequestSize() {
        var container=new SimpleContainer(1);
        container.setItem(0,new ItemStack(Items.IRON_INGOT,12));
        var storage=new ItemStorageCap(container);

        assertEquals(5,storage.simulateExtract(0,wrap(new ItemStack(Items.IRON_INGOT,5),5)));
        assertTrue(storage.extract(0,wrap(new ItemStack(Items.GOLD_INGOT,5),5)).isEmpty());
        assertEquals(5,storage.extract(0,wrap(new ItemStack(Items.IRON_INGOT,5),5)).getAmount());
        assertEquals(7,container.getItem(0).getCount());
        assertTrue(storage.extract(0,wrap(new ItemStack(Items.IRON_INGOT,20),0)).isEmpty());
    }

    @Test
    @DisplayName("Sided containers expose only face slots and honor face-specific permissions")
    void sidedAccessFiltersSlotsAndOperations() {
        var container=new RestrictedSidedContainer();
        container.setItem(0,new ItemStack(Items.IRON_INGOT,4));
        container.setItem(1,new ItemStack(Items.GOLD_INGOT,6));
        var storage=new ItemStorageCap(container,Direction.UP);

        assertEquals(1,storage.getSlotsCount());
        assertEquals(Items.GOLD_INGOT,storage.getStack(0).stack.getItem());
        assertEquals(0,storage.simulateInsert(0,wrap(new ItemStack(Items.GOLD_INGOT,1),1)));
        assertEquals(0,storage.simulateExtract(0,wrap(new ItemStack(Items.GOLD_INGOT,1),1)));

        container.allowInsert=true;
        container.allowExtract=true;
        assertEquals(1,storage.simulateInsert(0,wrap(new ItemStack(Items.GOLD_INGOT,1),1)));
        assertEquals(1,storage.simulateExtract(0,wrap(new ItemStack(Items.GOLD_INGOT,1),1)));
        assertEquals(1,storage.insert(0,wrap(new ItemStack(Items.GOLD_INGOT,1),1)).getAmount());
        assertEquals(1,storage.extract(0,wrap(new ItemStack(Items.GOLD_INGOT,1),1)).getAmount());
        assertEquals(4,container.getItem(0).getCount());
        assertEquals(6,container.getItem(1).getCount());
    }

    @Test
    @DisplayName("Empty and null simulation requests are rejected without changing storage")
    void emptyRequestsAreRejected() {
        var container=new SimpleContainer(1);
        var storage=new ItemStorageCap(container);
        assertEquals(0,storage.simulateInsert(0,null));
        assertEquals(0,storage.simulateExtract(0,null));
        assertEquals(0,storage.simulateInsert(0,UniStack.EMPTY()));
        assertEquals(0,storage.simulateExtract(0,UniStack.EMPTY()));
        assertTrue(container.isEmpty());
    }

    private static UniStack<ItemStack> wrap(ItemStack item,long amount) {
        return new UniStack<>(item,ignored->amount,ItemStack::isEmpty);
    }

    private static final class RestrictedSidedContainer extends SimpleContainer implements WorldlyContainer {
        private boolean allowInsert;
        private boolean allowExtract;

        private RestrictedSidedContainer() { super(2); }

        @Override public int[] getSlotsForFace(Direction side) { return new int[]{1}; }
        @Override public boolean canPlaceItemThroughFace(int slot,ItemStack stack,Direction side) {
            return allowInsert;
        }
        @Override public boolean canTakeItemThroughFace(int slot,ItemStack stack,Direction side) {
            return allowExtract;
        }
    }
}
