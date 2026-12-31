package dev.tiansuluo;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

/** No phantom slots. Each button requests one atomic swap in the server inventory. */
public final class TopMenu extends AbstractContainerMenu {
    private final SpinningTop top;
    private final Inventory inventory;
    private final ContainerData state=new SimpleContainerData(8);
    public TopMenu(int id,Inventory inventory) { this(id,inventory,null); }
    TopMenu(int id,Inventory inventory,SpinningTop top) {
        super(Tiansuluo.FITTING.get(),id);
        this.top=top;
        this.inventory=inventory;
        addDataSlots(state);
        refresh();
    }
    public static int kind(ItemStack stack) {
        if(stack.isEmpty()) return 0;
        for(int i=1;i<=5;i++) if(stack.is(part(i))) return i;
        return 0;
    }
    public static Item part(int kind) {
        return switch(kind) {
            case 1->Tiansuluo.IRON_RING.get();
            case 2->Tiansuluo.DIAMOND_RING.get();
            case 3->Tiansuluo.FIRE_RING.get();
            case 4->Tiansuluo.BALLAST_RING.get();
            case 5->Tiansuluo.SPRING.get();
            default->Items.AIR;
        };
    }
    static int slotFor(int kind) { return Math.max(0,kind-3); }
    public int fitted(int i) { return state.get(slotFor(i)); }
    public int count(int i) { return state.get(i+2); }
    public int action(int i) { return fitted(i)*6+(fitted(i)==i?0:i); }
    private void refresh() {
        if (top==null) return;
        for(int i=0;i<3;i++) state.set(i,kind(top.gear(i)));
        for(int i=1;i<=5;i++) state.set(i+2,inventory.countItem(part(i)));
    }
    @Override public void broadcastChanges() { refresh(); super.broadcastChanges(); }
    @Override public boolean stillValid(Player p) {
        return p==inventory.player && (top==null || (top.resting() && p.getMainHandItem().isEmpty() && TopTools.within(p,top)));
    }
    @Override public ItemStack quickMoveStack(Player p,int slot) { return ItemStack.EMPTY; }
    @Override public boolean clickMenuButton(Player p,int code) {
        if (top==null || !stillValid(p) || code<0 || code>35) return false;
        int choice=code%6, old=code/6;
        int socket=slotFor(choice==0?old:choice);
        if (choice==old || kind(top.gear(socket))!=old) return false;
        ItemStack next=ItemStack.EMPTY;
        if (choice!=0) {
            int slot=0;
            while (slot<inventory.getContainerSize() && !inventory.getItem(slot).is(part(choice))) slot++;
            if (slot==inventory.getContainerSize()) return false;
            next=inventory.removeItem(slot,1);
            if (next.isEmpty()) return false;
        }
        var previous=top.gear(socket).copy();
        top.fit(socket,next);
        // Keep the main hand empty if possible, and never discard a part on a full inventory.
        if (!previous.isEmpty()) {
            for (int i=0;i<inventory.items.size() && !previous.isEmpty();i++) {
                if (i==inventory.selected) continue;
                var stack=inventory.getItem(i);
                if (ItemStack.isSameItemSameTags(stack,previous) && stack.getCount()<stack.getMaxStackSize()) {
                    stack.grow(1);
                    previous.shrink(1);
                }
            }
            for (int i=0;i<inventory.items.size() && !previous.isEmpty();i++)
                if (i!=inventory.selected && inventory.getItem(i).isEmpty()) inventory.setItem(i,previous.split(1));
            if (!previous.isEmpty()) inventory.placeItemBackInInventory(previous);
        }
        inventory.setChanged();
        top.playSound(choice==0?SoundEvents.CHAIN_BREAK:SoundEvents.ANVIL_USE,.36f,1.65f);
        broadcastChanges();
        return true;
    }
}
