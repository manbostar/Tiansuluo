package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.item.*;
import net.minecraft.world.effect.*;
import static net.minecraft.world.InteractionHand.*;

/** Dev-only reproducible fixture in a normal world. All edits after dispatch go through the actual workers. */
final class PreviewWorks {
    static final boolean FAR="distance".equals(System.getProperty("tiansuluo.preview"));
    static final BlockPos BASE=new BlockPos(-19,37,13);
    static BondTools.Panel box;
    static final TiansuluoEntity[] team=new TiansuluoEntity[16];
    static final int LIMIT=FAR?7800:3500;
    static volatile int front,finish=LIMIT;
    static void put(ServerLevel w,int x,int y,int z,Block b){
        w.setBlock(BASE.offset(x,y,z),b.defaultBlockState(),2);
    }
    static void setup(ServerLevel w,ServerPlayer p){
        p.setGameMode(GameType.CREATIVE);
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,3000,0,false,false));
        w.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(12,w.getServer());
        for(int z=-18;z<=8;z++)for(int x=-7;x<=7;x++)for(int y=-2;y<=6;y++){
            Block b=z<0?Blocks.STONE:Math.abs(x)==7||z==8||y==6?Blocks.DEEPSLATE_TILES:y<0?Blocks.POLISHED_ANDESITE:Blocks.AIR;
            if(z<0&&z>=-16&&Math.abs(x)<=2&&y>=0&&y<=4&&x==0&&y==1&&z%4==0)b=Blocks.DIRT;
            put(w,x,y,z,b);
        }
        put(w,-3,2,-2,Blocks.COAL_ORE);put(w,0,-1,-3,Blocks.IRON_ORE);
        put(w,3,0,-4,Blocks.GOLD_ORE);put(w,1,5,-5,Blocks.DIAMOND_ORE);
        if(FAR){
            // Long-distance test isolates simulation range. One rock plug per 16-row segment.
            for(int n=1;n<=256;n++)for(int x=-5;x<=5;x++){
                put(w,x,-1,-n,Blocks.STONE);
                if(n<=18)for(int y=0;y<=5;y++)put(w,x,y,-n,Blocks.AIR);
                if(n%16==0&&x==n/16%9-4)put(w,x,2,-n,Blocks.COAL_ORE);
            }
        }
        for(int x:new int[]{-1,1}){put(w,x,0,0,Blocks.BARREL);put(w,x*5,0,5,Blocks.BARREL);}
        put(w,0,0,0,BondTools.BOX.get());put(w,0,1,0,Blocks.BARREL);
        var src=(Container)w.getBlockEntity(BASE.above());
        if(FAR)src.setItem(7,new ItemStack(Items.TORCH,64));
        for(int j=0;j<7;j++)src.setItem(j,new ItemStack(j==0?Items.TORCH:j==1?Items.BLUE_ICE:Items.STONE_BRICKS,64));
        box=(BondTools.Panel)w.getBlockEntity(BASE);box.owner=p.getUUID();box.manual=true;box.stop=true;
        box.heading=Direction.NORTH;PreviewBonds.box=BASE;
        for(int i=0;i<16;i++){
            p.teleportTo(w,-18.5,37,16.5,180,10);
            var m=team[i]=PreviewBonds.make(w,BASE.offset(i%5-2,0,1+i/5));
            var frame=new ItemStack(BondTools.FRAME.get());p.setItemInHand(MAIN_HAND,frame);m.bond.command(p,4,frame);
            int side=i==14?-1:1;
            if(i>=14)p.setItemInHand(MAIN_HAND,PreviewBonds.card(p,BASE.offset(side,0,0),BASE.offset(5*side,0,5)));
            else {p.setItemInHand(MAIN_HAND,new ItemStack(BondTools.CARD.get()));PreviewYard.mark(p,BASE);}
            Item tool=i<9?Items.DIAMOND_PICKAXE:i==9?Items.DIAMOND_SHOVEL:i<13?Items.STONE_BRICKS:Items.TORCH;
            p.setItemInHand(OFF_HAND,i>=14?ItemStack.EMPTY:new ItemStack(tool));
            var result=m.bond.command(p,0,p.getMainHandItem());
            if(!m.bond.working())System.out.println("WORKS dispatch "+i+" "+result.getString());
            m.setNoAi(false);
        }
        p.setItemInHand(MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(OFF_HAND,ItemStack.EMPTY);
        p.teleportTo(w,-23.5,37,17.5,180,0);
        open(p);var ui=p.containerMenu;
        for(int key:FAR?new int[]{53,53,53,3,3,3,3,45}:new int[]{53,53,53,3,3,3,3,54,54,54,55,56,45})ui.clickMenuButton(p,key);
    }
    static void open(ServerPlayer p){
        p.openMenu(new SimpleMenuProvider((id,inv,who)->new CrewMenu(id,inv,box),Component.translatable("gui.tiansuluo.crew.title")));
    }
    // Separate elevated test lane in the same temporary world. Keep the player by the underground controller.
    static BondTools.Panel remote;
    static void distance(ServerLevel w,ServerPlayer p){
        BlockPos start=new BlockPos(-3,242,13);
        for(int n=-5;n<=256;n++){
            for(int x=-5;x<=5;x++)w.setBlock(start.offset(x,-1,-n),Blocks.STONE.defaultBlockState(),2);
            if(n>0&&n%16==0)w.setBlock(start.offset(n/16%9-4,2,-n),Blocks.COAL_ORE.defaultBlockState(),2);
        }
        w.setBlock(start,BondTools.BOX.get().defaultBlockState(),2);
        w.setBlock(start.west(),Blocks.BARREL.defaultBlockState(),2);
        remote=(BondTools.Panel)w.getBlockEntity(start);remote.owner=p.getUUID();
        remote.heading=Direction.NORTH;remote.manual=true;remote.site.section=3;remote.length=256;
        p.teleportTo(w,-2.5,242,15.5,180,0);
        for(int i=-2;i<=2;i++){
            var m=PreviewBonds.make(w,start.offset(i,0,1));
            var frame=new ItemStack(BondTools.FRAME.get());p.setItemInHand(MAIN_HAND,frame);
            m.bond.command(p,4,frame);
            p.setItemInHand(MAIN_HAND,new ItemStack(BondTools.CARD.get()));PreviewYard.mark(p,start);
            p.setItemInHand(OFF_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
            m.bond.command(p,0,p.getMainHandItem());m.setNoAi(false);
        }
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        if(t==1){
            if(!FAR)distance(w,p);
            setup(w,p);
        }
        if(!FAR&&(t%200==0||t==finish-10))
            System.out.println("RANGE rows="+remote.site.done+" ore="+remote.site.ores+" fault="+remote.site.fault+" owner="+p.blockPosition());
        if(t==86){
            for(int key:FAR?new int[]{0}:new int[]{53,53,53,3,3,0})p.containerMenu.clickMenuButton(p,key);
            p.closeContainer();
        }
        if(t==490||t==finish-90)open(p);
        if(t==550||t==finish-20)p.closeContainer();
        Tunnel s=box.site;front=s.done;
        if(front==box.length&&(FAR||remote.site.done==256)&&finish==LIMIT)finish=Math.min(finish,t+130);
        if(t%100==0||t==finish-10){
            StringBuilder status=new StringBuilder();
            for(var m:team)status.append(" ").append(m.bond.order).append("/").append(m.bond.status).append("@").append(m.getBlockZ());
            System.out.println("WORKS t="+t+" size="+s.width()+"x"+s.height()+"x"+box.length+" rows="+front+" pending="+s.pending()+" fault="+s.fault+" dug="+s.dug+" ore="+s.ores+" build="+s.placed+" lights="+s.lamps+" yield="+s.items+status);
        }
        if(t==finish-10){
            if(FAR){
                System.out.println("WORKS distance "+s.done+" mined "+s.dug+" owner Z "+p.getZ());
                w.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(3,w.getServer());return;
            }
            int incorrect=0;
            for(int n=1;n<=16;n++)for(int x=-3;x<=3;x++)for(int y=-1;y<=5;y++){
                if(Math.abs(x)==3&&(y<0||y==5))continue;
                Block expected=y<0&&Math.abs(x)<2?Blocks.BLUE_ICE:y<0||y==5||Math.abs(x)==3?Blocks.STONE_BRICKS:
                    x==-2&&y==0&&n%6==2?Blocks.TORCH:Blocks.AIR;
                if(!w.getBlockState(BASE.offset(x,y,-n)).is(expected))incorrect++;
            }
            int accounted=0;
            for(var m:team)accounted+=m.parcel().getCount();
            for(int side:new int[]{-1,1}){
                var bin=(Container)w.getBlockEntity(BASE.offset(side,0,0));
                for(int i=0;i<bin.getContainerSize();i++)accounted+=bin.getItem(i).getCount();
                var c=(Container)w.getBlockEntity(BASE.offset(5*side,0,5));int count=0;
                for(int i=0;i<c.getContainerSize();i++)count+=c.getItem(i).getCount();
                accounted+=count;
                System.out.println("WORKS depot "+side+" delivered="+count);
            }
            System.out.println("WORKS mismatch="+incorrect+" accounted="+accounted+" expected="+s.items);
            w.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(3,w.getServer());
        }
    }
    static void client(Minecraft mc,int t,int last){
        mc.options.hideGui=mc.screen==null;mc.options.fov().set(68);mc.getToasts().clear();
        PreviewBonds.cam(mc,-18.5,98.25,13.5+(FAR?6.7:Math.max(-11,4.7-front)),180,15);
        int[] shots={70,210,415,530,1550,1950,2220,2600,finish-110,finish-50};
        for(int moment:shots)if(last<moment&&t>=moment)Preview.save(mc,"site"+moment);
        if(t>=finish)mc.stop();
    }
}
