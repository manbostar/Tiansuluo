package dev.tiansuluo;

import static net.minecraft.network.chat.Component.translatable;
import java.util.Comparator;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.nbt.CompoundTag;
import dev.tiansuluo.TiansuluoEntity.Face;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Server owns orders and impacts. The client only needs the start of each wind-up. */
public final class BigTiansuluoEntity extends PathfinderMob implements PlushState.Host {
    private static final EntityDataAccessor<Boolean> CAPTAIN=SynchedEntityData.defineId(BigTiansuluoEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> STEWARD=SynchedEntityData.defineId(BigTiansuluoEntity.class,EntityDataSerializers.BYTE);
    public int steward(){return entityData.get(STEWARD);}
    void steward(int phase){entityData.set(STEWARD,(byte)phase);}
    GateWatch watch;
    public boolean captain(){return entityData.get(CAPTAIN);}
    void commandPost(net.minecraft.core.BlockPos bell){
        entityData.set(CAPTAIN,true);
        watch=new GateWatch(this,bell);
    }
    @Override public void onRemovedFromWorld(){
        if(watch!=null)watch.bar.removeAllPlayers();
        super.onRemovedFromWorld();
    }
    private static final EntityDataAccessor<Byte> CONDITION=SynchedEntityData.defineId(BigTiansuluoEntity.class,EntityDataSerializers.BYTE);
    private final PlushState condition=new PlushState(this,CONDITION);
    @Override public PlushState plush() { return condition; }
    @Override public boolean isEffectiveAi() {
        return super.isEffectiveAi() && (condition==null || !condition.locked());
    }
    @Override protected void jumpFromGround() {
        if (condition.lost()<2 && !condition.locked()) super.jumpFromGround();
    }
    @Override protected net.minecraft.world.InteractionResult mobInteract(Player p,net.minecraft.world.InteractionHand hand) {
        if(steward()>0&&level().isClientSide)return net.minecraft.world.InteractionResult.SUCCESS;
        if(watch!=null&&Abbey.kind(this)==3){
            if(Abbey.data(this).getBoolean("Yield")&&p.getItemInHand(hand).isEmpty()){
                Milestones.award(p,"lord_win");Manor.win(this);discard();
            }
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        if(captain() && (p.getItemInHand(hand).is(Den.MASH.get())||p.getItemInHand(hand).is(Tiansuluo.PASS.get()))){
            if(watch!=null)watch.pay(p,hand);
            return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(p.isShiftKeyDown() && p.getItemInHand(hand).isEmpty()){
            if(!level().isClientSide){Bond.greet(this,p);BondTools.tell(p,translatable("message.tiansuluo.bond.leader",Bond.address(p),Bond.score(p)));}
            return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
        }
        var result=condition.interact(p,hand);
        if(result.consumesAction()&&!level().isClientSide&&!condition.locked())snackUntil=tickCount+56;
        return result==net.minecraft.world.InteractionResult.PASS ? super.mobInteract(p,hand) : result;
    }
    static final int RANGE=16;
    public static final int WINDUP=20, RECOVERY=9;
    private static final EntityDataAccessor<Integer> START=
        SynchedEntityData.defineId(BigTiansuluoEntity.class,EntityDataSerializers.INT);
    private int snackUntil;
    private int nextOrder, nextPath, nextHammer, unseen;
    private float aim;
    public enum Mood {
        SMILE(Face.NORMAL), LAUGH(Face.JOY), STERN(Face.ANGRY), ANGRY(Face.ANGRY),
        CRY(Face.CRYING), SOB(Face.SOBBING), CHEW(Face.CHEW), PROUD(Face.SMUG), DOZE(Face.SLEEPY);
        public final Face texture;
        Mood(Face texture) { this.texture=texture; }
    }
    private static final Mood[] MOODS=Mood.values();
    private static final EntityDataAccessor<Byte> MOOD=
        SynchedEntityData.defineId(BigTiansuluoEntity.class,EntityDataSerializers.BYTE);
    private static final byte BURST=(byte)(Remains.BURST+Remains.Kind.BLAST.ordinal());
    public static final int POP_TICK=17;
    private int alertSince=-1, upsetUntil;
    private boolean nearby, pendingBurst, popped;
    private Vec3 launch=Vec3.ZERO;
    private net.minecraft.core.BlockPos burrowHome;
    void guard(net.minecraft.core.BlockPos center){
        burrowHome=center.immutable();
        restrictTo(burrowHome,6);
    }

    public BigTiansuluoEntity(EntityType<? extends BigTiansuluoEntity> type,Level level) {
        super(type,level);
        xpReward=18;
    }
    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,80)
            .add(Attributes.MOVEMENT_SPEED,.17).add(Attributes.FOLLOW_RANGE,28)
            .add(Attributes.ATTACK_DAMAGE,12).add(Attributes.KNOCKBACK_RESISTANCE,.65);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CAPTAIN,false);
        entityData.define(STEWARD,(byte)0);
        entityData.define(CONDITION,(byte)0);
        entityData.define(START,-1);
        entityData.define(MOOD,(byte)Mood.SMILE.ordinal());
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new Goal() {
            { setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK)); }
            @Override public boolean canUse() { return getTarget()!=null; }
            @Override public boolean requiresUpdateEveryTick() { return true; }
            @Override public void tick() { engage(getTarget()); }
            @Override public void stop() { getNavigation().stop(); cancelHammer(); }
        });
        goalSelector.addGoal(3,new WaterAvoidingRandomStrollGoal(this,.8){
            @Override public boolean canUse(){return Abbey.kind(BigTiansuluoEntity.this)!=3&&super.canUse();}
        });
        goalSelector.addGoal(4,new LookAtPlayerGoal(this,TiansuluoEntity.class,6,.05f));
        goalSelector.addGoal(5,new RandomLookAroundGoal(this));
    }

    boolean validEnemy(LivingEntity e) {
        return !condition.locked() && e!=null && e.isAlive() && !e.isRemoved() && e.level()==level() && !e.isSpectator()
            && !(e instanceof Player p && p.isCreative()) && !(e instanceof TiansuluoEntity)
            && !(e instanceof BigTiansuluoEntity) && !isAlliedTo(e) && canAttack(e)
            && level().getDifficulty()!=Difficulty.PEACEFUL && distanceToSqr(e)<=28*28;
    }
    public Mood mood() { return MOODS[entityData.get(MOOD)]; }
    public int wearStage() { return TiansuluoEntity.wearStage(this); }
    public boolean popped() { return popped; }

    private void updateMood(ServerLevel world) {
        boolean fighting=getTarget()!=null;
        boolean aware=nearby || fighting || tickCount<upsetUntil;
        if (!aware) alertSince=-1;
        else if (alertSince<0) alertSince=tickCount;
        float hp=getHealth()/getMaxHealth();
        Mood next;
        if (condition.shocked() || condition.folded() || hp<=.2f) next=Mood.SOB;
        else if (hp<=.45f) next=Mood.CRY;
        else if (tickCount<upsetUntil || hammerAge()>=0 || (fighting && tickCount-alertSince>=40)) next=Mood.ANGRY;
        else if (!fighting && snackUntil>tickCount) next=snackUntil-tickCount>32?Mood.CHEW:Mood.PROUD;
        else if (aware) next=Mood.STERN;
        else if (world.isNight() && getDeltaMovement().horizontalDistanceSqr()<.001 && Math.floorMod(tickCount+getId()*37,260)>=172)next=Mood.DOZE;
        else next=Math.floorMod(tickCount+getId()*37,260)<62 ? Mood.LAUGH : Mood.SMILE;
        if (next==mood()) return;
        entityData.set(MOOD,(byte)next.ordinal());
        if (isSilent() || !isAlive()) return;
        if (next==Mood.CRY || next==Mood.SOB)
            Voice.CRY.reaction(this);
        if (next==Mood.ANGRY && hammerAge()<0)
            world.sendParticles(ParticleTypes.ANGRY_VILLAGER,getX(),getY(1.04),getZ(),3,.21,.06,.21,0);
    }
    @Override public void tick() {
        super.tick();
        if (!isAlive()) return;
        condition.tick();
        if (level() instanceof ServerLevel world) {
            if(watch!=null)watch.tick(world);
            condition.checkBoss();
            if(watch==null&&nearby&&tickCount%1500==0&&getTarget()==null&&world.isDay()&&getHealth()>getMaxHealth()*.6f){
                int count=world.getEntitiesOfClass(TiansuluoEntity.class,getBoundingBox().inflate(8)).size();
                Voice.say(this,count==0?186:183+random.nextInt(4));
            }
            // Include creative onlookers in the facial response only. Spectators stay invisible.
            if (tickCount==1 || (tickCount+getId())%10==0)
                nearby=world.getNearestPlayer(getX(),getY(),getZ(),RANGE,
                    e -> e.isAlive() && !e.isSpectator())!=null;
            updateMood(world);
        } else {
            boolean crying=mood()==Mood.CRY || mood()==Mood.SOB;
            TiansuluoEntity.showStuffing(this,tickCount+getId(),wearStage(),getHealth()<=getMaxHealth()*.30f,crying);
        }
    }

    @Override public void die(DamageSource cause) {
        boolean wasDead=dead;
        super.die(cause);
        if (wasDead || !dead || isRemoved() || !(level() instanceof ServerLevel)) return;
        if(cause.getEntity() instanceof Player p)Bond.change(p,20);
        if(watch!=null)Milestones.victory(cause.getEntity() instanceof LivingEntity killer?killer:getKillCredit(),blade()?"gate_win":"lord_win");
        if(watch!=null&&Abbey.kind(this)==3){
            watch.bar.removeAllPlayers();Manor.win(this);
        }else if(watch!=null){
            watch.bar.removeAllPlayers();
            if(level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT))
                spawnAtLocation(net.minecraft.world.item.Items.GOAT_HORN);
            var w=(ServerLevel)level();
            Abbey.site(w,watch.bell).putBoolean("GateDown",true);
            for(var m:w.getEntitiesOfClass(TiansuluoEntity.class,getBoundingBox().inflate(48),m->watch.bell.equals(m.post)))
                m.standDown(w);
        }
        Voice.finish(this);
        cancelHammer();
        entityData.set(MOOD,(byte)Mood.SOB.ordinal());
        if (cause.is(DamageTypes.FELL_OUT_OF_WORLD) || cause.is(DamageTypes.GENERIC_KILL)) return;
        pendingBurst=true;
        Vec3 from=cause.getSourcePosition();
        if (from!=null) launch=position().subtract(from).multiply(1,0,1).normalize();
        playSound(Voice.SQUEEZE.get(),.74f,.65f);
    }
    @Override protected void tickDeath() {
        // Keep vanilla death, XP and the loot table. Fire the visual burst once before removal.
        if (pendingBurst && deathTime>=POP_TICK-1 && level() instanceof ServerLevel world) {
            pendingBurst=false;
            if (launch.lengthSqr()<.01) launch=Vec3.directionFromRotation(0,yBodyRot);
            Remains.scatter(world,this,Remains.Kind.BLAST,launch);
            playSound(SoundEvents.SLIME_SQUISH,1f,.73f);
            world.sendParticles(ParticleTypes.POOF,getX(),getY(.38),getZ(),25,.48,.35,.48,.12);
        }
        super.tickDeath();
    }
    @Override public void handleEntityEvent(byte id) {
        if (Voice.receive(this,id)) return;
        if(id==119){
            if(level().isClientSide&&Tiansuluo.detailed())for(int i=0;i<5+wearStage()*4;i++)
                level().addParticle(ParticleTypes.ITEM_SNOWBALL,getRandomX(.65),getY(.36),getRandomZ(.65),0,.1,0);
            return;
        }
        if (id==BURST) {
            if (level().isClientSide && !popped) {
                popped=true;
                dev.tiansuluo.client.Fragments.burst(this,Remains.Kind.BLAST);
            }
        } else if (id!=60 || !popped) super.handleEntityEvent(id);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if(watch!=null){
            tag.putLong("WaterGate",watch.bell.asLong());
            if(watch.rotation!=null)tag.putInt("GateRotation",watch.rotation.ordinal());
        }
        if(burrowHome!=null)tag.putLong("BurrowGuard",burrowHome.asLong());
        condition.write(tag);
        if (pendingBurst) tag.putBoolean("PendingCotton",true);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if(tag.contains("WaterGate")){
            commandPost(net.minecraft.core.BlockPos.of(tag.getLong("WaterGate")));
            if(tag.contains("GateRotation"))watch.rotation=net.minecraft.world.level.block.Rotation.values()[tag.getInt("GateRotation")&3];
        }
        if(tag.contains("BurrowGuard"))guard(net.minecraft.core.BlockPos.of(tag.getLong("BurrowGuard")));
        condition.read(tag);
        pendingBurst=isDeadOrDying() && tag.getBoolean("PendingCotton");
    }

    @Override public boolean hurt(DamageSource cause,float damage) {
        float before=getHealth();
        boolean hit=super.hurt(cause,damage);
        if(hit&&getHealth()<before&&level() instanceof ServerLevel w&&cause.getEntity() instanceof LivingEntity enemy
                &&!(enemy instanceof TiansuluoEntity)&&!(enemy instanceof BigTiansuluoEntity)){
            for(var ally:w.getEntitiesOfClass(BigTiansuluoEntity.class,getBoundingBox().inflate(16),
                    a->a!=this&&a.isAlive()&&!a.isNoAi()&&distanceToSqr(a)<=256&&a.validEnemy(enemy))){
                ally.alarm(enemy);
            }
        }
        if (hit && getHealth()<before && isAlive() && level() instanceof ServerLevel world) {
            if(cause.getEntity() instanceof Player p)Bond.change(p,2);
            condition.checkBoss();
            if (cause.getEntity() instanceof LivingEntity e) alarm(e);
            if(watch==null&&isAlive())Voice.say(this,getHealth()<getMaxHealth()*.2?192:191);
            upsetUntil=tickCount+80;
            updateMood(world);
            int stage=wearStage();
            playSound(Voice.TAP.get(),.6f,1.07f-.12f*stage);
            world.broadcastEntityEvent(this,(byte)119);
        }
        return hit;
    }
    void patted(Player player){
        Voice.say(this,random.nextBoolean()?162:187);upsetUntil=tickCount+70;
        playSound(SoundEvents.WOOL_HIT,.55f,.86f);
        alarm(player);
    }
    boolean blade(){return watch!=null&&Abbey.kind(this)!=3;}
    void alarm(LivingEntity attacker) {
        if (steward()==3||!isAlive() || isNoAi() || !validEnemy(attacker)) return;
        if (getTarget()!=attacker) {
            // Another attacker cannot redirect a blow already in progress.
            if (hammerAge()>=0 && validEnemy(getTarget())) return;
            cancelHammer();
            if(watch!=null)watch.ring(attacker);else Voice.say(this,getLastHurtByMob()==attacker?190:(random.nextBoolean()?163:188));
            setTarget(attacker);
            nextPath=unseen=nextOrder=0;
        }
        if (getTarget()==attacker && tickCount>=nextOrder) broadcastOrder(attacker);
    }
    private void broadcastOrder(LivingEntity target) {
        var group=level().getEntitiesOfClass(TiansuluoEntity.class,getBoundingBox().inflate(RANGE),
            m -> !m.demobilized() && !Uprising.rebel(m) && m.marine()!=17 && m.marine()!=13 && m.marine()!=10 && m.marine()!=9 && !m.bond.bound() && (watch==null?m.post==null:watch.bell.equals(m.post)) && m.isAlive() && !m.isBaby() && !m.stuffed() && !m.plush().locked() && !m.isNoAi() && distanceToSqr(m)<=RANGE*RANGE && !m.isAlliedTo(target));
        // Match angular slots in approach order so the two wings do not cross at the centre.
        double axis=Math.atan2(getZ()-target.getZ(),getX()-target.getX());
        group.sort(Comparator.<TiansuluoEntity>comparingDouble(m -> Math.IEEEremainder(
            Math.atan2(m.getZ()-target.getZ(),m.getX()-target.getX())-axis,2*Math.PI))
            .thenComparingInt(Entity::getId));
        for (int i=0;i<group.size();i++) group.get(i).order(this,target,i,group.size());
        nextOrder=tickCount+16;
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity victim=getTarget();
        if (victim!=null) {
            if (getSensing().hasLineOfSight(victim)) unseen=0;
            else unseen++;
            if (!validEnemy(victim) || unseen>60) {
                setTarget(null);
                cancelHammer();
                getNavigation().stop();
            } else if (tickCount>=nextOrder) broadcastOrder(victim);
        }
    }

    public int hammerAge() {
        int start=entityData.get(START);
        return start<0 ? -1 : ((int)level().getGameTime()-start)&Integer.MAX_VALUE;
    }
    void cancelHammer() { entityData.set(START,-1); }
    private void engage(LivingEntity victim) {
        if (!validEnemy(victim)) return;
        if(Manor.seated(this)||Abbey.data(this).getBoolean("Yield")){
            getNavigation().stop();getLookControl().setLookAt(victim,35,30);return;
        }
        int age=hammerAge();
        if (age<0) {
            getLookControl().setLookAt(victim,30,25);
            if (distanceToSqr(victim)>(blade()?4.8*4.8:2.3*2.3) || !getSensing().hasLineOfSight(victim)) {
                if (tickCount>=nextPath) {
                    getNavigation().moveTo(victim,1);
                    nextPath=tickCount+9;
                }
                return;
            }
            getNavigation().stop();
            if ((!blade()&&condition.lost()==2) || tickCount<nextHammer) return;
            aim=(float)Math.toDegrees(Math.atan2(getX()-victim.getX(),victim.getZ()-getZ()));
            entityData.set(START,(int)level().getGameTime()&Integer.MAX_VALUE);
            nextHammer=tickCount+56;
            if(blade())Voice.say(this,144);else if(watch==null)Voice.say(this,189);
            playSound(SoundEvents.ARMOR_EQUIP_IRON,.65f,.88f);
            age=0;
        }
        if(blade()&&age<WINDUP-7){
            float wanted=(float)Math.toDegrees(Math.atan2(getX()-victim.getX(),victim.getZ()-getZ()));
            aim=net.minecraft.util.Mth.approachDegrees(aim,wanted,8);
        }
        setYRot(aim);
        setYHeadRot(aim);
        setYBodyRot(aim);
        Vec3 front=Vec3.directionFromRotation(0,aim);
        ServerLevel world=(ServerLevel)level();
        if (age<WINDUP && age%4==0)
            world.sendParticles(ParticleTypes.ANGRY_VILLAGER,getX(),getY(1.05),getZ(),2,.25,.07,.25,0);
        if(Abbey.kind(this)==3&&age>=WINDUP-6&&age<WINDUP&&condition.lost()<2)
            setDeltaMovement(front.x*.36,getDeltaMovement().y,front.z*.36);
        if(blade()&&age<WINDUP&&age%4==0){
            for(int i=1;i<=5;i++)world.sendParticles(ParticleTypes.WAX_ON,getX()+front.x*i,getY()+.15,getZ()+front.z*i,2,.09,.02,.09,0);
        }
        if (age==WINDUP) {
            playSound(blade()?SoundEvents.PLAYER_ATTACK_SWEEP:SoundEvents.PLAYER_ATTACK_KNOCKBACK,.85f,.83f);
            if(blade())for(int i=2;i<=5;i++)
                world.sendParticles(ParticleTypes.SWEEP_ATTACK,getX()+front.x*i,getY()+1.6-i*.23,getZ()+front.z*i,1,0,0,0,0);
            world.sendParticles(ParticleTypes.SWEEP_ATTACK,getX()+front.x,getY(.55),getZ()+front.z,1,0,0,0,0);
            Vec3 dir=victim.position().subtract(position()).multiply(1,0,1).normalize();
            if (distanceToSqr(victim)<=(blade()?5.5*5.5:2.8*2.8) && Math.abs(getY()-victim.getY())<1.65
                    && front.dot(dir)>(blade()?.5:.64) && hasLineOfSight(victim)
                    && victim.hurt(damageSources().mobAttack(this),(float)getAttributeValue(Attributes.ATTACK_DAMAGE)*(blade()?2:1))) {
                victim.knockback(1.65,-dir.x,-dir.z);
                victim.hurtMarked=true;
                world.sendParticles(ParticleTypes.CRIT,victim.getX(),victim.getY(.5),victim.getZ(),15,.3,.22,.3,.25);
            }
        }
        if (age>=WINDUP+RECOVERY) cancelHammer();
    }
}
