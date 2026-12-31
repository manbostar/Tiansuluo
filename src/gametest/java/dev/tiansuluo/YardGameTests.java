package dev.tiansuluo;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import static dev.tiansuluo.BondGameTests.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class YardGameTests {
    static final BlockPos A=C.offset(-3,0,-3),B=C.offset(3,0,3),S=C.offset(2,0,2);
    static final class Pen {
        final GameTestHelper h;
        final TiansuluoEntity mob;
        final FakePlayer p;
        final BarrelBlockEntity barrel;
        Pen(GameTestHelper h,Item tool){
            this.h=h;p=human(h);mob=doll(h);mob.bond.adjust(p,30);
            for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++){
                var pos=C.offset(i,0,j);
                h.setBlock(pos.below(),Blocks.STONE);
                h.setBlock(pos,Math.abs(i)==3||Math.abs(j)==3?Blocks.OAK_FENCE:Blocks.AIR);
            }
            h.setBlock(S,Blocks.BARREL);barrel=(BarrelBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(S));
            var card=new ItemStack(BondTools.CARD.get());
            var t=card.getOrCreateTagElement("Route");t.putUUID("User",p.getUUID());t.putString("World",mob.bond.here());
            t.putLong("Corner",h.absolutePos(A).asLong());t.putLong("Far",h.absolutePos(B).asLong());t.putLong("Store",h.absolutePos(S).asLong());
            p.setItemInHand(InteractionHand.MAIN_HAND,card);
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(tool));
            p.getInventory().add(new ItemStack(Den.MASH.get(),2));
        }
        void start(){
            var msg=mob.bond.command(p,0,p.getMainHandItem());
            h.assertTrue(mob.bond.field()&&p.getOffhandItem().isEmpty()&&p.getInventory().countItem(Den.MASH.get())==1,msg.getString());
        }
        void run(int count){
            for(int i=0;i<count;i++){mob.tickCount++;mob.bond.yard.tick(p);}
        }
    }
    @GameTest(template="flock",batch="pens")
    public static void stopAndSave(GameTestHelper h){
        Pen pen=new Pen(h,Items.IRON_PICKAXE);var p=pen.p;var m=pen.mob;
        h.setBlock(A.east(),Blocks.AIR);m.bond.command(p,0,p.getMainHandItem());
        h.assertTrue(!m.bond.bound()&&p.getInventory().countItem(Den.MASH.get())==2&&!p.getOffhandItem().isEmpty(),"no pay through gap");
        h.setBlock(A.east(),Blocks.OAK_FENCE);pen.start();
        h.setBlock(C.east(),Blocks.STONE);pen.run(2);h.setBlock(A.east(),Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN,true));pen.run(20);
        h.assertTrue(h.getBlockState(C.east()).is(Blocks.STONE),"opening midway cancels hit");
        h.setBlock(A.east(),Blocks.OAK_FENCE_GATE);pen.run(100);
        h.assertTrue(pen.barrel.getItem(0).is(Items.COBBLESTONE)&&m.headTool().getDamageValue()==1,"mining deposits once "+pen.barrel.getItem(0)+" / "+m.headTool().getDamageValue()+" / "+m.bond.status);
        var t=new CompoundTag();m.addAdditionalSaveData(t);m.discard();
        var copy=doll(h);copy.readAdditionalSaveData(t);
        h.assertTrue(copy.headTool().getDamageValue()==1&&copy.bond.order==Bond.DIG,"durability saved");
        copy.bond.command(human(h),2,ItemStack.EMPTY);
        h.assertTrue(!copy.headTool().isEmpty(),"only owner can retrieve");
        copy.bond.command(p,2,ItemStack.EMPTY);copy.bond.command(p,2,ItemStack.EMPTY);
        h.assertTrue(p.getInventory().countItem(Items.IRON_PICKAXE)==1&&copy.headTool().isEmpty(),"only one tool returned");
        h.succeed();
    }
    @GameTest(template="flock",batch="pens")
    public static void cropCycle(GameTestHelper h){
        Pen pen=new Pen(h,Items.IRON_HOE);
        var site=C.east();
        h.setBlock(site.below(),Blocks.DIRT);h.setBlock(site.north(),Blocks.GLOWSTONE);pen.barrel.setItem(0,new ItemStack(Items.CARROT,3));
        pen.start();h.runAfterDelay(4,()->{pen.run(40);
        h.assertTrue(h.getBlockState(site).is(Blocks.CARROTS)&&pen.barrel.getItem(0).getCount()==2,"till and use one seed "+h.getBlockState(site.below())+" / "+h.getBlockState(site)+" / "+pen.mob.bond.status+" light "+h.getLevel().getRawBrightness(h.absolutePos(site),0));
        h.setBlock(site,((CropBlock)Blocks.CARROTS).getStateForAge(7));pen.run(70);
        h.assertTrue(h.getBlockState(site).is(Blocks.CARROTS)&&!ForageGoal.ripe(h.getBlockState(site))&&pen.barrel.getItem(0).getCount()>2,"harvest and replant");
        h.succeed();});
    }
    @GameTest(template="flock",batch="pens")
    public static void watch(GameTestHelper h){
        Pen pen=new Pen(h,Items.IRON_SWORD);pen.start();
        var ally=doll(h);var foe=h.spawn(EntityType.HUSK,C.east());foe.setNoAi(true);
        var outside=h.spawn(EntityType.HUSK,C.east(4));outside.setNoAi(true);
        pen.run(12);
        h.assertTrue(foe.getHealth()<foe.getMaxHealth()&&outside.getHealth()==outside.getMaxHealth()&&ally.getHealth()==ally.getMaxHealth(),"only hostile inside");
        h.succeed();
    }
    @GameTest(template="flock",batch="pens")
    public static void limitedDig(GameTestHelper h){
        Pen pen=new Pen(h,Items.IRON_SHOVEL);pen.start();
        h.setBlock(C.north(),Blocks.GRAVEL);h.setBlock(C.south(),Blocks.DIAMOND_ORE);h.setBlock(C.west(),Blocks.CHEST);
        h.setBlock(C.below(),Blocks.DIRT);h.setBlock(C.east(4),Blocks.GRAVEL);
        pen.run(45);
        h.assertTrue(h.getBlockState(C.north()).isAir()&&h.getBlockState(C.south()).is(Blocks.DIAMOND_ORE)
            &&h.getBlockState(C.west()).is(Blocks.CHEST)&&h.getBlockState(C.below()).is(Blocks.DIRT)&&h.getBlockState(C.east(4)).is(Blocks.GRAVEL),"shovel boundaries");
        h.succeed();
    }
}
