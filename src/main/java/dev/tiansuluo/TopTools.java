package dev.tiansuluo;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class TopTools {
    private static final String PACKED="PackedTop";
    static boolean within(Player p,SpinningTop top) {
        return !p.isSpectator() && p.isAlive() && top.isAlive() && p.level()==top.level() &&
            p.distanceToSqr(top)<=16 && SpinningTop.visible(p,p.getEyePosition(),top.getBoundingBox().getCenter());
    }
    // Aiming at the horizon is easier than sticking the cursor to a fast, ankle-high toy.
    private static SpinningTop nearest(Player p) {
        Vec3 look=Vec3.directionFromRotation(0,p.getYRot());
        SpinningTop result=null;
        double best=Double.POSITIVE_INFINITY;
        for(var toy:p.level().getEntitiesOfClass(SpinningTop.class,p.getBoundingBox().inflate(4))) {
            Vec3 d=toy.position().subtract(p.position()).multiply(1,0,1);
            double along=d.dot(look), side=Math.abs(d.cross(look).y);
            double score=side*3+Math.abs(along);
            if (along<-.2 || side>.85 || score>=best || !within(p,toy)) continue;
            best=score;
            result=toy;
        }
        return result;
    }
    static InteractionResult strike(Player p,InteractionHand hand,SpinningTop top) {
        var stack=p.getItemInHand(hand);
        if (!stack.is(Tiansuluo.WHIP.get()) || !within(p,top) || p.getCooldowns().isOnCooldown(stack.getItem())) return InteractionResult.FAIL;
        if (!(p.level() instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        var magic=WhipMagic.from(stack);
        top.launch(world,p,magic,true);
        if (magic.sweep()>0) {
            Vec3 forward=Vec3.directionFromRotation(0,p.getYRot());
            world.getEntitiesOfClass(SpinningTop.class,p.getBoundingBox().inflate(4),extra->extra!=top
                && extra.belongsTo(p) && within(p,extra) && extra.position().subtract(p.position()).dot(forward)>0
                && extra.distanceToSqr(top)<=9)
                .stream().sorted(java.util.Comparator.comparingDouble(t->t.distanceToSqr(top))).limit(magic.sweep())
                .forEach(extra->extra.launch(world,p,magic,false));
        }
        p.getCooldowns().addCooldown(stack.getItem(),Tiansuluo.WHIP_DELAY.get());
        stack.hurtAndBreak(1,p,user->user.broadcastBreakEvent(hand));
        // A bent lash from the player's leading hand to the hit point, visible to nearby players.
        double side=(hand==InteractionHand.MAIN_HAND)==(p.getMainArm()==HumanoidArm.RIGHT)?1:-1;
        Vec3 right=Vec3.directionFromRotation(0,p.getYRot()+90).scale(side);
        Vec3 handPos=p.getEyePosition().add(right.scale(.32)).add(p.getLookAngle().scale(.54)).add(0,-.29,0);
        Vec3 impact=top.getBoundingBox().getCenter();
        var cord=new DustParticleOptions(new Vector3f(.42f,.16f,.045f),.53f);
        for (int i=1;i<16;i++) {
            double t=i/16.0, bend=Math.sin(t*Math.PI);
            Vec3 pos=handPos.lerp(impact,t).add(right.scale(.37*bend)).add(0,.22*bend,0);
            world.sendParticles(cord,pos.x,pos.y,pos.z,1,0,0,0,0);
        }
        return InteractionResult.CONSUME;
    }
    static InteractionResult collect(Player p,InteractionHand hand,SpinningTop top) {
        var stack=p.getItemInHand(hand);
        if (!stack.is(Tiansuluo.POUCH.get()) || !within(p,top)) return InteractionResult.FAIL;
        if (stack.getTagElement(PACKED)!=null) {
            if (!p.level().isClientSide) TopMaking.tell(p,"full");
            return InteractionResult.FAIL;
        }
        if (!(p.level() instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        stack.addTagElement(PACKED,top.contents());
        world.sendParticles(ParticleTypes.POOF,top.getX(),top.getY(.5),top.getZ(),8,.12,.08,.12,.025);
        top.playSound(SoundEvents.BUNDLE_INSERT,.95f,1.06f);
        top.discard();
        Milestones.award(p,"packed");
        TopMaking.tell(p,"packed");
        return InteractionResult.CONSUME;
    }
    static final class Whip extends Item {
        @Override public int getEnchantmentValue() { return 16; }
        Whip() { super(new Properties().durability(384)); }
        @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag f) {
            lines.add(Component.translatable("tip.tiansuluo.whip"));
            lines.add(Component.translatable("tip.tiansuluo.manual"));
            lines.add(Component.translatable("tip.tiansuluo.recall"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand hand) {
            var top=nearest(p);
            if (top!=null) return new InteractionResultHolder<>(strike(p,hand,top),p.getItemInHand(hand));
            if (p.isSpectator() || p.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(p.getItemInHand(hand));
            p.startUsingItem(hand);
            return InteractionResultHolder.consume(p.getItemInHand(hand));
        }
        @Override public int getUseDuration(ItemStack stack) { return 12; }
        @Override public ItemStack finishUsingItem(ItemStack stack,Level level,net.minecraft.world.entity.LivingEntity user) {
            if (level instanceof ServerLevel w && user instanceof Player p && p.isAlive() && !p.isSpectator()) {
                double r=Tiansuluo.recallRange();
                var nearest=w.getEntitiesOfClass(SpinningTop.class,p.getBoundingBox().inflate(r),
                    t->t.isAlive() && t.belongsTo(p) && t.distanceToSqr(p)<=r*r)
                    .stream().min(java.util.Comparator.comparingDouble(t->t.distanceToSqr(p)));
                if (nearest.isPresent()) nearest.get().recall(p);
                TopMaking.tell(p,nearest.isPresent()?"returning":"no_top");
                p.getCooldowns().addCooldown(this,10);
            }
            return stack;
        }
    }
    static final class Pouch extends Item {
        Pouch() { super(new Properties().stacksTo(1)); }
        @Override public String getDescriptionId(ItemStack s) {
            return super.getDescriptionId(s)+(s.getTagElement(PACKED)==null?"":".filled");
        }
        @Override public void appendHoverText(ItemStack s,Level w,List<Component> lines,TooltipFlag f) {
            CompoundTag tag=s.getTagElement(PACKED);
            if (tag!=null) {
                if(tag.getBoolean("Mouse"))lines.add(Component.translatable("tip.tiansuluo.mouse_top"));
                lines.add(Component.translatable("tip.tiansuluo.weight",tag.getByte("Weight")));
                for(String key:SpinningTop.PART_KEYS)
                    if (tag.contains(key)) lines.add(ItemStack.of(tag.getCompound(key)).getHoverName());
            }
            lines.add(Component.translatable("tip.tiansuluo."+(tag==null?"empty":"packed")));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand hand) {
            var s=p.getItemInHand(hand);
            var top=s.getTagElement(PACKED)==null?nearest(p):null;
            return new InteractionResultHolder<>(top==null?InteractionResult.PASS:collect(p,hand,top),s);
        }
        @Override public InteractionResult useOn(UseOnContext ctx) {
            Player p=ctx.getPlayer();
            var stack=ctx.getItemInHand();
            CompoundTag tag=stack.getTagElement(PACKED);
            if (tag==null || p==null || p.isSpectator() || ctx.getClickedFace()!=Direction.UP) return InteractionResult.PASS;
            var pos=ctx.getClickedPos().above();
            Level level=ctx.getLevel();
            if (!p.mayUseItemAt(pos,Direction.UP,stack) || !level.mayInteract(p,pos.below())
                || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)) return InteractionResult.FAIL;
            if (!(level instanceof ServerLevel w)) return InteractionResult.SUCCESS;
            var toy=Tiansuluo.TOP.get().create(w);
            if (toy==null) return InteractionResult.FAIL;
            toy.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.getYRot()+180,0);
            Component name=null;
            if (tag.contains("Name")) {
                try { name=Component.Serializer.fromJson(tag.getString("Name")); }
                catch (com.google.gson.JsonParseException ignored) { /* tolerate malformed old names */ }
            }
            toy.prepare(tag.getByte("Weight"),name,tag.getBoolean("Quiet"));
            toy.claim(p);
            toy.restoreParts(tag);
            if (!toy.fits(w) || !w.addFreshEntity(toy)) {
                TopMaking.tell(p,"space");
                return InteractionResult.FAIL;
            }
            stack.removeTagKey(PACKED);
            toy.playSound(SoundEvents.BUNDLE_REMOVE_ONE,.85f,1.18f);
            return InteractionResult.CONSUME;
        }
    }
}
