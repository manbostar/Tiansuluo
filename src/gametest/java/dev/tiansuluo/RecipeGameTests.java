package dev.tiansuluo;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public class RecipeGameTests {
    @GameTest(template="empty")
    public static void fieldNotesOptional(GameTestHelper h) {
        var w=h.getLevel();
        var recipe=w.getRecipeManager().byKey(Tiansuluo.id("field_notes"));
        var loaded=net.minecraftforge.fml.ModList.get().isLoaded("patchouli");
        h.assertTrue(loaded==recipe.isPresent(),"manual recipe should follow Patchouli availability");
        var award=w.getServer().getAdvancements().getAdvancement(Tiansuluo.id("recipes/field_notes"));
        h.assertTrue(loaded==(award!=null),"manual unlock should follow Patchouli availability");
        if (loaded) {
            var holder=new AbstractContainerMenu(null,-1) {
                public boolean stillValid(net.minecraft.world.entity.player.Player player) { return true; }
                public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player,int id) { return ItemStack.EMPTY; }
            };
            var grid=new TransientCraftingContainer(holder,2,2);
            grid.setItem(1,new ItemStack(Items.WHEAT));
            grid.setItem(2,new ItemStack(Items.BOOK));
            var book=w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,w).orElseThrow().assemble(grid,w.registryAccess());
            var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(book.getItem());
            h.assertTrue(id!=null && id.toString().equals("patchouli:guide_book") && book.hasTag()
                && "tiansuluo:field_notes".equals(book.getTag().getString("patchouli:book")),"guide and NBT in 2x2 crafting");
        }
        h.succeed();
    }

    static void craft(GameTestHelper h, Item result, int count, int buckets, Item... inputs) {
        var holder=new AbstractContainerMenu(null,-1) {
            public boolean stillValid(net.minecraft.world.entity.player.Player player) { return true; }
            public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player,int id) { return ItemStack.EMPTY; }
        };
        var grid=new TransientCraftingContainer(holder,3,3);
        for (int i=0;i<inputs.length;i++) grid.setItem(8-i,new ItemStack(inputs[i]));
        var recipe=h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,h.getLevel()).orElseThrow();
        var stack=recipe.assemble(grid,h.getLevel().registryAccess());
        h.assertTrue(stack.is(result) && stack.getCount()==count,"incorrect output "+stack);
        var rest=recipe.getRemainingItems(grid);
        int total=0;
        for(var s:rest) if(!s.isEmpty()) {
            h.assertTrue(s.is(Items.BUCKET),"unexpected remainder");
            total+=s.getCount();
        }
        h.assertTrue(total==buckets,"incorrect bucket count "+total);
    }
    @GameTest(template="empty")
    public static void preserveBothBuckets(GameTestHelper h) {
        craft(h,Tiansuluo.ALKALI.get(),1,0,Items.WATER_BUCKET,Items.CHARCOAL,Items.BONE_MEAL);
        craft(h,Tiansuluo.SOAKED.get(),1,2,Tiansuluo.FLUFF.get(),Items.MILK_BUCKET,
            Tiansuluo.ALKALI.get(),Tiansuluo.FLUFF.get());
        h.succeed();
    }
    @GameTest(template="empty")
    public static void dryingRoutes(GameTestHelper h) {
        var level=h.getLevel();
        var grid=new SimpleContainer(new ItemStack(Tiansuluo.SOAKED.get()));
        var smelt=level.getRecipeManager().getRecipeFor(RecipeType.SMELTING,grid,level).orElseThrow();
        var smoke=level.getRecipeManager().getRecipeFor(RecipeType.SMOKING,grid,level).orElseThrow();
        h.assertTrue(smelt.assemble(grid,level.registryAccess()).is(Tiansuluo.HARDENED.get()),"furnace");
        h.assertTrue(smoke.assemble(grid,level.registryAccess()).is(Tiansuluo.HARDENED.get()),"smoker");
        h.assertTrue(smelt.getCookingTime()==200 && smoke.getCookingTime()==100,"drying time");
        craft(h,Tiansuluo.HARDENED.get(),1,0,Tiansuluo.SOAKED.get(),Items.IRON_INGOT);
        h.succeed();
    }
    @GameTest(template="empty")
    public static void eightShots(GameTestHelper h) {
        var ammo=new ItemStack(Tiansuluo.AMMO.get());
        h.assertTrue(ammo.getMaxStackSize()==64 && !ammo.isDamageableItem() && !ammo.isBarVisible(),"ammo stack");
        craft(h,Tiansuluo.AMMO.get(),8,0,Items.GUNPOWDER,Tiansuluo.EGG.get());
        h.succeed();
    }
}
