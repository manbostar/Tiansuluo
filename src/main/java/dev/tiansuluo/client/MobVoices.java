package dev.tiansuluo.client;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;

/** Client main thread only. Never stop all sounds in a category or with the same resource id. */
public final class MobVoices {
    private static final WeakHashMap<LivingEntity,WeakReference<SoundInstance>> active=new WeakHashMap<>();
    private MobVoices() {}
    public static void replace(LivingEntity mob,SoundEvent sound,float volume,float pitch,boolean death) {
        var manager=Minecraft.getInstance().getSoundManager();
        var previous=active.remove(mob);
        var old=previous==null?null:previous.get();
        if (old!=null) manager.stop(old);
        if (sound==null || !death && !mob.isAlive()) return;
        var rng=SoundInstance.createUnseededRandom();
        // Death tails must play to completion even after the server removes the body.
        if (death) {
            manager.play(new SimpleSoundInstance(sound,SoundSource.NEUTRAL,volume,pitch,rng,
                mob.getX(),mob.getY(.5),mob.getZ()));
        } else {
            var line=new EntityBoundSoundInstance(sound,SoundSource.NEUTRAL,volume,pitch,mob,rng.nextLong());
            active.put(mob,new WeakReference<>(line));
            manager.play(line);
        }
    }
}
