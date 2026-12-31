package dev.tiansuluo;

import dev.tiansuluo.TiansuluoEntity.Variant;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.*;

/** One renewable resource and one active tool per wild trait. */
enum WildGear {
    STEP(Variant.MANYFOOT,"spring_joint","stride_staff",50,SoundEvents.SLIME_JUMP),
    SLAM(Variant.GIANT,"dense_wadding","quake_maul",90,SoundEvents.ANVIL_LAND),
    FETCH(Variant.DWARF,"tiny_tuft","pocket_chime",40,SoundEvents.AMETHYST_BLOCK_CHIME),
    FLOAT(Variant.FLEECE,"silk_lock","down_parasol",180,SoundEvents.WOOL_PLACE),
    FLARE(Variant.OILY,"amber_fat","oil_fan",70,SoundEvents.FIRECHARGE_USE);

    private final Variant trait;
    private final String ingredient,tool;
    private final int cooldown;
    private final SoundEvent sound;
    RegistryObject<Item> material,equipment;

    WildGear(Variant trait,String ingredient,String tool,int cooldown,SoundEvent sound){
        this.trait=trait;this.ingredient=ingredient;this.tool=tool;
        this.cooldown=cooldown;this.sound=sound;
    }
    static void register(DeferredRegister<Item> items){
        for(var kind:values()){
            kind.material=items.register(kind.ingredient,()->new Item(new Item.Properties()){
                @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag flag){
                    lines.add(Component.translatable("tip.tiansuluo.wild_source",Lineage.name(kind.trait)));
                    lines.add(Component.translatable("tip.tiansuluo.wild_craft",kind.equipment.get().getDescription()));
                }
            });
            kind.equipment=items.register(kind.tool,()->new Tool(kind));
        }
    }
    static void materials(CreativeModeTab.Output tab){for(var k:values())tab.accept(k.material.get());}
    static void tools(CreativeModeTab.Output tab){for(var k:values())tab.accept(k.equipment.get());}
    static void drop(TiansuluoEntity mob,int count){
        for(var k:values())if(mob.has(k.trait))mob.spawnAtLocation(new ItemStack(k.material.get(),count));
    }
    private static final class Tool extends Item {
        final WildGear kind;
        Tool(WildGear kind){super(new Properties().durability(192));this.kind=kind;}
        @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag flag){
            lines.add(Component.translatable("tip.tiansuluo."+kind.tool));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level world,Player p,InteractionHand hand){
            var stack=p.getItemInHand(hand);
            if(p.isSpectator())return InteractionResultHolder.pass(stack);
            if(world instanceof ServerLevel w){
                if(p.getCooldowns().isOnCooldown(this)||!kind.activate(w,p,hand))
                    return InteractionResultHolder.fail(stack);
                w.playSound(null,p.blockPosition(),kind.sound,SoundSource.PLAYERS,.7f,1.1f);
                p.getCooldowns().addCooldown(this,kind.cooldown);
                stack.hurtAndBreak(1,p,who->who.broadcastBreakEvent(hand));
            }
            return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
        }
    }
    private boolean activate(ServerLevel w,Player p,InteractionHand hand){
        switch(this){
            case STEP -> {
                if(!p.onGround()||p.isPassenger())return false;
                var forward=Vec3.directionFromRotation(0,p.getYRot());
                p.push(forward.x*.68,.57,forward.z*.68);
                p.hurtMarked=true;
                w.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.1,p.getZ(),9,.22,.04,.22,.04);
            }
            case FETCH -> {
                var filter=p.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
                int count=0;
                for(var item:w.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(8))){
                    if(item.distanceToSqr(p)>64 || !filter.isEmpty()&&!filter.is(item.getItem().getItem())
                        || !p.hasLineOfSight(item) || !FieldSkills.available(item,p))continue;
                    w.sendParticles(ParticleTypes.END_ROD,item.getX(),item.getY()+.2,item.getZ(),3,.1,.1,.1,.02);
                    item.teleportTo(p.getX(),p.getY()+.2,p.getZ());
                    item.setDeltaMovement(Vec3.ZERO);
                    item.playerTouch(p);
                    if(++count>=16)break;
                }
                if(count==0){
                    p.displayClientMessage(Component.translatable("tip.tiansuluo.chime_empty"),true);
                    return false;
                }
            }
            case FLOAT -> {
                p.fallDistance=0;
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,120,0));
                w.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+2,p.getZ(),16,.45,.07,.45,.02);
            }
            case SLAM,FLARE -> {
                boolean slam=this==SLAM;
                if(slam&&!p.onGround())return false;
                double reach=slam?4:6;
                var aim=p.getLookAngle();
                for(var e:w.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(reach))){
                    if(!(e instanceof Enemy)||!e.isAlive()||p.isAlliedTo(e)||e.isAlliedTo(p)
                        ||e.distanceToSqr(p)>reach*reach||!p.hasLineOfSight(e))continue;
                    if(slam){
                        // Some stationary mobs never update onGround. Check the blocks under their feet too.
                        if(Math.abs(e.getY()-p.getY())>1.2 || (!e.onGround() &&
                            !w.getBlockCollisions(e,e.getBoundingBox().move(0,-.09,0)).iterator().hasNext()))continue;
                        if(e.hurt(p.damageSources().playerAttack(p),7)){
                            e.knockback(1.35,p.getX()-e.getX(),p.getZ()-e.getZ());
                            e.push(0,.32,0);
                        }
                    }else if(e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(aim)>.87){
                        if(!e.fireImmune()&&e.hurt(p.damageSources().playerAttack(p),4))e.setSecondsOnFire(5);
                    }
                }
                if(slam){
                    for(int i=0;i<32;i++){
                        double a=i*Math.PI/16;
                        w.sendParticles(ParticleTypes.POOF,p.getX()+3*Math.cos(a),p.getY()+.16,p.getZ()+3*Math.sin(a),2,.14,.06,.14,.03);
                    }
                }else for(int i=1;i<=6;i++){
                    var v=p.getEyePosition().add(aim.scale(i));
                    w.sendParticles(ParticleTypes.FLAME,v.x,v.y,v.z,7,i*.18,i*.14,i*.18,.015);
                }
            }
        }
        return true;
    }
}
