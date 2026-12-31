package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import static dev.tiansuluo.Remains.Kind.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public class RemainsGameTests {
    private static final BlockPos POS=new BlockPos(14,2,14);
    private static TiansuluoEntity mob(GameTestHelper h) {
        var m=h.spawn(Tiansuluo.MOB.get(),POS);
        m.setNoAi(true);
        return m;
    }
    private static FakePlayer user(GameTestHelper h) {
        var u=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"ToyKeeper"));
        u.setPos(Vec3.atCenterOf(h.absolutePos(POS.north(2))));
        return u;
    }
    private static List<Remains> pieces(GameTestHelper h){
        return h.getLevel().getEntitiesOfClass(Remains.class,new net.minecraft.world.phys.AABB(h.absolutePos(POS)).inflate(15),Remains::isAlive);
    }
    private static Remains get(GameTestHelper h,Remains.Kind k) {
        return pieces(h).stream().filter(p->p.kind()==k).findFirst().orElseThrow(()->new AssertionError("missing "+k));
    }

    @GameTest(template="flock",setupTicks=20,batch="wear")
    public static void wearStages(GameTestHelper h){
        var m=mob(h);
        float[] hp={12,9,8.99f,6,5.99f,3.6f,3,11};
        int[] stages={0,0,1,1,2,2,3,0};
        for(int i=0;i<hp.length;i++){
            m.setHealth(hp[i]);
            h.assertTrue(m.wearStage()==stages[i],"stage "+hp[i]+" got "+m.wearStage());
        }
        h.succeed();
    }

    @GameTest(template="flock",setupTicks=20,batch="sources")
    public static void lethalSources(GameTestHelper h){
        var ds=h.getLevel().damageSources();
        var u=user(h);
        var projectile=new RoeProjectileEntity(h.getLevel(),u);
        h.assertTrue(Remains.choose(ds.playerAttack(u),false,8,.06f)==CRAWL,"special");
        h.assertTrue(Remains.choose(ds.playerAttack(u),false,8,.9f)==ROLL,"heavy");
        h.assertTrue(Remains.choose(ds.playerAttack(u),false,3,.9f)==SHELL,"light");
        var sources=List.of(ds.generic(),ds.generic(),ds.inFire(),ds.fall(),ds.drown(),ds.explosion(null,null),ds.thrown(projectile,u));
        var expected=List.of(SHELL,ROLL,CHAR,FLAT,FLOAT,BLAST,BLAST);
        for(int i=0;i<sources.size();i++){
            var m=mob(h);
            m.setHealth(2);
            m.hurt(sources.get(i),i==0?4:20);
            get(h,expected.get(i));
            int count=pieces(h).size();
            h.assertTrue(count==(i==1?2:1),"one set of remains for "+i+" got "+count);
            m.die(sources.get(i));
            h.assertTrue(pieces(h).size()==count,"no double spawn");
            pieces(h).forEach(Remains::discard);
        }
        h.succeed();
    }

    @GameTest(template="flock",setupTicks=20,batch="capacity")
    public static void capAndFlock(GameTestHelper h){
        h.assertTrue(h.getLevel().isPositionEntityTicking(h.absolutePos(POS)), "test arena must be ticking");
        for(int i=0;i<22;i++) {
            var m=mob(h);
            m.hurt(m.damageSources().generic(),18);
            m.discard();
        }
        h.assertTrue(pieces(h).size()==Remains.LIMIT,"12-piece cap: "+pieces(h).size());
        var survivor=mob(h);
        survivor.setHealth(3);
        h.runAfterDelay(4,()->{
            h.assertTrue(survivor.isBegging(),"scraps are not witnesses, hp="+survivor.getHealth()+" pos="+survivor.position()+" age="+survivor.tickCount);
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="ragKick")
    public static void kickTakeAndPlace(GameTestHelper h){
        var m=mob(h);
        m.hurt(m.damageSources().generic(),15);
        var head=get(h,ROLL);
        var u=user(h);
        h.runAfterDelay(24,()->{
            h.assertTrue(head.position().distanceTo(m.position())>1,"head rolls forward");
            h.assertTrue(head.hurt(head.damageSources().playerAttack(u),1) && head.getDeltaMovement().y>0 && head.isAlive(),"kick");
            u.setShiftKeyDown(true);
            h.assertTrue(head.interact(u,InteractionHand.MAIN_HAND).consumesAction(),"take remains");
            head.interact(u,InteractionHand.MAIN_HAND);
            h.assertTrue(u.getInventory().countItem(Tiansuluo.HEAD.get().asItem())==1,"no duplicates");
            for (var trophy:List.of(Tiansuluo.HEAD.get(),Tiansuluo.SHELL.get(),Tiansuluo.MAT.get())) {
                var pos=h.absolutePos(POS.east(3));
                h.getLevel().setBlockAndUpdate(pos,trophy.defaultBlockState());
                h.assertTrue(h.getLevel().getBlockEntity(pos) instanceof Trophy.Display,"display");
                h.getLevel().destroyBlock(pos,true);
                h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(.5),
                    item->item.getItem().is(trophy.asItem())).size()==1,"display drops its item");
            }
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="slowHead",timeoutTicks=335)
    public static void crawlLifeCycle(GameTestHelper h) {
        var m=mob(h);
        Remains.scatter(h.getLevel(),m,CRAWL,new Vec3(0,0,1));
        m.discard();
        var head=get(h,CRAWL);
        h.runAfterDelay(65,()->{
            h.assertTrue(head.crawling(),"wriggle");
            var start=head.position();
            // Obstacles can turn the head while it is bouncing. Check progress along its actual heading.
            var heading=Vec3.directionFromRotation(0,head.getYRot());
            h.runAfterDelay(115,()->h.assertTrue(head.position().subtract(start).dot(heading)>.8,
                "crawl did not move along its heading "+heading+" from "+start+" to "+head.position()));
        });
        h.runAfterDelay(243,()->h.assertTrue(!head.crawling() && head.isAlive(),"eyes off and waiting for pickup"));
        h.runAfterDelay(305,()->{
            h.assertTrue(head.isRemoved() && get(h,HUSK).isAlive(),"head expired before shell");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="finish")
    public static void oneHitAndLootRule(GameTestHelper h) {
        var world=h.getLevel();
        var rule=world.getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        boolean old=rule.get();
        try {
            rule.set(false,world.getServer());
            var m=mob(h);
            for(var kind:List.of(CRAWL,CHAR)) {
                Remains.scatter(world,m,kind,new Vec3(1,0,0));
                var r=get(h,kind);
                h.assertTrue(r.hurt(m.damageSources().generic(),1) && r.isRemoved(),"one hit "+kind);
                h.assertTrue(!r.hurt(m.damageSources().generic(),1),"already gone");
            }
            var u=user(h);
            u.setShiftKeyDown(true);
            var husk=get(h,HUSK);
            h.assertTrue(!husk.interact(u,InteractionHand.MAIN_HAND).consumesAction(),"no free drops");
            h.succeed();
        } finally {rule.set(old,world.getServer());}
    }

    @GameTest(template="flock",setupTicks=20,batch="waterFloat",timeoutTicks=640)
    public static void buoyancyAndExpiry(GameTestHelper h) {
        var w=h.getLevel();
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=0;y<3;y++)
            w.setBlockAndUpdate(h.absolutePos(POS.offset(x,y,z)),Blocks.WATER.defaultBlockState());
        var m=mob(h);
        m.hurt(m.damageSources().drown(),30);
        var wet=get(h,FLOAT);
        double surface=h.absolutePos(POS).getY()+3;
        h.runAfterDelay(115,()->h.assertTrue(Math.abs(wet.getY()-surface)<.46,"float "+wet.position()+" surface="+surface));
        h.runAfterDelay(607,()->{
            h.assertTrue(wet.isRemoved(),"temporary pieces expire");
            h.succeed();
        });
    }
}
