package dev.tiansuluo;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Tiansuluo.ID)
public final class Abbey extends SavedData {
    // Site-wide outcomes must survive when a distant worker's chunk is asleep.
    private CompoundTag records=new CompoundTag();
    public CompoundTag save(CompoundTag out){out.put("Sites",records);return out;}
    static CompoundTag site(ServerLevel w,BlockPos pos){return site(w,pos,true);}
    static CompoundTag site(ServerLevel w,BlockPos pos,boolean writing){
        var book=w.getDataStorage().computeIfAbsent(t->{
            var b=new Abbey();b.records=t.getCompound("Sites");return b;
        },Abbey::new,"tiansuluo_river");
        String key=Long.toString(pos.asLong());
        if(!book.records.contains(key))book.records.put(key,new CompoundTag());
        if(writing)book.setDirty();
        return book.records.getCompound(key);
    }
    static CompoundTag data(Entity m){return m.getPersistentData().getCompound("FloatingCotton");}
    static CompoundTag location(Entity m){
        return m.getPersistentData().contains("Plantation")?m.getPersistentData().getCompound("Plantation"):data(m);
    }
    static int kind(Entity m){return data(m).getInt("Site");}
    static BlockPos center(Entity m){return BlockPos.of(location(m).getLong("Post"));}
    static BlockPos at(Entity m,int x,int z){
        return center(m).offset(new BlockPos(x,0,z).rotate(Rotation.values()[location(m).getInt("Turn")&3]));
    }
    static Component msg(String key,Object... args){return Component.translatable("abbey."+key,args);}
    static void spawn(ServerLevel w,BlockPos center,Rotation rot,int[] slot){
        int k=slot[0],role=slot[3];
        var pos=center.offset(new BlockPos(slot[1],0,slot[2]).rotate(rot));
        Mob m=role==0?Tiansuluo.BIG.get().create(w):role==14?EntityType.VILLAGER.create(w):Tiansuluo.MOB.get().create(w);
        if(m==null)return;
        m.moveTo(pos.getX()+.5,pos.getY()+.01,pos.getZ()+.5,rot.rotate(Direction.SOUTH).toYRot(),0);
        m.setPersistenceRequired();
        var t=new CompoundTag();
        t.putInt("Site",k);t.putLong("Post",center.asLong());t.putInt("Turn",rot.ordinal());
        t.putInt("Lane",slot[1]);t.putLong("Home",pos.asLong());
        m.getPersistentData().put("FloatingCotton",t);
        m.setCustomName(role==0?msg("lord"):Component.translatable("gate.tiansuluo.role"+role));
        if(m instanceof BigTiansuluoEntity b){
            b.commandPost(center);b.watch.rotation=rot;
            b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150);b.setHealth(150);
        }else if(m instanceof TiansuluoEntity a){
            a.enlist(center,role);a.restrictTo(center,k==3?24:10);
            if(role==12||role==1||role==15||role==17){a.getAttribute(Attributes.MAX_HEALTH).setBaseValue(24);a.setHealth(24);}
        }else m.setNoAi(true);
        w.addFreshEntity(m);
    }
    static boolean foe(Player p){
        return p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&p.level().getDifficulty()!=Difficulty.PEACEFUL;
    }
    static void alert(ServerLevel w,BlockPos post,Player p){
        if(!foe(p))return;
        for(var m:w.getEntitiesOfClass(TiansuluoEntity.class,new AABB(post).inflate(32),
                a->post.equals(a.post)&&kind(a)>0&&a.marine()!=13)){
            data(m).putUUID("Enemy",p.getUUID());data(m).putLong("Alarm",w.getGameTime()+400);
        }
        for(var b:w.getEntitiesOfClass(BigTiansuluoEntity.class,new AABB(post).inflate(32),
                a->kind(a)==3&&post.equals(center(a))))b.alarm(p);
    }
    @SubscribeEvent public static void hit(LivingHurtEvent e){
        var m=e.getEntity();
        if(!(m.level() instanceof ServerLevel w)||!m.getPersistentData().contains("FloatingCotton"))return;
        if(m instanceof TiansuluoEntity a&&a.marine()==10){
            Manor.unload(a);data(a).putLong("Spook",w.getGameTime()+110);
        }
        if(e.getSource().getEntity() instanceof Player p)alert(w,center(m),p);
    }
    static final class Duty extends Goal{
        final TiansuluoEntity m;
        Duty(TiansuluoEntity mob){m=mob;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        public boolean canUse(){return m.post!=null&&kind(m)>0&&!m.isOnFire()&&!m.plush().locked()
            &&m.combatPhase()==SquadGoal.Phase.FREE;}
        public void stop(){m.getNavigation().stop();}
        public void tick(){
            if(m.tickCount%4>1)return;
            var w=(ServerLevel)m.level();
            var d=data(m);
            int role=m.marine(),k=kind(m);
            if(k==3&&Uprising.rebel(m)){Uprising.defend(w,m);return;}
            if(k==3&&role==17){Uprising.clerk(w,m);return;}
            if(k==3&&role==12&&m.tickCount%1200==0&&w.isDay())Voice.say(m,177);
            if(k==3&&role==13){Manor.work(w,m);return;}
            Player enemy=d.getLong("Alarm")>w.getGameTime()&&d.hasUUID("Enemy")?w.getPlayerByUUID(d.getUUID("Enemy")):null;
            if(enemy!=null&&(!foe(enemy)||!m.post.closerToCenterThan(enemy.position(),k==3?27:16)))enemy=null;
            if(enemy==null&&k!=4){
                var visitor=w.getNearestPlayer(m.getX(),m.getY(),m.getZ(),k==3?7:9,e->e instanceof Player p&&foe(p));
                if(visitor!=null&&m.hasLineOfSight(visitor)){
                    if(role==8){
                        if(!w.hasChunkAt(m.post)||!w.getBlockState(m.post).is(Blocks.NOTE_BLOCK))return;
                        if(!d.contains("Warn")){
                            d.putLong("Warn",w.getGameTime()+60);
                            Voice.say(m,148);visitor.displayClientMessage(msg("warn"),true);
                            m.playSound(SoundEvents.CHICKEN_HURT,.7f,1);
                        }
                        if(w.getGameTime()>=d.getLong("Warn")){
                            if(!walk(m,m.post,1.45))return;
                            m.playSound(SoundEvents.BELL_BLOCK,1,1.4f);
                            d.remove("Warn");alert(w,m.post,visitor);
                        }
                        return;
                    }
                    if((k!=1||m.distanceToSqr(visitor)<6.25)&&role!=10){
                        alert(w,m.post,visitor);enemy=visitor;
                    }
                }else d.remove("Warn");
            }
            if(k==3&&role==10){
                if(d.getLong("Spook")>w.getGameTime())walk(m,at(m,-4,-10),1.45);
                else Manor.deliver(w,m);
                return;
            }
            if(enemy==null){
                if(k==4)Mission.idle(w,m);
                else if(!BlockPos.of(d.getLong("Home")).closerToCenterThan(m.position(),2))
                    walk(m,BlockPos.of(d.getLong("Home")),1);
                return;
            }
            if(role==10||role==11||role==8){
                if(m.distanceToSqr(enemy)<36){
                    var dir=m.position().subtract(enemy.position()).normalize().scale(5).add(m.position());
                    m.getNavigation().moveTo(dir.x,dir.y,dir.z,1.3);
                }
                return;
            }
            m.getLookControl().setLookAt(enemy,50,40);
            long now=w.getGameTime();
            double dist=m.distanceToSqr(enemy);
            if(role==9&&(dist>=64||!m.hasLineOfSight(enemy)))d.remove("Cast");
            if(role==9&&dist<64&&m.hasLineOfSight(enemy)&&now>=d.getLong("Net")){
                if(!d.contains("Cast")){
                    d.putLong("Cast",now+16);d.putLong("Aim",enemy.blockPosition().asLong());
                    m.level().broadcastEntityEvent(m,SquadGoal.SWING);
                    w.sendParticles(ParticleTypes.SPLASH,enemy.getX(),enemy.getY()+.15,enemy.getZ(),18,.65,.05,.65,0);
                }
                if(now>=d.getLong("Cast")){
                    var pos=BlockPos.of(d.getLong("Aim"));
                    w.sendParticles(ParticleTypes.POOF,pos.getX()+.5,pos.getY()+.35,pos.getZ()+.5,24,.65,.14,.65,.01);
                    for(var victim:w.getEntitiesOfClass(Player.class,new AABB(pos).inflate(1),Abbey::foe)){
                        if(victim.getMainHandItem().is(Items.SHEARS))continue;
                        victim.getPersistentData().putLong("RiverNet",now+54);
                        Voice.say(m,171);victim.displayClientMessage(msg("net"),true);
                    }
                    d.remove("Cast");d.putLong("Net",now+115);
                }
                return;
            }
            if(dist>(role==6?5:2.5)){m.getNavigation().moveTo(enemy,1.25);return;}
            if(now<d.getLong("Hit")||!m.hasLineOfSight(enemy))return;
            d.putLong("Hit",now+24);w.broadcastEntityEvent(m,SquadGoal.SWING);
            if(m.doHurtTarget(enemy)&&role==7)enemy.knockback(1,m.getX()-enemy.getX(),m.getZ()-enemy.getZ());
        }
    }
    static boolean walk(Mob m,BlockPos at,double speed){
        if(at.closerToCenterThan(m.position(),1.85)){m.getNavigation().stop();return true;}
        m.getNavigation().moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,speed);
        return false;
    }
    @SubscribeEvent public static void tick(LivingEvent.LivingTickEvent e){
        var m=e.getEntity();
        if(!(m.level() instanceof ServerLevel w))return;
        if(m instanceof ServerPlayer p){
            var t=p.getPersistentData();
            if(t.getLong("RiverNet")>w.getGameTime()){
                if(p.getMainHandItem().is(Items.SHEARS)||p.getOffhandItem().is(Items.SHEARS))t.remove("RiverNet");
                else if(p.tickCount%4==0)p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,6,3));
            }
        }
        if(m.tickCount%10!=0||!(m instanceof Mob a)||!m.getPersistentData().contains("FloatingCotton"))return;
        if(kind(m)==4&&m instanceof TiansuluoEntity pilgrim)Mission.depart(w,pilgrim);
        if(kind(m)==3&&!(a instanceof BigTiansuluoEntity))Manor.check(w,a);
    }
}
