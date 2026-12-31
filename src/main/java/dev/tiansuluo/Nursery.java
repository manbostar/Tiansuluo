package dev.tiansuluo;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Tiansuluo.ID)
public final class Nursery {
    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        Player p=event.getEntity();
        var stack=p.getMainHandItem();
        if (p.isSpectator()) return;
        if (event.getTarget() instanceof SpinningTop top && stack.is(Tiansuluo.WHIP.get())) {
            event.setCanceled(true);
            top.interact(p,net.minecraft.world.InteractionHand.MAIN_HAND);
            return;
        }
        if (!(event.getTarget() instanceof LivingEntity target)) return;
        if (stack.isEmpty() && target instanceof PlushState.Host host) {
            event.setCanceled(true);
            if (!p.level().isClientSide && !(target instanceof TiansuluoEntity small && small.making.beat(p)))
                host.plush().pat(p);
        } else if (stack.is(Tiansuluo.PROD.get()) && Prod.accepts(target)) {
            event.setCanceled(true);
            Prod.apply(stack,p,target,net.minecraft.world.InteractionHand.MAIN_HAND,2);
        }
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void allowShellUse(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        // Sneaking normally bypasses block interaction. Respect protection mods' explicit denials.
        if (e.getUseBlock()==net.minecraftforge.eventbus.api.Event.Result.DEFAULT && e.getEntity().isShiftKeyDown()
                && Trophy.axe(e.getItemStack()) && e.getLevel().getBlockState(e.getPos()).is(Tiansuluo.SHELL.get()))
            e.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }
    @SubscribeEvent public static void trades(VillagerTradesEvent e) {
        if (e.getType()==VillagerProfession.BUTCHER) {
            buy(e,1,Tiansuluo.EGG.get(),12);
            buy(e,2,Tiansuluo.FRAGMENT.get().asItem(),8);
        } else if (e.getType()==VillagerProfession.LEATHERWORKER) {
            buy(e,1,Tiansuluo.FLUFF.get(),16);
            buy(e,2,Tiansuluo.HARDENED.get(),4);
        }
    }
    private static void buy(VillagerTradesEvent e,int level,Item item,int count) {
        e.getTrades().get(level).add((trader,rng)->new MerchantOffer(new ItemStack(item,count),
            new ItemStack(Items.EMERALD),12,level*2,.05f));
    }
    static boolean leader(ServerLevel w,TiansuluoEntity origin,boolean revolt) {
        if (w.getDifficulty()==Difficulty.PEACEFUL || (!revolt && w.isCloseToVillage(origin.blockPosition(),2))) return false;
        var boss=Tiansuluo.BIG.get().create(w);
        if (boss==null) return false;
        for (int i=0;i<19;i++) {
            BlockPos pos=origin.blockPosition();
            if (i!=0 || !revolt) pos=pos.offset(w.random.nextInt(7)-3,0,w.random.nextInt(7)-3);
            if (!w.hasChunkAt(pos) || !w.getBlockState(pos.below()).isSolidRender(w,pos.below())) continue;
            boss.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,origin.getYRot(),0);
            if (!w.getWorldBorder().isWithinBounds(boss.getBoundingBox()) || !w.noCollision(boss)
                    || w.containsAnyLiquid(boss.getBoundingBox()) || (!revolt && w.isCloseToVillage(pos,2))) continue;
            if (revolt) {
                boss.setPersistenceRequired();
                if (origin.hasCustomName()) boss.setCustomName(origin.getCustomName());
            }
            if (!w.addFreshEntity(boss)) return false;
            if (revolt) {
                // Promotion and retaliation are independent. Never redirect blame to a bystander.
                LivingEntity offender=origin.recentOffender(w);
                if (offender!=null && boss.validEnemy(offender) && boss.distanceToSqr(offender)<=256 && boss.hasLineOfSight(offender)) {
                    boss.alarm(offender);
                    w.sendParticles(ParticleTypes.ANGRY_VILLAGER,boss.getX(),boss.getY(1),boss.getZ(),12,.45,.25,.45,.02);
                    boss.playSound(SoundEvents.SHIELD_BLOCK,.6f,1.5f);
                } else {
                    w.sendParticles(ParticleTypes.HAPPY_VILLAGER,boss.getX(),boss.getY(.9),boss.getZ(),9,.4,.2,.4,.02);
                }
            }
            return true;
        }
        return false;
    }
    // Villages are structures, so a biome list alone misses villages in other biomes.
    @SubscribeEvent public static void villages(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel w)
            || w.getGameTime()%600!=0 || !w.isDay() || w.dimension()!=Level.OVERWORLD
            || !w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        for (var p:w.players()) {
            if (p.isSpectator() || !w.isCloseToVillage(p.blockPosition(),3) || w.random.nextInt(6)!=0) continue;
            double a=w.random.nextDouble()*Math.PI*2;
            BlockPos c=p.blockPosition().offset((int)(Math.sin(a)*30),0,(int)(Math.cos(a)*30));
            if (!w.hasChunkAt(c) || !w.isCloseToVillage(c,2)
                || !w.getEntitiesOfClass(TiansuluoEntity.class,new AABB(c).inflate(48)).isEmpty()) continue;
            int n=2+w.random.nextInt(3);
            var group=new java.util.ArrayList<TiansuluoEntity>();
            for (int i=0;i<20 && group.size()<n;i++) {
                BlockPos col=c.offset(w.random.nextInt(9)-4,0,w.random.nextInt(9)-4);
                if (!w.hasChunkAt(col)) continue;
                var pos=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,col);
                if (!w.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK) || w.getMaxLocalRawBrightness(pos)<=8
                        || group.stream().anyMatch(m->m.blockPosition().equals(pos))) continue;
                var m=Tiansuluo.MOB.get().create(w);
                if (m==null) continue;
                m.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,w.random.nextFloat()*360,0);
                if (!w.noCollision(m) || !m.checkSpawnObstruction(w)) continue;
                m.finalizeSpawn(w,w.getCurrentDifficultyAt(pos),MobSpawnType.NATURAL,new AgeableMob.AgeableMobGroupData(false),null);
                group.add(m);
            }
            if (group.size()>=2) group.forEach(w::addFreshEntity);
        }
    }
    // In a panic avoid crossing the threat to reach a guardian on its far side.
    static Mob guardian(TiansuluoEntity baby,net.minecraft.world.phys.Vec3 danger) {
        double closest=81;
        Mob safe=null;
        for (Mob adult:baby.level().getEntitiesOfClass(Mob.class,baby.getBoundingBox().inflate(9),
                m->m instanceof PlushState.Host && m.isAlive() && !m.isBaby() && !m.isOnFire())) {
            double d=baby.distanceToSqr(adult);
            if (d>=closest || danger!=null && (adult.distanceToSqr(danger)<baby.distanceToSqr(danger)
                    || adult.position().subtract(baby.position()).dot(danger.subtract(baby.position()))>0)) continue;
            if (baby.hasLineOfSight(adult)) { closest=d; safe=adult; }
        }
        return safe;
    }
    static final class Follow extends Goal {
        final TiansuluoEntity baby;
        Mob adult;
        int scan,walk;
        Follow(TiansuluoEntity m) { baby=m; setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (!baby.isBaby() || baby.isPanicking() || baby.tickCount<scan) return false;
            scan=baby.tickCount+20;
            adult=guardian(baby,null);
            return adult!=null && baby.distanceToSqr(adult)>6.25;
        }
        @Override public boolean canContinueToUse() {
            return baby.isBaby() && !baby.isPanicking() && adult.isAlive() && baby.distanceToSqr(adult)>1.44 && baby.distanceToSqr(adult)<144;
        }
        @Override public void tick() {
            if (baby.tickCount>=walk) { baby.getNavigation().moveTo(adult,1.14); walk=baby.tickCount+10; }
        }
        @Override public void stop() { baby.getNavigation().stop(); adult=null; }
    }
}
