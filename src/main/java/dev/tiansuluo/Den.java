package dev.tiansuluo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

final class Den {
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Tiansuluo.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Tiansuluo.ID);
    private static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,Tiansuluo.ID);
    private static final List<RegistryObject<Item>> PALETTE=new ArrayList<>();
    private static RegistryObject<Block> part(String key,Supplier<Block> factory) {
        var block=BLOCKS.register(key,factory);
        PALETTE.add(ITEMS.register(key,()->new BlockItem(block.get(),new Item.Properties())));
        return block;
    }
    private static Properties clay() { return Properties.copy(Blocks.PACKED_MUD).strength(.9f); }
    private static Properties wood() { return Properties.copy(Blocks.STRIPPED_SPRUCE_LOG); }
    static final RegistryObject<Block> DAUB=part("cotton_daub",()->new Block(clay()));
    static final RegistryObject<Block> BRICKS=part("den_bricks",()->new Block(clay()));
    static final RegistryObject<Block> STAIRS=part("den_brick_stairs",()->new StairBlock(()->BRICKS.get().defaultBlockState(),clay()));
    static final RegistryObject<Block> SLAB=part("den_brick_slab",()->new SlabBlock(clay()));
    static final RegistryObject<Block> WALL=part("den_brick_wall",()->new WallBlock(clay()));
    static final RegistryObject<Block> POST=part("bound_timber",()->new RotatedPillarBlock(wood()));
    static final RegistryObject<Block> JOINT=part("timber_joint",()->new Block(wood().mapColor(net.minecraft.world.level.material.MapColor.PODZOL)));
    static final RegistryObject<Block> WEAVE=part("nest_thatch",()->new Block(Properties.copy(Blocks.HAY_BLOCK)));
    static final RegistryObject<Block> MAT=part("nest_mat",()->new CarpetBlock(Properties.copy(Blocks.YELLOW_CARPET)));
    static final RegistryObject<Block> NEST=part("hatching_nest",Nest::new);
    static final RegistryObject<Block> LAMP=part("egg_glow",()->new Block(Properties.copy(Blocks.SHROOMLIGHT).lightLevel(s->14)));
    static final RegistryObject<Block> STORE=part("shrimp_mash_block",()->new Block(Properties.copy(Blocks.HONEYCOMB_BLOCK).strength(.5f)));
    static final RegistryObject<Item> MASH=ITEMS.register("shrimp_mash",()->ingredient("mash",new Item.Properties()));
    static final RegistryObject<Item> SPIT=ITEMS.register("saliva_bottle",()->ingredient("saliva",new Item.Properties()
        .stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)));
    private static Item ingredient(String key,Item.Properties settings) {
        return new Item(settings) {
            @Override public void appendHoverText(ItemStack stack,net.minecraft.world.level.Level w,List<Component> lines,TooltipFlag flag) {
                lines.add(Component.translatable("tip.tiansuluo."+key));
            }
        };
    }
    static final RegistryObject<CreativeModeTab> TAB=TABS.register("den",()->CreativeModeTab.builder()
        .title(Component.translatable("tab.tiansuluo.den")).icon(()->new ItemStack(NEST.get()))
        .displayItems((params,out)-> {
            for(var entry:PALETTE) out.accept(entry.get());
            out.accept(MASH.get()); out.accept(SPIT.get());
            out.accept(Tiansuluo.MOON.get());out.accept(Tiansuluo.ELASTIC.get());out.accept(Tiansuluo.HOOK.get());
            Kitchen.display(out);
            WildGear.materials(out);WildGear.tools(out);
            out.accept(Tiansuluo.BROWN_COTTON.get()); out.accept(Tiansuluo.FLUFF.get());
            out.accept(Tiansuluo.EGG.get()); out.accept(Tiansuluo.SPAWN_EGG.get()); out.accept(Tiansuluo.BIG_EGG.get());
            for(var variant:TiansuluoEntity.Variant.values())
                if(variant!=TiansuluoEntity.Variant.NORMAL)out.accept(Tiansuluo.variantEgg(variant));
            Tiansuluo.mixedEggs(out);
        }).build());
    static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); TABS.register(bus); }

    static final class Nest extends Block {
        static final double BED=3/16d;
        private static final VoxelShape SHAPE=Shapes.or(box(0,0,0,16,3,16),
            box(0,3,0,16,6,3),box(0,3,13,16,6,16),
            box(0,3,3,3,6,13),box(13,3,3,16,6,13));
        Nest() { super(Properties.copy(Blocks.YELLOW_WOOL).noOcclusion().strength(.4f)); }
        @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx) { return SHAPE; }
    }
}
