package dev.tiansuluo;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

// The water bucket becomes the alkali bucket. Returning it here would duplicate iron.
final class AlkaliRecipe extends ShapelessRecipe {
    private AlkaliRecipe(ShapelessRecipe recipe) {
        super(recipe.getId(), recipe.getGroup(), recipe.category(),
            recipe.getResultItem(RegistryAccess.EMPTY), recipe.getIngredients());
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        var leftovers = super.getRemainingItems(grid);
        for (int i = 0; i < grid.getContainerSize(); i++) {
            if (grid.getItem(i).is(Items.WATER_BUCKET)) leftovers.set(i, ItemStack.EMPTY);
        }
        return leftovers;
    }

    @Override public RecipeSerializer<?> getSerializer() { return Tiansuluo.MIXING.get(); }

    static final class Serializer implements RecipeSerializer<AlkaliRecipe> {
        @Override public AlkaliRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new AlkaliRecipe(SHAPELESS_RECIPE.fromJson(id, json));
        }
        @Override public AlkaliRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new AlkaliRecipe(SHAPELESS_RECIPE.fromNetwork(id, buf));
        }
        @Override public void toNetwork(FriendlyByteBuf buf, AlkaliRecipe recipe) {
            SHAPELESS_RECIPE.toNetwork(buf, recipe);
        }
    }
}
