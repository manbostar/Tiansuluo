package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public class PlushGameTests {
    static final BlockPos POS=new BlockPos(14,2,14);

    private static FakePlayer keeper(GameTestHelper h) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"DollKeeper"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(POS.north(2))));
        p.setOnGround(true);
        return p;
    }
    private static Remains head(GameTestHelper h,Remains.Kind kind) {
        var mob=h.spawn(Tiansuluo.MOB.get(),POS);
        Remains.scatter(h.getLevel(),mob,kind,new Vec3(0,0,1));
        mob.discard();
        var r=h.getLevel().getEntitiesOfClass(Remains.class,mob.getBoundingBox().inflate(3),
            e->e.kind()==kind).get(0);
        r.setPos(mob.position());
        r.setOnGround(true);
        return r;
    }

    @GameTest(template="flock",setupTicks=20,batch="pressure")
    public static void cryOnContact(GameTestHelper h) {
        var u=keeper(h);
        var r=head(h,Remains.Kind.CRAWL);
        var r2=head(h,Remains.Kind.CRAWL);
        var rolling=head(h,Remains.Kind.ROLL);
        var rec=new GunGameTests.Recorder();
        boolean saved=Tiansuluo.VOICES.get();
        MinecraftForge.EVENT_BUS.register(rec);
        try {
            Tiansuluo.VOICES.set(true);
            r.playerTouch(u);
            u.setPos(r.position().add(0,.75,0));
            r.playerTouch(u);
            u.setPos(r.position());
            u.getAbilities().flying=true;
            r.playerTouch(u);
            u.getAbilities().flying=false;
            rolling.playerTouch(u);
            h.assertTrue(rec.heard.isEmpty(),"not a step");
            r.playerTouch(u);
            h.assertTrue(rec.heard.equals(List.of("voice.press")) && r.isAlive(),"first step "+rec.heard);
            r2.playerTouch(u);
            h.assertTrue(rec.heard.size()==1,"shared quiet period");
            for(int i=1;i<=60;i++) {
                r.tickCount++;
                r.playerTouch(u);
                h.assertTrue(i<=9 || r.compression(0)==0,"held contact must not pulse repeatedly");
            }
            r.setPos(r.position().add(12,0,0));u.setPos(r.position());
            Tiansuluo.VOICES.set(false);
            r.tickCount+=12;
            r.playerTouch(u);
            h.assertTrue(rec.heard.size()==1,"muted step");
        } finally {
            Tiansuluo.VOICES.set(saved);
            MinecraftForge.EVENT_BUS.unregister(rec);
        }
        h.succeed();
    }

    @GameTest(template="flock",setupTicks=20,batch="steps",timeoutTicks=275)
    public static void repeatAndStop(GameTestHelper h) {
        var r=head(h,Remains.Kind.CRAWL);
        var u=keeper(h);
        h.runAfterDelay(43,()->{ u.setPos(r.position()); r.playerTouch(u); });
        h.runAfterDelay(87,()->{
            var rec=new GunGameTests.Recorder();
            MinecraftForge.EVENT_BUS.register(rec);
            try {
                u.setPos(r.position()); r.playerTouch(u);
                h.assertTrue(rec.heard.equals(List.of("voice.press")),"stepping again after a gap");
            } finally { MinecraftForge.EVENT_BUS.unregister(rec); }
        });
        h.runAfterDelay(243,()->{
            u.setPos(r.position()); r.playerTouch(u);
            h.assertTrue(r.isAlive() && !r.crawling() && r.compression(1)==0,"still head");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="scrapDrops")
    public static void fragmentLoot(GameTestHelper h) {
        var w=h.getLevel();
        var ds=w.damageSources();
        var rule=w.getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        boolean old=rule.get();
        try {
            for (int i=0;i<5;i++) {
                rule.set(i!=4,w.getServer());
                var m=h.spawn(Tiansuluo.MOB.get(),POS);
                var cause=switch(i) {
                    case 1 -> ds.explosion(null,null);
                    case 2 -> ds.inFire();
                    case 3 -> ds.genericKill();
                    default -> ds.generic();
                };
                m.hurt(cause,22);
                m.die(cause);
                var drops=w.getEntitiesOfClass(ItemEntity.class,m.getBoundingBox().inflate(3),
                    e->e.isAlive() && e.getItem().is(Tiansuluo.FRAGMENT.get().asItem()));
                int count=drops.stream().mapToInt(d->d.getItem().getCount()).sum();
                h.assertTrue(drops.size()<=1 && (i==0 ? count>=1 && count<=2 : i==1 ?
                    count>=3 && count<=5 : count==0),"wrong fragment roll "+i+" got "+count);
                drops.forEach(ItemEntity::discard);
            }
        } finally {rule.set(old,w.getServer());}
        h.succeed();
    }

    @GameTest(template="flock",setupTicks=20,batch="scrapForms")
    public static void sameStackSixShapes(GameTestHelper h) {
        var u=keeper(h);
        var pos=h.absolutePos(POS);
        var w=h.getLevel();
        var fragment=Tiansuluo.FRAGMENT.get();
        var stack=new ItemStack(fragment,64);
        u.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var hit=new BlockHitResult(Vec3.atCenterOf(pos.below()),Direction.UP,pos.below(),false);
        var c=new BlockPlaceContext(u,InteractionHand.MAIN_HAND,stack,hit);
        var cuts=new HashSet<Integer>();
        h.assertTrue(stack.getMaxStackSize()==64,"64 fragments per stack");
        for (int i=0;i<128;i++) {
            var state=fragment.getStateForPlacement(c);
            if (!cuts.add(state.getValue(Trophy.Fragment.CUT))) continue;
            w.setBlockAndUpdate(pos,state);
            var be=w.getBlockEntity(pos);
            h.assertTrue(be instanceof Trophy.Display && be.getBlockState()==state,"placed cut");
            var drops=Block.getDrops(state,w,pos,be);
            h.assertTrue(drops.size()==1 && drops.get(0).getCount()==1 &&
                ItemStack.isSameItemSameTags(drops.get(0),stack),"all cuts stack");
            w.removeBlock(pos,false);
        }
        h.assertTrue(cuts.size()==6,"all six cuts available");
        var a=fragment.asItem();
        RecipeGameTests.craft(h,Tiansuluo.STATUE.get().asItem(),1,0,a,a,a,a,a,a,a,a,a);
        h.succeed();
    }

    @GameTest(template="flock",setupTicks=20,batch="scrapBlast")
    public static void roeImpact(GameTestHelper h) {
        var w=h.getLevel();
        var m=h.spawn(Tiansuluo.MOB.get(),POS);
        m.setHealth(2);
        var projectile=new RoeProjectileEntity(Tiansuluo.PROJECTILE.get(),w);
        projectile.setPos(m.position().add(0,.3,0));
        w.addFreshEntity(projectile);
        projectile.onHit(new EntityHitResult(m,projectile.position()));
        var items=w.getEntitiesOfClass(ItemEntity.class,m.getBoundingBox().inflate(3),
            e->e.isAlive() && e.getItem().is(Tiansuluo.FRAGMENT.get().asItem()));
        h.assertTrue(items.size()==1 && items.get(0).getItem().getCount()>=3,"collectible after impact");
        var pos=h.absolutePos(POS.east(6));
        w.setBlockAndUpdate(pos,Tiansuluo.STATUE.get().defaultBlockState());
        var shot=new RoeProjectileEntity(Tiansuluo.PROJECTILE.get(),w);
        shot.setPos(Vec3.atCenterOf(pos).add(0,0,-.32));
        w.addFreshEntity(shot);
        var rec=new GunGameTests.Recorder();
        MinecraftForge.EVENT_BUS.register(rec);
        try {
            shot.onHit(new BlockHitResult(shot.position(),Direction.NORTH,pos,false));
            h.assertTrue(w.getBlockState(pos).is(Tiansuluo.STATUE.get()) &&
                rec.heard.contains("block.doll.tap"),"statue reacts and survives");
        } finally { MinecraftForge.EVENT_BUS.unregister(rec); }
        h.succeed();
    }

    @GameTest(template="flock",setupTicks=20,batch="plush")
    public static void punchAndPack(GameTestHelper h) {
        var w=h.getLevel();
        var pos=h.absolutePos(POS);
        var u=keeper(h);
        var block=Tiansuluo.STATUE.get();
        var state=block.defaultBlockState();
        w.setBlockAndUpdate(pos,state);
        var display=w.getBlockEntity(pos);
        boolean saved=Tiansuluo.VOICES.get();
        var rec=new GunGameTests.Recorder();
        MinecraftForge.EVENT_BUS.register(rec);
        try {
            Tiansuluo.VOICES.set(true);
            h.assertTrue(state.getDestroyProgress(u,w,pos)==0,"no mining progress");
            for (var mode:List.of(GameType.SURVIVAL,GameType.CREATIVE)) {
                u.gameMode.changeGameModeForPlayer(mode);
                for (int i=0;i<100;i++)
                    u.gameMode.handleBlockBreakAction(pos,Action.START_DESTROY_BLOCK,Direction.NORTH,w.getMaxBuildHeight(),i);
                h.assertTrue(w.getBlockState(pos)==state && w.getBlockEntity(pos)==display,"unchanged "+mode);
            }
            h.assertTrue(rec.heard.equals(List.of("block.doll.tap","voice.squeeze")),"noise throttle "+rec.heard);
            Tiansuluo.VOICES.set(false);
            var other=pos.east();
            w.setBlockAndUpdate(other,state);
            u.gameMode.handleBlockBreakAction(other,Action.START_DESTROY_BLOCK,Direction.NORTH,w.getMaxBuildHeight(),1);
            h.assertTrue(rec.heard.equals(List.of("block.doll.tap","voice.squeeze","block.doll.tap")),"mute speech only");
            u.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.NORTH,pos,false);
            state.use(w,u,InteractionHand.MAIN_HAND,hit);
            h.assertTrue(w.getBlockState(pos)==state,"no accidental pickup");
            u.setShiftKeyDown(true);
            state.use(w,u,InteractionHand.MAIN_HAND,hit);
            state.use(w,u,InteractionHand.MAIN_HAND,hit);
            h.assertTrue(w.isEmptyBlock(pos) && u.getInventory().countItem(block.asItem())==1,"pack exactly once");
        } finally {
            Tiansuluo.VOICES.set(saved);
            MinecraftForge.EVENT_BUS.unregister(rec);
        }
        h.succeed();
    }
}
