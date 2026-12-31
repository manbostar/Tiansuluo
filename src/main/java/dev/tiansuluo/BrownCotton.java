package dev.tiansuluo;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.CropBlock;

final class BrownCotton extends BoneMealItem {
    BrownCotton() { super(new Item.Properties()); }

    @Override public int getBurnTime(ItemStack stack,RecipeType<?> type) {
        return Tiansuluo.COTTON_BURN.get();
    }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        var w=ctx.getLevel();
        var pos=ctx.getClickedPos();
        var initial=w.getBlockState(pos);
        // Keep vanilla/Forge handling for trees, grass and modded bonemeal targets.
        if (!(initial.getBlock() instanceof CropBlock crop)) return super.useOn(ctx);
        if (crop.isMaxAge(initial)) return InteractionResult.PASS;
        var player=ctx.getPlayer();
        if (player!=null && (!w.mayInteract(player,pos) || !player.mayBuild())) return InteractionResult.FAIL;
        if (!w.isClientSide) {
            if (!w.setBlockAndUpdate(pos,crop.getStateForAge(crop.getMaxAge()))) return InteractionResult.FAIL;
            if (player==null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
            w.levelEvent(1505,pos,0);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
}
