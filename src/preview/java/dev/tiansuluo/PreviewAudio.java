package dev.tiansuluo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;

/** Deliberately start the same event on both sides of the listener. */
final class PreviewAudio {
    private static volatile SoundInstance left,right,death;
    private static boolean before,after;
    static void record(SoundInstance sound) {
        if (sound==null || !Tiansuluo.ID.equals(sound.getLocation().getNamespace())) return;
        String key=sound.getLocation().getPath();
        System.out.println("TSL audio "+key+" at "+sound.getX()+" "+sound.getSound().getLocation());
        if(key.equals("voice.hatch")) {
            if(sound.getX()<0) left=sound;
            else right=sound;
        } else if(key.equals("voice.death")) death=sound;
    }
    static void server(int t,TiansuluoEntity a,TiansuluoEntity b,TiansuluoEntity c) {
        if(t==2) {
            b.discard();
            a.teleportTo(-5,a.getY(),3);
            c.teleportTo(6,c.getY(),3);
        }
        if(t==20) System.out.println("TSL started "+Voice.HATCH.speak(a)+" "+Voice.HATCH.speak(c));
        if(t==36) a.hurt(a.damageSources().generic(),50);
    }
    static void client(Minecraft mc,int t) {
        var sm=mc.getSoundManager();
        if(t>=25 && t<36 && left!=null && right!=null && sm.isActive(left) && sm.isActive(right)) before=true;
        if(t>=46 && t<=56 && before && death!=null && !sm.isActive(left) && sm.isActive(right)
            && sm.isActive(death)) after=true;
        if(t>=82) {
            System.out.println("TSL check both started="+before+" only left interrupted and death playing="+after);
            mc.stop();
        }
    }
}
