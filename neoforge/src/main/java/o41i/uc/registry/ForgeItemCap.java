package o41i.uc.registry;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

public final class ForgeItemCap implements IStorageCap<ItemStack> {
    private final IItemHandler storage;
    public ForgeItemCap(IItemHandler storage) { this.storage=storage; }
    private boolean valid(int slot) { return slot>=0 && slot<storage.getSlots(); }
    private static UniStack<ItemStack> wrap(ItemStack stack) {
        return stack.isEmpty()?UniStack.EMPTY():new UniStack<>(stack,item->(long)item.getCount(),ItemStack::isEmpty);
    }
    /** withAmount changes the logical quantity, not the payload ItemStack count. */
    private static ItemStack requested(UniStack<ItemStack> stack) {
        if(stack==null||stack.isEmpty())return ItemStack.EMPTY;
        int count=(int)Math.max(0,Math.min(stack.getAmount(),stack.stack.getCount()));
        return count==0?ItemStack.EMPTY:stack.stack.copyWithCount(count);
    }
    @Override public int getSlotsCount(){return storage.getSlots();}
    @Override public UniStack<ItemStack> getStack(int slot){return valid(slot)?wrap(storage.getStackInSlot(slot).copy()):UniStack.EMPTY();}
    @Override public long simulateInsert(int slot,UniStack<ItemStack> stack){
        if(!valid(slot))return 0;var request=requested(stack);
        if(request.isEmpty()||!storage.isItemValid(slot,request))return 0;
        int count=request.getCount();var remaining=storage.insertItem(slot,request,true);
        return Math.max(0,count-remaining.getCount());
    }
    @Override public long simulateExtract(int slot,UniStack<ItemStack> stack){
        if(!valid(slot))return 0;var request=requested(stack);if(request.isEmpty())return 0;
        if(!ItemStack.isSameItemSameComponents(storage.getStackInSlot(slot),request))return 0;
        var result=storage.extractItem(slot,request.getCount(),true);
        return ItemStack.isSameItemSameComponents(result,request)?Math.min(request.getCount(),result.getCount()):0;
    }
    @Override public UniStack<ItemStack> insert(int slot,UniStack<ItemStack> stack){
        if(!valid(slot))return UniStack.EMPTY();var request=requested(stack);
        if(request.isEmpty()||!storage.isItemValid(slot,request))return UniStack.EMPTY();
        var sample=request.copy();int count=request.getCount();var remainder=storage.insertItem(slot,request,false);
        return wrap(sample.copyWithCount(Math.max(0,count-remainder.getCount())));
    }
    @Override public UniStack<ItemStack> extract(int slot,UniStack<ItemStack> stack){
        if(!valid(slot))return UniStack.EMPTY();var request=requested(stack);if(request.isEmpty())return UniStack.EMPTY();
        if(!ItemStack.isSameItemSameComponents(storage.getStackInSlot(slot),request))return UniStack.EMPTY();
        return wrap(storage.extractItem(slot,request.getCount(),false));
    }
}
