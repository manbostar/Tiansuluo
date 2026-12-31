package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.InteractionHand;
import static dev.tiansuluo.BondTools.*;

final class PreviewBonds {
    static TiansuluoEntity a,b,c;
    static BlockPos start,end,box;
    static ItemStack card(ServerPlayer p,BlockPos a,BlockPos b){
        var card=new ItemStack(CARD.get());var r=card.getOrCreateTagElement("Route");
        r.putUUID("User",p.getUUID());r.putString("World","minecraft:overworld");
        r.putLong("A",a.asLong());r.putLong("B",b.asLong());
        r.putLong("Box",box.asLong());r.putUUID("Key",((Panel)p.level().getBlockEntity(box)).key);
        return card;
    }
    static TiansuluoEntity make(ServerLevel w,BlockPos pos){
        var m=Tiansuluo.MOB.get().create(w);
        m.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,180,0);
        m.setYHeadRot(180);m.setYBodyRot(180);m.setNoAi(true);
        w.addFreshEntity(m);m.setOnGround(true);return m;
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        int y=w.getMinBuildHeight()+5;
        if(t==1){
            w.setDayTime(2000);p.teleportTo(w,3.5,y,6,0,22);
            for(int x=-5;x<12;x++)for(int z=-3;z<=12;z++){
                w.setBlockAndUpdate(new BlockPos(x,y-1,z),((x==-3||x==10)?Den.WEAVE:Den.BRICKS).get().defaultBlockState());
                if(x==-4||x==11||z==12)for(int h=0;h<5;h++)
                    w.setBlockAndUpdate(new BlockPos(x,y+h,z),(x%4==0?Den.POST:h==2&&x%2==0?Den.LAMP:h==0?Den.BRICKS:Den.DAUB).get().defaultBlockState());
            }
            start=new BlockPos(1,y,10);end=new BlockPos(1,y,2);box=new BlockPos(7,y,8);
            for(var pos:new BlockPos[]{start,end,start.east(4),end.east(4)})w.setBlockAndUpdate(pos,Blocks.BARREL.defaultBlockState());
            ((BarrelBlockEntity)w.getBlockEntity(start)).setItem(0,new ItemStack(Items.CARROT,16));
            ((BarrelBlockEntity)w.getBlockEntity(start.east(4))).setItem(0,new ItemStack(Items.WHEAT,32));
            w.setBlockAndUpdate(box,BOX.get().defaultBlockState());
            ((Panel)w.getBlockEntity(box)).owner=p.getUUID();
            w.setBlockAndUpdate(box.east(),Blocks.REDSTONE_BLOCK.defaultBlockState());
            a=make(w,start.north());b=make(w,start.east(4).north());c=make(w,new BlockPos(3,y,9));
            a.bond.adjust(p,30);c.bond.adjust(p,85);
            c.bond.set(p,Bond.HIRED,Bond.WAIT);c.bond.completed();
            System.out.println("TSL pair "+c.bond.command(p,3,new ItemStack(Items.NAME_TAG)));
            c.bond.command(p,2,ItemStack.EMPTY);
            System.out.println("TSL brace "+b.bond.command(p,4,new ItemStack(FRAME.get())));
        }
        if(t==12||t==52){
            var actor=t==12?a:b;
            p.setItemInHand(InteractionHand.MAIN_HAND,t==12?card(p,start,end):card(p,start.east(4),end.east(4)));
            actor.mobInteract(p,InteractionHand.MAIN_HAND);
        }
        if(t==40||t==82){
            var actor=t==40?a:b;
            actor.setOnGround(true);
            if(p.containerMenu instanceof BondMenu m)System.out.println("TSL clicked "+m.clickMenuButton(p,0));
            if(actor.bond.order!=Bond.HAUL)throw new IllegalStateException("Route was not accepted");
            System.out.println("TSL menu "+a.bond.order+" "+b.bond.order+" power "+b.bond.power());
        }
        if(t==85)p.teleportTo(w,9,y,7,0,10);
        if(t==120){a.setOnGround(true);a.setNoAi(false);}
        if(t==175){b.setOnGround(true);b.setNoAi(false);}
        if(t%20==0){
            System.out.println("TSL carry t="+t+" "+a.getZ()+" "+a.parcel()+" / "+b.getZ()+" "+b.parcel()+
                " stock "+((BarrelBlockEntity)w.getBlockEntity(end)).getItem(0)+" "+((BarrelBlockEntity)w.getBlockEntity(end.east(4))).getItem(0));
        }
    }
    static void cam(Minecraft mc,double x,double h,double z,float yaw,float pitch){
        var c=new ArmorStand(mc.level,0,0,0);
        c.moveTo(x,mc.level.getMinBuildHeight()+5+h-c.getEyeHeight(),z,yaw,pitch);
        c.setOldPosAndRot(); c.yHeadRotO=c.yHeadRot=yaw;
        PreviewStudio.tripod=c;
    }
    static String client(Minecraft mc,int t,int last){
        if(last<26&&t>=26)return "menu";
        if(last<72&&t>=72)return "machine";
        if(last<87&&t>=87){mc.options.fov().set(49);cam(mc,3.5,1.4,6,0,18);}
        if(last<103&&t>=103)return "lineup";
        if(t<121)return null;
        if(a==null||b==null)return null;
        var m=mc.level.getEntity((t<192?a:b).getId());
        if(m!=null){
            if(t<192)cam(mc,m.getX()+1.1, .80,m.getZ()-1.44,37,14);
            else if(t<244)cam(mc,m.getX()+1.18,.82,m.getZ()-1.22,44,16);
            else cam(mc,3.45,1.94,-.4,0,16);
        }
        return t<362 && t/2>last/2?"frame"+t:null;
    }
}
