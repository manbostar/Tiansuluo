package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public class MobGameTests {
    private static TiansuluoEntity spawn(GameTestHelper h) {
        TiansuluoEntity mob = h.spawn(Tiansuluo.MOB.get(), new BlockPos(3,2,3));
        mob.setNoAi(true);
        return mob;
    }

    @GameTest(template = "empty")
    public static void normalHit(GameTestHelper h) {
        var mob = spawn(h);
        h.assertTrue(mob.getHealth() == 12 && mob.getBbWidth() == .6f && mob.getBbHeight() == .7f, "stats");
        h.assertTrue(mob.hurt(mob.damageSources().generic(), 2) && mob.getHealth()==10, "normal damage");
        h.assertTrue(!mob.hurt(mob.damageSources().generic(), 2), "ignore duplicate hit");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void firePenalty(GameTestHelper h) {
        var first = spawn(h);
        first.hurt(first.damageSources().inFire(), 2);
        h.assertTrue(first.getHealth()==7, "fire multiplier");
        first.invulnerableTime=0;
        first.hurt(first.damageSources().inFire(), 5);
        var second = spawn(h);
        second.setSecondsOnFire(6);
        second.hurt(second.damageSources().generic(), 99);
        h.assertTrue(first.isDeadOrDying() && second.isDeadOrDying(), "both should die");
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class,
            first.getBoundingBox().inflate(2)).isEmpty(), "burning loot must be empty");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void normalLoot(GameTestHelper h) {
        int eggs=0;
        for (int i=0; i<40; i++) {
            var mob=spawn(h);
            mob.getRandom().setSeed(173L+i*2309L);
            mob.hurt(mob.damageSources().generic(), 99);
            int fluff=0, egg=0;
            for(var drop:h.getLevel().getEntitiesOfClass(ItemEntity.class,mob.getBoundingBox().inflate(2))) {
                var item=drop.getItem();
                if (item.is(Tiansuluo.FLUFF.get())) fluff+=item.getCount();
                if (item.is(Tiansuluo.EGG.get())) egg+=item.getCount();
                drop.discard();
            }
            mob.discard();
            h.assertTrue(fluff>=1 && fluff<=2 && egg<=1,"invalid loot");
            eggs+=egg;
        }
        h.assertTrue(eggs>0 && eggs<40,"eggs should be optional");
        h.succeed();
    }
}
