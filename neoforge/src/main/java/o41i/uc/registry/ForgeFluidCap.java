package o41i.uc.registry;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

/** Common fluid transport currently carries a raw Fluid, not a full variant.
 * Refuse metadata-bearing fluids rather than silently stripping their identity. */
public class ForgeFluidCap implements IStorageCap<Fluid> {
    private final IFluidHandler storage;
    public ForgeFluidCap(IFluidHandler storage){this.storage=storage;}
    private boolean valid(int slot){return slot>=0&&slot<storage.getTanks();}
    private static boolean supported(FluidStack stack){return !stack.isEmpty()&&stack.isComponentsPatchEmpty();}
    private static UniStack<Fluid> wrap(FluidStack stack){return supported(stack)?wrap(stack.getFluid(),stack.getAmount()):UniStack.EMPTY();}
    private static UniStack<Fluid> wrap(Fluid fluid,long amount){return fluid==Fluids.EMPTY||amount<=0?UniStack.EMPTY():new UniStack<>(fluid,f->amount,f->f==Fluids.EMPTY);}
    @Override public int getSlotsCount(){return storage.getTanks();}
    @Override public UniStack<Fluid> getStack(int slot){return valid(slot)?wrap(storage.getFluidInTank(slot)):UniStack.EMPTY();}
    private FluidStack insertion(int slot,UniStack<Fluid> stack){
        if(!valid(slot)||stack==null||stack.isEmpty())return null;
        var current=storage.getFluidInTank(slot);
        if(!current.isEmpty()&&(!supported(current)||current.getFluid()!=stack.stack))return null;
        int count=(int)Math.min(stack.getAmount(),Math.max(0,storage.getTankCapacity(slot)-current.getAmount()));
        if(count<=0)return null;var request=new FluidStack(stack.stack,count);
        return storage.isFluidValid(slot,request)?request:null;
    }
    private FluidStack extraction(int slot,UniStack<Fluid> stack){
        if(!valid(slot)||stack==null||stack.isEmpty())return null;var current=storage.getFluidInTank(slot);
        if(!supported(current)||current.getFluid()!=stack.stack)return null;
        int count=(int)Math.min(stack.getAmount(),current.getAmount());return count<=0?null:new FluidStack(current.getFluid(),count);
    }
    @Override public long simulateInsert(int slot,UniStack<Fluid> stack){var request=insertion(slot,stack);return request==null?0:Math.min(request.getAmount(),storage.fill(request,IFluidHandler.FluidAction.SIMULATE));}
    @Override public long simulateExtract(int slot,UniStack<Fluid> stack){var request=extraction(slot,stack);if(request==null)return 0;var result=storage.drain(request,IFluidHandler.FluidAction.SIMULATE);return supported(result)&&result.getFluid()==request.getFluid()?Math.min(request.getAmount(),result.getAmount()):0;}
    @Override public UniStack<Fluid> insert(int slot,UniStack<Fluid> stack){var request=insertion(slot,stack);return request==null?UniStack.EMPTY():wrap(stack.stack,storage.fill(request,IFluidHandler.FluidAction.EXECUTE));}
    @Override public UniStack<Fluid> extract(int slot,UniStack<Fluid> stack){var request=extraction(slot,stack);return request==null?UniStack.EMPTY():wrap(storage.drain(request,IFluidHandler.FluidAction.EXECUTE));}
}
