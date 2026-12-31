package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class TopGameTests {
    private static final BlockPos C=new BlockPos(14,2,12);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    private static FakePlayer player(GameTestHelper h) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"Spinner"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(C.north(2))));
        p.setYRot(0);
        for(var pos:BlockPos.betweenClosed(C.offset(-2,-1,-3),C.offset(3,-1,12))) h.setBlock(pos,Blocks.STONE);
        return p;
    }
    private static void tool(FakePlayer p,Item item) { p.setItemInHand(HAND,new ItemStack(item)); }
    private static SpinningTop top(GameTestHelper h,BlockPos at,int weight) {
        var t=h.spawn(Tiansuluo.TOP.get(),at);
        t.prepare(weight,Component.literal("Gold"),false);
        return t;
    }
    @GameTest(template="flock",setupTicks=20,batch="top")
    public static void allStepsAndSave(GameTestHelper h) {
        RecipeGameTests.craft(h,Tiansuluo.WHIP.get(),1,0,Items.STICK,Items.STRING,Tiansuluo.WHIP_LEATHER.get());
        RecipeGameTests.craft(h,Tiansuluo.POUCH.get(),1,0,Items.STRING,Items.LEATHER,Items.STRING,Items.LEATHER,Items.LEATHER);
        var p=player(h);
        var m=h.spawn(Tiansuluo.MOB.get(),C);
        m.setNoAi(true);
        m.setCustomName(Component.literal("Mochi"));
        tool(p,Items.MILK_BUCKET);
        m.mobInteract(p,HAND);
        h.assertTrue(p.getMainHandItem().is(Items.MILK_BUCKET) && m.feltProgress()==0,"milk too early");
        tool(p,Items.IRON_AXE);
        m.mobInteract(p,HAND);
        m.mobInteract(p,HAND);
        h.assertTrue(m.plush().lost()==1 && p.getMainHandItem().getDamageValue()==1,"one foot at a time");
        p.getCooldowns().removeCooldown(Items.IRON_AXE);
        m.mobInteract(p,HAND);
        h.assertTrue(m.plush().lost()==2 && p.getMainHandItem().getDamageValue()==2,"second foot");
        tool(p,Items.MILK_BUCKET);
        m.mobInteract(p,HAND);
        h.assertTrue(p.getMainHandItem().is(Items.BUCKET) && m.feltProgress()>0,"return bucket");
        tool(p,Items.MILK_BUCKET);
        m.mobInteract(p,HAND);
        h.assertTrue(p.getMainHandItem().is(Items.MILK_BUCKET),"no double soaking");
        tool(p,Items.AIR);
        p.attack(m);
        p.attack(m);
        h.assertTrue(m.feltProgress()==.4f && m.getHealth()==12,"real attack event, debounce, no pat");
        CompoundTag save=new CompoundTag();
        m.saveWithoutId(save);
        m.discard();
        // Base Entity.load also restores the custom name. Allocate a fresh test UUID.
        save.remove("UUID");
        var loaded=Tiansuluo.MOB.get().create(h.getLevel());
        loaded.load(save);
        h.assertTrue(h.getLevel().addFreshEntity(loaded) && loaded.getName().getString().equals("Mochi"),"world reload, named doll");
        tool(p,Tiansuluo.TOP_CORE.get());
        loaded.mobInteract(p,HAND);
        h.assertTrue(loaded.isAlive() && !p.getMainHandItem().isEmpty() && loaded.feltProgress()==.4f,"no incomplete craft");
        tool(p,Items.AIR);
        p.attack(loaded);
        loaded.tickCount+=6;
        p.attack(loaded);
        h.assertTrue(loaded.feltProgress()==1 && loaded.getHealth()==12,"three presses");
        p.setItemInHand(HAND,new ItemStack(Tiansuluo.TOP_CORE.get(),2));
        loaded.mobInteract(p,HAND);
        loaded.mobInteract(p,HAND);
        var toys=h.getLevel().getEntitiesOfClass(SpinningTop.class,loaded.getBoundingBox().inflate(1));
        h.assertTrue(!loaded.isAlive() && toys.size()==1 && p.getMainHandItem().getCount()==1 &&
            toys.get(0).getName().getString().equals("Mochi"),"one top, one core: "+toys+" / "+p.getMainHandItem()+" removed="+loaded.isRemoved());
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="top")
    public static void protectsOthers(GameTestHelper h) {
        var p=player(h);
        var big=h.spawn(Tiansuluo.BIG.get(),C);
        var baby=h.spawn(Tiansuluo.MOB.get(),C.east(2));
        baby.hatch();
        tool(p,Items.STONE_AXE);
        big.mobInteract(p,HAND); baby.mobInteract(p,HAND);
        h.assertTrue(big.plush().lost()==0 && baby.plush().lost()==0 && !p.getMainHandItem().isDamaged(),"adults only");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="top")
    public static void catchMovingSavePlaceOnce(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,3);
        t.fit(new ItemStack(Tiansuluo.BALLAST_RING.get()));
        t.fit(new ItemStack(Tiansuluo.SPRING.get()));
        t.fit(new ItemStack(Tiansuluo.DIAMOND_RING.get()));
        t.launch(h.getLevel(),p);
        tool(p,Tiansuluo.POUCH.get());
        var pouch=p.getMainHandItem();
        h.assertTrue(pouch.use(h.getLevel(),p,HAND).getResult().consumesAction() && t.isRemoved(),"catch in flight");
        var other=top(h,C,0);
        other.interact(p,HAND);
        h.assertTrue(other.isAlive(),"no overwriting");
        var restored=ItemStack.of(pouch.save(new CompoundTag()));
        p.setItemInHand(HAND,restored);
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(h.absolutePos(C)),Direction.UP,h.absolutePos(C.below()),false);
        var use=new UseOnContext(p,HAND,hit);
        restored.useOn(use);
        h.assertTrue(restored.getTagElement("PackedTop")!=null,"blocked spot keeps bag");
        other.discard();
        restored.useOn(use);
        restored.useOn(use);
        var toys=h.getLevel().getEntitiesOfClass(SpinningTop.class,new AABB(h.absolutePos(C)).inflate(1));
        h.assertTrue(restored.getTagElement("PackedTop")==null && toys.size()==1,"release only once "+restored+" "+toys.size());
        var out=toys.get(0);
        h.assertTrue(out.blade()==2 && out.weighted() && out.spring() && out.belongsTo(p) && out.heavy() && out.weight()==3 && out.getName().getString().equals("Gold")
            && out.spin()==0 && out.getDeltaMovement().equals(Vec3.ZERO),"name and weight, no stored velocity");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="top")
    public static void controlAndSound(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,0);
        tool(p,Tiansuluo.WHIP.get());
        var whip=p.getMainHandItem();
        var rec=new GunGameTests.Recorder();
        MinecraftForge.EVENT_BUS.register(rec);
        try {
            p.attack(t);
            double first=t.getDeltaMovement().z;
            t.interact(p,HAND);
            h.assertTrue(first>.4 && whip.getDamageValue()==1 && t.spin()==100,"left click + cooldown");
            p.getCooldowns().removeCooldown(whip.getItem());
            whip.use(h.getLevel(),p,HAND);
            h.assertTrue(t.getDeltaMovement().z>first && t.spin()==200 && whip.getDamageValue()==2,"right click boosts");
            h.assertTrue(rec.heard.stream().filter(s->s.equals("voice.hurt")).count()==1 &&
                rec.heard.stream().filter(s->s.equals("block.doll.tap")).count()==2,"shared voice lock "+rec.heard);
            CompoundTag n=t.saveWithoutId(new CompoundTag());
            var copy=Tiansuluo.TOP.get().create(h.getLevel());
            copy.load(n);
            h.assertTrue(copy.spin()==200 && copy.getDeltaMovement().z>first,"world save");
        } finally { MinecraftForge.EVENT_BUS.unregister(rec); }
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="top")
    public static void gentleAimAndCover(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,0);
        var z=h.spawn(EntityType.HUSK,C.south(7).east());
        z.setNoAi(true);
        var dir=t.aim(p);
        h.assertTrue(dir.x>.085 && dir.x<.088,"assist limited to 5 degrees "+dir);
        enchanted(p);
        t.launch(h.getLevel(),p);
        h.assertTrue(t.aim(p).x>.13 && t.aim(p).x<.15,"guided launch");
        p.setShiftKeyDown(true);
        h.assertTrue(Math.abs(t.aim(p).x)<.001,"manual aim");
        p.setShiftKeyDown(false);
        for (int x=0;x<=1;x++) for(int y=0;y<3;y++) h.setBlock(C.offset(x,y,3),Blocks.STONE);
        h.assertTrue(Math.abs(t.aim(p).x)<.001,"cover");
        z.discard();
        var flank=h.spawn(EntityType.HUSK,C.east(3));
        h.assertTrue(Math.abs(t.aim(p).x)<.001,"flank ignored");
        flank.discard();
        var cow=h.spawn(EntityType.COW,C.south(7).west());
        h.assertTrue(Math.abs(t.aim(p).x)<.001,"passive animals not selected");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="top")
    public static void ricochetThenRest(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,0);
        h.setBlock(C.south(3),Blocks.STONE);
        h.setBlock(C.south(3).above(),Blocks.STONE);
        t.launch(h.getLevel(),p);
        for (int i=0;i<8;i++) t.tick();
        h.assertTrue(t.getDeltaMovement().z<0 && t.getZ()<h.absolutePos(C.south(3)).getZ(),"reflect off stone");
        for (int i=0;i<110;i++) t.tick();
        h.assertTrue(t.spin()==0 && t.getDeltaMovement().horizontalDistanceSqr()==0,"eventual rest");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="top")
    public static void heavierHitsHarder(GameTestHelper h) {
        var p=player(h);
        var a=top(h,C,0);
        var b=top(h,C.east(3),2);
        p.setShiftKeyDown(true);
        var c=h.spawn(EntityType.IRON_GOLEM,C.south(3));
        var d=h.spawn(EntityType.IRON_GOLEM,C.south(3).east(3));
        c.setNoAi(true); d.setNoAi(true);
        a.launch(h.getLevel(),p); b.launch(h.getLevel(),p);
        for(int i=0;i<10;i++) { a.tick(); b.tick(); }
        h.assertTrue(a.getZ()<b.getZ() && d.getHealth()<c.getHealth() && c.getHealth()<90,"heavy inertia "+a.position()+" "+b.position()+" hp "+d.getHealth()+"/"+c.getHealth());
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="ring")
    public static void climbAndStrike(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,2);
        for (int z=2;z<=4;z++) h.setBlock(C.south(z).below(),Blocks.DIRT_PATH);
        for (int z=5;z<11;z++) h.setBlock(C.south(z),Blocks.STONE);
        var e=h.spawn(EntityType.SKELETON,C.south(7).above());
        e.setNoAi(true);
        t.fit(new ItemStack(Tiansuluo.DIAMOND_RING.get()));
        t.launch(h.getLevel(),p);
        for (int i=0;i<22;i++) t.tick();
        h.assertTrue(t.getY()>=h.absolutePos(C.above()).getY() && !e.isAlive(),"path up step, one hit "+t.position()+" hp "+e.getHealth());
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="ring")
    public static void pitAndSlab(GameTestHelper h) {
        var p=player(h);
        h.setBlock(C.below(),Blocks.AIR);
        h.setBlock(C.below(2),Blocks.STONE);
        h.setBlock(C.south(3),Blocks.OAK_SLAB);
        h.setBlock(C.south(5).below(),Blocks.FARMLAND);
        var t=top(h,C.below(),0);
        t.launch(h.getLevel(),p);
        for (int i=0;i<23;i++) t.tick();
        h.assertTrue(t.getZ()>h.absolutePos(C.south(6)).getZ(),"cross pit and slab "+t.position());
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="ring")
    public static void headroomAndAim(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,0);
        var z=h.spawn(EntityType.HUSK,C.south(7).east().above());
        z.setNoAi(true);
        for (int i=0;i<=1;i++) h.setBlock(C.south(3).east(i),Blocks.STONE);
        h.assertTrue(t.aim(p).x>.08,"high target");
        h.setBlock(C.south(2).above(),Blocks.STONE);
        t.launch(h.getLevel(),p);
        for(int i=0;i<8;i++) t.tick();
        h.assertTrue(t.getDeltaMovement().z<0,"no phasing through overhang");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="ring")
    public static void spinContact(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,0);
        var c=h.spawn(EntityType.IRON_GOLEM,C);
        c.setNoAi(true);
        t.launch(h.getLevel(),p);
        t.setDeltaMovement(Vec3.ZERO);
        t.tick();
        float once=c.getHealth();
        h.assertTrue(once<95,"stationary high spin");
        for (int i=0;i<10;i++) t.tick();
        h.assertTrue(c.getHealth()==once,"repeat contact immunity");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="ring")
    public static void fitting(GameTestHelper h) {
        Item iron=Tiansuluo.IRON_RING.get(),dia=Tiansuluo.DIAMOND_RING.get();
        RecipeGameTests.craft(h,iron,1,0,Items.IRON_INGOT,Items.IRON_INGOT,Items.IRON_INGOT,Items.IRON_INGOT,Items.IRON_NUGGET,Items.IRON_NUGGET);
        RecipeGameTests.craft(h,dia,1,0,iron,Items.DIAMOND,Items.DIAMOND);
        var p=player(h);
        var t=top(h,C,0);
        var menu=new TopMenu(1,p.getInventory(),t);
        var inv=p.getInventory();
        h.assertTrue(!menu.clickMenuButton(p,2),"cannot create missing parts");
        inv.setItem(1,new ItemStack(iron,2));
        inv.setItem(2,new ItemStack(dia));
        h.assertTrue(menu.clickMenuButton(p,1) && t.blade()==1 && inv.countItem(iron)==1,"fit");
        h.assertTrue(!menu.clickMenuButton(p,1) && inv.countItem(iron)==1,"stale click");
        h.assertTrue(menu.clickMenuButton(p,8) && inv.countItem(iron)==2 && inv.countItem(dia)==0,"swap");
        var saved=t.saveWithoutId(new CompoundTag());
        var copy=Tiansuluo.TOP.get().create(h.getLevel());
        copy.load(saved);
        h.assertTrue(copy.blade()==2,"persistence");
        for(int i=1;i<36;i++) inv.setItem(i,new ItemStack(Items.DIRT,64));
        h.assertTrue(menu.clickMenuButton(p,12) && inv.countItem(dia)==1 && t.blade()==0 && !menu.clickMenuButton(p,12),"one refund with full pack");
        tool(p,Items.AIR);
        inv.setItem(1,new ItemStack(iron));
        t.launch(h.getLevel(),p);
        h.assertTrue(!menu.clickMenuButton(p,1) && inv.countItem(iron)==1,"moving lock");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="ring")
    public static void whipReturn(GameTestHelper h) {
        var p=player(h);
        tool(p,Tiansuluo.WHIP.get());
        var t=top(h,C.south(8),0);
        t.claim(p);
        var other=top(h,C.south(4).east(2),0);
        var e=h.spawn(EntityType.HUSK,C.south(3));
        e.setNoAi(true);
        var stack=p.getMainHandItem();
        stack.finishUsingItem(h.getLevel(),p);
        for (int i=0;i<21;i++) t.tick();
        h.assertTrue(other.spin()==0 && e.getHealth()<20 && t.distanceTo(p)<1.4 && t.resting(),"safe return "+t.position());
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="ring")
    public static void ordinaryAtSixBlocks(GameTestHelper h) {
        var p=player(h);
        var e=h.spawn(EntityType.SKELETON,C.south(6));
        e.setNoAi(true);
        var t=top(h,C,0);
        t.launch(h.getLevel(),p);
        for(int i=0;i<20;i++) t.tick();
        h.assertTrue(e.getHealth()>0 && e.getHealth()<=10,"half health in one pass "+e.getHealth());
        System.out.println("TSL ordinary at six blocks, hp left="+e.getHealth());
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="ring")
    public static void bladeReach(GameTestHelper h) {
        var p=player(h); p.setShiftKeyDown(true);
        var t=top(h,C,0);
        var e=h.spawn(EntityType.HUSK,C.south(3).east());
        e.setNoAi(true);
        e.setPos(t.getX()+.96,t.getY(),t.getZ()+3);
        t.launch(h.getLevel(),p);
        for(int i=0;i<9;i++) t.tick();
        h.assertTrue(e.getHealth()==20,"clear of a bare top");
        t.discard();
        var blade=top(h,C,0);
        blade.fit(new ItemStack(Tiansuluo.IRON_RING.get()));
        blade.launch(h.getLevel(),p);
        for(int i=0;i<9;i++) blade.tick();
        h.assertTrue(e.getHealth()<10,"steel ring catches off-axis enemy");
        h.succeed();
    }
    private static ItemStack enchanted(FakePlayer p) {
        tool(p,Tiansuluo.WHIP.get());
        var stack=p.getMainHandItem();
        for(var key:WhipMagic.REGISTRY.getEntries()) stack.enchant(key.get(),key.get().getMaxLevel());
        return stack;
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void hardware(GameTestHelper h) {
        RecipeGameTests.craft(h,Tiansuluo.FIRE_RING.get(),1,0,Items.BLAZE_ROD,Items.MAGMA_CREAM);
        RecipeGameTests.craft(h,Tiansuluo.SPRING.get(),1,0,Items.SLIME_BALL,Items.SLIME_BALL,Items.IRON_INGOT,Items.IRON_INGOT);
        RecipeGameTests.craft(h,Tiansuluo.BALLAST_RING.get(),1,0,Items.IRON_BLOCK,Items.CHAIN,Items.CHAIN);
        var p=player(h);
        var t=top(h,C,0);
        var menu=new TopMenu(4,p.getInventory(),t);
        for(int n=3;n<=5;n++) {
            p.getInventory().setItem(n,new ItemStack(TopMenu.part(n)));
            h.assertTrue(menu.clickMenuButton(p,n) && !menu.clickMenuButton(p,n),"install once "+n);
        }
        h.assertTrue(t.blade()==3 && t.weighted() && t.spring(),"three sockets");
        h.assertTrue(menu.clickMenuButton(p,24) && !t.weighted() && t.spring() && t.blade()==3,"independent removal");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void enchantments(GameTestHelper h) {
        var p=player(h);
        var stack=new ItemStack(Tiansuluo.WHIP.get());
        h.assertTrue(stack.isEnchantable() && net.minecraft.world.item.enchantment.Enchantments.UNBREAKING.canEnchant(stack)
            && net.minecraft.world.item.enchantment.Enchantments.MENDING.canEnchant(stack),"vanilla enchantments");
        for(var key:WhipMagic.REGISTRY.getEntries())
            h.assertTrue(key.get().canApplyAtEnchantingTable(stack) && !key.get().canEnchant(new ItemStack(Items.IRON_SWORD)),"whip only");
        h.assertTrue(WhipMagic.from(enchanted(p)).equals(new WhipMagic(5,3,3,3,3,1,3)),"seven levels");
        var v=SpinningTop.curve(new Vec3(0,0,1),new Vec3(4,0,0),3);
        h.assertTrue(v.x>.99 && Math.abs(v.length()-1)<.001,"curve preserves speed");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void sweep(GameTestHelper h) {
        var p=player(h);
        var stack=enchanted(p);
        var t=top(h,C,0);
        var friends=java.util.List.of(top(h,C.east(),0),top(h,C.west(),0),top(h,C.east(2),0));
        for(var f:friends) f.claim(p);
        var other=top(h,C.south(),0);
        TopTools.strike(p,HAND,t);
        h.assertTrue(stack.getDamageValue()==1 && other.spin()==0 && t.spin()==170,"one charge and ownership");
        for(var f:friends) h.assertTrue(f.spin()==170,"extra top");
        tool(p,Items.STICK);
        for(int i=0;i<10;i++) t.tick();
        h.assertTrue(t.spin()==165,"duration snapshot");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void platform(GameTestHelper h) {
        var p=player(h);
        for(int z=3;z<=10;z++) for(int y=0;y<=1;y++) h.setBlock(C.offset(0,y,z),Blocks.STONE);
        var t=top(h,C,0);
        double y=t.getY();
        t.fit(new ItemStack(Tiansuluo.SPRING.get()));
        t.launch(h.getLevel(),p);
        for(int i=0;i<12;i++) t.tick();
        h.assertTrue(t.getY()>y+1.95,"spring climbed two blocks "+(t.getY()-y));
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void inertia(GameTestHelper h) {
        var p=player(h);
        var a=top(h,C,0);
        var b=top(h,C.east(2),0);
        b.fit(new ItemStack(Tiansuluo.BALLAST_RING.get()));
        for(var t:java.util.List.of(a,b)) { t.launch(h.getLevel(),p); for(int i=0;i<10;i++) t.tick(); }
        h.assertTrue(b.impact(.4)>a.impact(.4) && b.getDeltaMovement().horizontalDistance()>a.getDeltaMovement().horizontalDistance(),"mass");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void hotBlade(GameTestHelper h) {
        var p=player(h); enchanted(p);
        var t=top(h,C,0);
        var e=h.spawn(EntityType.HUSK,C.south(2));
        t.fit(new ItemStack(Tiansuluo.FIRE_RING.get()));
        t.launch(h.getLevel(),p);
        for(int i=0;i<6;i++) t.tick();
        h.assertTrue(e.isOnFire(),"burn on contact");
        e.discard();
        t.setDeltaMovement(Vec3.ZERO);
        for(int i=0;i<80;i++) t.tick();
        h.assertTrue(t.overheated() && t.impact(.4)>10,"hot still deals impact");
        var tag=t.saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        var copy=top(h,C.east(),0);
        copy.load(tag);
        h.assertTrue(copy.overheated() && copy.blade()==3,"persist heat");
        for(int i=0;i<60;i++) copy.tick();
        h.assertTrue(!copy.overheated() && copy.spin()>80,"cooled and retained long spin");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void dizzyIsCosmetic(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,0);
        t.launch(h.getLevel(),p); t.launch(h.getLevel(),p);
        t.setDeltaMovement(Vec3.ZERO);
        for(int i=1;i<=262;i++) {
            t.tick();
            if(i==20 || i==40 || i==215 || i==262)
                h.assertTrue(t.dizzy()==(i==20?1:i==262?0:2),"eye stage "+i);
            h.assertTrue(t.spin()==Math.max(0,200-i),"unchanged spin");
        }
        h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,t.getBoundingBox().inflate(2)).isEmpty(),"no drops");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void ricochet(GameTestHelper h) {
        var p=player(h);
        p.setShiftKeyDown(true);
        for(int x=0;x<=2;x++) for(int y=0;y<3;y++) h.setBlock(C.offset(x,y,3),Blocks.STONE);
        var a=top(h,C,0);
        var b=top(h,C.east(2),0);
        a.launch(h.getLevel(),p);
        tool(p,Tiansuluo.WHIP.get());
        p.getMainHandItem().enchant(WhipMagic.REBOUND.get(),3);
        b.fit(new ItemStack(Tiansuluo.SPRING.get()));
        b.launch(h.getLevel(),p);
        for(int i=0;i<9;i++) { a.tick(); b.tick(); }
        h.assertTrue(a.getDeltaMovement().z<0 && b.getDeltaMovement().z<a.getDeltaMovement().z*1.18,"3-block wall, faster rebound");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="enhanced")
    public static void dizzyRecall(GameTestHelper h) {
        var p=player(h);
        var t=top(h,C,0);
        enchanted(p); t.launch(h.getLevel(),p);
        t.setDeltaMovement(Vec3.ZERO);
        for(int i=0;i<45;i++) t.tick();
        t.recall(p);
        for(int i=0;i<5;i++) t.tick();
        h.assertTrue(t.resting() && t.dizzy()==2,"recall preserves dizzy");
        t.launch(h.getLevel(),p); t.tick();
        h.assertTrue(t.spin()>=169 && t.dizzy()==0,"immediate relaunch");
        h.succeed();
    }
}
