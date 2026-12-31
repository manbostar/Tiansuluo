package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public class GunGameTests {
    @GameTest(template="empty")
    public static void makeGun(GameTestHelper h) {
        RecipeGameTests.craft(h,Tiansuluo.GUN.get(),1,0,Tiansuluo.HARDENED.get(),Items.IRON_INGOT,Items.REDSTONE);
        h.succeed();
    }

    private static FakePlayer shooter(GameTestHelper h,boolean creative,int count) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"RoeTester"));
        p.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(3,2,3))));
        p.getAbilities().instabuild=creative;
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Tiansuluo.GUN.get()));
        if (count>0) p.getInventory().setItem(20,new ItemStack(Tiansuluo.AMMO.get(),count));
        return p;
    }

    private static void burst(GameTestHelper h,boolean creative,int ammo) {
        var player=shooter(h,creative,ammo);
        var gun=player.getMainHandItem();
        var level=h.getLevel();
        var result=gun.use(level,player,InteractionHand.MAIN_HAND);
        h.assertTrue(result.getResult().consumesAction()==(creative||ammo>0),"empty trigger");
        int fired=0;
        for(int i=0;i<20;i++) {
            if (player.isUsingItem()) gun.onUseTick(level,player,gun.getUseDuration()-i);
            var rounds=level.getEntitiesOfClass(RoeProjectileEntity.class,player.getBoundingBox().inflate(2),
                shot -> shot.getOwner()==player);
            int expected=i%3==0 && (creative||fired<ammo) ? 1:0;
            h.assertTrue(rounds.size()==expected,"shot count at tick "+i);
            for(var shot:rounds) {
                h.assertTrue(shot.getItem().is(Tiansuluo.AMMO.get()),"ammo sprite");
                shot.discard();
                fired++;
            }
            player.getCooldowns().tick();
        }
        h.assertTrue(fired==(creative?7:Math.min(7,ammo)),"incorrect cadence");
        h.assertTrue(player.getInventory().countItem(Tiansuluo.AMMO.get())==(creative?ammo:ammo-fired),"ammo mismatch");
        if(!creative && ammo<7)h.assertTrue(!player.isUsingItem(),"did not stop when empty");
        h.succeed();
    }

    public static final class Recorder {
        final java.util.List<String> heard=new java.util.ArrayList<>();
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public void sound(net.minecraftforge.event.PlayLevelSoundEvent e) {
            if (e.getSound()==null) return;
            var id=e.getSound().value().getLocation();
            if (Tiansuluo.ID.equals(id.getNamespace())) heard.add(id.getPath());
        }
    }

    @GameTest(template="empty",batch="soundCheck")
    public static void gunSoundsAndMute(GameTestHelper h) {
        var recorder=new Recorder();
        var bus=net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        boolean saved=Tiansuluo.VOICES.get();
        bus.register(recorder);
        try {
            for (boolean enabled:new boolean[]{true,false}) {
                Tiansuluo.VOICES.set(enabled);
                recorder.heard.clear();
                var player=shooter(h,true,0);
                var held=player.getMainHandItem();
                var gun=(TiansuluoGun)held.getItem();
                var level=h.getLevel();
                gun.use(level,player,InteractionHand.MAIN_HAND);
                for (int t=1;t<=45;t++) {
                    gun.onUseTick(level,player,held,gun.getUseDuration(held)-t);
                    player.getCooldowns().tick();
                }
                var expected=new java.util.ArrayList<>(java.util.Collections.nCopies(16,"item.gun.squeeze"));
                if (enabled) expected.add("voice.overheat");
                h.assertTrue(expected.equals(recorder.heard),"gun sounds "+recorder.heard);
                level.getEntitiesOfClass(RoeProjectileEntity.class,player.getBoundingBox().inflate(3))
                    .forEach(p->p.discard());
            }
            var mob=h.spawn(Tiansuluo.MOB.get(),new BlockPos(3,2,3));
            h.assertTrue(!Voice.BOW.speak(mob) && !Voice.HURT.speak(mob),"voices=false must mute mob speech");
        } finally {
            Tiansuluo.VOICES.set(saved);
            bus.unregister(recorder);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="thermal")
    public static void heatCycle(GameTestHelper h) {
        var player=shooter(h,false,24);
        var item=player.getMainHandItem();
        var gun=(TiansuluoGun)item.getItem();
        var level=h.getLevel();
        h.assertTrue(item.getUseAnimation()==UseAnim.NONE,"no bow animation");
        gun.use(level,player,InteractionHand.MAIN_HAND);
        for(int t=0;t<=45;t++) {
            if(t>0) gun.onUseTick(level,player,item,gun.getUseDuration(item)-t);
            var bullets=level.getEntitiesOfClass(RoeProjectileEntity.class,player.getBoundingBox().inflate(3),
                     round->round.getOwner()==player);
            h.assertTrue(bullets.size()==(t%3==0?1:0),"shot spacing "+t);
            for(var round:bullets) {
                h.assertTrue(round.getY()<player.getEyeY()-.2,"shot should originate below eyes");
                round.discard();
            }
            player.getCooldowns().tick();
        }
        long now=level.getGameTime();
        h.assertTrue(!player.isUsingItem() && TiansuluoGun.cooldown(item,now)==60,"overheat");
        h.assertTrue(player.getInventory().countItem(Tiansuluo.AMMO.get())==8,"only 16 rounds");
        var copy=item.copy();
        h.assertTrue(TiansuluoGun.cooldown(copy,now+59)==1 && TiansuluoGun.heat(copy,now+60)==0,"cooling deadline");
        player.getCooldowns().removeCooldown(gun);
        gun.use(level,player,InteractionHand.MAIN_HAND);
        h.assertTrue(player.getInventory().countItem(Tiansuluo.AMMO.get())==8,"no bypass with swapped slot");
        h.runAfterDelay(61,()->{
            gun.use(level,player,InteractionHand.MAIN_HAND);
            h.assertTrue(player.getInventory().countItem(Tiansuluo.AMMO.get())==7,"fire after cooling");
            level.getEntitiesOfClass(RoeProjectileEntity.class,player.getBoundingBox().inflate(3)).forEach(p->p.discard());
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="protection")
    public static void terrainSwitch(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(4,2,4));
        level.setBlockAndUpdate(pos,Blocks.WHITE_WOOL.defaultBlockState());
        boolean saved=Tiansuluo.BREAK_BLOCKS.get();
        try {
            Tiansuluo.BREAK_BLOCKS.set(false);
            Vec3 at=Vec3.atCenterOf(pos).add(0,0,-.501);
            var shot=new RoeProjectileEntity(Tiansuluo.PROJECTILE.get(),level);
            shot.setPos(at);
            level.addFreshEntity(shot);
            shot.onHit(new BlockHitResult(at,Direction.NORTH,pos,false));
            h.assertTrue(level.getBlockState(pos).is(Blocks.WHITE_WOOL),"terrain switch");
        } finally { Tiansuluo.BREAK_BLOCKS.set(saved); }
        h.succeed();
    }

    @GameTest(template="empty") public static void survival(GameTestHelper h) { burst(h,false,8); }
    @GameTest(template="empty") public static void empty(GameTestHelper h) { burst(h,false,0); }
    @GameTest(template="empty") public static void runOut(GameTestHelper h) { burst(h,false,2); }
    @GameTest(template="empty") public static void creative(GameTestHelper h) { burst(h,true,0); }

    @GameTest(template="empty")
    public static void microBlast(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        level.setBlockAndUpdate(pos.north(),Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.north().above(),Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.north().below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos,Blocks.WHITE_WOOL.defaultBlockState());
        var point=Vec3.atCenterOf(pos).add(0,0,-.501);
        var mob=h.spawn(Tiansuluo.MOB.get(),new BlockPos(3,2,2));
        mob.setNoAi(true);
        mob.setPos(point.x, pos.getY(), point.z-.75);
        h.runAfterDelay(2, () -> {
            var shot=new RoeProjectileEntity(Tiansuluo.PROJECTILE.get(),level);
            shot.setPos(point);
            level.addFreshEntity(shot);
            mob.setDeltaMovement(Vec3.ZERO);
            h.assertTrue(net.minecraft.world.level.Explosion.getSeenPercent(point,mob)>0,"test target must be exposed");
            shot.onHit(new BlockHitResult(point,Direction.NORTH,pos,false));
            System.out.println("TSL blast: center="+point+" mob="+mob.position()+" health="+mob.getHealth()+" velocity="+mob.getDeltaMovement());
            h.assertTrue(shot.isRemoved(),"projectile not consumed");
            h.assertTrue(level.getBlockState(pos).isAir(),"wool wall must break");
            h.assertTrue(mob.getDeltaMovement().z < 0,"no blast knockback");
            h.succeed();
        });
    }

    @GameTest(template="empty")
    public static void directHit(GameTestHelper h) {
        var level=h.getLevel();
        var mob=h.spawn(Tiansuluo.MOB.get(),new BlockPos(4,2,4));
        mob.setNoAi(true);
        var round=new RoeProjectileEntity(Tiansuluo.PROJECTILE.get(),level);
        round.setPos(mob.position().add(0,.4,-.3));
        level.addFreshEntity(round);
        round.onHit(new EntityHitResult(mob,round.position()));
        h.assertTrue(round.isRemoved() && mob.getHealth()<=7f,"direct hit did not deal 5 damage");
        h.succeed();
    }
}
