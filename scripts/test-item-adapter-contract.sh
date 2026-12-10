#!/usr/bin/env bash
# Isolated contract check, NOT a Minecraft runtime test. Minimal API doubles deliberately.
set -euo pipefail
cd "$(dirname "$0")/.."
root=${1:-$PWD}
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/net/minecraft/world/item"
cat > "$tmp/net/minecraft/world/item/ItemStack.java" <<'JAVA'
package net.minecraft.world.item;
public class ItemStack {
    public static final ItemStack EMPTY=new ItemStack("",0);
    private final String item; private final int count;
    public ItemStack(String item,int count){this.item=item;this.count=count;}
    public int getCount(){return count;} public boolean isEmpty(){return count<=0;}
    public ItemStack copy(){return copyWithCount(count);}
    public ItemStack copyWithCount(int amount){return new ItemStack(item,amount);}
    public static boolean isSameItemSameComponents(ItemStack a,ItemStack b){return a.item.equals(b.item);}
}
JAVA
for loader in forge neoforge; do
  if [[ "$loader" == forge ]]; then ns=net.minecraftforge; else ns=net.neoforged.neoforge; fi
  path=${ns//./\/};mkdir -p "$tmp/$path/items"
  cat > "$tmp/$path/items/IItemHandler.java" <<JAVA
package $ns.items;
import net.minecraft.world.item.ItemStack;
public interface IItemHandler {
 int getSlots(); ItemStack getStackInSlot(int slot); boolean isItemValid(int slot,ItemStack stack);
 ItemStack insertItem(int slot,ItemStack stack,boolean simulate); ItemStack extractItem(int slot,int amount,boolean simulate);
}
JAVA
  cat > "$tmp/AdapterContract.java" <<JAVA
import net.minecraft.world.item.ItemStack;
import $ns.items.IItemHandler;
import o41i.iW.api.capability.UniStack;
import o41i.iW.registry.ForgeItemCap;
public class AdapterContract {
 static class Handler implements IItemHandler {
  int count,capacity=10; public int getSlots(){return 1;}
  public ItemStack getStackInSlot(int s){return new ItemStack("ore",count);}
  public boolean isItemValid(int s,ItemStack i){return true;}
  public ItemStack insertItem(int s,ItemStack i,boolean sim){int n=Math.min(i.getCount(),capacity-count);if(!sim)count+=n;return i.copyWithCount(i.getCount()-n);}
  public ItemStack extractItem(int s,int n,boolean sim){int a=Math.min(n,count);if(!sim)count-=a;return new ItemStack("ore",a);}
 }
 static void eq(long a,long b){if(a!=b)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  var h=new Handler();var cap=new ForgeItemCap(h);var payload=new ItemStack("ore",64);var stack=new UniStack<>(payload,i->(long)i.getCount(),ItemStack::isEmpty);
  eq(cap.simulateInsert(0,stack.withAmount(7)),7);eq(h.count,0);
  eq(cap.insert(0,stack.withAmount(7)).getAmount(),7);eq(h.count,7);
  eq(cap.simulateInsert(0,stack.withAmount(2)),2);eq(h.count,7);
  eq(cap.insert(0,stack.withAmount(2)).getAmount(),2);eq(h.count,9);
  eq(cap.simulateExtract(0,stack.withAmount(4)),4);eq(h.count,9);
  eq(cap.extract(0,stack.withAmount(4)).getAmount(),4);eq(h.count,5);
  eq(cap.insert(0,stack.withAmount(64)).getAmount(),5);eq(h.count,10);eq(payload.getCount(),64);
  eq(cap.simulateInsert(-1,stack),0);eq(cap.insert(0,stack.withAmount(0)).getAmount(),0);
  System.out.println("PASS: $loader amount/rollback contract (15 assertions; API doubles)");
 }
}
JAVA
  mkdir -p "$tmp/classes-$loader"
  javac --release 21 -d "$tmp/classes-$loader" "$tmp/net/minecraft/world/item/ItemStack.java" "$tmp/$path/items/IItemHandler.java" "$root/common/src/main/java/o41i/iW/api/capability/UniStack.java" "$root/common/src/main/java/o41i/iW/api/capability/IStorageCap.java" "$root/$loader/src/main/java/o41i/iW/registry/ForgeItemCap.java" "$tmp/AdapterContract.java"
  java -cp "$tmp/classes-$loader" AdapterContract
done
