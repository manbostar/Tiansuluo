package dev.tiansuluo;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.registries.*;

public final class Kitchen {
    public static final int COOK=120, SPIT_TIME=200;
    static RegistryObject<Block> iron,plate,spit;
    public static RegistryObject<BlockEntityType<Tray>> type;
    public enum Dish {
        TOE("puff_ball",0), CRISP("golden_puff",5), EGG("sunny_egg",5),
        RAW("stuffed_roll",0), ROAST("seared_roll",6), ONE("glaze_one",0),
        TWO("glaze_two",0), THREE("triple_glaze",12),
        CAKE("shrimp_cake",6), PIE("honey_pie",7), RICE("fish_wrap",8), SPIT("spit_roast",10), SASHIMI("ice_sashimi",7);
        public final String key;
        final int food;
        public RegistryObject<Item> item;
        Dish(String key,int food){this.key=key;this.food=food;}
        public boolean is(ItemStack s){return s.is(item.get());}
        public boolean kind(){return this==CAKE||this==PIE||this==RICE;}
        public ItemStack stack(){return new ItemStack(item.get());}
    }
    static void register(DeferredRegister<Block> blocks,DeferredRegister<Item> items,DeferredRegister<BlockEntityType<?>> types){
        iron=blocks.register("griddle",()->new Counter(true));
        plate=blocks.register("serving_plate",()->new Counter(false));
        spit=blocks.register("rotisserie",()->new Counter(true,true));
        type=types.register("kitchen_tray",()->BlockEntityType.Builder.of(Tray::new,iron.get(),plate.get(),spit.get()).build(null));
        for(var block:List.of(iron,plate,spit))items.register(block.getId().getPath(),()->new BlockItem(block.get(),new Item.Properties()){
            @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag flag){
                lines.add(Component.translatable("tip.tiansuluo."+block.getId().getPath()));
            }
        });
        for(var d:Dish.values())d.item=items.register(d.key,()->new Item(d.food==0?new Item.Properties():
            new Item.Properties().food(new FoodProperties.Builder().nutrition(d.food).saturationMod(.65f).build())){
            @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag flag){
                lines.add(Component.translatable("tip.tiansuluo."+d.key));
            }
        });
    }
    static void display(CreativeModeTab.Output out){
        out.accept(iron.get());out.accept(plate.get());out.accept(spit.get());
        for(var d:Dish.values())out.accept(d.item.get());
    }
    public static Dish fry(ItemStack s){
        if(s.is(Tiansuluo.EGG.get()))return Dish.EGG;
        if(Dish.TOE.is(s))return Dish.CRISP;
        if(Dish.RAW.is(s))return Dish.ROAST;
        return null;
    }
    static Dish glaze(ItemStack s){
        if(Dish.ROAST.is(s))return Dish.ONE;
        if(Dish.ONE.is(s))return Dish.TWO;
        if(Dish.TWO.is(s))return Dish.THREE;
        return null;
    }
    static boolean accepts(ItemStack s){
        for(var d:Dish.values())if(d.is(s))return d.food>0||glaze(s)!=null;
        return false;
    }
    static final class Counter extends Block implements EntityBlock {
        final boolean hot,rack;
        Counter(boolean hot){this(hot,false);}
        Counter(boolean hot,boolean rack){
            super(BlockBehaviour.Properties.copy(hot?Blocks.IRON_BLOCK:Blocks.QUARTZ_BLOCK).strength(1).noOcclusion());
            this.hot=hot;this.rack=rack;
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
            builder.add(BlockStateProperties.HORIZONTAL_FACING);
        }
        @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx){
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,ctx.getHorizontalDirection().getOpposite());
        }
        @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext c){
            if(rack)return s.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()==Direction.Axis.Z
                ?box(0,0,3,16,13,13):box(3,0,0,13,13,16);
            return hot?box(0,0,0,16,3,16):box(1,0,1,15,2,15);
        }
        @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState s){return new Tray(pos,s);}
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> ty){
            return ty==type.get()?(level,pos,state,be)->((Tray)be).tick():null;
        }
        @Override public boolean triggerEvent(BlockState state,Level level,BlockPos pos,int id,int n){
            return level.getBlockEntity(pos) instanceof Tray tray&&tray.triggerEvent(id,n);
        }
        @Override public void onRemove(BlockState s,Level w,BlockPos pos,BlockState next,boolean moving){
            if(!next.is(this)&&!w.isClientSide&&w.getBlockEntity(pos) instanceof Tray tray)
                Containers.dropContents(w,pos,tray);
            super.onRemove(s,w,pos,next,moving);
        }
        @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand h,BlockHitResult hit){
            if(p.isSpectator()||!(w.getBlockEntity(pos) instanceof Tray tray))return InteractionResult.PASS;
            if(w.isClientSide)return InteractionResult.SUCCESS;
            int slot=hot&&!rack?(hit.getLocation().x-pos.getX()>=.5?1:0)+(hit.getLocation().z-pos.getZ()>=.5?2:0):0;
            return tray.serve(p,h,slot);
        }
    }
    public static final class Tray extends BlockEntity implements WorldlyContainer {
        public final boolean hot,rack;
        private final NonNullList<ItemStack> slots;
        private final int[] elapsed=new int[4];
        private static final int[] ALL={0,1,2,3}, SINGLE={0}, OIL={1};
        public int splash;
        private int clock;
        public Tray(BlockPos pos,BlockState s){
            super(type.get(),pos,s);rack=s.is(spit.get());hot=rack||s.is(iron.get());
            slots=NonNullList.withSize(rack?1:hot?4:2,ItemStack.EMPTY);
        }
        public boolean heated(){
            var below=level.getBlockState(worldPosition.below());
            if(below.is(Blocks.HOPPER)){
                for(var dir:Direction.Plane.HORIZONTAL)if(level.getBlockState(worldPosition.relative(dir)).is(Blocks.MAGMA_BLOCK))return true;
            }
            return below.is(Blocks.MAGMA_BLOCK)||below.is(Blocks.FIRE)||below.is(Blocks.SOUL_FIRE)
                ||below.hasProperty(BlockStateProperties.LIT)&&below.getValue(BlockStateProperties.LIT) && (below.getBlock() instanceof CampfireBlock
                ||below.getBlock() instanceof AbstractFurnaceBlock);
        }
        public int duration(){return rack?SPIT_TIME:COOK;}
        public Dish result(ItemStack s){return rack?(Dish.RAW.is(s)?Dish.SPIT:null):fry(s);}
        private boolean chilled(){
            var floor=level.getBlockState(worldPosition.below());
            return floor.is(Blocks.ICE)||floor.is(Blocks.BLUE_ICE)||floor.is(Blocks.PACKED_ICE);
        }
        public int age(int i){return elapsed[i];}
        private void update(){
            setChanged();
            if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
        private void sound(SoundEvent s,float pitch){level.playSound(null,worldPosition,s,SoundSource.BLOCKS,.55f,pitch);}
        InteractionResult serve(Player p,InteractionHand hand,int i){
            var held=p.getItemInHand(hand);
            if(held.isEmpty()){
                if(!hot&&getItem(0).isEmpty()&&!getItem(1).isEmpty())i=1;
                if(hot&&getItem(i).isEmpty())for(int j=0;j<slots.size();j++)if(!getItem(j).isEmpty()){i=j;break;}
                if(!getItem(i).isEmpty()){
                    p.setItemInHand(hand,removeItem(i,1));
                    sound(SoundEvents.ITEM_PICKUP,1);
                }else hint(p,rack?"rotisserie":hot?"griddle":"serving_plate");
            }else if(!hot&&held.is(Items.SHEARS)&&Dish.RAW.is(getItem(0))){
                if(!chilled()){hint(p,"ice_sashimi");return InteractionResult.CONSUME;}
                Voice.kitchen(level,worldPosition,level.random.nextInt(2));setItem(0,Dish.SASHIMI.stack());
                if(!p.getAbilities().instabuild)held.hurtAndBreak(1,p,user->user.broadcastBreakEvent(hand));
                sound(SoundEvents.SHEEP_SHEAR,1.18f);
            }else if(!hot&&held.is(WildGear.FLARE.material.get())&&glaze(getItem(0))!=null){
                if(clock>0){hint(p,"wait_oil");return InteractionResult.CONSUME;}
                var next=pour();
                if(!p.getAbilities().instabuild)held.shrink(1);
                hint(p,next.key);
            }else if(canPlaceItem(i,held)){
                if(hot&&!slots.get(i).isEmpty())for(int j=0;j<slots.size();j++)if(slots.get(j).isEmpty()){i=j;break;}
                if(slots.get(i).isEmpty()){
                    setItem(i,held.copyWithCount(1));
                    if(!p.getAbilities().instabuild)held.shrink(1);
                    sound(SoundEvents.ITEM_FRAME_ADD_ITEM,1);
                    if(hot&&!heated())hint(p,"cold");
                    else if(!hot&&Dish.RAW.is(getItem(0)))hint(p,"ice_sashimi");
                    else if(!hot&&glaze(getItem(0))!=null)hint(p,"seared_roll");
                }else hint(p,"full_tray");
            }else hint(p,rack?"rotisserie":hot?"griddle":"serving_plate");
            return InteractionResult.CONSUME;
        }
        void hint(Player p,String key){p.displayClientMessage(Component.translatable("tip.tiansuluo."+key),true);}
        @Override public boolean triggerEvent(int id,int n){
            if(id==2){Voice.dishSound(level,worldPosition,n);return true;}
            if(id==1){splash=14;return true;}
            return super.triggerEvent(id,n);
        }
        private Dish pour(){
            var next=glaze(getItem(0));
            setItem(0,next.stack());
            clock=15;
            if(next==Dish.THREE||next==Dish.TWO&&level.random.nextBoolean())Voice.kitchen(level,worldPosition,next==Dish.TWO?8:9);
            level.blockEvent(worldPosition,getBlockState().getBlock(),1,0);
            sound(SoundEvents.BOTTLE_EMPTY,1.22f);
            return next;
        }
        void tick(){
            if(clock>0)clock--;
            if(splash>0)splash--;
            if(!hot){
                if(!level.isClientSide&&clock==0&&glaze(getItem(0))!=null&&getItem(1).is(WildGear.FLARE.material.get())){
                    slots.set(1,ItemStack.EMPTY);
                    pour();
                }
                return;
            }
            if(isEmpty()||!heated())return;
            for(int i=0;i<slots.size();i++){
                var result=result(getItem(i));
                if(result==null)continue;
                if(level.isClientSide){
                    elapsed[i]=Math.min(duration(),elapsed[i]+1);
                    if(level.random.nextInt(16)==0)level.addParticle(ParticleTypes.SMOKE,
                        worldPosition.getX()+(rack?.5:.29+.42*(i%2)),worldPosition.getY()+(rack?.72:.29),worldPosition.getZ()+(rack?.5:.29+.42*(i/2)),0,.02,0);
                }else if(++elapsed[i]>=duration()){
                    setItem(i,result.stack());
                    sound(SoundEvents.EXPERIENCE_ORB_PICKUP,1.35f);
                }else {
                    if(elapsed[i]==1)Voice.kitchen(level,worldPosition,(rack?6:result==Dish.EGG?4:2)+level.random.nextInt(2));
                    if(elapsed[i]==1)sound(SoundEvents.FIRE_EXTINGUISH,1.65f);
                    if(elapsed[i]==1||elapsed[i]%20==0)setChanged();
                }
            }
        }
        @Override public int[] getSlotsForFace(Direction side){return rack?SINGLE:hot?ALL:side.getAxis().isHorizontal()?OIL:SINGLE;}
        @Override public boolean canPlaceItemThroughFace(int i,ItemStack s,Direction side){return side!=Direction.DOWN&&getItem(i).isEmpty()&&(hot||i==1||glaze(s)!=null)&&canPlaceItem(i,s);}
        @Override public boolean canTakeItemThroughFace(int i,ItemStack s,Direction side){return side==Direction.DOWN&&(hot?result(s)==null:Dish.THREE.is(s));}
        @Override public boolean canPlaceItem(int i,ItemStack s){return hot?result(s)!=null:i==1?s.is(WildGear.FLARE.material.get())&&glaze(getItem(0))!=null:accepts(s)||Dish.RAW.is(s)&&chilled();}
        @Override public int getMaxStackSize(){return 1;}
        @Override public int getContainerSize(){return slots.size();}
        @Override public boolean isEmpty(){for(var s:slots)if(!s.isEmpty())return false;return true;}
        @Override public boolean stillValid(Player p){return Container.stillValidBlockEntity(this,p);}
        @Override public ItemStack getItem(int i){return slots.get(i);}
        @Override public void setItem(int i,ItemStack s){
            slots.set(i,s);elapsed[i]=0;update();
        }
        @Override public ItemStack removeItem(int i,int n){
            if(n<=0)return ItemStack.EMPTY;
            var old=slots.get(i);setItem(i,ItemStack.EMPTY);return old;
        }
        @Override public ItemStack removeItemNoUpdate(int i){return removeItem(i,1);}
        @Override public void clearContent(){slots.clear();Arrays.fill(elapsed,0);update();}
        @Override protected void saveAdditional(CompoundTag tag){
            super.saveAdditional(tag);ContainerHelper.saveAllItems(tag,slots);tag.putIntArray("Heat",elapsed);tag.putInt("PourDelay",clock);
        }
        @Override public void load(CompoundTag tag){
            Dish next=level!=null&&level.isClientSide&&!hot?glaze(getItem(0)):null;
            super.load(tag);slots.clear();ContainerHelper.loadAllItems(tag,slots);
            if(next!=null&&next.is(getItem(0)))splash=14;
            clock=tag.getInt("PourDelay");int[] saved=tag.getIntArray("Heat");
            for(int i=0;i<4;i++)elapsed[i]=i<saved.length?Math.min(duration(),Math.max(0,saved[i])):0;
        }
        @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    }
}
