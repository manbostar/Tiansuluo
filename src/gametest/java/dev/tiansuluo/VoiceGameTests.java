package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public class VoiceGameTests {
    // A 12-block radius around every subject must fit inside its own test area.
    private static BlockPos center(int x,int z) { return new BlockPos(x+11,2,z+11); }

    private static TiansuluoEntity mob(GameTestHelper h, int x) {
        var mob=h.spawn(Tiansuluo.MOB.get(),center(x,3));
        mob.setNoAi(true);
        mob.setNoGravity(true);
        return mob;
    }

    private static String describe(TiansuluoEntity m) {
        return " mob="+m.getId()+" pos="+m.position()+" hp="+m.getHealth()+" alive="+m.isAlive()
            +" lastDamage="+m.getLastDamageSource()+" age="+m.tickCount+" until="+m.voiceUntil+" now="+m.level().getGameTime()+" plea="+m.nextPlea;
    }

    private static java.util.List<TiansuluoEntity> crowd(GameTestHelper h) {
        var group=new java.util.ArrayList<TiansuluoEntity>();
        for (int x=1;x<=6;x++) for (int z=1;z<=6;z++) {
            var m=h.spawn(Tiansuluo.MOB.get(),center(x,z));
            m.setNoAi(true);
            m.setNoGravity(true);
            group.add(m);
        }
        return group;
    }

    @GameTest(template="flock",setupTicks=20,batch="alarmCrowd")
    public static void flockAlarm(GameTestHelper h) {
        var mobs=crowd(h);
        var leader=mobs.remove(0);
        leader.hurt(leader.damageSources().generic(),99);
        h.assertTrue(mobs.stream().allMatch(TiansuluoEntity::isPanicking),"every witness must flee");
        h.runAfterDelay(63,()->{
            long count=mobs.stream().filter(m -> m.voiceUntil>0).count();
            h.assertTrue(count>=1 && count<=2,"alarm participants: "+count);
            System.out.println("TSL witnesses="+mobs.size()+" shouts="+count);
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="chatter")
    public static void watchSharesQuietPeriod(GameTestHelper h) {
        var group=crowd(h);
        var one=group.get(0);
        h.assertTrue(Voice.IDLE.speak(one),"idle line");
        long delay=one.nextChat-h.getLevel().getGameTime();
        h.assertTrue(delay>=900 && delay<=1800,"idle delay");
        h.runAfterDelay(52,()->{
            for (var other:group) {
                h.assertTrue(!Voice.WATCH.speak(other) && !Voice.IDLE.speak(other),"chatting crowd");
            }
            h.assertTrue(Voice.HURT.speak(one),"ambient lock must not suppress reactions"+describe(one));
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="begCrowd",timeoutTicks=180)
    public static void crowdNeverBows(GameTestHelper h) {
        var mobs=crowd(h);
        mobs.forEach(m -> m.setHealth(3));
        h.runAfterDelay(166,()->{
            h.assertTrue(mobs.stream().noneMatch(TiansuluoEntity::isBegging),"companions prevent bowing");
            for (var m:mobs) h.assertTrue(m.isAlive() && m.voiceUntil==0 && m.nextPlea==0,"no opening or followup plea"+describe(m));
            System.out.println("TSL low health crowd="+mobs.size()+" bows=0 voices=0");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="aloneBoundary")
    public static void companionRadiusAndReturn(GameTestHelper h) {
        var m=mob(h,3);
        var peer=mob(h,4);
        peer.setSilent(true);
        peer.setPos(m.getX()+12,m.getY(),m.getZ());
        m.setHealth(3);
        h.runAfterDelay(3,()->{
            h.assertTrue(!m.isBegging() && m.nextPlea==0,"silent companion exactly 12 blocks away counts");
            // Inside the search box but just outside the sphere.
            peer.setPos(m.getX()+12,m.getY(),m.getZ()+1);
        });
        h.runAfterDelay(6,()->{
            h.assertTrue(m.isBegging(),"alone beyond radius");
            peer.setPos(m.getX()+2,m.getY(),m.getZ());
        });
        h.runAfterDelay(9,()->{
            h.assertTrue(!m.isBegging() && m.face()==TiansuluoEntity.Face.SAD,"return interrupts bow and expression");
            peer.setHealth(0);
        });
        h.runAfterDelay(12,()->{
            h.assertTrue(!peer.isAlive() && m.isBegging(),"dying companion does not count");
            peer.discard();
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="aloneFlee")
    public static void injuredInGroup(GameTestHelper h) {
        var m=mob(h,3);
        var a=mob(h,5);
        var b=mob(h,6);
        m.hurt(m.damageSources().generic(),9);
        h.assertTrue(!m.isBegging() && m.isPanicking() && m.isLeaking(),"injured group member flees");
        h.assertTrue(a.isPanicking() && b.isPanicking(),"group still reacts");
        a.discard();
        h.runAfterDelay(2,()->{
            h.assertTrue(!m.isBegging(),"one other survivor is enough");
            b.discard();
        });
        h.runAfterDelay(5,()->{
            h.assertTrue(m.isBegging() && !m.isPanicking(),"last survivor bows");
            var newcomer=mob(h,4);
            newcomer.hurt(newcomer.damageSources().generic(),1);
            h.assertTrue(!m.isBegging() && m.isPanicking(),"a new alert interrupts an existing bow");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="aloneOther",timeoutTicks=180)
    public static void unrelatedMobAndLateCompanion(GameTestHelper h) {
        var m=mob(h,3);
        var chicken=h.spawn(net.minecraft.world.entity.EntityType.CHICKEN,center(4,3));
        chicken.setNoAi(true);
        m.setHealth(3);
        h.runAfterDelay(8,()->{
            h.assertTrue(m.isBegging() && m.nextPlea>0,"a chicken should not prevent the opening plea");
            var neighbor=mob(h,5);
            long next=m.nextPlea;
            h.runAfterDelay(160,()->{
                h.assertTrue(neighbor.isAlive() && m.isAlive() && m.distanceToSqr(neighbor)<=144,
                    "pair must stay in range"+describe(m)+describe(neighbor));
                h.assertTrue(!m.isBegging() && m.nextPlea==next && next<h.getLevel().getGameTime(),
                    "no further pleas after reunion"+describe(m));
                h.succeed();
            });
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="quiet")
    public static void quietRadius(GameTestHelper h) {
        var a=mob(h,2);
        var b=mob(h,4);
        var c=mob(h,6);
        b.setPos(a.getX()+10,a.getY(),a.getZ());
        c.setPos(a.getX()-10.2,a.getY(),a.getZ());
        h.assertTrue(Voice.HURT.speak(a),"first speaker");
        h.assertTrue(!Voice.IDLE.speak(b),"inclusive radius");
        h.assertTrue(Voice.HURT.speak(c),"independent group");
        h.runAfterDelay(39,()->h.assertTrue(!Voice.HURT.speak(b),"40 ticks not elapsed"));
        h.runAfterDelay(40,()->{
            h.assertTrue(Voice.HURT.speak(b),"quiet period ends at tick 40");
            b.discard(); c.discard(); h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="surrender",timeoutTicks=200)
    public static void pleaAndRecovery(GameTestHelper h) {
        var m=mob(h,3);
        m.setNoAi(false);
        h.assertTrue(m.hurt(m.damageSources().generic(),9) && m.isBegging(),"three HP should trigger bow");
        h.assertTrue(!m.isPanicking() && m.face()==TiansuluoEntity.Face.SOBBING,"bow replaces panic");
        long start=h.getLevel().getGameTime();
        h.runAfterDelay(8,()->h.assertTrue(m.voiceUntil>start && m.voiceUntil<=start+104,"opening apology"));
        h.runAfterDelay(95,()->h.assertTrue(m.isBegging() && m.getNavigation().isDone() && m.voiceUntil<=start+104 && m.nextPlea>start+95,"quiet loop"));
        h.runAfterDelay(167,()->{
            h.assertTrue(m.voiceUntil>start+140,"followup after five to eight seconds"+describe(m)+" start="+start);
            m.heal(9);
        });
        h.runAfterDelay(171,()->{
            h.assertTrue(!m.isBegging() && !m.isPanicking() && !m.isLeaking(),"healing frees the mob");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="threshold")
    public static void priorityAndBoundary(GameTestHelper h) {
        var m=mob(h,3);
        m.setHealth(m.getMaxHealth()*.30f);
        h.runAfterDelay(3,()->{
            h.assertTrue(!m.isBegging() && m.isLeaking(),"exactly 30 percent");
            m.setHealth(3);
        });
        h.runAfterDelay(6,()->{
            h.assertTrue(m.isBegging(),"under 30 percent");
            m.setInvulnerable(true);
            m.setSecondsOnFire(2);
        });
        h.runAfterDelay(10,()->{
            h.assertTrue(!m.isBegging() && m.isPanicking(),"fire interrupts");
            m.clearFire();
        });
        h.runAfterDelay(13,()->{
            h.assertTrue(m.isBegging() && !m.isPanicking(),"resume when safe");
            h.succeed();
        });
    }

    @GameTest(template="flock",setupTicks=20,batch="greeting")
    public static void silentAndGreeting(GameTestHelper h) {
        var m=mob(h,3);
        m.setSilent(true);
        h.assertTrue(!Voice.HURT.speak(m),"Silent NBT honored");
        m.setSilent(false);
        m.finalizeSpawn(h.getLevel(),h.getLevel().getCurrentDifficultyAt(m.blockPosition()),
            net.minecraft.world.entity.MobSpawnType.SPAWN_EGG,null,null);
        h.runAfterDelay(3,()->{
            h.assertTrue(m.voiceUntil>h.getLevel().getGameTime()+70,"spawn egg line");
            h.succeed();
        });
    }
}
