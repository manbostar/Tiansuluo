package dev.tiansuluo;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import dev.tiansuluo.TiansuluoEntity.Face;

/** Only the server chooses faces. No new AI goals, voice events or searches per frame. */
final class Expressions {
    private Face action, glance, idle=Face.NORMAL;
    private int until, nextLook, nextIdle, afterMeal, muddyUntil, nextMud;
    private boolean stolen;

    void show(TiansuluoEntity m, Face face, int ticks) {
        action=face;
        until=m.tickCount+ticks;
    }
    void meal(TiansuluoEntity m, boolean theft){
        show(m,Face.CHEW,24);
        afterMeal=until+34;
        stolen=theft;
    }
    private static Face interest(TiansuluoEntity m,Player p){
        if(p==null || !m.hasLineOfSight(p)) return null;
        for(var item:p.getHandSlots()){
            if(item.isEmpty())continue;
            if(item.is(ItemTags.FLOWERS))return Face.LOVE;
            if(item.is(Items.DIAMOND)||item.is(Items.EMERALD))return Face.STAR;
            if(item.getItem() instanceof ShearsItem || item.is(Tiansuluo.PROD.get()))return Face.STARTLED;
            if(item.getItem() instanceof AxeItem || item.is(Tiansuluo.WHIP.get()))return Face.SUSPICIOUS;
            if(!m.stuffed() && (item.is(Items.COD)||item.is(Items.SALMON)||item.is(Items.COOKED_SALMON)
                ||item.is(Items.COOKED_COD)||item.is(Items.BAKED_POTATO)
                ||!m.isBaby()&&(Husbandry.produce(item)||item.is(Den.MASH.get()))))return Face.HUNGRY;
        }
        return null;
    }
    Face quiet(TiansuluoEntity m, boolean watching) {
        int now=m.tickCount;
        if(now<until)return action;
        if(now<afterMeal)return stolen?Face.SMUG:Face.LOVE;
        if(m.bond.joy>0)return Face.JOY;
        if(!m.mouth().isEmpty())return m.hasHarvest()?Face.SUSPICIOUS:Face.FOCUS;
        if(now>=nextLook){
            nextLook=now+10+Math.floorMod(m.getId(),5);
            if(now>=nextMud && m.getBlockStateOn().is(net.minecraft.world.level.block.Blocks.MUD)){
                muddyUntil=now+76;
                nextMud=now+240;
            }
            glance=interest(m,m.level().getNearestPlayer(m,5));
        }
        int phase=Math.floorMod(now+m.getId()*31,160);
        if(m.isInWaterOrRain())muddyUntil=0;
        if(now<muddyUntil)return Face.DIRTY;
        if(glance!=null && (phase<128 || m.longTongue() && glance==Face.HUNGRY))return glance;
        if(m.stuffed())return phase<80?Face.SLEEPY:phase<125?Face.SMUG:Face.CALM;
        boolean resting=m.getDeltaMovement().horizontalDistanceSqr()<.001;
        if(resting&&m.level().isNight()&&phase<105)return phase<58?Face.SLEEPY:Face.CALM;
        if(now>=nextIdle){
            // Vary pauses and reactions separately for every plush, even within one flock.
            var dice=m.getRandom();
            nextIdle=now+36+dice.nextInt(40);
            idle=switch(dice.nextInt(12)){
                case 0 -> Face.WINK;
                case 1 -> Face.JOY;
                case 2 -> m.isBaby()?Face.STAR:Face.SMUG;
                case 3 -> watching?Face.WINK:Face.SUSPICIOUS;
                case 4 -> m.shorn()?Face.SAD:resting?Face.CALM:Face.FOCUS;
                case 5 -> m.fatness()>=2?Face.SMUG:m.isBaby()?Face.WINK:Face.NORMAL;
                case 6 -> m.shorn()?Face.SAD:watching?Face.STAR:Face.NORMAL;
                default -> Face.NORMAL;
            };
        }
        if(resting && phase>=148 && idle==Face.NORMAL)return Face.CALM;
        return idle;
    }
}
