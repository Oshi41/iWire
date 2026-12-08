package o41i.uc.capability;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

/** Raw-fluid adapter: deliberately rejects variants with components. */
public class FabricFluidCap implements IStorageCap<Fluid> {
    private final Storage<FluidVariant> storage;
    public FabricFluidCap(Storage<FluidVariant> storage){this.storage=storage;}
    private StorageView<FluidVariant> view(int slot){int i=0;for(var v:storage)if(i++==slot)return v;return null;}
    private static boolean supported(StorageView<FluidVariant> v){return v!=null&&!v.isResourceBlank()&&!v.getResource().hasComponents();}
    private static UniStack<Fluid> wrap(Fluid fluid,long amount){return fluid==Fluids.EMPTY||amount<=0?UniStack.EMPTY():new UniStack<>(fluid,f->amount,f->f==Fluids.EMPTY);}
    @Override public int getSlotsCount(){int i=0;for(var ignored:storage)i++;return i;}
    @Override public UniStack<Fluid> getStack(int slot){var v=view(slot);return supported(v)?wrap(v.getResource().getFluid(),v.getAmount()):UniStack.EMPTY();}
    private long insertAmount(int slot,UniStack<Fluid> stack,boolean commit){
        if(!storage.supportsInsertion()||stack==null||stack.isEmpty())return 0;var v=view(slot);if(v==null)return 0;
        if(!v.isResourceBlank()&&(!supported(v)||v.getResource().getFluid()!=stack.stack))return 0;
        var variant=FluidVariant.of(stack.stack);
        try(var tx=Transaction.openOuter()){
            long n=v instanceof SingleSlotStorage<FluidVariant> tank?tank.insert(variant,stack.getAmount(),tx):storage.insert(variant,stack.getAmount(),tx);
            if(commit&&n>0)tx.commit();return n;
        }
    }
    private long extractAmount(int slot,UniStack<Fluid> stack,boolean commit){
        if(!storage.supportsExtraction()||stack==null||stack.isEmpty())return 0;var v=view(slot);
        if(!supported(v)||v.getResource().getFluid()!=stack.stack)return 0;
        try(var tx=Transaction.openOuter()){
            long n=v.extract(v.getResource(),Math.min(stack.getAmount(),v.getAmount()),tx);if(commit&&n>0)tx.commit();return n;
        }
    }
    @Override public long simulateInsert(int slot,UniStack<Fluid> stack){return insertAmount(slot,stack,false);}
    @Override public long simulateExtract(int slot,UniStack<Fluid> stack){return extractAmount(slot,stack,false);}
    @Override public UniStack<Fluid> insert(int slot,UniStack<Fluid> stack){return stack==null?UniStack.EMPTY():wrap(stack.stack,insertAmount(slot,stack,true));}
    @Override public UniStack<Fluid> extract(int slot,UniStack<Fluid> stack){return stack==null?UniStack.EMPTY():wrap(stack.stack,extractAmount(slot,stack,true));}
}
