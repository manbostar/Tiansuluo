package dev.tiansuluo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static dev.tiansuluo.TiansuluoEntity.Face.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public class AiGameTests {
    private static TiansuluoEntity still(GameTestHelper h, int x) {
        var m=h.spawn(Tiansuluo.MOB.get(),new BlockPos(x,2,3));
        m.setNoAi(true);
        return m;
    }

    @GameTest(template="flock",setupTicks=20,batch="recovery",timeoutTicks=125)
    public static void hitAndRecover(GameTestHelper h) {
        // Keep the face timers away from combat in neighboring arenas.
        var m=h.spawn(Tiansuluo.MOB.get(),new BlockPos(16,2,18));
        var witness=h.spawn(Tiansuluo.MOB.get(),new BlockPos(19,2,18));
        m.setNoAi(true);
        witness.setNoAi(true);
        h.assertTrue(m.hurt(m.damageSources().generic(),8),"first hit");
        h.assertTrue(m.isLeaking() && m.face()==SOBBING && m.isPanicking(),"direct hit must cause tears");
        h.assertTrue(witness.face()==SCARED && witness.getHealth()==12 && witness.isPanicking(),"witness");
        h.runAfterDelay(42,()->h.assertTrue(m.face()==CRYING,"cry after initial wail "+m.face()+" HP="+m.getHealth()+" age="+m.tickCount+" pos="+m.position()));
        h.runAfterDelay(77,()->h.assertTrue(!witness.isPanicking() && m.isPanicking(),"witness calms first"));
        h.runAfterDelay(96,()->{
            h.assertTrue(!m.isPanicking() && m.face()==SAD && m.isLeaking(),"low health persists");
            m.heal(1);
            h.assertTrue(!m.isLeaking(),"healing must stop leaking");
        });
        h.runAfterDelay(118,()->{
            h.assertTrue(m.face()!=SAD,"settles after expression lock");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="faces")
    public static void faceLock(GameTestHelper h) {
        var m=still(h,4);
        m.tickCount=110-Math.floorMod(m.getId()*31,110);
        h.runAfterDelay(11,()->{
            h.assertTrue(m.face()==CALM,"short blink must hold for 20 ticks");
            m.hurt(m.damageSources().generic(),1);
            h.assertTrue(m.face()==SOBBING,"injury overrides blink");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="fireRules")
    public static void fireRules(GameTestHelper h) {
        var level=h.getLevel();
        var rules=level.getGameRules();
        var grief=rules.getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        var fire=rules.getRule(net.minecraft.world.level.GameRules.RULE_DOFIRETICK);
        boolean g=grief.get(),f=fire.get(),config=Tiansuluo.SPREAD_FIRE.get();
        var m=still(h,3);
        var pos=h.absolutePos(new BlockPos(4,2,3));
        var server=level.getServer();
        try {
            grief.set(true,server);fire.set(true,server);
            h.assertTrue(!m.ignite(level,pos),"unlit mob");
            m.setSecondsOnFire(2);
            grief.set(false,server);
            h.assertTrue(!m.ignite(level,pos),"mobGriefing");
            grief.set(true,server);fire.set(false,server);
            h.assertTrue(!m.ignite(level,pos),"doFireTick");
            fire.set(true,server);
            Tiansuluo.SPREAD_FIRE.set(false);
            h.assertTrue(!m.ignite(level,pos),"config off");
            Tiansuluo.SPREAD_FIRE.set(true);
            h.assertTrue(!m.ignite(level,pos.below()),"solid ground must remain");
            h.assertTrue(m.ignite(level,pos) && level.getBlockState(pos).is(Blocks.FIRE),"vanilla fire");
        } finally {
            grief.set(g,server);fire.set(f,server);Tiansuluo.SPREAD_FIRE.set(config);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="alarm")
    public static void singleHopEvenOnLethalHit(GameTestHelper h) {
        var victim=still(h,1);
        var near=still(h,3);
        var far=still(h,5);
        near.setPos(victim.position().add(11.9,0,0));
        far.setPos(victim.position().add(12.1,0,0));
        victim.hurt(victim.damageSources().generic(),99);
        boolean ok=near.isPanicking() && !far.isPanicking();
        far.discard();
        near.discard();
        h.assertTrue(ok,"alarm should stop at 12 blocks and not relay");
        h.succeed();
    }

    @GameTest(template="empty",batch="movement")
    public static void fleeUnderOwnPower(GameTestHelper h) {
        var a=still(h,2);
        var b=still(h,5);
        var player=h.makeMockSurvivalPlayer();
        player.setPos(a.position().add(0,0,-3));
        a.setNoAi(false);
        b.setNoAi(false);
        a.hurt(a.damageSources().playerAttack(player),1);
        h.assertTrue(a.danger().equals(player.position()) && b.danger().equals(player.position()),"attacker location");
        var start=b.position();
        h.runAfterDelay(20,()->{
            h.assertTrue(b.position().distanceToSqr(start)>.2,"unharmed witness should run");
            h.assertTrue(b.getHealth()==12 && b.face()==SCARED,"no shared injury "+b.face()+" HP="+b.getHealth()+" age="+b.tickCount+" pos="+b.position());
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="burn")
    public static void fireAndWater(GameTestHelper h) {
        var m=still(h,3);
        var witness=still(h,5);
        m.setSecondsOnFire(2);
        h.runAfterDelay(4,()->{
            h.assertTrue(m.isPanicking() && m.face()==SOBBING && m.isCharred(),"fire panic");
            h.assertTrue(witness.isPanicking() && !witness.isCharred(),"witness remains clean");
            m.clearFire();
        });
        h.runAfterDelay(8,()->{
            h.assertTrue(m.isCharred() && m.isPanicking(),"brief aftermath");
            h.getLevel().setBlockAndUpdate(m.blockPosition(),Blocks.WATER.defaultBlockState());
        });
        h.runAfterDelay(13,()->{
            h.assertTrue(!m.isCharred(),"water washes soot");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="soot",timeoutTicks=330)
    public static void scorchFadesAfterReload(GameTestHelper h) {
        var m=still(h,3);
        m.hurt(m.damageSources().inFire(),1);
        var save=new net.minecraft.nbt.CompoundTag();
        m.addAdditionalSaveData(save);
        h.assertTrue(m.isCharred() && save.getInt("SootTicks")==300,"direct fire must scorch");
        m.discard();
        var copy=still(h,3);
        copy.readAdditionalSaveData(save);
        h.assertTrue(copy.isCharred(),"preserve soot across reload");
        h.runAfterDelay(280,()->h.assertTrue(copy.isCharred(),"soot faded too soon"));
        h.runAfterDelay(305,()->{
            h.assertTrue(!copy.isCharred() && !copy.isPanicking(),"soot must wear off");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="birth")
    public static void spawnEgg(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,1,3));
        var egg=new ItemStack(Tiansuluo.SPAWN_EGG.get());
        var hit=new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0),Direction.UP,pos,false);
        var result=egg.useOn(new UseOnContext(level,null,InteractionHand.MAIN_HAND,egg,hit));
        var all=level.getEntitiesOfClass(TiansuluoEntity.class,new AABB(pos.above()).inflate(.3));
        h.assertTrue(result.consumesAction() && all.size()==1,"egg use must spawn one, got "+all.size());
        var m=all.get(0);
        h.assertTrue(m.face()==JOY && !m.isNoAi() && !m.isLeaking(),"egg greeting");
        h.runAfterDelay(42,()->{
            h.assertTrue(m.face()!=JOY,"greeting ends");
            m.hurt(m.damageSources().generic(),1);
            h.assertTrue(m.isPanicking() && m.face()==SOBBING,"egg mob has full AI");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="birth")
    public static void spawnListAndGround(GameTestHelper h) {
        var level=h.getLevel();
        var registry=level.registryAccess().registryOrThrow(Registries.BIOME);
        for(var biome:java.util.List.of(Biomes.PLAINS,Biomes.SUNFLOWER_PLAINS,Biomes.MEADOW,Biomes.DESERT)) {
            var list=registry.getOrThrow(biome).getMobSettings().getMobs(MobCategory.CREATURE).unwrap();
            h.assertTrue(registry.getOrThrow(biome).getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream()
                .noneMatch(e->e.type==Tiansuluo.BIG.get()),"commander must not occupy a monster slot");
            var commanders=list.stream()
                .filter(e->e.type==Tiansuluo.BIG.get()).toList();
            h.assertTrue(commanders.size()==(biome.equals(Biomes.DESERT)?0:1),"leader spawn list "+biome);
            for (var e:commanders) h.assertTrue(e.minCount==1 && e.maxCount==1 && e.getWeight().asInt()==4,"solo leader");
            var entries=list.stream().filter(e->e.type==Tiansuluo.MOB.get()).toList();
            h.assertTrue(entries.size()==(biome.equals(Biomes.DESERT)?0:1),"biome list "+biome);
            for(var e:entries) h.assertTrue(e.minCount==2 && e.maxCount==4 && e.getWeight().asInt()==8,"group size");
        }
        var p=h.absolutePos(new BlockPos(2,2,2));
        level.setBlockAndUpdate(p.east(),Blocks.GLOWSTONE.defaultBlockState());
        h.runAfterDelay(15,()->{
            int light=level.getMaxLocalRawBrightness(p);
            h.assertTrue(light>8,"test light too low "+light+" at "+p+" block="+level.getBlockState(p));
            h.assertTrue(!SpawnPlacements.checkSpawnRules(Tiansuluo.MOB.get(),level,MobSpawnType.NATURAL,p,level.random),"reject stone");
            level.setBlockAndUpdate(p.below(),Blocks.GRASS_BLOCK.defaultBlockState());
            h.assertTrue(SpawnPlacements.checkSpawnRules(Tiansuluo.MOB.get(),level,MobSpawnType.NATURAL,p,level.random),"allow bright grass");
            h.succeed();
        });
    }
}
