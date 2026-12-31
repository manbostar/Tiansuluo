package dev.tiansuluo;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraftforge.common.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.*;
import static dev.tiansuluo.BondTools.Panel;

/** Ports turn with the mine heading. Only adjacent, unlocked vanilla stores are eligible. */
final class Station {
    static final int ORE=0, ROCK=1, FOOD=2, OTHER=3, SUPPLY=4;
    static Direction face(Panel b,int port){
        return switch(port){
            case ORE->b.heading.getCounterClockWise();
            case ROCK->b.heading.getClockWise();
            case FOOD->b.heading.getOpposite();
            case SUPPLY->Direction.UP;
            default->Direction.DOWN;
        };
    }
    static int category(ItemStack s){
        Item i=s.getItem();
        if(s.is(Tags.Items.ORES)||s.is(Tags.Items.RAW_MATERIALS)||s.is(Tags.Items.GEMS)
            ||s.is(Items.COAL)||s.is(Items.REDSTONE)||s.is(Items.QUARTZ)||s.is(Items.GOLD_NUGGET))return ORE;
        if(Yard.crop(s)!=null||s.is(Items.WHEAT)||s.is(Items.BEETROOT)||s.is(Items.POISONOUS_POTATO)
            ||s.is(Items.MELON_SLICE)||s.is(Items.PUMPKIN)||s.is(Items.SUGAR_CANE))return FOOD;
        if(i instanceof BlockItem bi&&Crew.material(bi.getBlock().defaultBlockState())!=0||s.is(Items.FLINT)||s.is(Items.CLAY_BALL))return ROCK;
        return OTHER;
    }
    static IItemHandler port(Player p,Panel b,int n){
        var w=p.level();Direction dir=face(b,n);BlockPos pos=b.getBlockPos().relative(dir);
        if(b.getLevel()!=w||!b.mine(p.getUUID())||!w.hasChunkAt(pos)||!w.mayInteract(p,pos)
            ||!w.getWorldBorder().isWithinBounds(pos))return null;
        if(!(w.getBlockEntity(pos) instanceof BaseContainerBlockEntity c)
            ||!(c instanceof ChestBlockEntity||c instanceof BarrelBlockEntity)||!c.canOpen(p)
            ||c.saveWithoutMetadata().contains("LootTable"))return null;
        if(c instanceof ChestBlockEntity){
            if(ChestBlock.isChestBlockedAt(w,pos))return null;
            var state=w.getBlockState(pos);
            if(state.getValue(ChestBlock.TYPE)!=net.minecraft.world.level.block.state.properties.ChestType.SINGLE){
                var mate=pos.relative(ChestBlock.getConnectedDirection(state));
                if(!w.hasChunkAt(mate)||!w.mayInteract(p,mate)||!(w.getBlockEntity(mate) instanceof ChestBlockEntity other)
                   ||!other.canOpen(p)||other.saveWithoutMetadata().contains("LootTable")||ChestBlock.isChestBlockedAt(w,mate))return null;
            }
        }
        return c.getCapability(ForgeCapabilities.ITEM_HANDLER,dir.getOpposite()).resolve().orElse(null);
    }
    static int first(IItemHandler src,boolean torch){
        if(src!=null)for(int i=0;i<src.getSlots();i++){
            var s=src.getStackInSlot(i);
            if((torch?s.is(Items.TORCH):Yard.crop(s)!=null)&&!src.extractItem(i,1,true).isEmpty())return i;
        }
        return -1;
    }
    static ItemStack send(Player p,Panel b,ItemStack s,boolean simulate){
        IItemHandler out=port(p,b,category(s));
        return out==null?s:ItemHandlerHelper.insertItemStacked(out,s,simulate);
    }
    // Simulate a whole harvest, including two drops competing for the same last slot.
    static boolean fits(Player p,Panel b,List<ItemStack> loot){
        Map<Integer,ItemStackHandler> copies=new HashMap<>();
        for(ItemStack s:loot)if(!s.isEmpty()){
            int n=category(s);
            if(!copies.containsKey(n)){
                var handler=port(p,b,n);if(handler==null)return false;
                var copy=new ItemStackHandler(handler.getSlots());
                for(int i=0;i<handler.getSlots();i++)copy.setStackInSlot(i,handler.getStackInSlot(i).copy());
                copies.put(n,copy);
            }
            if(!ItemHandlerHelper.insertItemStacked(copies.get(n),s.copy(),false).isEmpty())return false;
        }
        return true;
    }
    static int sort(Player p,Panel b){
        var src=port(p,b,SUPPLY);
        if(src==null)return 4;
        boolean blocked=false;
        for(int i=0;i<src.getSlots();i++){
            var sample=src.extractItem(i,16,true);
            if(sample.isEmpty()||sample.is(Items.TORCH)||b.site.enabled()&&Tunnel.brick(sample))continue;
            int count=sample.getCount()-send(p,b,sample,true).getCount();
            if(count<=0){blocked=true;continue;}
            var left=send(p,b,src.extractItem(i,count,false),false);
            if(!left.isEmpty())Block.popResource(p.level(),b.getBlockPos(),src.insertItem(i,left,false));
            return 10;
        }
        return blocked?3:1;
    }
}
