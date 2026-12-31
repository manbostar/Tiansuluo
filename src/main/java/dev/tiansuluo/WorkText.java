package dev.tiansuluo;

import net.minecraft.network.chat.Component;

/** Menu indices follow Bond, CrewMenu and Station. Keep all labels translatable on the client. */
public final class WorkText {
    private WorkText() {}
    private static final String[] ROLE = {
        "work.tiansuluo.role.free", "work.tiansuluo.role.hired",
        "work.tiansuluo.role.friend", "work.tiansuluo.role.partner",
        "work.tiansuluo.role.braced",
    };
    private static final String[] JOB = {
        "work.tiansuluo.job.wait", "work.tiansuluo.job.follow",
        "work.tiansuluo.job.guard", "work.tiansuluo.job.haul",
        "work.tiansuluo.job.farm", "work.tiansuluo.job.dig",
        "work.tiansuluo.job.sentry", "work.tiansuluo.job.tunnel",
        "work.tiansuluo.job.light", "work.tiansuluo.job.sort",
        "work.tiansuluo.job.march", "work.tiansuluo.job.shovel",
        "work.tiansuluo.job.build", "work.tiansuluo.job.probe",
    };
    private static final String[] STATUS = {
        "work.tiansuluo.status.ready", "work.tiansuluo.status.stock",
        "work.tiansuluo.status.carry", "work.tiansuluo.status.full",
        "work.tiansuluo.status.route", "work.tiansuluo.status.idle",
        "work.tiansuluo.status.pen", "work.tiansuluo.status.search",
        "work.tiansuluo.status.seed", "work.tiansuluo.status.broken",
        "work.tiansuluo.status.working", "work.tiansuluo.status.lava",
        "work.tiansuluo.status.unstable", "work.tiansuluo.status.partner",
        "work.tiansuluo.status.end", "work.tiansuluo.status.torch",
        "work.tiansuluo.status.protected", "work.tiansuluo.status.gap",
        "work.tiansuluo.status.danger", "work.tiansuluo.status.unloaded",
        "work.tiansuluo.status.advance",
        "work.tiansuluo.status.material", "work.tiansuluo.status.builder", "work.tiansuluo.status.lighter",
        "work.tiansuluo.status.pick", "work.tiansuluo.status.spade", "work.tiansuluo.status.survey",
    };
    private static final String[] DIRECTION = {
        "work.tiansuluo.direction.south", "work.tiansuluo.direction.west",
        "work.tiansuluo.direction.north", "work.tiansuluo.direction.east",
        "work.tiansuluo.direction.up", "work.tiansuluo.direction.down",
    };
    private static final String[] PORT = {
        "work.tiansuluo.port.ore", "work.tiansuluo.port.stone",
        "work.tiansuluo.port.crop", "work.tiansuluo.port.other",
        "work.tiansuluo.port.supply",
    };

    public static Component role(int index) { return Component.translatable(ROLE[index]); }
    public static Component job(int index) { return Component.translatable(JOB[index]); }
    public static Component status(int index) { return Component.translatable(STATUS[index]); }
    public static Component direction(int index) { return Component.translatable(DIRECTION[index]); }
    public static Component port(int index) { return Component.translatable(PORT[index]); }
}
