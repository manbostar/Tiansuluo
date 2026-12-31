package dev.tiansuluo;

import java.lang.reflect.Field;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Add one parallel goal. Never replace vanilla villager targets or player retaliation. */
@Mod.EventBusSubscriber(modid=Tiansuluo.ID)
public final class VillagerEnemies extends NearestAttackableTargetGoal<LivingEntity> {
    private VillagerEnemies(Mob mob){
        super(mob,LivingEntity.class,10,true,false,
            target->target instanceof TiansuluoEntity || target instanceof BigTiansuluoEntity);
    }

    // Detect third-party goals that explicitly target a villager class. Fall back to known families.
    private static final Field TYPE=targetClass();
    private static Field targetClass(){
        for(String name:new String[]{"targetType","f_26048_"}){
            try{
                Field f=NearestAttackableTargetGoal.class.getDeclaredField(name);
                if(f.trySetAccessible())return f;
            }catch(NoSuchFieldException|SecurityException ignored){}
        }
        return null;
    }
    private static boolean huntsVillagers(NearestAttackableTargetGoal<?> goal){
        if(TYPE==null)return false;
        try{
            return TYPE.get(goal) instanceof Class<?> c && AbstractVillager.class.isAssignableFrom(c);
        }catch(IllegalAccessException ignored){return false;}
    }
    @SubscribeEvent public static void joined(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob)
                || !(mob instanceof Enemy) || mob instanceof ZombifiedPiglin)return;
        int priority=Integer.MAX_VALUE;
        for(var wrapped:mob.targetSelector.getAvailableGoals()){
            if(wrapped.getGoal() instanceof VillagerEnemies)return;
            if(wrapped.getGoal() instanceof NearestAttackableTargetGoal<?> goal && huntsVillagers(goal))
                priority=Math.min(priority,wrapped.getPriority());
        }
        if(priority==Integer.MAX_VALUE){
            if(!(mob instanceof Zombie || mob instanceof Evoker || mob instanceof Illusioner ||
                 mob instanceof Pillager || mob instanceof Ravager || mob instanceof Vindicator))return;
            priority=3;
        }
        mob.targetSelector.addGoal(priority,new VillagerEnemies(mob));
    }
    @Override public boolean canUse(){
        return Tiansuluo.VILLAGER_ENEMIES.get() && super.canUse();
    }
}
