package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class BurrowGameTests {
    static final BlockPos STORE=new BlockPos(16,2,16);
    private static TiansuluoEntity resident(GameTestHelper h,Rotation turn) {
        var m=h.spawn(Tiansuluo.MOB.get(),STORE.offset(new BlockPos(-1,0,0).rotate(turn)));
        m.setNoAi(true);
        m.errand.bind(h.absolutePos(STORE),turn);
        return m;
    }
    private static BarrelBlockEntity barrel(GameTestHelper h){
        h.setBlock(STORE,Blocks.BARREL);
        return (BarrelBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(STORE));
    }
    @GameTest(template="flock",batch="burrow")
    public static void rotateAndReload(GameTestHelper h){
        var b=barrel(h);
        for(Rotation r:Rotation.values()){
            var m=resident(h,r);
            m.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.CARROT));
            var tag=new CompoundTag();m.addAdditionalSaveData(tag);
            var loaded=Tiansuluo.MOB.get().create(h.getLevel());
            loaded.readAdditionalSaveData(tag);
            loaded.setPos(m.position());m.discard();
            h.assertTrue(loaded.hasHarvest() && loaded.errand.canUse(),"load produce");
            loaded.errand.start();loaded.errand.tick();loaded.errand.stop();
            h.assertTrue(!loaded.hasHarvest(),"deposit after rotation");
        }
        h.assertTrue(b.getItem(0).is(Items.CARROT) && b.getItem(0).getCount()==4,"four single deposits");
        h.succeed();
    }
    @GameTest(template="flock",batch="burrow")
    public static void oneAtATime(GameTestHelper h){
        var b=barrel(h);
        var a=resident(h,Rotation.NONE);var c=resident(h,Rotation.CLOCKWISE_90);
        long old=h.getLevel().getDayTime();
        try {
            h.getLevel().setDayTime(2000);
            h.assertTrue(a.errand.canUse() && !c.errand.canUse(),"only one dispatched");
            a.errand.start();a.errand.stop();
            c.tickCount+=100;
            h.assertTrue(!c.errand.canUse(),"cooldown after interrupt");
        }finally{h.getLevel().setDayTime(old);}
        h.succeed();
    }
    @GameTest(template="flock",batch="burrow")
    public static void missingDepot(GameTestHelper h) {
        barrel(h);
        var m=resident(h,Rotation.NONE);
        m.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.POTATO));
        h.setBlock(STORE,Blocks.AIR);
        h.assertTrue(!m.errand.canUse()&&!m.errand.resident()&&!m.hasHarvest(),"release resident");
        h.assertTrue(!m.errand.canUse(),"no second delivery");
        h.succeed();
    }
    @GameTest(template="flock",batch="burrow")
    public static void replantOnce(GameTestHelper h) {
        var w=h.getLevel();
        var m=resident(h,Rotation.NONE);
        var p=h.absolutePos(STORE);
        w.setBlockAndUpdate(p.below(),Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7));
        w.setBlockAndUpdate(p,((CropBlock)Blocks.WHEAT).getStateForAge(7));
        h.assertTrue(ForageGoal.pick(m,p)==Items.WHEAT && ForageGoal.pick(m,p)==null,"one harvest");
        h.assertTrue(w.getBlockState(p).is(Blocks.WHEAT)&&!ForageGoal.ripe(w.getBlockState(p)),"seedling");
        h.succeed();
    }
    @GameTest(template="flock",batch="burrow")
    public static void fullDepot(GameTestHelper h){
        var b=barrel(h);
        for(int i=0;i<b.getContainerSize();i++)b.setItem(i,new ItemStack(Items.DIRT,64));
        var m=resident(h,Rotation.NONE);
        h.assertTrue(!m.errand.canUse(),"full store");
        var normal=h.spawn(Tiansuluo.MOB.get(),STORE.south(2));
        h.assertTrue(!normal.errand.resident()&&!normal.errand.canUse(),"normal mobs do not join");
        h.succeed();
    }
}
