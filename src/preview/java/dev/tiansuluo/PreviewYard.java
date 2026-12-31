package dev.tiansuluo;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import static net.minecraft.world.InteractionHand.*;
final class PreviewYard {
    static final int END=610;
    static SpinningTop spinner;
    static TiansuluoEntity tiny,big;
    static TiansuluoEntity[] crew=new TiansuluoEntity[3];
    static LivingEntity threat;
    static void mark(ServerPlayer p,BlockPos at){
        p.setShiftKeyDown(true);
        BondTools.CARD.get().useOn(new UseOnContext(p,MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false)));
        p.setShiftKeyDown(false);
    }
    static void pen(ServerLevel w,ServerPlayer p,int y,int i){
        int x=i*6-6;
        BlockPos c=new BlockPos(x,y,2);
        for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
            BlockPos tile=c.offset(u,0,v);
            if(Math.abs(u)==3||Math.abs(v)==3)w.setBlockAndUpdate(tile,Blocks.OAK_FENCE.defaultBlockState());
            else if(i==0)w.setBlockAndUpdate(tile.below(),Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7));
            else w.setBlockAndUpdate(tile.below(),Blocks.SMOOTH_STONE.defaultBlockState());
        }
        var store=c.offset(2,0,2);
        w.setBlockAndUpdate(store,Blocks.BARREL.defaultBlockState());
        if(i==0){
            ((BarrelBlockEntity)w.getBlockEntity(store)).setItem(0,new ItemStack(Items.WHEAT_SEEDS,32));
            w.setBlockAndUpdate(c.offset(-2,0,-2),Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE,7));
            w.setBlockAndUpdate(c.offset(-2,-1,2),Blocks.WATER.defaultBlockState());
        }else if(i==1){
            for(int u=-2;u<=2;u++)w.setBlockAndUpdate(c.offset(u,0,-2),(u%2==0?Blocks.STONE:Blocks.IRON_ORE).defaultBlockState());
        }
        p.teleportTo(w,x+2,y,2,0,0);
        var m=crew[i]=PreviewBonds.make(w,c);m.setOnGround(true);
        m.bond.adjust(p,85);
        if(i==1){
            m.bond.command(p,4,new ItemStack(BondTools.FRAME.get()));
            var box=c.offset(-2,0,2);
            w.setBlockAndUpdate(box,BondTools.BOX.get().defaultBlockState());
            ((BondTools.Panel)w.getBlockEntity(box)).owner=p.getUUID();
            w.setBlockAndUpdate(box.below(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        }else if(i==2){
            m.bond.set(p,Bond.HIRED,Bond.WAIT);m.bond.completed(p);
            m.bond.command(p,3,new ItemStack(Items.NAME_TAG));
        }
        p.setItemInHand(MAIN_HAND,new ItemStack(BondTools.CARD.get()));
        p.setItemInHand(OFF_HAND,new ItemStack(new Item[]{Items.IRON_HOE,Items.DIAMOND_PICKAXE,Items.DIAMOND_SWORD}[i]));
        mark(p,c.offset(-3,0,-3));mark(p,c.offset(3,0,3));mark(p,store);
        if(i==1)mark(p,c.offset(-2,0,2));
        var msg=m.bond.command(p,0,p.getMainHandItem());
        System.out.println("TSL yard "+i+" "+msg+" "+m.headTool());
    }
    static void server(ServerLevel w,ServerPlayer p,int t){
        int y=w.getMinBuildHeight()+5;
        if(t==1){
            w.setDayTime(2500);p.teleportTo(w,3,y,1,0,0);
            for(int x=-12;x<=12;x++)for(int z=-6;z<=9;z++){
                w.setBlockAndUpdate(new BlockPos(x,y-1,z),Blocks.GRASS_BLOCK.defaultBlockState());
                if(z==6)w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.SPRUCE_FENCE.defaultBlockState());
            }
            big=PreviewBonds.make(w,new BlockPos(0,y,2));
            tiny=PreviewBonds.make(w,new BlockPos(-1,y,2));
            tiny.setAge(-24000);tiny.setPos(-.28,y,2.45);
        }
        if(t==24){
            p.setItemInHand(MAIN_HAND,new ItemStack(Items.SHEARS));
            for(var m:new TiansuluoEntity[]{big,tiny})m.mobInteract(p,MAIN_HAND);
            for(var e:w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,big.getBoundingBox().inflate(3)))e.discard();
        }
        if(t==92){
            big.discard();tiny.discard();
            for(int i=0;i<3;i++)pen(w,p,y,i);
            p.teleportTo(w,2,y,8,0,0);
        }
        if(t==472){
            p.teleportTo(w,-31.5,y,13.5,0,0);
            for(int x=-34;x<=34;x++)for(int z=12;z<=14;z++)w.setBlockAndUpdate(new BlockPos(x,y-1,z),Blocks.STONE.defaultBlockState());
            spinner=Tiansuluo.TOP.get().create(w);
            spinner.moveTo(32.5,y,13.5,0,0);spinner.prepare(0,net.minecraft.network.chat.Component.literal("64"),false);
            spinner.claim(p);w.addFreshEntity(spinner);
            p.setItemInHand(MAIN_HAND,new ItemStack(Tiansuluo.WHIP.get()));
        }
        if(t==478){
            System.out.println("TSL whip start "+spinner.distanceTo(p));
            p.getMainHandItem().finishUsingItem(w,p);
        }
        if(t>=480&&t%20==0)System.out.println("TSL whip "+spinner.distanceTo(p)+" spin "+spinner.spin());
        if(t==242)for(var m:crew){m.setYRot(180);m.setYHeadRot(180);m.setYBodyRot(180);}
        if(t==289){
            var zombie=EntityType.HUSK.create(w);zombie.setNoAi(true);zombie.moveTo(6.5,y,.6,0,0);
            w.addFreshEntity(zombie);threat=zombie;
        }
        if(t==290)for(var m:crew)m.setNoAi(false);
        if(t>=300&&t%20==0&&t<=460){
            System.out.println("TSL work "+t+" enemy "+threat.getHealth());
            for(int i=0;i<3;i++){
                var m=crew[i];var b=(BarrelBlockEntity)w.getBlockEntity(new BlockPos(i*6-4,y,4));
                System.out.println("TSL job "+i+" order "+m.bond.order+" status "+m.bond.status+" at "+m.blockPosition()+" output "+b.getItem(0)+" "+b.getItem(1)+" "+m.face());
            }
        }
    }
    static String client(Minecraft mc,int t,int last){
        if(t>465)return null;
        if(t<46)PreviewBonds.cam(mc,.1,.52,1.05,0,8);
        else if(t<70)PreviewBonds.cam(mc,-.28,.287,1.76,0,8);
        else if(t<95)PreviewBonds.cam(mc,.5,.54,1.24,0,8);
        else if(t<244)PreviewBonds.cam(mc,.5,3,-3,0,25);
        else if(t<290){
            int i=Math.min(2,(t-244)/15);
            PreviewBonds.cam(mc,i*6-5.17,.87,.16,8,6);
        }else if(t<337)PreviewBonds.cam(mc,8.7,1.62,1.15,85,23);
        else if(t<397)PreviewBonds.cam(mc,.4,2.4,4.8,180,29);
        else PreviewBonds.cam(mc,-5.5,3,-2.55,0,31);
        if(last<20&&t>=20)return "before";
        if(last<45&&t>=45)return "both";
        if(last<58&&t>=58)return "tiny";
        if(last<85&&t>=85)return "adult";
        if(last<253&&t>=253)return "hoe";
        if(last<267&&t>=267)return "pick";
        if(last<282&&t>=282)return "sword";
        return t>=290&&t<460&&t/2>last/2?"frame"+t:null;
    }
}
