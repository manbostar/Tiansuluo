package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.network.chat.Component;
import static net.minecraft.world.InteractionHand.*;
final class PreviewCrew {
    static final int END=720;
    static BondTools.Panel box;
    static LivingEntity foe;
    static TiansuluoEntity[] team=new TiansuluoEntity[4];
    static void server(ServerLevel w,ServerPlayer p,int t){
        int y=w.getMinBuildHeight()+5;var c=new BlockPos(0,y,0);
        if(t==1){
            w.setDayTime(1800);
            p.teleportTo(w,2.5,y,2,0,0);
            for(int x=-6;x<=7;x++)for(int z=-15;z<=7;z++){
                w.setBlockAndUpdate(new BlockPos(x,y-1,z),Blocks.STONE.defaultBlockState());
                if(x==-1&&z<0)for(int i=0;i<3;i++)w.setBlockAndUpdate(new BlockPos(x,y+i,z),
                    (z==-4&&i==0?Blocks.IRON_ORE:Blocks.DEEPSLATE).defaultBlockState());
                if(x==0&&z<=-3&&z>=-11)for(int i=0;i<2;i++)
                    w.setBlockAndUpdate(new BlockPos(x,y+i,z),(z==-6?Blocks.DIRT:z==-5?Blocks.IRON_ORE:Blocks.STONE).defaultBlockState());
            }
            w.setBlockAndUpdate(c,BondTools.BOX.get().defaultBlockState());
            box=(BondTools.Panel)w.getBlockEntity(c);box.manual=true;box.owner=p.getUUID();
            for(int i=0;i<5;i++)w.setBlockAndUpdate(c.relative(Station.face(box,i)),(i<3?Blocks.CHEST:Blocks.BARREL).defaultBlockState());
            ((BarrelBlockEntity)w.getBlockEntity(c.above())).setItem(0,new ItemStack(Items.TORCH,32));
            p.setItemInHand(MAIN_HAND,new ItemStack(BondTools.CARD.get()));PreviewYard.mark(p,c);
            for(int i=0;i<4;i++){
                var m=team[i]=PreviewBonds.make(w,c.offset(i==0?0:i,0,i==0?-2:-1));m.bond.adjust(p,70);
                p.setItemInHand(OFF_HAND,new ItemStack(new Item[]{Items.DIAMOND_PICKAXE,Items.IRON_SHOVEL,Items.TORCH,Items.DIAMOND_SWORD}[i]));
                System.out.println("TSL crew "+i+" "+m.bond.command(p,0,p.getMainHandItem()));
            }
            box.length=8;box.stairs=true;
            for(int z=1;z<=10;z++){
                for(int j=2;j<=5;j++)w.setBlockAndUpdate(c.north(z).below(j),Blocks.STONE.defaultBlockState());
                for(int x:new int[]{-1,1}){
                    for(int j=1;j<=4;j++)w.setBlockAndUpdate(c.north(z).offset(x,-j,0),Blocks.DEEPSLATE.defaultBlockState());
                }
            }
        }
        if(t==12){p.setItemInHand(MAIN_HAND,ItemStack.EMPTY);p.openMenu(new SimpleMenuProvider((id,inv,who)->new CrewMenu(id,inv,box),Component.translatable("gui.tiansuluo.crew.title")));}
        if(t==42||t==690)p.closeContainer();
        if(t==640){
            p.teleportTo(w,2.5,y,2,0,0);
            p.openMenu(new SimpleMenuProvider((id,inv,who)->new CrewMenu(id,inv,box),Component.translatable("gui.tiansuluo.crew.title")));
        }
        if(t==49)for(var m:team)m.setNoAi(false);
        if(t==250){
            p.teleportTo(w,3,y,5,0,0);
            var target=EntityType.HUSK.create(w);target.setNoAi(true);target.moveTo(5,y,4,90,0);w.addFreshEntity(target);foe=target;
        }
        if(t%30==0){
            String report="";
            for(var m:team)report+=m.bond.order+"/"+m.bond.status+"@"+m.getBlockX()+","+m.getBlockZ()+" ";
            System.out.println("TSL shift "+t+" "+report+" enemy="+(foe==null?-1:foe.getHealth())+
                " stone="+Station.port(p,box,1).getStackInSlot(0)+" ore="+Station.port(p,box,0).getStackInSlot(0)+
                " torch="+Station.port(p,box,4).getStackInSlot(0));
        }
    }
    static String client(Minecraft mc,int t,int last){
        mc.options.hideGui=mc.screen==null;
        if(t<47)PreviewBonds.cam(mc,5,2.3,-3,65,19);
        else if(t<135)PreviewBonds.cam(mc,3.5,1.72,-2.6,90,21);
        else if(t<242)PreviewBonds.cam(mc,4.4,3.4,-4.6,92,37);
        else if(t<345)PreviewBonds.cam(mc,7.6,1.7,1.75,55,14);
        else PreviewBonds.cam(mc,5,4,-3,100,34);
        if(last<34&&t>=34)return "monitor";
        if(last<400&&t>=400)return "site";
        if(last<666&&t>=666)return "done";
        return t>=48&&t<344&&t/2>last/2?"step"+(1000+t):null;
    }
}
