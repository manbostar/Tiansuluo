package dev.tiansuluo;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

public final class BondMenu extends AbstractContainerMenu {
    private final Inventory inv;
    private final Bond bond;
    private final InteractionHand hand;
    private final ContainerData state=new SimpleContainerData(22);
    private int arm=-1;
    public BondMenu(int id,Inventory inv){this(id,inv,null,InteractionHand.MAIN_HAND);}
    BondMenu(int id,Inventory inv,Bond bond,InteractionHand hand){
        super(BondTools.MENU.get(),id);this.inv=inv;this.bond=bond;this.hand=hand;
        addDataSlots(state);refresh();
    }
    public int value(int i){return state.get(i);}
    public int score(){return (value(0)&65535)|(value(1)<<16);}
    public Component address(){return Bond.address(score());}
    private void refresh(){
        if(bond==null)return;
        Player p=inv.player;int n=Bond.score(p);
        state.set(0,(short)n);state.set(1,n>>16);state.set(2,bond.trust(p));
        state.set(3,bond.kind);state.set(4,bond.order);state.set(5,bond.shift);
        state.set(6,bond.wear);state.set(7,bond.heat);state.set(8,bond.resist);
        state.set(9,bond.braced()?bond.power():0);state.set(10,bond.status);
        state.set(11,bond.mob.errand.resident()?2:bond.bound()&&!bond.mine(p)?1:0);
        state.set(12,bond.mob.parcel().getCount());
        var item=p.getItemInHand(hand);
        state.set(13,item.is(BondTools.FRAME.get())?1:item.is(BondTools.CARD.get())?2:item.is(Items.NAME_TAG)?3:0);
        state.set(14,bond.signal());state.set(15,bond.mine(p)?1:0);
        state.set(16,bond.peopleWorked(p)?1:0);state.set(17,bond.cooling?1:0);state.set(18,bond.mob.implantLeft());
        var route=item.getTagElement("Route");
        boolean pen=route!=null&&route.contains("Corner");
        boolean crew=item.is(BondTools.CARD.get())&&!pen&&(route==null||!route.contains("A"))
            &&(route!=null&&route.contains("Box")||p.getOffhandItem().getItem() instanceof SwordItem);
        state.set(19,crew?2:pen?1:0);
        state.set(20,crew?p.getOffhandItem().getItem() instanceof ShovelItem?11:Crew.job(p.getOffhandItem()):Yard.job(p.getOffhandItem()));
        var tool=bond.mob.headTool();state.set(21,tool.isEmpty()?0:Math.min(32767,tool.getMaxDamage()-tool.getDamageValue()));
    }
    @Override public void broadcastChanges(){refresh();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return p==inv.player&&(bond==null||bond.mob.isAlive()&&bond.mob.level()==p.level()&&bond.mob.distanceToSqr(p)<=36&&p.hasLineOfSight(bond.mob));
    }
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public boolean clickMenuButton(Player p,int code){
        if(bond==null||code<0||code>7||!stillValid(p))return false;
        if(code==7){arm=p.tickCount;return true;}
        if(code==4&&(arm<0||p.tickCount-arm<40||p.tickCount-arm>120))return false;
        arm=-1;Component message=bond.command(p,code,p.getItemInHand(hand));
        p.closeContainer();BondTools.tell(p,message);
        return true;
    }
}
