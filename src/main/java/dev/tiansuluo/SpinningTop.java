package dev.tiansuluo;

import java.util.HashMap;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** The server owns motion, equipment, hit detection and heat. Client effects never alter movement. */
public final class SpinningTop extends Entity {
    private static final EntityDataAccessor<Boolean> MOUSE=SynchedEntityData.defineId(SpinningTop.class,EntityDataSerializers.BOOLEAN);
    public boolean mouse(){return entityData.get(MOUSE);}
    void mouse(boolean value){entityData.set(MOUSE,value);}
    private static final EntityDataAccessor<Byte> WEIGHT=SynchedEntityData.defineId(SpinningTop.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> SPIN=SynchedEntityData.defineId(SpinningTop.class,EntityDataSerializers.INT);
    private final HashMap<Integer,Integer> contacts=new HashMap<>();
    private static final EntityDataAccessor<ItemStack> RING=SynchedEntityData.defineId(SpinningTop.class,EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> MASS=SynchedEntityData.defineId(SpinningTop.class,EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> BASE=SynchedEntityData.defineId(SpinningTop.class,EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Byte> HEAT=SynchedEntityData.defineId(SpinningTop.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DIZZY=SynchedEntityData.defineId(SpinningTop.class,EntityDataSerializers.BYTE);
    static final String[] PART_KEYS={"Ring","Ballast","Spring"};
    private WhipMagic magic=WhipMagic.NONE;
    private int heat,spinDebt,fastTicks,settling;
    private float leap;
    private UUID striker,keeper;
    private int returning;
    private java.lang.ref.WeakReference<Player> caller;
    private float hop;
    private int open;
    public float openTicks(float partial) { return open+partial; }
    public float hop(float partial) { return Math.max(0,hop-partial); }
    private static EntityDataAccessor<ItemStack> socket(int index) {
        return switch(index) { case 0->RING; case 1->MASS; case 2->BASE; default->throw new IllegalArgumentException(); };
    }
    ItemStack gear(int index) { return entityData.get(socket(index)); }
    public int blade() { return TopMenu.kind(gear(0)); }
    public boolean weighted() { return !gear(1).isEmpty(); }
    public boolean spring() { return !gear(2).isEmpty(); }
    public boolean overheated() { return entityData.get(HEAT)<0; }
    public int dizzy() { return entityData.get(DIZZY); }
    public int settling() { return settling; }
    public float leap() { return leap; }
    void fit(ItemStack stack) { fit(TopMenu.slotFor(TopMenu.kind(stack)),stack); }
    void fit(int index,ItemStack stack) {
        int k=TopMenu.kind(stack);
        entityData.set(socket(index),k!=0 && TopMenu.slotFor(k)==index ? stack.copyWithCount(1):ItemStack.EMPTY);
    }
    void restoreParts(CompoundTag tag) {
        mouse(tag.getBoolean("Mouse"));
        for(int i=0;i<PART_KEYS.length;i++) {
            String key=PART_KEYS[i];
            fit(i,tag.contains(key)?ItemStack.of(tag.getCompound(key)):ItemStack.EMPTY);
        }
        heat=Mth.clamp(tag.getInt("BladeHeat"),-600,99);
        updateHeatState();
    }
    void claim(Player p) { keeper=p.getUUID(); }
    boolean belongsTo(Player p) { return p.getUUID().equals(keeper); }
    boolean resting() { return spin()==0 && returning==0 && getDeltaMovement().lengthSqr()<.001; }
    void recall(Player p) {
        if (!belongsTo(p)) return;
        returning=Math.max(80,(int)Math.ceil(distanceTo(p)/.68)+26);
        striker=p.getUUID();
        caller=new java.lang.ref.WeakReference<>(p);
        entityData.set(SPIN,Math.max(Math.min(200,returning+5),spin()));
        playSound(SoundEvents.TRIDENT_RETURN,.6f,1.6f);
    }
    private void steerBack(ServerLevel w) {
        Player player=caller.get();
        if (player==null || player.level()!=w || !belongsTo(player) || !player.isAlive() || player.isSpectator() ||
                distanceTo(player)>Tiansuluo.recallRange()+4 || --returning==0) {
            returning=0;
            return;
        }
        Vec3 d=player.position().subtract(position()).multiply(1,0,1);
        if (d.length()<1.35 && Math.abs(player.getY()-getY())<1.25) {
            returning=0;
            striker=null; magic=WhipMagic.NONE; spinDebt=0;
            contacts.clear();
            entityData.set(SPIN,0);
            setDeltaMovement(Vec3.ZERO);
            playSound(SoundEvents.BUNDLE_INSERT,.6f,1.35f);
        } else setDeltaMovement(d.normalize().scale(.68).add(0,Math.min(0,getDeltaMovement().y),0));
    }
    private int grace, lastBounce=-8;
    private int formedUntil,spinLineUntil;
    private boolean whipNear;
    void freshlyMade() { formedUntil=tickCount+48; }
    private void voices(ServerLevel world) {
        if (isSilent() || !Tiansuluo.VOICES.get() || tickCount%5!=0) return;
        if (formedUntil>tickCount && Voice.SHAPE.react(world,position(),1f)) formedUntil=0;
        if (spin()==0) { whipNear=false; return; }
        if (spinLineUntil>tickCount && spin()>65 && Voice.SPIN.react(world,position(),heavy()?.93f:1.06f))
            spinLineUntil=0;
        if (tickCount%10==0) {
            boolean near=world.getNearestPlayer(getX(),getY(),getZ(),4,
                p->p instanceof Player player && !player.isSpectator() && player.isHolding(Tiansuluo.WHIP.get())
                    && player.hasLineOfSight(this))!=null;
            if (near && !whipNear && spin()<90) Voice.WHIP.react(world,position(),1f);
            whipNear=near;
        }
    }
    private double tx,ty,tz;
    private int steps;
    private float phase, advance;
    public SpinningTop(EntityType<? extends SpinningTop> type,Level level) { super(type,level); }
    @Override protected void defineSynchedData() {
        entityData.define(MOUSE,false);
        entityData.define(WEIGHT,(byte)0);
        entityData.define(SPIN,0);
        for(int i=0;i<3;i++) entityData.define(socket(i),ItemStack.EMPTY);
        entityData.define(HEAT,(byte)0);
        entityData.define(DIZZY,(byte)0);
    }
    public int weight() { return entityData.get(WEIGHT); }
    public boolean heavy() { return weight()>=2; }
    public int spin() { return entityData.get(SPIN); }
    public float rotation(float partial) { return phase+partial*advance; }
    @Override public boolean isPickable() { return isAlive(); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key==WEIGHT||key==MOUSE) refreshDimensions();
    }
    @Override public EntityDimensions getDimensions(Pose pose) {
        return super.getDimensions(pose).scale(1+weight()*.058f,1).scale(mouse()?.80f:1);
    }
    void prepare(int weight,Component name,boolean silent) {
        entityData.set(WEIGHT,(byte)Mth.clamp(weight,0,4));
        setCustomName(name);
        setSilent(silent);
    }
    boolean fits(Level level) {
        return level.getWorldBorder().isWithinBounds(getBoundingBox()) && level.noCollision(this,getBoundingBox())
            && level.getEntitiesOfClass(SpinningTop.class,getBoundingBox(),Entity::isAlive).isEmpty();
    }
    // Bags intentionally do not carry motion, UUIDs, coordinates, combat credit or arbitrary entity tags.
    CompoundTag contents() {
        CompoundTag tag=new CompoundTag();
        if(mouse())tag.putBoolean("Mouse",true);
        tag.putByte("Weight",(byte)weight());
        for(int i=0;i<3;i++) if(!gear(i).isEmpty()) tag.put(PART_KEYS[i],gear(i).save(new CompoundTag()));
        if (heat!=0) tag.putInt("BladeHeat",heat);
        if (hasCustomName()) tag.putString("Name",Component.Serializer.toJson(getCustomName()));
        if (isSilent()) tag.putBoolean("Quiet",true);
        return tag;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.merge(contents());
        if (keeper!=null) tag.putUUID("Keeper",keeper);
        tag.putInt("Spin",spin());
        if(spin()>0) {
            magic.save(tag);
            tag.putInt("SpinDebt",spinDebt);
            tag.putInt("FastTicks",fastTicks);
        }
        if (striker!=null) tag.putUUID("Striker",striker);
        tag.putInt("Grace",grace);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        restoreParts(tag);
        magic=WhipMagic.load(tag);
        spinDebt=Mth.clamp(tag.getInt("SpinDebt"),0,99);
        fastTicks=Mth.clamp(tag.getInt("FastTicks"),0,600);
        keeper=tag.hasUUID("Keeper")?tag.getUUID("Keeper"):null;
        prepare(tag.getByte("Weight"),getCustomName(),isSilent());
        entityData.set(SPIN,Mth.clamp(tag.getInt("Spin"),0,200));
        striker=tag.hasUUID("Striker")?tag.getUUID("Striker"):null;
        grace=Mth.clamp(tag.getInt("Grace"),0,5);
    }
    @Override public InteractionResult interact(Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (stack.is(Tiansuluo.WHIP.get())) return TopTools.strike(player,hand,this);
        if (stack.is(Tiansuluo.POUCH.get())) return TopTools.collect(player,hand,this);
        if (hand==InteractionHand.MAIN_HAND && stack.isEmpty() && !player.isSpectator()) {
            if (!level().isClientSide && TopTools.within(player,this)) {
                if (!resting()) TopMaking.tell(player,"still_spinning");
                else player.openMenu(new SimpleMenuProvider((id,inv,p)->new TopMenu(id,inv,this),
                    Component.translatable("menu.tiansuluo.fitting")));
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return InteractionResult.PASS;
    }
    static boolean visible(Entity from,Vec3 a,Vec3 b) {
        return from.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,from)).getType()==HitResult.Type.MISS;
    }
    Vec3 aim(Player player) {
        Vec3 forward=Vec3.directionFromRotation(0,player.getYRot());
        double limit=Tiansuluo.AIM_DEGREES.get()*(1+.4*magic.aim());
        if (limit==0 || player.isShiftKeyDown()) return forward;
        double best=Double.POSITIVE_INFINITY, turn=0;
        Vec3 center=getBoundingBox().getCenter();
        for (LivingEntity e:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(12,2.2,12),
                e->e instanceof Enemy && e.isAlive() && !e.isSpectator() && !e.isInvisibleTo(player) && !player.isAlliedTo(e))) {
            Vec3 d=e.position().subtract(position()).multiply(1,0,1);
            double dist=d.length();
            if (dist<.6 || dist>12 || e.getY()>getY()+(spring()?2.063:1.063) || e.getBoundingBox().maxY<getY()+.08) continue;
            double degrees=Math.toDegrees(Math.atan2(forward.cross(d).y,forward.dot(d)));
            double score=Math.abs(degrees)+dist*.22;
            if (Math.abs(degrees)>10+magic.aim()*3 || score>=best || !player.hasLineOfSight(e)
                    || !visible(this,center.add(0,Math.max(0,e.getY()-getY()),0),
                            new Vec3(e.getX(),Math.max(center.y,e.getY()+.25),e.getZ()))) continue;
            best=score;
            turn=Mth.clamp(degrees,-limit,limit);
        }
        return forward.yRot((float)Math.toRadians(turn));
    }
    void launch(ServerLevel world,Player p) {
        launch(world,p,WhipMagic.from(p.getMainHandItem()),true);
    }
    void launch(ServerLevel world,Player p,WhipMagic effects,boolean primary) {
        magic=effects;
        Vec3 heading=aim(p);
        double speed=mouse()?Math.min(1.38,.76+getDeltaMovement().horizontalDistance()*.82+spin()*.0013)
            :Math.min(.94,.48+getDeltaMovement().horizontalDistance()*.72+spin()*.0011);
        if (keeper==null) claim(p);
        returning=0;
        setDeltaMovement(heading.scale(speed));
        hasImpulse=true;
        hurtMarked=true;
        striker=p.getUUID();
        caller=new java.lang.ref.WeakReference<>(p);
        grace=5;
        entityData.set(SPIN,Math.min(200,spin()+100+Tiansuluo.LASH_BONUS.get()*magic.power()));
        if(primary) playSound(SoundEvents.PLAYER_ATTACK_SWEEP,.68f,1.55f);
        if(primary) playSound(Voice.TAP.get(),.83f,1.15f+spin()*.002f);
        if (spin()>100) spinLineUntil=tickCount+48;
        else if (!isSilent() && formedUntil<=tickCount) Voice.HURT.react(world,position(),heavy()?.95f:1.12f);
        world.sendParticles(ParticleTypes.CRIT,getX(),getY(.42),getZ(),9,.16,.12,.16,.09);
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int ticks,boolean teleport) {
        if (!level().isClientSide || teleport || distanceToSqr(x,y,z)>9) {
            steps=0;
            setPos(x,y,z);
        } else { tx=x; ty=y; tz=z; steps=2; }
        setYRot(yaw);
    }
    private void animate() {
        if (hop>0) hop--;
        if (dizzy()>0 && spin()==0) {
            settling=Math.min(60,settling+1);
            phase=Mth.wrapDegrees(phase)*.68f;
        } else settling=0;
        if (blade()==3 && spin()>16 && tickCount%4==0 && !isInWaterOrRain()) {
            double angle=phase*Mth.DEG_TO_RAD,r=.62;
            var effect=overheated()?ParticleTypes.SMOKE:ParticleTypes.FLAME;
            level().addParticle(effect,getX()+r*Math.cos(angle),getY(.45),getZ()+r*Math.sin(angle),0,.025,0);
            if (entityData.get(HEAT)>0)
                level().addParticle(ParticleTypes.SMALL_FLAME,getX()-r*Math.cos(angle),getY(.52),getZ()-r*Math.sin(angle),0,.02,0);
        }
        open=spin()>0?Math.min(open+1,5):0;
        if (steps>0) {
            if (ty-getY()>.53 && hop<=1) {
                leap=spring() && ty-getY()>1.1 ? 2.2f:1;
                hop=6;
            }
            setPos(getX()+(tx-getX())/steps,getY()+(ty-getY())/steps,getZ()+(tz-getZ())/steps);
            steps--;
        }
        phase=(phase+advance)%360;
        advance=spin()==0?0:Math.min(mouse()?94:70,spin()*(mouse()?.65f:.48f));
        if (spin()>22 && tickCount%2==0) {
            double r=getBbWidth()*.49;
            level().addParticle(ParticleTypes.END_ROD,getX()+r*Mth.cos(phase*Mth.DEG_TO_RAD),getY(.31),
                getZ()+r*Mth.sin(phase*Mth.DEG_TO_RAD),0,.007,0);
        }
    }
    // Signed heat: positive while the blade warms, negative for forced cooling.
    private void updateHeatState() {
        entityData.set(HEAT,(byte)(heat<0?-1:heat>=70?1:0));
    }
    private void warm(ServerLevel world,int amount) {
        heat+=amount;
        if(heat>=100) {
            heat=-Tiansuluo.COOL_TIME.get();
            playSound(SoundEvents.FIRE_EXTINGUISH,.45f,1.25f);
            world.sendParticles(ParticleTypes.LARGE_SMOKE,getX(),getY(.62),getZ(),8,.25,.1,.25,.025);
        }
        updateHeatState();
    }
    private void thermalTick(ServerLevel w) {
        if(heat==0 && blade()!=3) return;
        if(isInWaterOrRain()) heat=heat<0?Math.min(0,heat+5):Math.max(0,heat-6);
        else if(heat<0) heat++;
        else if(blade()==3 && spin()>=100) warm(w,1);
        else heat=Math.max(0,heat-2);
        updateHeatState();
    }
    private void dizzinessTick() {
        int threshold=Tiansuluo.DIZZY_AFTER.get();
        if(spin()>0) {
            settling=0;
            if(spin()>=100) fastTicks=Math.min(threshold,fastTicks+1);
            else if(fastTicks<threshold) fastTicks=0;
            entityData.set(DIZZY,(byte)(fastTicks>=threshold?2:fastTicks>=threshold/2?1:0));
        } else {
            if(fastTicks>=threshold) settling=60;
            fastTicks=0;
            entityData.set(DIZZY,(byte)(settling>0?2:0));
            if(settling>0) settling--;
        }
    }
    private Vec3 curveBack(ServerLevel world,double x,double z) {
        var p=striker==null?null:world.getPlayerByUUID(striker);
        if(p==null && caller!=null) p=caller.get();
        if(p==null || !p.isAlive() || p.level()!=world || !p.getUUID().equals(striker)) return new Vec3(x,0,z);
        return curve(new Vec3(x,0,z),p.position().subtract(position()),magic.curve());
    }
    static Vec3 curve(Vec3 v,Vec3 toward,int level) {
        if(toward.horizontalDistanceSqr()<1 || v.horizontalDistanceSqr()<.0001) return v;
        double turn=Math.atan2(v.cross(toward).y,v.dot(toward));
        double max=Math.toRadians(32*level);
        return v.yRot((float)Mth.clamp(turn,-max,max));
    }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) { animate(); return; }
        if (isRemoved()) return;
        if (spin()>0 || formedUntil>tickCount || whipNear) voices(world);
        if (returning>0) steerBack(world);
        thermalTick(world);
        if (spin()>0 || settling>0 || fastTicks>0 || dizzy()>0) dizzinessTick();
        Vec3 old=position(), v=getDeltaMovement();
        if (spin()==0 && onGround() && v.lengthSqr()==0 && !world.noCollision(this,getBoundingBox().move(0,-.02,0))) return;
        if (!isNoGravity()) v=v.add(0,-.045,0);
        // Use the swept vanilla step solver: path (15/16) to full block + one step.
        // Ground contact on spawn or on the lip of a path can lag by a tick.
        setMaxUpStep(spin()>0 ? (spring()?2.0625f:1.0625f) : 0);
        if (spin()>0 && !onGround() && v.y<=0 && v.y>-.16 &&
            !world.noCollision(this,getBoundingBox().move(0,-.07,0))) setOnGround(true);
        move(MoverType.SELF,v);
        Vec3 path=position().subtract(old);
        if (path.y>.55 && spin()>0) {
            playSound(SoundEvents.SLIME_JUMP_SMALL,.43f,path.y>1.1?1.12f:1.65f);
            world.sendParticles(ParticleTypes.POOF,old.x,old.y+.15,old.z,4,.12,.04,.12,.02);
        }
        boolean wallX=Math.abs(v.x-path.x)>1e-5, wallZ=Math.abs(v.z-path.z)>1e-5;
        double basicBounce=mouse()?.62:heavy()?.86:.79;
        double bounce=basicBounce+(.99-basicBounce)*magic.rebound()/3.;
        double drag=isInWaterOrBubble()?.70:onGround()?(heavy()?.975:.962):.987;
        if(mouse() && !isInWaterOrBubble())drag=1-(1-drag)*1.8;
        if(weighted() && !isInWaterOrBubble()) drag=1-(1-drag)*.53;
        double x=v.x*(wallX?-bounce:1)*drag, z=v.z*(wallZ?-bounce:1)*drag;
        double y=verticalCollision?0:Math.max(-2,v.y*.98);
        if (path.y<-.15 && onGround() && spin()>0) { x*=1.05; z*=1.05; }
        if (wallX || wallZ) {
            returning=0;
            grace=0;
            if (tickCount-lastBounce>=4 && v.horizontalDistance()>.08) {
                lastBounce=tickCount;
                playSound(blade()==0?SoundEvents.SLIME_SQUISH_SMALL:SoundEvents.CHAIN_HIT,.61f,1.42f);
                world.sendParticles(ParticleTypes.CRIT,getX(),getY(.28),getZ(),6,.14,.08,.14,.07);
            }
        }
        if (spin()>0) {
            boolean struck=(spin()>=18 || path.horizontalDistance()>.105) && hitAlong(world,old,path,v.horizontalDistance());
            if (struck) {
                double retain=mouse()?(weighted()?.74:.56):weighted()?.9:.78;
                x*=retain; z*=retain;
            }
            if (magic.curve()>0 && returning==0 && (struck || wallX || wallZ)) {
                Vec3 bent=curveBack(world,x,z);
                if(wallX && bent.x*x<0) bent=new Vec3(-bent.x,0,bent.z);
                if(wallZ && bent.z*z<0) bent=new Vec3(bent.x,0,-bent.z);
                x=bent.x; z=bent.z;
            }
            spinDebt+=(isInWaterOrBubble()?6:1)*((mouse()?130:100)-15*magic.duration());
            entityData.set(SPIN,Math.max(0,spin()-spinDebt/100));
            spinDebt%=100;
            if (grace>0) grace--;
            if (spin()==0) { striker=null; contacts.clear(); magic=WhipMagic.NONE; spinDebt=0; returning=0; }
        }
        if (spin()==0 || x*x+z*z<.00035) x=z=0;
        setDeltaMovement(x,y,z);
    }
    float impact(double speed) {
        // Keep existing save multipliers. The old base of 6 now pays for BOTH spin and travel.
        double power=Math.min(1,spin()/80.0);
        double force=1.42*power+.58*Math.min(1.8,speed/.48)+.55*Math.max(0,spin()-100)/100.;
        double ratio=heavy()?1+(Tiansuluo.HEAVY_HIT.get()-1)*.56:1;
        if(weighted()) ratio*=Tiansuluo.BALLAST.get();
        double edge=blade()==2?Tiansuluo.DIAMOND_BONUS.get():blade()!=0?Tiansuluo.IRON_BONUS.get():0;
        return (float)(Tiansuluo.TOP_DAMAGE.get()*(Math.min(3,force)*ratio+edge*Math.min(1,spin()/45.)/6));
    }
    private boolean hitAlong(ServerLevel w,Vec3 start,Vec3 path,double speed) {
        contacts.values().removeIf(deadline->deadline<=tickCount);
        var owner=striker==null?null:w.getPlayerByUUID(striker);
        double edge=blade()==0?0:Tiansuluo.REACH.get()*Math.min(1,spin()/45.);
        var box=getBoundingBox().expandTowards(path.reverse()).inflate(edge,0,edge);
        Vec3 a=start.add(0,getBbHeight()*.5,0), b=a.add(path);
        boolean hit=false;
        for (var target:w.getEntitiesOfClass(LivingEntity.class,box,e->e.isAlive() && !e.isSpectator() && e.isPickable())) {
            if (contacts.containsKey(target.getId()) || (grace>0 || returning>0) && target.getUUID().equals(striker)) continue;
            if (target instanceof Player other && (other.isCreative() || owner!=other && (owner==null || !owner.canHarmPlayer(other) || !w.getServer().isPvpAllowed()))) continue;
            var bounds=target.getBoundingBox().inflate(getBbWidth()*.5+edge,getBbHeight()*.5,getBbWidth()*.5+edge);
            if (!bounds.contains(a) && bounds.clip(a,b).isEmpty()) continue;
            if (!visible(this,b,new Vec3(target.getX(),Mth.clamp(b.y,target.getY()+.02,target.getBoundingBox().maxY),target.getZ()))) continue;
            float damage=impact(speed);
            if (blade()==2) damage*=1+Math.min(20,target.getArmorValue())*.01f;
            boolean protectedOwner=magic.tame()>0 && target.getUUID().equals(striker);
            if (protectedOwner) damage*=Tiansuluo.TAME_FACTOR.get();
            if (damage<=0) continue;
            contacts.put(target.getId(),tickCount+12);
            if (target.hurt(damageSources().thrown(this,owner),damage)) {
                if (blade()==3 && !overheated() && !isInWaterOrRain() && !protectedOwner
                        && !target.fireImmune() && !target.isInWaterOrRain()) {
                    target.setSecondsOnFire(Tiansuluo.BURN_SECONDS.get());
                    warm(w,24);
                }
                Vec3 push=path.horizontalDistanceSqr()>.001 ? path : target.position().subtract(position());
                if (push.horizontalDistanceSqr()>.0001) target.knockback((heavy()?.74:.48)*(weighted()?1.45:1),-push.x,-push.z);
                if (blade()!=0) w.sendParticles(ParticleTypes.ELECTRIC_SPARK,target.getX(),getY(.5),target.getZ(),9,.24,.13,.24,.095);
                w.sendParticles(ParticleTypes.CRIT,target.getX(),target.getY(.35),target.getZ(),8,.13,.15,.13,.08);
                hit=true;
            }
        }
        if (hit) playSound(blade()==0?SoundEvents.PLAYER_ATTACK_KNOCKBACK:SoundEvents.ANVIL_LAND,blade()==0?.65f:.25f,1.65f);
        return hit;
    }
}
