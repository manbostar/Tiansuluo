package dev.tiansuluo;

import static net.minecraft.network.chat.Component.translatable;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.*;
import net.minecraftforge.eventbus.api.IEventBus;

public final class BondTools {
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Tiansuluo.ID);
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Tiansuluo.ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,Tiansuluo.ID);
    static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,Tiansuluo.ID);
    public static final RegistryObject<MenuType<BondMenu>> MENU=MENUS.register("bond",()->new MenuType<>(BondMenu::new,net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    public static final RegistryObject<MenuType<CrewMenu>> MONITOR=MENUS.register("crew",()->new MenuType<>(CrewMenu::new,net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final RegistryObject<Block> BOX=BLOCKS.register("control_box",Control::new);
    static final RegistryObject<BlockEntityType<Panel>> PANEL=ENTITIES.register("control_box",()->BlockEntityType.Builder.of(Panel::new,BOX.get()).build(null));
    static final RegistryObject<Item> CONTROL=ITEMS.register("control_box",()->new BlockItem(BOX.get(),new Item.Properties()));
    static final RegistryObject<Item> FRAME=ITEMS.register("metal_brace",()->new Item(new Item.Properties().durability(101)));
    static final RegistryObject<Item> KIT=ITEMS.register("repair_kit",()->new Item(new Item.Properties()));
    static final RegistryObject<Item> CARD=ITEMS.register("work_card",Card::new);
    static void register(IEventBus bus){
        BLOCKS.register(bus);ITEMS.register(bus);ENTITIES.register(bus);MENUS.register(bus);
        bus.addListener(BondTools::creative);
    }
    static void creative(net.minecraftforge.event.BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES || e.getTabKey().equals(Den.TAB.getKey())){
            e.accept(CARD.get());e.accept(FRAME.get());e.accept(CONTROL.get());e.accept(KIT.get());
        }
    }
    static void tell(Player p,Component msg){p.displayClientMessage(msg,true);}
    static boolean accessible(Player p,BlockPos at){
        var w=p.level();
        return w.hasChunkAt(at)&&w.getWorldBorder().isWithinBounds(at)&&w.mayInteract(p,at)
            &&w.getBlockEntity(at) instanceof BarrelBlockEntity b && !b.saveWithoutMetadata().contains("LootTable") && b.canOpen(p);
    }
    static final class Card extends Item {
        Card(){super(new Properties().stacksTo(1));}
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand h){
            var stack=p.getItemInHand(h);
            if(!w.isClientSide){
                if(p.isShiftKeyDown()){stack.removeTagKey("Route");tell(p,translatable("message.tiansuluo.card.cleared"));}
                else tell(p,translatable("message.tiansuluo.card.summary",Bond.address(p),Bond.score(p)));
            }
            return InteractionResultHolder.sidedSuccess(stack,w.isClientSide);
        }
        @Override public InteractionResult useOn(UseOnContext c){
            var p=c.getPlayer();
            if(p==null || !p.isShiftKeyDown())return InteractionResult.PASS;
            if(c.getLevel().isClientSide)return InteractionResult.SUCCESS;
            var pos=c.getClickedPos();var w=p.level();
            var tag=c.getItemInHand().getOrCreateTagElement("Route");
            String dim=w.dimension().location().toString();
            if(!dim.equals(tag.getString("World"))||!p.getUUID().equals(tag.hasUUID("User")?tag.getUUID("User"):null)){
                tag=new CompoundTag();tag.putString("World",dim);tag.putUUID("User",p.getUUID());
                c.getItemInHand().addTagElement("Route",tag);
            }
            if(w.getBlockState(pos).getBlock() instanceof FenceBlock){
                if(!tag.contains("Corner")||tag.contains("Far")){
                    for(String key:List.of("A","B","Far","Store"))tag.remove(key);
                    tag.putLong("Corner",pos.asLong());
                    tell(p,translatable("message.tiansuluo.card.corner"));
                }else if(!Yard.size(BlockPos.of(tag.getLong("Corner")),pos)){
                    tell(p,translatable("message.tiansuluo.card.size"));
                }else{
                    tag.putLong("Far",pos.asLong());
                    tell(p,translatable("message.tiansuluo.card.pen"));
                }
            }else if(w.getBlockEntity(pos) instanceof Panel panel){
                if(!panel.mine(p.getUUID()))tell(p,translatable("message.tiansuluo.card.owner"));
                else {tag.putLong("Box",pos.asLong());tag.putUUID("Key",panel.key);tell(p,translatable("message.tiansuluo.card.box",pos.toShortString()));}
            }else if(!accessible(p,pos))tell(p,translatable("message.tiansuluo.card.barrel"));
            else if(tag.contains("Far")&&Yard.inside(BlockPos.of(tag.getLong("Corner")),BlockPos.of(tag.getLong("Far")),pos)){
                tag.putLong("Store",pos.asLong());tell(p,translatable("message.tiansuluo.card.store"));
            }else if(!tag.contains("A")||tag.contains("B")){
                for(String key:List.of("Corner","Far","Store"))tag.remove(key);
                tag.remove("B");tag.putLong("A",pos.asLong());tell(p,translatable("message.tiansuluo.card.start",pos.toShortString()));
            }else {
                var start=BlockPos.of(tag.getLong("A"));
                if(pos.equals(start)||pos.distSqr(start)>256)tell(p,translatable("message.tiansuluo.card.distance"));
                else {tag.putLong("B",pos.asLong());tell(p,translatable("message.tiansuluo.card.end"));}
            }
            return InteractionResult.CONSUME;
        }
        @Override public void appendHoverText(ItemStack s,Level w,List<Component> l,TooltipFlag f){
            l.add(translatable("tip.tiansuluo.card.haul"));
            l.add(translatable("tip.tiansuluo.card.pen"));
            l.add(translatable("tip.tiansuluo.card.crew"));
            var t=s.getTagElement("Route");
            if(t!=null)for(String key:List.of("A","B","Box","Corner","Far","Store"))if(t.contains(key)){
                var label=switch(key){
                    case "A" -> translatable("tip.tiansuluo.card.from");
                    case "B" -> translatable("tip.tiansuluo.card.to");
                    case "Corner" -> translatable("tip.tiansuluo.card.corner");
                    case "Far" -> translatable("tip.tiansuluo.card.far");
                    case "Store" -> translatable("tip.tiansuluo.card.store");
                    default -> translatable("tip.tiansuluo.card.box");
                };
                l.add(translatable("tip.tiansuluo.card.position",label,BlockPos.of(t.getLong(key)).toShortString()));
            }
        }
    }
    static final class Control extends Block implements EntityBlock {
        Control(){super(Properties.copy(Blocks.IRON_BLOCK).strength(2));}
        public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Panel(p,s);}
        @Override public void setPlacedBy(Level w,BlockPos pos,BlockState state,LivingEntity e,ItemStack stack){
            if(!w.isClientSide&&e instanceof Player p&&w.getBlockEntity(pos) instanceof Panel panel){
                panel.owner=p.getUUID();panel.manual=true;panel.heading=p.getDirection();panel.setChanged();
            }
        }
        @Override public InteractionResult use(BlockState state,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
            if(p.isShiftKeyDown()&&p.getItemInHand(hand).is(CARD.get()))return InteractionResult.PASS;
            if(!w.isClientSide&&!p.isSpectator()&&w.getBlockEntity(pos) instanceof Panel panel){
                if(!panel.mine(p.getUUID()))tell(p,translatable("message.tiansuluo.crew.taken"));
                else if(!p.isShiftKeyDown()){
                    p.openMenu(new SimpleMenuProvider((id,inv,who)->new CrewMenu(id,inv,panel),translatable("gui.tiansuluo.crew.title")));
                }else {
                    panel.stop=!panel.stop;panel.setChanged();
                    w.updateNeighbourForOutputSignal(pos,this);
                    tell(p,translatable("message.tiansuluo.crew.signal",
                        panel.stop?translatable("message.tiansuluo.crew.stopped"):translatable("message.tiansuluo.crew.resumed"),
                        w.getBestNeighborSignal(pos),panel.bound.size()));
                }
            }
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> type){
            if(w.isClientSide||type!=PANEL.get())return null;
            return (level,pos,state,e)->((Panel)e).site.tick((net.minecraft.server.level.ServerLevel)level);
        }
        @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
        @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos pos){
            return w.getBlockEntity(pos) instanceof Panel b?b.output():0;
        }
    }
    static final class Panel extends BlockEntity {
        UUID owner,key=UUID.randomUUID();
        boolean stop,manual,stairs;
        int length=16;
        final Tunnel site=new Tunnel(this);
        Direction heading=Direction.NORTH;
        final Set<UUID> paused=new HashSet<>();
        void unlink(UUID id){bound.remove(id);paused.remove(id);changed();}
        final Set<UUID> bound=new LinkedHashSet<>();
        Panel(BlockPos pos,BlockState state){super(PANEL.get(),pos,state);}
        boolean mine(UUID u){return u!=null&&u.equals(owner);}
        int power(){return stop||level==null?0:manual?1:level.getBestNeighborSignal(worldPosition);}
        int output(){
            int max=0;
            if(level instanceof net.minecraft.server.level.ServerLevel w)for(var u:bound)
                if(w.getEntity(u) instanceof TiansuluoEntity t && key.equals(t.bond.controlKey))max=Math.max(max,t.bond.signal());
            return max;
        }
        void changed(){
            setChanged();if(level!=null)level.updateNeighbourForOutputSignal(worldPosition,BOX.get());
        }
        @Override protected void saveAdditional(CompoundTag t){
            super.saveAdditional(t);if(owner!=null)t.putUUID("Owner",owner);
            site.save(t);t.putInt("Length",length);t.putBoolean("Stairs",stairs);t.putBoolean("Manual",manual);
            t.putInt("Heading",heading.get2DDataValue());
            var halted=new ListTag();for(UUID u:paused)halted.add(NbtUtils.createUUID(u));t.put("Paused",halted);
            t.putUUID("Key",key);t.putBoolean("Stop",stop);var list=new ListTag();
            for(UUID u:bound)list.add(NbtUtils.createUUID(u));t.put("Units",list);
        }
        @Override public void load(CompoundTag t){
            super.load(t);owner=t.hasUUID("Owner")?t.getUUID("Owner"):null;
            if(t.hasUUID("Key"))key=t.getUUID("Key");stop=t.getBoolean("Stop");
            manual=t.getBoolean("Manual");stairs=t.getBoolean("Stairs");
            heading=t.contains("Heading")?Direction.from2DDataValue(t.getInt("Heading")):Direction.NORTH;
            length=switch(t.getInt("Length")){case 8->8;case 32,64,128,256->t.getInt("Length");default->16;};
            site.load(t);
            paused.clear();for(Tag u:t.getList("Paused",Tag.TAG_INT_ARRAY))paused.add(NbtUtils.loadUUID(u));
            bound.clear();for(Tag u:t.getList("Units",Tag.TAG_INT_ARRAY))if(bound.size()<Tunnel.CAP)bound.add(NbtUtils.loadUUID(u));
        }
    }
}
