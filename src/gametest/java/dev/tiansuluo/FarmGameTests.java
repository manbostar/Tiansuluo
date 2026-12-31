package dev.tiansuluo;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class FarmGameTests {
    private static final BlockPos C=new BlockPos(15,2,15);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    private static FakePlayer farmer(GameTestHelper h,Item item,int amount) {
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"Harvester"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(C.south(2))));
        p.setItemInHand(HAND,new ItemStack(item,amount));
        return p;
    }
    private static TiansuluoEntity doll(GameTestHelper h) {
        var m=h.spawn(Tiansuluo.MOB.get(),C);
        m.setNoAi(true);
        return m;
    }
    private static int count(GameTestHelper h,Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(h.absolutePos(C)).inflate(8),
            e->e.getItem().is(item)).stream().mapToInt(e->e.getItem().getCount()).sum();
    }
    private static BlockPos field(GameTestHelper h,int offset,int age) {
        var pos=h.absolutePos(C.east(offset));
        h.getLevel().setBlockAndUpdate(pos.below(),Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7));
        h.getLevel().setBlockAndUpdate(pos,((CropBlock)Blocks.WHEAT).getStateForAge(age));
        return pos;
    }
    @GameTest(template="flock",setupTicks=20,batch="neutral",timeoutTicks=120)
    public static void peaceWithGolem(GameTestHelper h) {
        var big=h.spawn(Tiansuluo.BIG.get(),C);
        var golem=h.spawn(EntityType.IRON_GOLEM,C.east(3));
        h.assertTrue(big.getType().getCategory()==MobCategory.CREATURE &&
            !net.minecraft.world.entity.monster.Enemy.class.isInstance(big),"neutral creature");
        h.runAfterDelay(65,()->{
            h.assertTrue(golem.getTarget()==null && big.getTarget()==null && big.getHealth()==80,"no automatic fight");
            var f=farmer(h,Items.STICK,1);
            big.hurt(big.damageSources().playerAttack(f),1);
            h.assertTrue(big.getTarget()==f,"retaliation retained");
            big.discard(); golem.discard(); h.succeed();
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="neutral")
    public static void promotionRemembersAggressor(GameTestHelper h) {
        var w=h.getLevel();
        var baby=doll(h); baby.hatch();
        var culprit=h.spawn(EntityType.VILLAGER,C.south(4));
        var victim=h.spawn(Tiansuluo.MOB.get(),C.west(3));
        victim.hurt(victim.damageSources().mobAttack(culprit),1);
        var data=new CompoundTag(); baby.addAdditionalSaveData(data);
        baby.readAdditionalSaveData(data);
        h.assertTrue(baby.recentOffender(w)==culprit,"witness remembers attacker across reload");
        h.assertTrue(Nursery.leader(w,baby,true),"leader can spawn");
        var b=w.getEntitiesOfClass(BigTiansuluoEntity.class,baby.getBoundingBox().inflate(6)).get(0);
        h.assertTrue(b.getTarget()==culprit && victim.getTarget()==culprit && baby.getTarget()==null,"orders retaliate against culprit");
        b.discard(); victim.discard(); baby.discard(); culprit.discard(); h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="neutral")
    public static void safeGuardian(GameTestHelper h) {
        var m=doll(h);m.hatch();
        var danger=h.spawn(Tiansuluo.MOB.get(),C.east(2));
        var safe=h.spawn(Tiansuluo.BIG.get(),C.west(5));
        h.assertTrue(Nursery.guardian(m,danger.position())==safe,"baby chooses guardian away from threat");
        safe.discard(); danger.discard(); m.discard(); h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="sizes")
    public static void headItemVariants(GameTestHelper h) {
        var plain=new ItemStack(Tiansuluo.HEAD.get());
        var legacy=plain.copy();
        legacy.getOrCreateTagElement("BlockStateTag").putString("leader","true");
        h.assertTrue(Trophy.Head.isLeader(legacy) && !Trophy.Head.isLeader(plain),"read 0.3.0 head tags");
        h.assertTrue(plain.getDescriptionId().equals("block.tiansuluo.doll_head") &&
                legacy.getDescriptionId().equals("block.tiansuluo.doll_head.leader"),"different localized names");
        h.assertTrue(!plain.hasTag() && !ItemStack.isSameItemSameTags(plain,legacy),"do not mutate plain head");
        var player=farmer(h,Items.AIR,0);
        for (var large:new boolean[]{false,true}) {
            var state=Tiansuluo.HEAD.get().defaultBlockState().setValue(Trophy.Head.LEADER,large);
            var p=h.absolutePos(C);
            var hit=new BlockHitResult(Vec3.atCenterOf(p),Direction.UP,p,false);
            var pick=state.getCloneItemStack(hit,h.getLevel(),p,player);
            h.assertTrue(ItemStack.isSameItemSameTags(pick,large?legacy:plain),"creative pick retains source");
        }
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="sizes")
    public static void leaderTrophyPlacement(GameTestHelper h) {
        var w=h.getLevel();var boss=h.spawn(Tiansuluo.BIG.get(),C);
        Remains.scatter(w,boss,Remains.Kind.BLAST,Vec3.ZERO);
        var head=w.getEntitiesOfClass(Remains.class,boss.getBoundingBox().inflate(3)).get(0);
        boss.discard();
        var player=farmer(h,Items.AIR,0); player.setShiftKeyDown(true);
        h.runAfterDelay(15,()->{
            h.assertTrue(head.interact(player,HAND).consumesAction(),"collect leader head");
            var stack=player.getInventory().items.stream().filter(s->s.is(Tiansuluo.HEAD.get().asItem())).findFirst().orElseThrow();
            var floor=h.absolutePos(C.below());
            var hit=new BlockHitResult(Vec3.atCenterOf(floor),Direction.UP,floor,false);
            var ctx=new net.minecraft.world.item.context.BlockPlaceContext(player,HAND,stack,hit);
            h.assertTrue(((BlockItem)stack.getItem()).place(ctx).consumesAction(),"place head");
            var placed=w.getBlockState(floor.above());
            h.assertTrue(placed.is(Tiansuluo.HEAD.get()) && placed.getValue(Trophy.Head.LEADER),"retained size when placed");
            var drops=Block.getDrops(placed,w,floor.above(),w.getBlockEntity(floor.above()));
            h.assertTrue(drops.size()==1 && Trophy.Head.isLeader(drops.get(0))
                && "true".equals(drops.get(0).getOrCreateTagElement("BlockStateTag").getString("leader")),"leader size survives recollection");
            h.succeed();
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="sizes")
    public static void recoverPlacedShell(GameTestHelper h) {
        var w=h.getLevel();var pos=h.absolutePos(C);
        var p=farmer(h,Items.IRON_AXE,1);
        var shell=Tiansuluo.SHELL.get();
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var state=shell.defaultBlockState();
        w.setBlockAndUpdate(pos,state);
        p.setShiftKeyDown(true);
        shell.use(state,w,pos,p,HAND,hit);
        shell.use(state,w,pos,p,HAND,hit);
        h.assertTrue(w.isEmptyBlock(pos) && p.getInventory().countItem(Tiansuluo.HIDE.get())==1 &&
            p.getMainHandItem().getDamageValue()==1,"remove placed shell once");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="sizes")
    public static void threeHeadSizes(GameTestHelper h) {
        var w=h.getLevel();
        var m=doll(h); m.hatch();
        var adult=h.spawn(Tiansuluo.MOB.get(),C.east(3));
        var big=h.spawn(Tiansuluo.BIG.get(),C.west(3));
        for (LivingEntity source:List.of(m,adult,big)) {
            Remains.scatter(w,source,Remains.Kind.BLAST,new Vec3(0,0,-1));
            var r=w.getEntitiesOfClass(Remains.class,source.getBoundingBox().inflate(.5)).get(0);
            float scale=source==big?1.8f/.7f:source==m?.52f:1;
            h.assertTrue(Math.abs(r.getBbWidth()-.4*scale)<.001 && Math.abs(r.getBbHeight()-.32*scale)<.001,"scaled hitbox "+r.getBbWidth());
            h.assertTrue(r.leader()==(source==big) && r.tiny()==(source==m),"source tracked");
            r.discard(); source.discard();
        }
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="farm")
    public static void cropProtectionAndCompetition(GameTestHelper h) {
        var w=h.getLevel();
        var m=doll(h); var other=doll(h);
        var pos=field(h,1,2);
        h.assertTrue(!ForageGoal.harvest(m,pos),"leave seedlings");
        field(h,1,7);
        var rule=w.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean old=rule.get();
        try {
            rule.set(false,w.getServer());
            h.assertTrue(!ForageGoal.harvest(m,pos),"mobGriefing respected");
            rule.set(true,w.getServer());
            h.assertTrue(ForageGoal.harvest(m,pos) && m.fatness()==1,"harvest ripe wheat");
            h.assertTrue(!ForageGoal.harvest(other,pos) && w.getBlockState(pos).getValue(CropBlock.AGE)==0,"only one meal");
            field(h,1,7);
            h.assertTrue(!ForageGoal.harvest(m,pos),"raid cooldown");
        } finally { rule.set(old,w.getServer()); }
        m.discard();other.discard();h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="forage",timeoutTicks=220)
    public static void actuallyWalkToWheat(GameTestHelper h) {
        // The arena floor is at y=0. Keep the field flush with the approach at y=1
        // so a random jump from below cannot trample our only test crop.
        for (var tile:BlockPos.betweenClosed(C.offset(-2,-1,-2),C.offset(5,-1,2)))
            h.setBlock(tile,Blocks.STONE);
        var pos=field(h,4,7);
        var m=h.spawn(Tiansuluo.MOB.get(),C);
        h.succeedWhen(()->{
            var state=h.getLevel().getBlockState(pos);
            h.assertTrue(m.fatness()==1 && state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE)==0,
                "expected a meal and a seedling, got "+state+", fatness="+m.fatness()+", at "+m.position());
            m.discard();
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="farm")
    public static void fatnessDigestionReload(GameTestHelper h) {
        var m=doll(h);var w=h.getLevel();
        var p=farmer(h,Items.CARROT,6);
        h.assertTrue(m.mobInteract(p,HAND).consumesAction() && m.fatness()==1,"meal");
        m.mobInteract(p,HAND);
        h.assertTrue(p.getMainHandItem().getCount()==5,"meal cooldown");
        for (int i=2;i<=4;i++) m.farm.eat(w,Items.CARROT,false);
        h.assertTrue(m.stuffed() && m.getAttributeValue(Attributes.MOVEMENT_SPEED)==0 && m.getBbWidth()>.7,"stuffed and wider");
        var t=new CompoundTag();m.addAdditionalSaveData(t);
        var restored=Tiansuluo.MOB.get().create(w);
        restored.moveTo(m.position()); restored.readAdditionalSaveData(t);
        h.assertTrue(restored.stuffed() && !restored.isEffectiveAi(),"restored");
        t.putLong("DigestAt",w.getGameTime());restored.readAdditionalSaveData(t);
        restored.farm.tick(w);restored.farm.tick(w);
        h.assertTrue(restored.fatness()==3 && Math.abs(restored.getAttributeValue(Attributes.MOVEMENT_SPEED)-.095)<.001,"speed recovery");
        h.assertTrue(count(h,Tiansuluo.BROWN_COTTON.get())==1,"one cotton");
        m.discard();h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="farm")
    public static void shearAndRegrow(GameTestHelper h) {
        var m=doll(h);var w=h.getLevel();
        var p=farmer(h,Items.SHEARS,1);
        p.setShiftKeyDown(true);m.mobInteract(p,HAND);
        h.assertTrue(!m.shorn(),"sneak reserved");
        p.setShiftKeyDown(false);m.mobInteract(p,HAND);m.mobInteract(p,HAND);
        h.assertTrue(m.shorn() && p.getMainHandItem().getDamageValue()==1 && count(h,Tiansuluo.FLUFF.get())==2,"one fleece");
        m.farm.eat(w,Items.WHEAT,false);
        var t=new CompoundTag();m.addAdditionalSaveData(t);m.readAdditionalSaveData(t);
        h.assertTrue(m.shorn(),"first meal and reload");
        m.farm.eat(w,Items.WHEAT,false);
        h.assertTrue(!m.shorn(),"second meal regrows");
        m.mobInteract(p,HAND);
        h.assertTrue(count(h,Tiansuluo.FLUFF.get())==5,"fat yield");
        var baby=doll(h);baby.hatch();baby.mobInteract(p,HAND);
        h.assertTrue(baby.shorn() && count(h,Tiansuluo.FLUFF.get())==6,"one baby tuft");
        var infant=new CompoundTag();baby.addAdditionalSaveData(infant);baby.readAdditionalSaveData(infant);
        baby.mobInteract(p,HAND);
        h.assertTrue(baby.shorn()&&count(h,Tiansuluo.FLUFF.get())==6,"no second clip after reload");
        p.setItemInHand(HAND,new ItemStack(Items.COOKED_COD,2));
        baby.mobInteract(p,HAND);baby.mobInteract(p,HAND);
        h.assertTrue(!baby.shorn()&&baby.isBaby(),"baby regrowth after feeding");
        baby.discard();m.discard();h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="farm")
    public static void cottonAsFuelAndFertilizer(GameTestHelper h) {
        var w=h.getLevel();var p=farmer(h,Tiansuluo.BROWN_COTTON.get(),2);
        var pos=field(h,1,0);
        var stack=p.getMainHandItem();
        h.assertTrue(stack.getBurnTime(net.minecraft.world.item.crafting.RecipeType.SMELTING)==3200,"16 smelts");
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var ctx=new UseOnContext(p,HAND,hit);
        stack.useOn(ctx);stack.useOn(ctx);
        h.assertTrue(stack.getCount()==1 && ForageGoal.ripe(w.getBlockState(pos)),"consume once at maturity");
        h.succeed();
    }
    @GameTest(template="flock",setupTicks=20,batch="farm")
    public static void salvageOnce(GameTestHelper h) {
        var m=doll(h);var w=h.getLevel();
        var p=farmer(h,Items.IRON_AXE,1);
        Remains.scatter(w,m,Remains.Kind.SHELL,Vec3.ZERO);
        var r=w.getEntitiesOfClass(Remains.class,m.getBoundingBox().inflate(2)).get(0);
        m.discard();
        h.runAfterDelay(14,()->{
            h.assertTrue(!r.interact(p,HAND).consumesAction(),"requires shift");
            p.setShiftKeyDown(true);r.interact(p,HAND);r.interact(p,HAND);
            h.assertTrue(r.isRemoved() && p.getInventory().countItem(Tiansuluo.HIDE.get())==1 && p.getMainHandItem().getDamageValue()==1,"one hide");
            RecipeGameTests.craft(h,Items.LEATHER,1,0,Tiansuluo.HIDE.get(),Tiansuluo.HIDE.get());
            h.succeed();
        });
    }
    @GameTest(template="flock",setupTicks=20,batch="handFeed",timeoutTicks=160)
    public static void directFeeding(GameTestHelper h) {
        var m=doll(h);
        var p=farmer(h,Items.WHEAT,2);
        var first=new CompoundTag();
        Item[] menu={Items.WHEAT,Items.POTATO,Items.COOKED_COD,Items.COOKED_SALMON};
        for(int i=0;i<menu.length;i++) {
            final int k=i;
            h.runAfterDelay(2+32*k,()->{
                var stack=new ItemStack(menu[k],2);
                p.setItemInHand(HAND,stack);
                h.assertTrue(m.mobInteract(p,HAND).consumesAction() && stack.getCount()==1 && m.fatness()==k+1,"meal "+k);
                h.assertTrue(!m.mobInteract(p,HAND).consumesAction() && stack.getCount()==1,"spam blocked");
                if(k==2) m.addAdditionalSaveData(first);
                if(k==3) {
                    var after=new CompoundTag(); m.addAdditionalSaveData(after);
                    h.assertTrue(first.getLong("LayAt")>0 && first.getLong("LayAt")==after.getLong("LayAt")
                        && first.getLong("NextFeed")==after.getLong("NextFeed"),"fixed clutch");
                }
            });
        }
        h.runAfterDelay(131,()->{
            h.assertTrue(!m.mobInteract(p,HAND).consumesAction() && p.getMainHandItem().getCount()==1,"full");
            m.discard(); h.succeed();
        });
    }
}
