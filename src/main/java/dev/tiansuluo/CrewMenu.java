package dev.tiansuluo;

import static net.minecraft.network.chat.Component.translatable;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import static dev.tiansuluo.BondTools.Panel;

public final class CrewMenu extends AbstractContainerMenu {
    final Panel box;
    final Player owner;
    final ContainerData data=new SimpleContainerData(136);
    final List<UUID> ids;
    public CrewMenu(int id,Inventory inv){this(id,inv,null);}
    CrewMenu(int id,Inventory inv,Panel panel){
        super(BondTools.MONITOR.get(),id);box=panel;owner=inv.player;
        ids=panel==null?List.of():List.copyOf(panel.bound);
        addDataSlots(data);refresh();
    }
    public int val(int index){return data.get(index);}
    public int row(int i,int j){return val(8+i*6+j);}
    public int site(int i){return val(104+i);}
    public int total(int i){return (site(i)&65535)+(site(i+1)<<16);}
    private void refresh(){
        if(box==null)return;
        var w=(ServerLevel)box.getLevel();
        data.set(0,box.stop?1:0);data.set(1,box.manual?1:0);
        data.set(2,box.heading.get2DDataValue());data.set(3,box.length);
        data.set(4,box.stairs?1:0);data.set(5,box.power());data.set(6,ids.size());
        int ports=0;
        for(int n=0;n<5;n++)if(Station.port(owner,box,n)!=null)ports|=1<<n;
        data.set(7,ports);
        Tunnel t=box.site;
        int stock=0,transit=0;
        for(int n:new int[]{Station.ROCK,Station.ORE,Station.OTHER}){
            var h=Station.port(owner,box,n);
            if(h!=null)for(int j=0;j<h.getSlots();j++)stock+=h.getStackInSlot(j).getCount();
        }
        int eta=t.done==0?-1:(int)Math.min(32767,(long)t.elapsed*(box.length-t.done)/20/t.done);
        int[] stats={t.width(),t.height(),t.trim,t.ice?1:0,t.light?1:0,t.done,t.dug,t.placed,t.ores,t.items&65535,t.items>>>16,
            t.lamps,t.fault,t.missing,t.pending(),stock,eta,t.enabled()?1:0};
        for(int i=0;i<stats.length;i++)data.set(104+i,stats[i]);
        for(int i=0;i<5;i++)data.set(124+i,t.rows[i]);
        for(int i=0;i<ids.size()&&i<Tunnel.CAP;i++){
            int offset=8+i*6;UUID id=ids.get(i);
            data.set(offset,Math.floorMod(id.hashCode(),10000));
            data.set(offset+1,-1);data.set(offset+2,box.paused.contains(id)?1:0);
            if(!(w.getEntity(id) instanceof TiansuluoEntity m)||!box.key.equals(m.bond.controlKey))continue;
            Bond b=m.bond;
            if(b.order==Bond.HAUL&&b.carrying())transit+=m.parcel().getCount();
            data.set(offset+1,b.order==Bond.TUNNEL&&m.headTool().getItem() instanceof net.minecraft.world.item.ShovelItem?11:b.order);data.set(offset+3,!b.calm()?18:b.status);
            data.set(offset+4,b.braced()?-1-b.wear:(b.shift+19)/20);
            data.set(offset+5,Math.min(32767,m.headTool().getMaxDamage()-m.headTool().getDamageValue()));
        }
        data.set(129,transit);
    }
    private int next;
    @Override public void broadcastChanges(){
        if(owner.tickCount>=next){refresh();next=owner.tickCount+5;}
        super.broadcastChanges();
    }
    @Override public boolean stillValid(Player p){
        return owner==p&&(box==null||!box.isRemoved()&&box.getLevel()==p.level()&&box.mine(p.getUUID())
            &&box.getBlockPos().closerToCenterThan(p.position(),8)&&ids.equals(List.copyOf(box.bound)));
    }
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public boolean clickMenuButton(Player p,int code){
        if(box==null||!stillValid(p)||p.isSpectator())return false;
        if(code==0)box.stop=!box.stop;
        else if(code==1)box.manual=!box.manual;
        else if(code>=2&&code<=4||code>=53&&code<=57){
            if(!box.stop){BondTools.tell(p,translatable("message.tiansuluo.crew.pause_first"));return false;}
            if(code==2)box.heading=box.heading.getClockWise();
            var t=box.site;
            if(code==3)box.length=box.length==256?8:box.length*2;
            if(code==4){
                box.stairs=!box.stairs;
                if(box.stairs){t.section=t.trim=0;t.ice=t.light=false;box.length=Math.min(32,box.length);}
            }
            if(code==3&&box.length>32||code>=53&&code<=56)box.stairs=false;
            if(code==53)t.section=(t.section+1)%4;
            if(code==54)t.trim=(t.trim+1)%5;
            if(code==55)t.ice=!t.ice;
            if(code==56)t.light=!t.light;
            t.reset(code!=57);
        }else if(code>=5&&code<5+ids.size()){
            var id=ids.get(code-5);
            if(!box.paused.add(id))box.paused.remove(id);
        }else if(code>=21&&code<21+ids.size()){
            var id=ids.get(code-21);
            if(!box.stop)return false;
            var e=((ServerLevel)p.level()).getEntity(id);
            if(e instanceof TiansuluoEntity m&&box.key.equals(m.bond.controlKey)){
                if(!m.bond.mine(p)||m.bond.carrying())return false;
                m.bond.commandAtStation(p);
            }
            box.unlink(id);p.closeContainer();return true;
        }else if(code>=37&&code<37+ids.size()&&box.stop){
            var e=((ServerLevel)p.level()).getEntity(ids.get(code-37));
            if(!(e instanceof TiansuluoEntity m)||!box.key.equals(m.bond.controlKey)||!m.bond.mine(p)
                ||!(m.headTool().getItem() instanceof net.minecraft.world.item.PickaxeItem)
                ||m.bond.order!=Bond.TUNNEL&&m.bond.order!=Bond.PROBE)return false;
            m.bond.order=m.bond.order==Bond.PROBE?Bond.TUNNEL:Bond.PROBE;m.bond.crew.reset();
        }else return false;
        box.changed();refresh();return true;
    }
}
