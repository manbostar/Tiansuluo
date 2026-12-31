package dev.tiansuluo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Award action milestones only after the server has accepted the action. */
final class Milestones {
    static void victory(net.minecraft.world.entity.LivingEntity attacker,String id){
        if(attacker instanceof Player p)award(p,id);
        else if(attacker instanceof TiansuluoEntity t&&t.bond.bound())award(t.bond.player(),id);
    }
    static void award(Player player, String name) {
        if (!(player instanceof ServerPlayer sp)) return;
        var tree = sp.serverLevel().getServer().getAdvancements();
        var root = tree.getAdvancement(ResourceLocation.tryBuild(Tiansuluo.ID, "journey/root"));
        var goal = tree.getAdvancement(ResourceLocation.tryBuild(Tiansuluo.ID, "journey/" + name));
        if (root != null && goal != null && sp.getAdvancements().getOrStartProgress(root).isDone()) {
            sp.getAdvancements().award(goal, "action");
        }
    }
}
