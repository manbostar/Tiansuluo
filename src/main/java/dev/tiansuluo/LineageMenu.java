package dev.tiansuluo;

import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Read-only, server-supplied snapshot. No container slots or inventory transfers. */
public final class LineageMenu extends AbstractContainerMenu {
    private final SimpleContainerData data=new SimpleContainerData(11);
    public LineageMenu(int id,Inventory inv){
        super(Tiansuluo.LINEAGE.get(),id);
        addDataSlots(data);
    }
    private LineageMenu(int id,Inventory inv,Lineage l) {
        this(id,inv);
        var odds=l.odds();
        int[] values={l.traits(),l.generation(),l.streak(),l.stability(),l.parent(),l.grand(),
            l.yieldLevel(),odds.keep(),odds.add(),odds.lose(),odds.swap()};
        for(int i=0;i<values.length;i++)data.set(i,values[i]);
    }
    static void inspect(Player p,Lineage l,boolean egg){
        if(p.isShiftKeyDown()){p.displayClientMessage(l.report(),true);return;}
        var title=Component.translatable(egg?"gui.tiansuluo.line.egg":"gui.tiansuluo.line.title");
        p.openMenu(new SimpleMenuProvider((id,inv,who)->new LineageMenu(id,inv,l),title));
    }
    public int mask(){return data.get(0);}
    public int generation(){return data.get(1);}
    public int streak(){return data.get(2);}
    public int stability(){return data.get(3);}
    public int grade(){return Integer.bitCount(mask());}
    public String tier(){return Lineage.tier(grade());}
    public int yieldLevel(){return data.get(6);}
    public int ancestor(int distance){return distance==0?mask():data.get(distance+3);}
    public static Component form(int bits){
        return bits<0?Component.translatable("gui.tiansuluo.line.unknown"):Lineage.summary(bits);
    }
    public Component odds(){
        return Component.translatable("gui.tiansuluo.line.odds",data.get(7),data.get(8),data.get(9),data.get(10));
    }
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public boolean stillValid(Player p){return true;}
}
