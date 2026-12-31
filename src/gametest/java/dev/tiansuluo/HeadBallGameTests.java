package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public class HeadBallGameTests {
    private static final BlockPos START=new BlockPos(11,2,12);

    private static FakePlayer player(GameTestHelper h,Remains r) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"Kicker"));
        p.setPos(r.position().add(-.42,0,0));
        p.setYRot(-90);
        p.setOnGround(true);
        return p;
    }
    // Provide a solid level lane even where the generated terrain falls away.
    private static void lane(GameTestHelper h) {
        var w=h.getLevel();
        for (int x=-2;x<=12;x++) for (int z=-1;z<=4;z++) {
            var base=h.absolutePos(START.offset(x,0,z));
            w.setBlockAndUpdate(base.below(),Blocks.STONE.defaultBlockState());
            for (int y=0;y<3;y++) w.setBlockAndUpdate(base.above(y),Blocks.AIR.defaultBlockState());
        }
    }
    private static Remains head(GameTestHelper h,BlockPos pos,Remains.Kind k) {
        var m=h.spawn(Tiansuluo.MOB.get(),pos);
        Remains.scatter(h.getLevel(),m,k,new Vec3(0,0,1));
        m.discard();
        var r=h.getLevel().getEntitiesOfClass(Remains.class,new AABB(h.absolutePos(pos)).inflate(.45),
            e->e.kind()==k).get(0);
        r.setPos(Vec3.atBottomCenterOf(h.absolutePos(pos)));
        r.setDeltaMovement(Vec3.ZERO);
        r.setOnGround(true);
        return r;
    }

    @GameTest(template="flock",setupTicks=20,batch="footPass")
    public static void walkAndSprint(GameTestHelper h) {
        lane(h);
        var slow=head(h,START,Remains.Kind.ROLL);
        var fast=head(h,START.south(3),Remains.Kind.BLAST);
        var a=player(h,slow);
        var b=player(h,fast);
        b.setSprinting(true);
        double x=slow.getX();
        slow.playerTouch(a);
        fast.playerTouch(b);
        h.assertTrue(slow.isPushable() && slow.getDeltaMovement().x>.15 &&
            fast.getDeltaMovement().x>slow.getDeltaMovement().x*1.7,"different passes");
        h.runAfterDelay(5,()->{
            h.assertTrue(fast.getY()>slow.getY()+.25,"higher arc on sprint");
            h.assertTrue(Math.abs(fast.rotation(1).z)>.02,"side pass rotates around Z");
        });
        h.runAfterDelay(66,()->{
            double shortPass=slow.getX()-x,longPass=fast.getX()-x;
            h.assertTrue(shortPass>1 && shortPass<4 && longPass>6 && longPass<13,
                "distances "+shortPass+" and "+longPass);
            h.assertTrue(fast.onGround() && fast.getDeltaMovement().lengthSqr()<.0005,"rolls to rest");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="ballWall")
    public static void bankShot(GameTestHelper h) {
        lane(h);
        var r=head(h,START,Remains.Kind.ROLL);
        var u=player(h,r);
        var wall=h.absolutePos(START.east(3));
        for (int i=0;i<3;i++) h.getLevel().setBlockAndUpdate(wall.above(i),Blocks.STONE.defaultBlockState());
        r.hurt(u.damageSources().playerAttack(u),1);
        h.runAfterDelay(9,()->{
            h.assertTrue(r.isAlive() && r.getX()<wall.getX()-.19 && r.getDeltaMovement().x<-.08,
                "should rebound from wall "+r.getDeltaMovement());
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="ballPass")
    public static void transferMomentum(GameTestHelper h) {
        lane(h);
        var a=head(h,START,Remains.Kind.ROLL);
        var b=head(h,START.east(),Remains.Kind.BLAST);
        var start=b.position();
        a.setDeltaMovement(.51,0,0);
        h.runAfterDelay(5,()->{
            h.assertTrue(b.getX()>start.x+.32 && b.getX()>a.getX()+.35,
                "target must move ahead of striker "+a.position()+" "+b.position());
            h.assertTrue(a.getDeltaMovement().lengthSqr()+b.getDeltaMovement().lengthSqr()<.51*.51,
                "collision must dissipate energy");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="ballStop")
    public static void safePickupAndContact(GameTestHelper h) {
        lane(h);
        var r=head(h,START,Remains.Kind.ROLL);
        var u=player(h,r);
        u.setShiftKeyDown(true);
        r.playerTouch(u);
        u.setShiftKeyDown(false);
        u.getAbilities().flying=true;
        r.playerTouch(u);
        u.getAbilities().flying=false;
        u.setPos(r.position().add(-.65,0,0));
        r.playerTouch(u);
        h.assertTrue(r.getDeltaMovement().lengthSqr()==0,"near miss, sneak and flight");
        u.setPos(r.position().add(-.42,0,0));
        r.setDeltaMovement(-.28,0,0);
        r.playerTouch(u);
        h.assertTrue(r.getDeltaMovement().x>0 && r.getDeltaMovement().x<.28,"foot saves incoming ball");
        r.setDeltaMovement(Vec3.ZERO);
        r.playerTouch(u);
        h.assertTrue(r.getDeltaMovement().lengthSqr()==0,"no overlap spam");
        h.runAfterDelay(14,()->{
            u.setShiftKeyDown(true);
            r.interact(u,InteractionHand.MAIN_HAND);
            r.interact(u,InteractionHand.MAIN_HAND);
            h.assertTrue(r.isRemoved() && u.getInventory().countItem(Tiansuluo.HEAD.get().asItem())==1,"collect once");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="ballCrawl",timeoutTicks=335)
    public static void squeezeKickRecover(GameTestHelper h) {
        lane(h);
        var r=head(h,START,Remains.Kind.CRAWL);
        var u=player(h,r);
        r.playerTouch(u);
        h.assertTrue(r.compression(1)>0 && r.getDeltaMovement().lengthSqr()==0,"still squeezes");
        h.runAfterDelay(65,()->{
            var before=r.position();
            u.setPos(before.add(-.4,0,0));
            u.setSprinting(true);
            r.playerTouch(u);
            h.assertTrue(r.compression(1)>0 && r.getDeltaMovement().x>.4,"cry and kick");
            h.runAfterDelay(10,()->h.assertTrue(r.getX()>before.x+3,"crawl must not cancel impulse"));
        });
        h.runAfterDelay(138,()->{
            h.assertTrue(r.crawling() && Math.abs(r.rotation(1).w)>.99,"upright after landing");
            var here=r.position();
            h.runAfterDelay(36,()->h.assertTrue(r.getZ()>here.z+.09,"wriggling again"));
        });
        h.runAfterDelay(305,()->{
            h.assertTrue(!r.crawling() && r.isAlive() && r.lifetime()==665,"kick extends play, not crying");
            u.setPos(r.position().add(-.4,0,0));
            r.hurt(u.damageSources().playerAttack(u),1);
            h.assertTrue(r.getDeltaMovement().x>.4,"can still kick after crying stops");
            u.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            r.hurt(u.damageSources().playerAttack(u),5);
            h.assertTrue(r.isRemoved(),"weapon still breaks head");
            h.succeed();
        });
    }
}
