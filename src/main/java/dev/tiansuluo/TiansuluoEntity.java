package dev.tiansuluo;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public class TiansuluoEntity extends AgeableMob implements GeoEntity, PlushState.Host {
    private static final EntityDataAccessor<Byte> CONDITION=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> FARM=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> FELT=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.BYTE);
    final TopMaking making=new TopMaking(this,FELT);
    public float feltProgress() { return making.progress(); }
    final Husbandry farm=new Husbandry(this,FARM);
    private static final EntityDataAccessor<Integer> MARINE=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.INT);
    BlockPos post;
    private int navalAction=-100;
    public float navalAge(float partial){return tickCount-navalAction+partial;}
    public int marine(){return entityData.get(MARINE);}
    void enlist(BlockPos pos,int role){
        post=pos;
        entityData.set(MARINE,role);
        if(pos!=null)restrictTo(pos,8);
        else {clearRestriction();setCustomName(null);}
    }
    @Override public boolean canBreatheUnderwater(){return marine()==2||marine()==16||super.canBreatheUnderwater();}
    @Override public double getPassengersRidingOffset(){return marine()==4?.76:super.getPassengersRidingOffset();}
    public int fatness() { return farm.stage(); }
    public boolean shorn() { return farm.shorn(); }
    public float bellyWidth() { return (shorn()?.86f:1f)*(1+fatness()*.145f); }
    @Override public EntityDimensions getDimensions(Pose pose) {
        var original=super.getDimensions(pose);
        if(farm==null)return original;
        if(marine()==4)return original.scale(1.85f,1);
        original=original.scale(sizeFactor());
        if(mouse())original=original.scale(.8f,low()?.62f:.8f);
        if (isBaby()) return original;
        // Apply fatness only after the inherited size and juvenile scaling.
        return original.scale(Math.max(1,bellyWidth()*.84f),1);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key==MARINE || key==FARM || key==VARIANT || key==LOW) refreshDimensions();
        if(key==LICK)lickAt=lickOffset().lengthSquared()>.001f?tickCount:-100;
    }
    public boolean stuffed() { return fatness()==4; }
    private final PlushState condition=new PlushState(this,CONDITION);
    @Override public PlushState plush() { return condition; }
    @Override public boolean isEffectiveAi() {
        return super.isEffectiveAi() && (condition==null || !condition.locked()) && (farm==null || !stuffed())
            && (!implanting() || isOnFire() || isPanicking() || isInWaterOrBubble());
    }
    @Override protected void jumpFromGround() {
        if (condition.lost()<2 && !condition.locked() && !stuffed()) super.jumpFromGround();
    }
    @Override protected net.minecraft.world.InteractionResult mobInteract(Player p,net.minecraft.world.InteractionHand hand) {
        if(marine()==17&&p.isShiftKeyDown()&&p.getItemInHand(hand).isEmpty()){
            Uprising.privateBook(this);return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(marine()==11)return Mission.speak(this,p,hand);
        if(marine()!=0)return net.minecraft.world.InteractionResult.PASS;
        if(p.getItemInHand(hand).is(net.minecraft.world.item.Items.FEATHER)){
            if(!level().isClientSide)LineageMenu.inspect(p,lineage,false);
            return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
        }
        var command=bond.interact(p,hand);
        if(command!=net.minecraft.world.InteractionResult.PASS)return command;
        var work=making.use(p,hand);
        if (work!=net.minecraft.world.InteractionResult.PASS) return work;
        var meal=farm.interact(p,hand);
        if (meal!=net.minecraft.world.InteractionResult.PASS) return meal;
        var result=condition.interact(p,hand);
        return result==net.minecraft.world.InteractionResult.PASS ? super.mobInteract(p,hand) : result;
    }
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.tiansuluo.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.tiansuluo.walk");
    private static final RawAnimation BOW = RawAnimation.begin().thenLoop("animation.tiansuluo.bow");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public enum Face { NORMAL, CALM, WINK, JOY, SAD, SCARED, CRYING, SOBBING, ANGRY,
        LOVE, STAR, HUNGRY, CHEW, SLEEPY, SMUG, STARTLED, FOCUS, SUSPICIOUS, DIRTY, RELIEF }
    Lineage lineage=Lineage.founder(0);
    final FieldSkills skills=new FieldSkills(this);
    final Expressions expressions=new Expressions();
    public enum Variant {
        NORMAL(0), TONGUE(1), MOUSE(2), ALBINO(4), ROUND(8), MANYFOOT(16), GIANT(32), DWARF(64), FLEECE(128), OILY(256);
        private final int bit;
        Variant(int bit){this.bit=bit;}
        public int bit(){return bit;}
        public String key(){return name().toLowerCase(java.util.Locale.ROOT);}
        static Variant parse(String key){
            for(Variant v:VARIANTS)if(v.name().equalsIgnoreCase(key))return v;
            return NORMAL;
        }
    }
    private static final Variant[] VARIANTS=Variant.values();
    private static final EntityDataAccessor<Integer> VARIANT=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.INT);
    public int traits(){return entityData.get(VARIANT);}
    public Variant variant(){return Lineage.first(traits());}
    public boolean has(Variant v){return (traits()&v.bit())!=0;}
    public boolean albino(){return has(Variant.ALBINO);}
    public boolean round(){return has(Variant.ROUND);}
    private static final EntityDataAccessor<Boolean> LOW=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<org.joml.Vector3f> LICK=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.VECTOR3);
    private static final java.util.UUID QUICK=java.util.UUID.fromString("064431a7-0505-47e5-b4e3-c6412c6b9a85");
    private int lickAt=-100;
    public float sizeFactor(){return has(Variant.GIANT)?1.52f:has(Variant.DWARF)?.62f:1f;}
    public boolean mouse(){return has(Variant.MOUSE);}
    public boolean longTongue(){return has(Variant.TONGUE);}
    public boolean low(){return entityData.get(LOW);}
    private float oldDuck,duck;
    public float duck(float partial){return oldDuck+(duck-oldDuck)*partial;}
    public float lickAge(float partial){return tickCount-lickAt+partial;}
    public org.joml.Vector3f lickOffset(){return entityData.get(LICK);}
    void lick(Vec3 target){
        if(!longTongue())return;
        Vec3 d=target.subtract(position());
        entityData.set(LICK,new org.joml.Vector3f((float)d.x,(float)d.y,(float)d.z),true);
        lickAt=tickCount;
        getLookControl().setLookAt(target);
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        setYRot(yaw);setYHeadRot(yaw);setYBodyRot(yaw);
    }
    void variant(Variant value){applyLineage(Lineage.founder(value.bit()));}
    void applyLineage(Lineage value){
        lineage=value;
        entityData.set(VARIANT,value.traits());
        if(!level().isClientSide){
            var speed=getAttribute(Attributes.MOVEMENT_SPEED);
            speed.removeModifier(QUICK);
            if(mouse())speed.addTransientModifier(new AttributeModifier(QUICK,"Mouse stride",Tiansuluo.MOUSE_SPEED.get(),AttributeModifier.Operation.MULTIPLY_TOTAL));
            else entityData.set(LOW,false);
            TraitEffects.apply(this);
        }
    }
    @Override protected net.minecraft.network.chat.Component getTypeName(){
        return traits()!=0?Lineage.summary(traits()):super.getTypeName();
    }
    @Override public void playSound(net.minecraft.sounds.SoundEvent sound,float volume,float pitch){
        super.playSound(sound,mouse()?volume*.45f:volume,pitch);
    }
    private int sneakUntil;
    void sneakMeal(){if(mouse())sneakUntil=tickCount+24;}
    private void crouch(){
        if(!mouse()||isBaby())return;
        boolean down=tickCount<sneakUntil||isPanicking()||getDeltaMovement().horizontalDistanceSqr()>.0007||!getNavigation().isDone();
        if(!down && (tickCount%4==0 || low())){
            var area=getBoundingBox();
            down=!level().noCollision(this,new net.minecraft.world.phys.AABB(area.minX,getY()+.40,area.minZ,area.maxX,getY()+.57,area.maxZ));
        }
        entityData.set(LOW,down);
    }
    static Variant randomForm(net.minecraft.util.RandomSource rng){return VARIANTS[1+rng.nextInt(VARIANTS.length-1)];}
    void rollVariant(int chance) {
        variant(random.nextInt(100)<chance?randomForm(random):Variant.NORMAL);
    }
    private SquadGoal squad;
    BurrowErrand errand;
    final Bond bond=new Bond(this);
    private static final EntityDataAccessor<ItemStack> HAT=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.ITEM_STACK);
    @Override public void push(net.minecraft.world.entity.Entity other){
        // A single-width heading has no passing lane when the digger and shovel trade places.
        if(other instanceof TiansuluoEntity peer && bond!=null&&peer.bond!=null
            &&bond.inPassage()&&peer.bond.inPassage()&&bond.controlKey.equals(peer.bond.controlKey))return;
        super.push(other);
    }
    private int toolStrike=-20;
    public ItemStack headTool(){return entityData.get(HAT);}
    void headTool(ItemStack stack){entityData.set(HAT,stack);}
    public float strikeAge(float partial){return (tickCount-toolStrike)+partial;}
    private static final EntityDataAccessor<ItemStack> PARCEL=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Byte> BADGE=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.BYTE);
    public static final int IMPLANT_TICKS=120;
    // Only send the deadline on start, load and finish. Both sides share level game time.
    private static final EntityDataAccessor<Long> STITCH_END=SynchedEntityData.defineId(TiansuluoEntity.class,EntityDataSerializers.LONG);
    void implantTicks(int left){
        entityData.set(STITCH_END,left<=0?0L:level().getGameTime()+Math.min(left,IMPLANT_TICKS));
    }
    public int implantLeft(){
        return (int)Math.max(0,Math.min(IMPLANT_TICKS,entityData.get(STITCH_END)-level().getGameTime()));
    }
    public boolean implanting(){return implantLeft()>0;}
    void badge(int value){entityData.set(BADGE,(byte)value);}
    public int badge(){return entityData.get(BADGE);}
    ItemStack parcel(){return entityData.get(PARCEL);}
    void parcel(ItemStack goods){entityData.set(PARCEL,goods);}
    public ItemStack mouth(){return !parcel().isEmpty()?parcel():hasHarvest()?getMainHandItem():ItemStack.EMPTY;}
    
    public boolean hasHarvest(){return Husbandry.produce(getMainHandItem());}
    private static final EntityDataAccessor<Byte> REACTION =
        SynchedEntityData.defineId(TiansuluoEntity.class, EntityDataSerializers.BYTE);
    private static final int RUN = 1, CRY = 2, WAIL = 4, SOOT = 8, HATCH = 16, WATCH = 32, BEG = 64;
    private static final net.minecraft.resources.ResourceLocation LEADER = Tiansuluo.id("big_tiansuluo");
    private boolean firstBow, pendingFire;
    private int companionId = -1;
    private int reliefUntil;
    private long alarmAt;
    long lostLeaderAt;
    long voiceUntil, nextChat, nextPlea;
    static final int ALERT_RANGE = 12;
    private int panicTicks, cryTicks, sootTicks, hatchTicks;
    private static final EntityDataAccessor<Byte> EXPRESSION =
        SynchedEntityData.defineId(TiansuluoEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> CHAR =
        SynchedEntityData.defineId(TiansuluoEntity.class, EntityDataSerializers.BYTE);
    private static final Face[] FACES=Face.values();
    static final int MIN_FACE_TICKS=16;
    private int faceUntil, burnTime, trailClock;
    private float visualChar;
    private boolean wasBurning;
    private Vec3 danger;
    private float hitStrength;

    public int wearStage() { return wearStage(this); }
    static int wearStage(LivingEntity mob) {
        float fraction=mob.getHealth()/mob.getMaxHealth();
        return fraction>=.75f ? 0 : fraction>=.50f ? 1 : mob.getHealth()*10>=mob.getMaxHealth()*3 ? 2 : 3;
    }

    @Override public void die(DamageSource cause) {
        boolean wasDead=dead;
        super.die(cause);
        // A cancelled Forge death or a second call must not spawn another set of parts.
        if (!wasDead && dead && level() instanceof ServerLevel world && !isRemoved()) {
            if(cause.getEntity() instanceof Player p) {Bond.change(p,isBaby()?10:15);bond.hit(p);}
            bond.died();
            Voice.finish(this);
            Remains.breakApart(world,this,cause,hitStrength);
        }
    }

    @Override public void handleEntityEvent(byte id) {
        if(id==SquadGoal.SWING){navalAction=tickCount;return;}
        if(id==SquadGoal.SHOT){navalAction=tickCount-14;return;}
        if(id==119){
            if(level().isClientSide&&Tiansuluo.detailed())for(int i=0;i<22;i++)
                level().addParticle(ParticleTypes.ITEM_SNOWBALL,getRandomX(.65),getY(.36),getRandomZ(.65),0,.1,0);
            return;
        }
        if(id==Yard.ACTION){toolStrike=tickCount;return;}
        if (Voice.receive(this,id)) return;
        if (id>=Remains.BURST && id<Remains.BURST+Remains.Kind.HUSK.ordinal()) {
            if (level().isClientSide) dev.tiansuluo.client.Fragments.burst(this,Remains.Kind.values()[id-Remains.BURST]);
        } else if (id!=60) super.handleEntityEvent(id);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MARINE,0);
        entityData.define(HAT,ItemStack.EMPTY);entityData.define(STITCH_END,0L);entityData.define(PARCEL,ItemStack.EMPTY);entityData.define(BADGE,(byte)0);
        entityData.define(FELT,(byte)0);
        entityData.define(LOW,false);entityData.define(LICK,new org.joml.Vector3f());
        entityData.define(VARIANT,0);
        entityData.define(FARM,(byte)0);
        entityData.define(CONDITION,(byte)0);
        entityData.define(REACTION, (byte)0);
        entityData.define(EXPRESSION, (byte)0);
        entityData.define(CHAR, (byte)0);
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType reason, SpawnGroupData data, CompoundTag tag) {
        wild=reason==MobSpawnType.NATURAL || reason==MobSpawnType.CHUNK_GENERATION;
        if(wild)rollVariant(Tiansuluo.WILD_VARIANTS.get());
        companion=wild && data==null && random.nextInt(100)<18;
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason,
            data==null ? new AgeableMobGroupData(false) : data, tag);
        if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.DISPENSER) {
            hatchTicks = 36;
            syncReaction();
        }
        return result;
    }

    private boolean wild, companion, raised, revolt;
    private java.util.UUID offender;
    private long rememberUntil;
    LivingEntity recentOffender(ServerLevel world) {
        return offender!=null && world.getGameTime()<rememberUntil && world.getEntity(offender) instanceof LivingEntity e ? e : null;
    }
    void reportAttack(ServerLevel server,LivingEntity attacker) {
        if (attacker instanceof PlushState.Host || attacker.isSpectator() || attacker instanceof Player p && p.isCreative()) return;
        for (var baby:server.getEntitiesOfClass(TiansuluoEntity.class,getBoundingBox().inflate(ALERT_RANGE),
                e->(e.raised || e.revolt) && e.isAlive() && distanceToSqr(e)<=ALERT_RANGE*ALERT_RANGE)) {
            baby.offender=attacker.getUUID();
            baby.rememberUntil=server.getGameTime()+1200;
        }
        for (var boss:server.getEntitiesOfClass(BigTiansuluoEntity.class,getBoundingBox().inflate(BigTiansuluoEntity.RANGE),
                b -> (b.watch==null?post==null:b.watch.bell.equals(post)) && b.isAlive() && distanceToSqr(b)<=BigTiansuluoEntity.RANGE*BigTiansuluoEntity.RANGE))
            boss.alarm(attacker);
    }
    @Override public TiansuluoEntity getBreedOffspring(ServerLevel w,AgeableMob other) {
        return Tiansuluo.MOB.get().create(w);
    }
    void hatch(){hatch(ItemStack.EMPTY);}
    void hatch(ItemStack egg) {
        var record=egg.getTagElement(Lineage.KEY);
        if(Lineage.marked(record))applyLineage(Lineage.read(record));
        else rollVariant(Tiansuluo.HATCH_VARIANTS.get());
        setAge(-24000);
        setPersistenceRequired();
        raised=true;
        hatchTicks=36;
        syncReaction();
    }
    @Override protected void ageBoundaryReached() {
        super.ageBoundaryReached();
        if (level().isClientSide) return;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(isBaby()?4:12);
        if (isBaby()) setHealth(Math.min(4,getHealth()));
        else {
            setHealth(Math.min(12,getHealth()+8));
            if (raised) {
                raised=false;
                revolt=random.nextInt(50)==0 && condition.lost()==0;
            }
        }
    }
    private int excuse, excuseAt;
    boolean demobilized(){return level().getGameTime()<getPersistentData().getLong("FledUntil");}
    void standDown(ServerLevel w){
        var home=post;
        if(home==null)return;
        squad.dismiss();lostLeaderAt=0;
        stopRiding();ejectPassengers();enlist(null,0);
        getPersistentData().remove("FloatingCotton");
        getPersistentData().putLong("FledUntil",w.getGameTime()+200);
        var hp=getAttribute(Attributes.MAX_HEALTH);
        hp.setBaseValue(12);setHealth(Math.min(getHealth(),getMaxHealth()));
        refreshDimensions();
        var witness=w.getNearestPlayer(getX(),getY(),getZ(),18,false);
        flee(witness==null?Vec3.atCenterOf(home):witness.position(),90);
        var record=Abbey.site(w,home,false);
        if(witness!=null&&!record.getBoolean("PanicLine")){
            Abbey.site(w,home).putBoolean("PanicLine",true);
            // Wait for the captain’s death line, then retry if a nearby voice is still active.
            excuse=216+random.nextInt(5);
            excuseAt=tickCount+48;
        }
    }
    void startle(Player p) { cryTicks=45; flee(p.position(),55); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    public TiansuluoEntity(EntityType<? extends TiansuluoEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.MOVEMENT_SPEED, .19)
            .add(Attributes.ATTACK_DAMAGE,3);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this){
            @Override public boolean canUse(){return !((marine()==2||marine()==16)&&getTarget()!=null)&&super.canUse();}
        });
        goalSelector.addGoal(0,new Abbey.Duty(this));
        goalSelector.addGoal(2,new Goal(){
            {setFlags(java.util.EnumSet.of(Flag.MOVE));}
            public boolean canUse(){return post!=null && getTarget()==null && !isOnFire();}
            public void tick(){
                if(post==null)return;
                if(marine()==3 && !isPassenger() && tickCount%20==0){
                    for(var raft:level().getEntitiesOfClass(TiansuluoEntity.class,getBoundingBox().inflate(3),
                        r->r.marine()==4&&post.equals(r.post)&&!r.isVehicle())){
                        if(startRiding(raft,true)){Voice.say(raft,167);break;}
                    }
                }
                if(!isPassenger()&&tickCount%40==0&&!post.closerToCenterThan(position(),7))
                    getNavigation().moveTo(post.getX()+.5,post.getY(),post.getZ()+.5,1);
            }
        });
        squad=new SquadGoal(this);
        goalSelector.addGoal(1,squad);
        goalSelector.addGoal(1, new Goal() {
            { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
            @Override public boolean canUse() { return isBegging(); }
            @Override public void start() { getNavigation().stop(); }
            @Override public void tick() {
                Player nearby = level().getNearestPlayer(TiansuluoEntity.this, 12);
                if (nearby != null) {
                    double dx=nearby.getX()-getX(), dz=nearby.getZ()-getZ();
                    float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
                    setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(),yaw,24f));
                    setYHeadRot(getYRot());
                    setYBodyRot(getYRot());
                }
            }
        });
        goalSelector.addGoal(1, new FleeGoal(this));
        goalSelector.addGoal(2, new Goal() {
            private Player greeter;
            { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK)); }
            @Override public boolean canUse() {
                if (hatchTicks == 0) return false;
                greeter = level().getNearestPlayer(TiansuluoEntity.this, 7);
                return greeter != null;
            }
            @Override public boolean canContinueToUse() {
                return hatchTicks > 0 && greeter.isAlive() && !greeter.isSpectator() && distanceToSqr(greeter) < 49;
            }
            @Override public void tick() {
                getLookControl().setLookAt(greeter, 35, 20);
            }
            @Override public void stop() { greeter = null; }
        });
        goalSelector.addGoal(2,new Nursery.Follow(this));
        goalSelector.addGoal(2,new Porter(this));
        errand=new BurrowErrand(this);
        goalSelector.addGoal(2,errand);
        goalSelector.addGoal(2,new ForageGoal(this));
        goalSelector.addGoal(3, new RandomStrollGoal(this, 1.0) {
            @Override protected Vec3 getPosition() {
                Vec3 p=super.getPosition();
                return errand.inside(p)?p:null;
            }
        });
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 7f));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if(Uprising.shields(this,source))amount*=.18f;
        boolean fire = source.is(DamageTypeTags.IS_FIRE);
        boolean hit;
        hitStrength=amount;
        try { hit = super.hurt(source, fire ? (has(Variant.OILY)?3.5f:2.5f) * amount : amount); }
        finally { hitStrength=0; }
        if (!hit || amount <= 0 || !(level() instanceof ServerLevel server)) return hit;
        if(marine()==17&&getHealth()<=getMaxHealth()*.5)Uprising.privateBook(this);
        if(isAlive()&&source.getEntity() instanceof Player p){Bond.change(p,2);bond.hit(p);}
        if (isAlive()) farm.wake();
        if (source.getEntity() instanceof LivingEntity attacker) {
            if (isAlive() && !isBaby() && amount>=5 && getHealth()<getMaxHealth()*.30f && random.nextInt(4)==0)
                condition.lose(2);
            if(isAlive() && has(Variant.GIANT) && !condition.locked() && attacker instanceof net.minecraft.world.entity.monster.Enemy
                && attacker.distanceToSqr(this)<6.25 && source.getDirectEntity()==attacker)
                attacker.knockback(.95, getX()-attacker.getX(), getZ()-attacker.getZ());
            reportAttack(server,attacker);
        }
        Vec3 threat = source.getEntity() != null ? source.getEntity().position() : source.getSourcePosition();
        boolean interrupted=isAlive() && longTongue() && lickAge(0)<11;
        if(interrupted){
            entityData.set(LICK,new org.joml.Vector3f());
            skills.interrupt();
        }
        if (fire) {
            scorch(server);
        } else {
            if (isAlive() && !squad.active()) {
                cryTicks = 90;
                flee(threat,interrupted?130:90);
                if (!isBegging() && !isOnFire()) (isLeaking() ? Voice.LEAK : Voice.HURT).speak(this);
            }
            // Even a lethal hit can startle the rest of the group.
            alertOthers(server, threat != null ? threat : position());
            if (isAlive()) server.sendParticles(ParticleTypes.CLOUD, getX(), getY(.52), getZ(),
                isBaby()?4:8 + random.nextInt(5), getBbWidth()*.25, getBbHeight()*.17, getBbWidth()*.25, isBaby()?.025:.045);
            playSound(SoundEvents.WOOL_BREAK, .85f, .9f + random.nextFloat() * .2f);
        }
        return hit;
    }

    private void alertOthers(ServerLevel server, Vec3 threat) {
        // Reservoir sampling keeps every eligible witness equally likely, regardless of entity order.
        TiansuluoEntity first=null, second=null;
        int eligible=0;
        for (TiansuluoEntity other : server.getEntitiesOfClass(TiansuluoEntity.class,
                getBoundingBox().inflate(ALERT_RANGE), it -> it != this && it.isAlive()
                    && distanceToSqr(it) <= ALERT_RANGE * ALERT_RANGE)) {
            // A witness never forwards an alarm or overwrites a direct hit.
            if (!other.squad.active() && other.cryTicks == 0 && !other.isOnFire()) {
                boolean startled = !other.isPanicking();
                other.flee(threat, 70);
                if (startled && !other.isSilent() && other.isPanicking()) {
                    int slot=random.nextInt(++eligible);
                    if (slot==0) {
                        second=first;
                        first=other;
                    } else if (slot==1) second=other;
                }
            }
        }
        if (first==null) return;
        long now=server.getGameTime();
        long start=Math.max(now+5,voiceUntil+2);
        first.alarmAt=start;
        // Leave room for the first voice. For longer opening lines only distant groups can answer.
        if (second!=null && random.nextBoolean()) {
            second.alarmAt=start+(start+41<now+70 ? 41 : 12);
        }
    }

    SquadGoal.Phase combatPhase() { return squad.phase(); }
    void order(BigTiansuluoEntity leader,LivingEntity target,int index,int count) {
        if (!isBaby() && !condition.locked() && !stuffed() && squad.accept(leader,target,index,count)) {
            clearPanic();
            syncReaction();
            Voice.RALLY.speak(this);
        }
    }
    private void clearPanic() {
        if (!isOnFire()) {
            panicTicks=cryTicks=hatchTicks=reliefUntil=0;
            alarmAt=0;
            danger=null;
        }
    }

    private void flee(Vec3 from, int ticks) {
        if (panicTicks == 0 || cryTicks > 0) getNavigation().stop();
        danger = from;
        panicTicks = Math.max(panicTicks, ticks);
        hatchTicks = 0;
        syncReaction();
    }

    private void scorch(ServerLevel server) {
        if (!wasBurning && (isOnFire() || sootTicks == 0)) {
            pendingFire = !Voice.FIRE.speak(this);
            alertOthers(server, position());
        }
        if (!wasBurning) {
            trailClock=0;
            burnTime=Math.max(4,burnTime);
        }
        wasBurning = isOnFire();
        sootTicks = 300;
        if (!isAlive()) {
            syncReaction();
            return;
        }
        cryTicks = Math.max(cryTicks, 60);
        flee(position(), 60);
    }

    @Override public void tick() {
        super.tick();
        if (!isAlive()) return;
        condition.tick();
        if (level() instanceof ServerLevel server) {
            bond.tick();
            if(post==null)farm.tick(server);
            if(longTongue()&&tickCount-lickAt==12)entityData.set(LICK,new org.joml.Vector3f());
            if(traits()!=0){
                if(tickCount==1||tickCount%5==0)TraitEffects.tick(this,server);
                TraitEffects.motion(this);
            }
            crouch();skills.tick(server);
            if (companion) {
                companion=false;
                Nursery.leader(server,this,false);
            }
            if (revolt && !condition.locked() && (tickCount%20==0 || tickCount==1)) {
                if (server.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL || condition.lost()!=0) revolt=false;
                else if (Nursery.leader(server,this,true)) { discard(); return; }
            }
            if(post!=null&&Abbey.kind(this)==0&&(tickCount==1||tickCount%40==0)
                    &&Abbey.site(server,post,false).getBoolean("GateDown"))standDown(server);
            if(excuse!=0&&tickCount>=excuseAt&&isAlive()){
                Voice.say(this,excuse);
                if(getPersistentData().getInt("LastSpoken")==excuse||!Tiansuluo.VOICES.get()||tickCount>=excuseAt+80){
                    var line=net.minecraft.network.chat.Component.translatable("abbey.excuse"+(excuse-216));
                    for(var p:server.players())if(distanceToSqr(p)<24*24)p.displayClientMessage(line,false);
                    excuse=0;
                }
            }
            squad.expireIfNeeded();
            if (squad.active()) clearPanic();
            if (hatchTicks == 36 && !isOnFire() && !isLeaking()) Voice.HATCH.speak(this);
            if (hatchTicks > 0) hatchTicks--;
            if (panicTicks > 0 && --panicTicks == 0) danger = null;
            if (cryTicks > 0) cryTicks--;
            if (sootTicks > 0) sootTicks--;
            if (isOnFire()) {
                if (!wasBurning) scorch(server);
                burnTime=Math.min(80,burnTime+1);
                if (++trailClock>=12) {
                    trailClock=0;
                    double dx=getX()-xo,dz=getZ()-zo;
                    if (onGround() && dx*dx+dz*dz>.001 && random.nextFloat()<.25f) {
                        double step=.5/Math.sqrt(dx*dx+dz*dz);
                        ignite(server,BlockPos.containing(getX()-dx*step,getY()+.05,getZ()-dz*step));
                    }
                }
                sootTicks = 300;
                cryTicks = Math.max(cryTicks, 60);
                panicTicks = Math.max(panicTicks, 60);
            } else if (isInWaterOrBubble() || sootTicks==0) {
                sootTicks=burnTime=0;
            }
            if (wasBurning && !isOnFire() && isInWaterOrBubble()) {
                reliefUntil=tickCount+64;
                expressions.show(this,Face.RELIEF,110);
            }
            wasBurning = isOnFire();
            syncReaction();
            tickSpeech();
        } else {
            oldDuck=duck;
            duck=net.minecraft.util.Mth.approach(duck,low()?1f:0f,.25f);
            visualChar=net.minecraft.util.Mth.approach(visualChar,entityData.get(CHAR)/80f,.045f);
            showEffects();
        }
    }

    private void tickSpeech() {
        if (!Tiansuluo.VOICES.get() || isSilent()) return;
        long now=level().getGameTime();
        if (nextChat==0) nextChat=now+Voice.chatInterval(random);
        if (isOnFire()) {
            reliefUntil=0;
            if (pendingFire && tickCount%10==0 && Voice.FIRE.speak(this)) pendingFire=false;
            return;
        }
        if (lostLeaderAt!=0 && now>=lostLeaderAt) {
            lostLeaderAt=0;
            if (!squad.active() && !condition.locked() && !isBegging() && !isPanicking()) Voice.ORPHAN.speak(this);
        }
        if (squad.active() || condition.locked()) return;
        if (isBegging()) {
            if (now>=nextPlea) {
                Voice line=firstBow ? Voice.BOW : Voice.PLEAD;
                if (line.speak(this)) firstBow=false;
                else if (nextPlea<=now) nextPlea=now+10+random.nextInt(11);
            }
            return;
        }
        if (reliefUntil>tickCount) {
            if (tickCount%5==0 && Voice.RELIEF.speak(this)) reliefUntil=0;
            return;
        }
        if (isPanicking()) {
            if (alarmAt==now && cryTicks==0) Voice.ALARM.speak(this);
            if (cryTicks==34 && !isCharred() && !isLeaking()) Voice.CRY.speak(this);
            return;
        }
        if (bond.braced() || isLeaking() || isCharred() || hatchTicks>0) return;
        if (now>=nextChat) {
            Player listener=level().getNearestPlayer(this,12);
            boolean watching=listener!=null && distanceToSqr(listener)<=49 && (entityData.get(REACTION)&WATCH)!=0;
            Voice line=watching ? Bond.greeting(listener) : Voice.idle(this);
            if (listener==null || !line.speak(this)) nextChat=now+Voice.chatInterval(random);
        }
    }

    private boolean isNearbyCompanion(Entity other) {
        return other!=null && other!=this && other.isAlive()
            && distanceToSqr(other)<=ALERT_RANGE*ALERT_RANGE
            && (other instanceof TiansuluoEntity || LEADER.equals(EntityType.getKey(other.getType())));
    }

    private boolean shouldBeg() {
        if (condition.locked() || stuffed() || isBaby() || squad.active() || !isAlive() || getHealth()*10>=getMaxHealth()*3 || isOnFire() || isFreezing()
                || isInWaterOrBubble() || isInLava()) return false;

        // A single live companion is enough. Always recheck its distance and never cache solitude.
        if (companionId!=-1 && isNearbyCompanion(level().getEntity(companionId))) return false;
        var found=new java.util.ArrayList<LivingEntity>(1);
        level().getEntities(EntityTypeTest.forClass(LivingEntity.class),getBoundingBox().inflate(ALERT_RANGE),
            this::isNearbyCompanion,found,1);
        companionId=found.isEmpty() ? -1 : found.get(0).getId();
        return found.isEmpty();
    }

    boolean ignite(ServerLevel world,BlockPos pos) {
        if (!isOnFire() || !isAlive() || isInWaterRainOrBubble() || !Tiansuluo.SPREAD_FIRE.get()
            || !world.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)
            || !world.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            || !ForgeEventFactory.getMobGriefingEvent(world,this)
            || !world.isLoaded(pos) || world.isRainingAt(pos) || !world.isEmptyBlock(pos)) return false;
        var fire=BaseFireBlock.getState(world,pos);
        return fire.is(Blocks.FIRE) && fire.canSurvive(world,pos) && world.setBlockAndUpdate(pos,fire);
    }

    float burnFraction() { return Math.min(1,burnTime/80f); }
    public float scorchAmount() { return isCharred()?visualChar:0; }

    // Timers remain server-side. Only transitions change the synchronized byte.
    private void syncReaction() {
        boolean wasBegging=isBegging();
        boolean beg=shouldBeg();
        if (beg) {
            if (!wasBegging) {
                getNavigation().stop();
                firstBow=true;
            }
            panicTicks=cryTicks=hatchTicks=0;
            danger=null;
        }
        int flags = condition.locked() ? CRY|WAIL : beg ? BEG : panicTicks > 0 ? RUN : 0;
        if (cryTicks > 0) flags |= CRY;
        if (cryTicks > 60 || isOnFire()) flags |= WAIL;
        if (sootTicks > 0) flags |= SOOT;
        if (hatchTicks > 0) flags |= HATCH;
        if (getLookControl().isLookingAtTarget()) flags |= WATCH;
        entityData.set(REACTION, (byte)flags);
        entityData.set(CHAR,(byte)(Math.min(burnTime,sootTicks*4)/4*4));
        Face candidate=desiredFace(flags);
        if (candidate!=face() && (bond.braced() || wasBegging!=beg || candidate==Face.ANGRY || face()==Face.ANGRY || tickCount>=faceUntil || priority(candidate)>priority(face()))) {
            entityData.set(EXPRESSION,(byte)candidate.ordinal());
            faceUntil=tickCount+MIN_FACE_TICKS;
        }
    }

    Vec3 danger() { return danger; }
    public boolean isBegging() { return (entityData.get(REACTION) & BEG) != 0; }
    public boolean isPanicking() { return (entityData.get(REACTION) & RUN) != 0; }
    public boolean isCharred() { return isOnFire() || (entityData.get(REACTION) & SOOT) != 0; }
    public boolean isLeaking() { return isAlive() && getHealth() <= getMaxHealth() / 3f; }

    public Face face() { return FACES[entityData.get(EXPRESSION)]; }

    private static int priority(Face f) {
        return switch (f) {
            case SOBBING -> 4;
            case CRYING -> 3;
            case SCARED -> 2;
            case SAD -> 1;
            default -> 0;
        };
    }

    private Face desiredFace(int flags) {
        if (isOnFire() || (flags & (WAIL | BEG)) != 0) return Face.SOBBING;
        if (bond.braced()) {
            if(implanting() || (flags & (RUN|CRY))!=0 || bond.signal()>=8 || isLeaking())return Face.SOBBING;
            return Face.CRYING;
        }
        if (squad.active()) return Face.ANGRY;
        if ((flags & CRY) != 0) return Face.CRYING;
        if ((flags & RUN) != 0) return Face.SCARED;
        if (isLeaking()) return Face.SAD;
        if (isCharred()) return Face.DIRTY;
        if ((flags & HATCH)!=0) return hatchTicks>18?Face.STARTLED:Face.JOY;
        return expressions.quiet(this,(flags & WATCH)!=0);
    }

    // Smaller flames leave the face and scorched hood visible on a 0.7-block mob.
    @Override public boolean displayFireAnimation() { return false; }

    private void showEffects() {
        int phase = tickCount + getId();
        if (isOnFire() && phase % 2 == 0) {
            level().addParticle(ParticleTypes.FLAME, getRandomX(.78), getY(.32), getRandomZ(.78), 0,.024,0);
            level().addParticle(ParticleTypes.SMOKE, getRandomX(.65), getY(.9), getRandomZ(.65), 0,.025,0);
        }
        showStuffing(this,phase,wearStage(),isLeaking(),(entityData.get(REACTION) & CRY)!=0);
    }

    static void showStuffing(LivingEntity mob,int phase,int stage,boolean leaking,boolean tears) {
        if(!Tiansuluo.detailed())return;
        double scale=mob.getBbHeight()/.7;
        if (stage>=2 && !mob.isOnFire() && phase % (stage==3?7:18)==0) {
            double turn=Math.toRadians(mob.yBodyRot);
            mob.level().addParticle(ParticleTypes.FALLING_HONEY, mob.getX()-scale*.25*Math.sin(turn)+scale*.06*Math.cos(turn),
                mob.getY(.33),mob.getZ()+scale*.25*Math.cos(turn)+scale*.06*Math.sin(turn),0,0,0);
        }
        if (leaking && phase % 4 == 0) {
            // Keep loose fibres below the chin. They carry no loot or server entities.
            double angle = mob.getRandom().nextDouble() * Math.PI * 2;
            double x = Math.sin(angle), z = Math.cos(angle);
            double px = mob.getX() + x * scale*.245, pz = mob.getZ() + z * scale*.245;
            mob.level().addParticle(ParticleTypes.ITEM_SNOWBALL, px, mob.getY(.36), pz, x*.045,.025,z*.045);
            mob.level().addParticle(ParticleTypes.SNOWFLAKE, px, mob.getY(.31), pz, x*.015,-.02,z*.015);
        }
        if (tears && phase % 10 == 0) {
            double yaw = Math.toRadians(mob.getYHeadRot());
            double side = phase % 20 == 0 ? scale*.088 : scale*-.088;
            mob.level().addParticle(ParticleTypes.FALLING_WATER, mob.getX() - scale*.21*Math.sin(yaw) + side*Math.cos(yaw),
                mob.getY(.57), mob.getZ() + scale*.21*Math.cos(yaw) + side*Math.sin(yaw), 0,-.02,0);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if(post!=null){tag.putLong("GatePost",post.asLong());tag.putInt("Marine",marine());}
        condition.write(tag);
        var bonds=new CompoundTag();bond.write(bonds);tag.put("Bonds",bonds);
        farm.write(tag);
        errand.write(tag);
        making.write(tag);
        lineage.write(tag);
        tag.putBoolean("Wild",wild); tag.putBoolean("WithLeader",companion);
        if (offender!=null && rememberUntil>level().getGameTime()) {
            tag.putUUID("Offender",offender);
            tag.putLong("RememberUntil",rememberUntil);
        }
        tag.putBoolean("Raised",raised); tag.putBoolean("Revolt",revolt);
        if (sootTicks > 0) {
            tag.putInt("SootTicks", sootTicks);
            tag.putInt("Scorch",burnTime);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if(tag.contains("GatePost")){
            enlist(BlockPos.of(tag.getLong("GatePost")),tag.getInt("Marine"));
            if(Abbey.kind(this)==3)restrictTo(post,24);
        }
        condition.read(tag);
        bond.read(tag.getCompound("Bonds"));
        farm.read(tag);
        errand.read(tag);
        making.read(tag);
        applyLineage(Lineage.read(tag));
        wild=tag.getBoolean("Wild"); companion=tag.getBoolean("WithLeader");
        offender=tag.hasUUID("Offender")?tag.getUUID("Offender"):null;
        rememberUntil=tag.getLong("RememberUntil");
        raised=tag.getBoolean("Raised"); revolt=tag.getBoolean("Revolt");
        sootTicks = Math.min(300, Math.max(0, tag.getInt("SootTicks")));
        burnTime=Math.max(0,Math.min(80,tag.getInt("Scorch")));
        // Normal ticks refresh reactions after the chunk has finished loading.
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        if (isBaby() || isOnFire() || source.is(DamageTypeTags.IS_FIRE)) return;
        if (!shorn()) spawnAtLocation(new ItemStack(Tiansuluo.FLUFF.get(), 1 + random.nextInt(2)));
        if (random.nextFloat() < .30f) spawnAtLocation(Tiansuluo.EGG.get());
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL)) return;
        boolean blast=source.is(DamageTypeTags.IS_EXPLOSION) || source.getDirectEntity() instanceof RoeProjectileEntity;
        if(!shorn())WildGear.drop(this,1);
        Remains.dropScraps(this,blast,false);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 3,
            state -> {
                state.getController().setAnimationSpeed(state.isMoving() && isPanicking() ? 1.7 : 1.0);
                if (isBegging()) return state.setAndContinue(BOW);
                if (condition.locked() || stuffed()) return state.setAndContinue(IDLE);
                return state.setAndContinue(state.isMoving() ? WALK : IDLE);
            }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
