package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class NurseryGameTests {
    private static final BlockPos C=new BlockPos(15,2,15);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    private static FakePlayer farmer(GameTestHelper h) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"Farmer"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(C.south(2))));
        return p;
    }
    @GameTest(template="flock",setupTicks=20,batch="nursery")
    public static void strictFeetAndReload(GameTestHelper h) {
        var b=h.spawn(Tiansuluo.BIG.get(),C);
        b.setHealth(40); b.plush().checkBoss();
        h.assertTrue(b.plush().lost()==0,"exactly half still has both feet");
        b.setHealth(39.9f); b.plush().checkBoss();
        h.assertTrue(b.plush().lost()==1 && b.getAttributeValue(Attributes.MOVEMENT_SPEED)<.12,"below half limps");
        b.setHealth(12); b.plush().checkBoss();
        h.assertTrue(b.plush().lost()==1,"exactly 15% retains one");
        b.setHealth(11.9f); b.plush().checkBoss();
        h.assertTrue(b.plush().lost()==2 && b.isEffectiveAi(),"below 15% crawls");
        b.setHealth(80);
        var tag=new CompoundTag(); b.addAdditionalSaveData(tag);
        var copy=Tiansuluo.BIG.get().create(h.getLevel()); copy.readAdditionalSaveData(tag);
        double speed=copy.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.assertTrue(copy.plush().lost()==2 && speed>0 && speed<.04,"no regeneration after reload");
        b.discard();h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="nursery")
    public static void hatchAndGrow(GameTestHelper h) {
        var w=h.getLevel(); var p=farmer(h);
        p.setItemInHand(HAND,new ItemStack(Tiansuluo.EGG.get(),2));
        var pos=h.absolutePos(C.below());
        var ctx=new UseOnContext(p,HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos.above()),Direction.UP,pos,false));
        h.assertTrue(p.getMainHandItem().useOn(ctx).consumesAction(),"egg placed on grass");
        var box=new AABB(pos).inflate(6);
        var shell=w.getEntitiesOfClass(EggBall.class,box).get(0);
        h.assertTrue(shell.resting() && shell.remaining()==1200 && p.getMainHandItem().getCount()==1,"one minute");
        shell.place(w.getGameTime()+4);
        h.runAfterDelay(10,()->{
            var babies=w.getEntitiesOfClass(TiansuluoEntity.class,box);
            h.assertTrue(shell.isRemoved() && babies.size()==1,"one hatch, no duplicates");
            var m=babies.get(0);
            h.assertTrue(m.isBaby() && m.getMaxHealth()==4 && m.getAge()<=-23990,"baby health and duration");
            p.setItemInHand(HAND,new ItemStack(Items.COOKED_SALMON));
            m.mobInteract(p,HAND);
            h.assertTrue(m.getAge()>-21610 && m.getAge()<=-21580,"food accelerates growth");
            m.setAge(-1);
            h.runAfterDelay(2,()->{
                h.assertTrue(!m.isBaby() && m.getMaxHealth()==12,"adult growth");
                m.discard(); h.succeed();
            });
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="nursery")
    public static void manualLaying(GameTestHelper h) {
        var m=h.spawn(Tiansuluo.MOB.get(),C); m.setNoAi(true);
        var p=farmer(h);
        p.setItemInHand(HAND,new ItemStack(Items.BAKED_POTATO,3));
        h.assertTrue(m.mobInteract(p,HAND).consumesAction(),"food accepted");
        h.assertTrue(!m.mobInteract(p,HAND).consumesAction() && p.getMainHandItem().getCount()==2,"no repeat");
        var tag=new CompoundTag(); m.addAdditionalSaveData(tag);
        h.assertTrue(tag.getLong("NextFeed")-tag.getLong("LayAt")==4800,"four minute cooldown");
        m.readAdditionalSaveData(tag);
        var box=m.getBoundingBox().inflate(10);
        long start=h.getLevel().getGameTime();
        h.assertTrue(tag.getLong("LayAt")==start+60,"three-second deadline");
        var old=h.getLevel().getEntitiesOfClass(ItemEntity.class,box).stream().map(Entity::getUUID).toList();
        java.util.function.IntSupplier count=()->h.getLevel().getEntitiesOfClass(ItemEntity.class,box).stream()
            .filter(i->!old.contains(i.getUUID()) && i.getItem().is(Tiansuluo.EGG.get()))
            .mapToInt(i->i.getItem().getCount()).sum();
        h.runAfterDelay(45,()->{
            var saved=new CompoundTag();
            m.addAdditionalSaveData(saved);
            h.assertTrue(saved.getLong("LayAt")==start+60 && count.getAsInt()==0,"no early roe");
        });
        h.runAfterDelay(68,()->{
            int n=count.getAsInt();
            h.assertTrue(n>=1 && n<=2 && m.mobInteract(p,HAND).consumesAction() && m.fatness()==2,"can feed during laying cooldown");
            var after=new CompoundTag(); m.addAdditionalSaveData(after);
            h.assertTrue(after.getLong("NextFeed")==tag.getLong("NextFeed") && after.getLong("LayAt")==0,"no extra clutch");
            m.discard(); h.succeed();
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="nursery")
    public static void shockBreaksWindup(GameTestHelper h) {
        var b=h.spawn(Tiansuluo.BIG.get(),C);
        var p=farmer(h); b.alarm(p);
        p.setItemInHand(HAND,new ItemStack(Tiansuluo.PROD.get()));
        h.runAfterDelay(9,()->{
            h.assertTrue(b.hammerAge()>=0,"boss winding up");
            b.mobInteract(p,HAND);
            h.assertTrue(b.hammerAge()==-1 && b.plush().shocked() && !b.isEffectiveAi(),"stun interrupts");
            h.assertTrue(p.getMainHandItem().getDamageValue()==1 && p.getCooldowns().isOnCooldown(Tiansuluo.PROD.get()),"cost and cooldown");
        });
        h.runAfterDelay(76,()->h.assertTrue(b.plush().shocked() && p.getHealth()==20,"no late impact"));
        h.runAfterDelay(83,()->{ h.assertTrue(!b.plush().shocked() && b.isEffectiveAi(),"recovery"); b.discard();h.succeed(); });
    }
    @GameTest(template="flock",setupTicks=20,batch="nursery")
    public static void kinCounterAndSword(GameTestHelper h) {
        var m=h.spawn(Tiansuluo.MOB.get(),C);
        var p=farmer(h);
        var a=new ItemStack(Tiansuluo.SWORD.get()); var b=a.copy();
        long t=h.getLevel().getGameTime();
        for (int i=1;i<=5;i++) {
            a.getItem().hurtEnemy(a,m,p);
            h.assertTrue(LivingSword.grief(a,t)==i,"sword progression");
        }
        h.assertTrue(m.getDeltaMovement().horizontalDistance()>2,"launch impulse");
        h.assertTrue(LivingSword.grief(b,t)==0 && LivingSword.grief(a,t+299)==5
            && LivingSword.grief(a,t+300)==4 && LivingSword.grief(a,t+380)==0,"stack isolation and calming");
        m.discard();h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="nursery")
    public static void gentleHands(GameTestHelper h) {
        var m=h.spawn(Tiansuluo.MOB.get(),C);
        var p=farmer(h); m.setHealth(.5f);
        var evt=new net.minecraftforge.event.entity.player.AttackEntityEvent(p,m);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(evt);
        h.assertTrue(evt.isCanceled() && m.getHealth()==.5f,"unarmed hit cannot kill");
        m.plush().lose(2);
        h.assertTrue(!m.isEffectiveAi() && m.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,"small wriggles only");
        p.setItemInHand(HAND,new ItemStack(Tiansuluo.PROD.get()));
        var boss=h.spawn(Tiansuluo.BIG.get(),C.east(1));
        var tap=new net.minecraftforge.event.entity.player.AttackEntityEvent(p,boss);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(tap);
        h.assertTrue(tap.isCanceled() && boss.plush().shocked() && boss.getHealth()==78,"left prod hits once");
        boss.discard();m.discard();h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="nursery")
    public static void rebellionOnMaturity(GameTestHelper h) {
        var w=h.getLevel();
        var m=h.spawn(Tiansuluo.MOB.get(),C);
        var adult=h.spawn(Tiansuluo.MOB.get(),C.east(3));
        var young=h.spawn(Tiansuluo.MOB.get(),C.west(3));
        young.hatch(); m.hatch();
        long seed=0;
        var r=net.minecraft.util.RandomSource.create();
        do { r.setSeed(++seed); } while(r.nextInt(50)!=0);
        m.getRandom().setSeed(seed); m.setAge(0);
        var box=m.getBoundingBox().inflate(10);
        h.runAfterDelay(24,()->{
            var bosses=w.getEntitiesOfClass(BigTiansuluoEntity.class,box);
            h.assertTrue(m.isRemoved() && bosses.size()==1,"grown baby replaced by one leader");
            var boss=bosses.get(0);
            h.assertTrue(boss.getTarget()==null && adult.getTarget()==null,"peaceful promotion carries no target");
            var p=farmer(h); boss.alarm(p);
            h.assertTrue(boss.isPersistenceRequired() && adult.getTarget()==p && young.getTarget()==null,"adult joins, baby stays out");
            boss.discard();adult.discard();young.discard();h.succeed();
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="nursery")
    public static void originAndTrades(GameTestHelper h) {
        var w=h.getLevel(); var m=h.spawn(Tiansuluo.MOB.get(),C);
        m.finalizeSpawn(w,w.getCurrentDifficultyAt(m.blockPosition()),MobSpawnType.NATURAL,null,null);
        var tag=new CompoundTag(); m.addAdditionalSaveData(tag);
        h.assertTrue(tag.getBoolean("Wild") && !m.isBaby(),"natural group origin");
        var infant=Tiansuluo.MOB.get().create(w);
        infant.hatch(); infant.setHealth(2);
        var data=new CompoundTag(); infant.addAdditionalSaveData(data);
        var copy=Tiansuluo.MOB.get().create(w);copy.readAdditionalSaveData(data);
        h.assertTrue(!data.getBoolean("Wild") && copy.getHealth()==2 && copy.isBaby(),"baby save does not heal or grant rare loot");
        for (var profession:List.of(net.minecraft.world.entity.npc.VillagerProfession.BUTCHER,net.minecraft.world.entity.npc.VillagerProfession.LEATHERWORKER)) {
            var trades=new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<List<net.minecraft.world.entity.npc.VillagerTrades.ItemListing>>();
            trades.put(1,new ArrayList<>()); trades.put(2,new ArrayList<>());
            Nursery.trades(new net.minecraftforge.event.village.VillagerTradesEvent(trades,profession));
            for (int level=1;level<=2;level++) {
                var offer=trades.get(level).get(0).getOffer(m,w.random);
                h.assertTrue(offer.getResult().is(Items.EMERALD) && !offer.getCostA().isEmpty(),"valid purchase");
            }
        }
        m.discard();h.succeed();
    }
}
