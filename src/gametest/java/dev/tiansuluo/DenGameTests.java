package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class DenGameTests {
    static final BlockPos C=new BlockPos(3,1,3);
    static final InteractionHand H=InteractionHand.MAIN_HAND;
    private static FakePlayer player(GameTestHelper h) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"Builder"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(C.south(2))));
        return p;
    }
    @GameTest(template="empty",batch="den")
    public static void oneHelpingOneBottle(GameTestHelper h) {
        var p=player(h);
        var t=h.spawn(Tiansuluo.MOB.get(),C);
        p.setItemInHand(H,new ItemStack(Den.MASH.get(),2));
        t.mobInteract(p,H); t.mobInteract(p,H);
        h.assertTrue(t.fatness()==0 && p.getMainHandItem().getCount()==1,"no accidental fattening or waste");
        var tag=new CompoundTag();t.addAdditionalSaveData(tag);
        var m=Tiansuluo.MOB.get().create(h.getLevel());
        m.readAdditionalSaveData(tag);
        p.setItemInHand(H,new ItemStack(Items.GLASS_BOTTLE,2));
        m.mobInteract(p,H);m.mobInteract(p,H);
        h.assertTrue(p.getInventory().countItem(Den.SPIT.get())==1 && p.getInventory().countItem(Items.GLASS_BOTTLE)==1,"one serving persists");
        h.succeed();
    }
    @GameTest(template="empty",batch="den")
    public static void daubRecipe(GameTestHelper h) {
        var grid=new TransientCraftingContainer(new AbstractContainerMenu(null,-1) {
            public boolean stillValid(net.minecraft.world.entity.player.Player p) { return true; }
            public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player p,int index){return ItemStack.EMPTY;}
        },2,2);
        int j=0;
        for(Item item:List.of(Den.SPIT.get(),Items.DIRT,Items.DIRT,Tiansuluo.BROWN_COTTON.get()))
            grid.setItem(j++,new ItemStack(item));
        var w=h.getLevel();
        var recipe=w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,w).orElseThrow();
        var out=recipe.assemble(grid,w.registryAccess());
        h.assertTrue(out.is(Den.DAUB.get().asItem()) && out.getCount()==16 && recipe.getRemainingItems(grid).get(0).is(Items.GLASS_BOTTLE),"daub + bottle");
        h.succeed();
    }
    @GameTest(template="empty",batch="den")
    public static void pantry(GameTestHelper h) {
        Item food=Den.MASH.get(), block=Den.STORE.get().asItem();
        for(var fish:List.of(Items.COOKED_COD,Items.COOKED_SALMON))
            RecipeGameTests.craft(h,food,2,0,Items.BOWL,Items.WHEAT,Items.KELP,fish);
        RecipeGameTests.craft(h,block,1,0,food,food,food,food);
        RecipeGameTests.craft(h,food,4,0,block);
        RecipeGameTests.craft(h,Den.POST.get().asItem(),4,0,Items.OAK_LOG,Items.BIRCH_LOG,Tiansuluo.FLUFF.get());
        h.succeed();
    }
    @GameTest(template="empty",batch="den")
    public static void rotateAndBreak(GameTestHelper h) {
        var w=h.getLevel();var pos=h.absolutePos(C);
        var x=Den.POST.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X);
        h.assertTrue(x.rotate(Rotation.CLOCKWISE_90).getValue(RotatedPillarBlock.AXIS)==Direction.Axis.Z,"post rotation");
        var slab=Den.SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE,SlabType.DOUBLE);
        h.assertTrue(Block.getDrops(slab,w,pos,null).get(0).getCount()==2,"two slabs");
        for(var k:Den.BLOCKS.getEntries()) {
            var b=k.get();
            h.assertTrue(Block.getDrops(b.defaultBlockState(),w,pos,null).get(0).is(b.asItem()),"drop "+k.getId());
        }
        h.setBlock(C,Den.WALL.get()); h.setBlock(C.east(),Den.WALL.get());
        h.assertTrue(w.getBlockState(pos).getValue(WallBlock.EAST_WALL)!=WallSide.NONE,"walls connect");
        h.succeed();
    }
    private static EggBall putEgg(GameTestHelper h) {
        var p=player(h);var pos=h.absolutePos(C);
        h.setBlock(C,Den.NEST.get());
        p.setItemInHand(H,new ItemStack(Tiansuluo.EGG.get(),2));
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var ctx=new UseOnContext(p,H,hit);
        h.assertTrue(p.getMainHandItem().useOn(ctx).consumesAction(),"nest accepts egg");
        p.getMainHandItem().useOn(ctx);
        var eggs=h.getLevel().getEntitiesOfClass(EggBall.class,new AABB(pos));
        h.assertTrue(eggs.size()==1 && p.getMainHandItem().getCount()==1,"one egg per nest");
        var egg=eggs.get(0);
        h.assertTrue(egg.remaining()==1200 && egg.getY()==pos.getY()+3/16d,"padded floor");
        return egg;
    }
    @GameTest(template="empty",batch="den")
    public static void nestHatch(GameTestHelper h) {
        var e=putEgg(h);
        e.place(h.getLevel().getGameTime()+4);
        h.runAfterDelay(10,()->{
            var babies=h.getLevel().getEntitiesOfClass(TiansuluoEntity.class,new AABB(h.absolutePos(C)).inflate(2));
            h.assertTrue(e.isRemoved() && babies.size()==1 && babies.get(0).isBaby(),"hatched in nest");
            h.succeed();
        });
    }
    @GameTest(template="empty",batch="den")
    public static void nestRefund(GameTestHelper h) {
        var e=putEgg(h);
        h.setBlock(C,Blocks.AIR); e.tick();
        var items=h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(h.absolutePos(C)).inflate(1));
        h.assertTrue(e.isRemoved() && items.size()==1 && items.get(0).getItem().is(Tiansuluo.EGG.get()),"return one intact egg");
        h.succeed();
    }
}
