package dev.tiansuluo;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import static dev.tiansuluo.BondGameTests.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class CrewGameTests {
    static class Rig {
        final GameTestHelper h;
        final FakePlayer p;
        final BondTools.Panel box;
        final ItemStack card=new ItemStack(BondTools.CARD.get());
        Rig(GameTestHelper test){
            h=test;p=human(h);
            h.setBlock(C,BondTools.BOX.get());box=(BondTools.Panel)h.getLevel().getBlockEntity(h.absolutePos(C));
            box.owner=p.getUUID();box.manual=true;box.length=8;
            for(int i=0;i<5;i++)h.setBlock(C.relative(Station.face(box,i)),i>=3?Blocks.BARREL:Blocks.CHEST);
            for(int i=1;i<=9;i++)h.setBlock(C.north(i).below(),Blocks.STONE);
            var t=card.getOrCreateTagElement("Route");
            t.putUUID("User",p.getUUID());t.putString("World",p.level().dimension().location().toString());
            t.putUUID("Key",box.key);t.putLong("Box",h.absolutePos(C).asLong());
            p.setItemInHand(InteractionHand.MAIN_HAND,card);p.getInventory().add(new ItemStack(Den.MASH.get(),8));
        }
        TiansuluoEntity job(Item i,int mode){
            var m=doll(h);m.bond.adjust(p,40);
            m.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(C.north())));
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(i));
            var msg=m.bond.command(p,0,card);
            h.assertTrue(m.bond.order==mode&&box.bound.contains(m.getUUID()),msg.getString());
            return m;
        }
        void run(TiansuluoEntity m,int ticks){
            for(int n=0;n<ticks;n++){m.tickCount++;m.bond.crew.tick(p);}
        }
        void stock(int slot,Item item,int count){Station.port(p,box,4).insertItem(slot,new ItemStack(item,count),false);}
        ItemStack item(int out){return Station.port(p,box,out).getStackInSlot(0);}
    }
    @GameTest(template="flock",batch="crews")
    public static void split(GameTestHelper h){
        var r=new Rig(h);var m=r.job(Items.AIR,Bond.SORT);
        r.stock(0,Items.DIAMOND,2);r.stock(1,Items.COBBLESTONE,3);r.stock(2,Items.WHEAT,4);r.stock(3,Items.STRING,5);
        r.run(m,110);
        for(int i=0;i<4;i++)h.assertTrue(r.item(i).getCount()==2+i,"port "+i+" got "+r.item(i));
        h.assertTrue(r.item(4).isEmpty(),"no duplication");
        h.succeed();
    }
    @GameTest(template="flock",batch="crews")
    public static void caution(GameTestHelper h){
        var r=new Rig(h);var m=r.job(Items.IRON_PICKAXE,Bond.TUNNEL);
        var q=C.north(2);h.setBlock(q,Blocks.IRON_ORE);
        r.run(m,3);h.setBlock(q.east(),Blocks.LAVA);r.run(m,10);
        h.assertTrue(h.getBlockState(q).is(Blocks.IRON_ORE)&&m.bond.status==11&&m.headTool().getDamageValue()==0,"lava before impact");
        h.setBlock(q.east(),Blocks.AIR);h.setBlock(C.west(),Blocks.AIR);r.run(m,50);
        h.assertTrue(h.getBlockState(q).is(Blocks.IRON_ORE)&&m.bond.status==3,"missing chest");
        h.setBlock(C.west(),Blocks.CHEST);r.run(m,60);
        h.assertTrue(h.getBlockState(q).isAir()&&r.item(0).is(Items.RAW_IRON),"ore delivery "+m.bond.status);
        h.succeed();
    }
    @GameTest(template="flock",batch="crews")
    public static void team(GameTestHelper h){
        var r=new Rig(h);var pick=r.job(Items.IRON_PICKAXE,Bond.TUNNEL);
        var shovel=r.job(Items.IRON_SHOVEL,Bond.TUNNEL);var lamp=r.job(Items.TORCH,Bond.LIGHT);
        var q=C.north(2);h.setBlock(q.above(),Blocks.STONE);h.setBlock(q,Blocks.DIRT);r.stock(0,Items.TORCH,2);
        r.run(shovel,6);h.assertTrue(shovel.bond.status==13,"wait for pick");
        r.run(pick,16);r.run(shovel,40);r.run(lamp,15);
        h.assertTrue(r.item(1).is(Items.COBBLESTONE)&&h.getBlockState(q).is(Blocks.TORCH)&&r.item(4).getCount()==1,"handoff "+pick.bond.status+"/"+shovel.bond.status+"/"+lamp.bond.status);
        h.succeed();
    }
    @GameTest(template="flock",batch="crews")
    public static void console(GameTestHelper h){
        var r=new Rig(h);var m=r.job(Items.IRON_SWORD,Bond.MARCH);var menu=new CrewMenu(1,r.p.getInventory(),r.box);
        h.assertTrue(!menu.clickMenuButton(human(h),0)&&!menu.clickMenuButton(r.p,2),"owner and stop interlock");
        menu.clickMenuButton(r.p,5);h.assertTrue(m.bond.paused(),"unit pause");
        menu.clickMenuButton(r.p,0);menu.clickMenuButton(r.p,2);menu.clickMenuButton(r.p,4);
        var copy=new BondTools.Panel(r.box.getBlockPos(),r.box.getBlockState());copy.load(r.box.saveWithoutMetadata());
        h.assertTrue(copy.manual&&copy.stop&&copy.stairs&&copy.heading==Direction.EAST&&copy.paused.contains(m.getUUID()),"dispatch state");
        menu.clickMenuButton(r.p,21);
        h.assertTrue(!m.bond.working()&&r.box.bound.isEmpty()&&r.p.getInventory().countItem(Items.IRON_SWORD)==1,"return sword");
        h.succeed();
    }
    @GameTest(template="flock",batch="crews")
    public static void march(GameTestHelper h){
        var r=new Rig(h);var m=r.job(Items.IRON_SWORD,Bond.MARCH);
        var foe=h.spawn(EntityType.HUSK,C.north(2));foe.setNoAi(true);
        var sheep=h.spawn(EntityType.SHEEP,C.north(2));r.run(m,10);
        h.assertTrue(foe.getHealth()<foe.getMaxHealth()&&sheep.getHealth()==sheep.getMaxHealth()&&m.headTool().getDamageValue()==1,"attack only visible hostile");
        h.succeed();
    }
    @GameTest(template="flock",batch="crews")
    public static void fourPlots(GameTestHelper h){
        var r=new Rig(h);
        var farmers=new TiansuluoEntity[4];
        for(int i=0;i<4;i++){
            int dx=i%2==0?1:-1,dz=i<2?1:-1;
            var site=C.offset(dx*5,0,dz*5);
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
                var q=site.offset(x,0,z);
                h.setBlock(q.below(),Blocks.STONE);h.setBlock(q,Math.abs(x)==3||Math.abs(z)==3?Blocks.OAK_FENCE:Blocks.AIR);
            }
            h.setBlock(site.east().below(),Blocks.FARMLAND);
            h.setBlock(site.east().north(),Blocks.GLOWSTONE);
            h.setBlock(site.east(),((CropBlock)Blocks.WHEAT).getStateForAge(7));
            var tag=r.card.getTagElement("Route");
            tag.putLong("Corner",h.absolutePos(site.offset(-3,0,-3)).asLong());
            tag.putLong("Far",h.absolutePos(site.offset(3,0,3)).asLong());
            var m=farmers[i]=doll(h);
            m.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(site)));
            r.p.setPos(m.position());m.bond.adjust(r.p,40);
            r.p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.IRON_HOE));
            var message=m.bond.command(r.p,0,r.card);
            h.assertTrue(m.bond.order==Bond.FARM,message.getString());
        }
        h.assertTrue(r.box.bound.size()==4,"four farmers");
        h.runAfterDelay(5,()->{
            for(var m:farmers)for(int k=0;k<12;k++){m.tickCount++;m.bond.yard.tick(r.p);}
            int wheat=0;
            var dest=Station.port(r.p,r.box,Station.FOOD);
            for(int i=0;i<dest.getSlots();i++)if(dest.getStackInSlot(i).is(Items.WHEAT))wheat+=dest.getStackInSlot(i).getCount();
            h.assertTrue(wheat==4,"wheat in shared store "+wheat);h.succeed();
        });
    }
}
