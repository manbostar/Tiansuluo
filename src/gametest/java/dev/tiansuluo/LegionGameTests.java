package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class LegionGameTests {
    private static final BlockPos P=new BlockPos(15,2,15);
    private static FakePlayer player(GameTestHelper h) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"Challenger"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(P.south(5))));
        return p;
    }
    private static BigTiansuluoEntity boss(GameTestHelper h) {
        var boss=h.spawn(Tiansuluo.BIG.get(),P);
        boss.setPersistenceRequired();
        return boss;
    }
    @GameTest(template="flock",setupTicks=20,batch="feelings")
    public static void commanderMoods(GameTestHelper h) {
        var leader=boss(h);
        var p=player(h);
        h.runAfterDelay(3,()->{
            h.assertTrue(leader.mood()==BigTiansuluoEntity.Mood.SMILE || leader.mood()==BigTiansuluoEntity.Mood.LAUGH,
                "relaxed when alone");
            leader.alarm(p);
        });
        h.runAfterDelay(6,()->{
            h.assertTrue(leader.mood()==BigTiansuluoEntity.Mood.STERN,"stern on sight");
            leader.hurt(leader.damageSources().playerAttack(p),3);
            h.assertTrue(leader.mood()==BigTiansuluoEntity.Mood.ANGRY,"angry on hit");
            leader.setHealth(36);
        });
        h.runAfterDelay(9,()->{
            h.assertTrue(leader.mood()==BigTiansuluoEntity.Mood.CRY && leader.wearStage()==2,"45 percent tears");
            leader.setHealth(16);
        });
        h.runAfterDelay(12,()->{
            h.assertTrue(leader.mood()==BigTiansuluoEntity.Mood.SOB && leader.wearStage()==3,"20 percent wailing");
            h.assertTrue(leader.getTarget()==p,"damage expression does not drop target");
            leader.discard();
            h.succeed();
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="cotton")
    public static void oneCottonBurst(GameTestHelper h) {
        var w=h.getLevel();
        var leader=boss(h);
        var area=leader.getBoundingBox().inflate(10);
        var floor=h.absolutePos(P.below());
        var surface=w.getBlockState(floor);
        var sip=leader.damageSources().playerAttack(player(h));
        leader.hurt(sip,100);
        h.runAfterDelay(9,()->{
            h.assertTrue(!leader.isAlive() && leader.deathTime>0 && !leader.isRemoved(),"death animation");
            h.assertTrue(w.getEntitiesOfClass(Remains.class,area).isEmpty(),"no early burst");
        });
        h.runAfterDelay(24,()->{
            h.assertTrue(leader.isRemoved(),"vanilla cleanup");
            var parts=w.getEntitiesOfClass(Remains.class,area);
            h.assertTrue(parts.size()==1 && parts.get(0).kind()==Remains.Kind.BLAST,"one kickable head");
            var drops=w.getEntitiesOfClass(ItemEntity.class,area);
            int scraps=drops.stream().filter(i->i.getItem().is(Tiansuluo.FRAGMENT.get().asItem()))
                .mapToInt(i->i.getItem().getCount()).sum();
            h.assertTrue(scraps>=3 && scraps<=5,"only one blast worth of scraps "+scraps);
            for (var item:List.of(Tiansuluo.TOP_CORE.get(),Tiansuluo.WHIP_LEATHER.get()))
                h.assertTrue(drops.stream().filter(i->i.getItem().is(item)).mapToInt(i->i.getItem().getCount()).sum()==1,
                    "one original reward "+item);
            h.assertTrue(w.getBlockState(floor)==surface,"no block damage");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="orders")
    public static void lethalAlarmAndBoundary(GameTestHelper h) {
        var player=player(h);
        var sentry=h.spawn(Tiansuluo.MOB.get(),P.west());
        var recruit=h.spawn(Tiansuluo.MOB.get(),P.east(2));
        recruit.hurt(recruit.damageSources().generic(),1);
        h.assertTrue(recruit.isPanicking(),"panic fixture");
        var leader=boss(h);
        var edge=h.spawn(Tiansuluo.MOB.get(),P.east(3));
        var outside=h.spawn(Tiansuluo.MOB.get(),P.east(4));
        edge.setPos(leader.position().add(16,0,0));
        outside.setPos(leader.position().add(16,0,1));
        sentry.hurt(sentry.damageSources().playerAttack(player),30);
        h.assertTrue(leader.getTarget()==player && !sentry.isAlive(),"even lethal hits alert the leader");
        h.assertTrue(edge.getTarget()==player && outside.getTarget()==null,"sphere not cube");
        h.assertTrue(recruit.getTarget()==player && !recruit.isPanicking() &&
            recruit.face()==TiansuluoEntity.Face.ANGRY,"order interrupts fear");
        leader.discard();
        h.runAfterDelay(4,()->{
            h.assertTrue(recruit.getTarget()==null && recruit.combatPhase()==SquadGoal.Phase.FREE,"disband");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="maneuver",timeoutTicks=160)
    public static void circleAndBite(GameTestHelper h) {
        var leader=boss(h);
        leader.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        var target=h.spawn(EntityType.VILLAGER,P.south(7));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        var a=h.spawn(Tiansuluo.MOB.get(),P.west(6));
        var b=h.spawn(Tiansuluo.MOB.get(),P.east(6));
        leader.alarm(target);
        h.runAfterDelay(22,()->{
            h.assertTrue(a.combatPhase()==SquadGoal.Phase.RALLY && a.distanceTo(leader)<5 &&
                b.distanceTo(leader)<5,"rally near moving leader");
        });
        h.runAfterDelay(39,()->h.assertTrue(a.combatPhase()!=SquadGoal.Phase.RALLY &&
            a.combatPhase()!=SquadGoal.Phase.FREE,"periodic calls must not reset flanking"));
        h.runAfterDelay(52,()->{
            System.out.println("Wings: "+a.position()+" "+b.position()+" target "+target.position()+" leader "+leader.position());
            h.assertTrue((a.getX()-target.getX())*(b.getX()-target.getX())<0,"opposite sides "+a.position()+b.position()+target.position());
            // Keep the leader out of reach.
            leader.setPos(target.position().add(0,0,-12));
        });
        h.runAfterDelay(99,()->{
            leader.discard();
            h.assertTrue(target.getHealth()<20 && target.getHealth()>8,"bite damage "+target.getHealth()+" "+a.position()+b.position()+target.position()+a.combatPhase());
            h.succeed();
        });
    }

    private static void hammer(GameTestHelper h,int dodge) {
        var leader=boss(h);
        var target=h.spawn(EntityType.VILLAGER,P.south(2));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        leader.alarm(target);
        h.runAfterDelay(14,()->{
            h.assertTrue(leader.hammerAge()>=0 && target.getHealth()==20,"charge before damage");
            if (dodge==1) target.setPos(leader.position().add(2,0,0));
            if (dodge==2) for (int y=0;y<3;y++) h.setBlock(P.south().above(y),Blocks.STONE);
        });
        h.runAfterDelay(29,()->{
            leader.discard();
            if (dodge==0) h.assertTrue(target.getHealth()==8 && target.distanceTo(leader)>3,
                "hammer damage and knockback "+target.getHealth()+" / "+target.distanceTo(leader));
            else h.assertTrue(target.getHealth()==20,"sidestep or wall should stop hit");
            h.succeed();
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="headbutt")
    public static void chargedStrike(GameTestHelper h) { hammer(h,0); }
    @GameTest(template="flock",setupTicks=20,batch="evade")
    public static void sidestep(GameTestHelper h) { hammer(h,1); }
    @GameTest(template="flock",setupTicks=20,batch="cover")
    public static void cover(GameTestHelper h) { hammer(h,2); }

    @GameTest(template="flock",setupTicks=20,batch="tierloot")
    public static void loot(GameTestHelper h) {
        var p=player(h);
        int rugs=0;
        for (int i=0;i<48;i++) {
            var boss=boss(h);
            boss.hurt(boss.damageSources().playerAttack(p),500);
            var drops=h.getLevel().getEntitiesOfClass(ItemEntity.class,boss.getBoundingBox().inflate(2));
            for (var item:List.of(Tiansuluo.TOP_CORE.get(),Tiansuluo.WHIP_LEATHER.get()))
                h.assertTrue(drops.stream().filter(d->d.getItem().is(item)).mapToInt(d->d.getItem().getCount()).sum()==1,
                    "one "+item+" per kill");
            for (var drop:drops) {
                if (drop.getItem().is(Tiansuluo.RUG.get().asItem())) rugs++;
                drop.discard();
            }
            boss.discard();
        }
        h.assertTrue(rugs>0 && rugs<48,"bonus drop");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="roeLoot")
    public static void guaranteedLootSurvivesShot(GameTestHelper h) {
        var w=h.getLevel();
        var boss=boss(h);
        boss.setHealth(3);
        var shot=new RoeProjectileEntity(Tiansuluo.PROJECTILE.get(),w);
        shot.setOwner(player(h));
        shot.setPos(boss.position().add(0,.3,0));
        w.addFreshEntity(shot);
        shot.onHit(new EntityHitResult(boss,shot.position()));
        var items=w.getEntitiesOfClass(ItemEntity.class,boss.getBoundingBox().inflate(4),e->e.isAlive());
        for (var loot:List.of(Tiansuluo.TOP_CORE.get(),Tiansuluo.WHIP_LEATHER.get()))
            h.assertTrue(items.stream().anyMatch(i->i.getItem().is(loot)),"blast lost "+loot);
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="withdrawal")
    public static void outOfRangeOrdersExpire(GameTestHelper h) {
        var leader=boss(h);
        var target=player(h);
        var recruit=h.spawn(Tiansuluo.MOB.get(),P.west(3));
        leader.alarm(target);
        h.assertTrue(recruit.getTarget()==target,"fixture must start with live order");
        target.setPos(leader.position().add(29,0,0));
        h.runAfterDelay(4,()->{
            h.assertTrue(leader.getTarget()==null && recruit.getTarget()==null &&
                recruit.face()!=TiansuluoEntity.Face.ANGRY,"pursuit must end after escape");
            leader.discard();
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="rug")
    public static void carpet(GameTestHelper h) {
        var p=player(h);
        var w=h.getLevel();
        var pos=h.absolutePos(P);
        var rug=Tiansuluo.RUG.get();
        var stack=new ItemStack(rug,4);
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var hit=new BlockHitResult(Vec3.atCenterOf(pos.below()),Direction.UP,pos.below(),false);
        for (Direction facing:Direction.Plane.HORIZONTAL) {
            p.setYRot(facing.toYRot());
            var ctx=new BlockPlaceContext(p,InteractionHand.MAIN_HAND,stack,hit);
            var state=rug.getStateForPlacement(ctx);
            h.assertTrue(state.getValue(Trophy.FACING)==facing.getOpposite() && state.canSurvive(w,pos),"faces player");
            w.setBlockAndUpdate(pos,state);
            h.assertTrue(w.getBlockEntity(pos) instanceof Trophy.Display && state.getCollisionShape(w,pos).isEmpty(),"walkable");
            var drops=Block.getDrops(state,w,pos,w.getBlockEntity(pos));
            h.assertTrue(drops.size()==1 && drops.get(0).is(rug.asItem()),"recover rug");
            w.removeBlock(pos,false);
        }
        w.setBlockAndUpdate(pos,rug.defaultBlockState());
        w.removeBlock(pos.below(),false);
        h.assertTrue(w.isEmptyBlock(pos),"no floating rug");
        h.succeed();
    }
}
