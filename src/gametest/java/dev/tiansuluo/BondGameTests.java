package dev.tiansuluo;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import static dev.tiansuluo.BondTools.*;

@GameTestHolder(Tiansuluo.ID)
@PrefixGameTestTemplate(false)
public final class BondGameTests {
    static final BlockPos C=new BlockPos(15,2,15);
    static FakePlayer human(GameTestHelper h){
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"Worker"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(C.east(2))));return p;
    }
    static TiansuluoEntity doll(GameTestHelper h){
        var t=h.spawn(Tiansuluo.MOB.get(),C);t.setNoAi(true);t.setOnGround(true);return t;
    }
    static BarrelBlockEntity barrel(GameTestHelper h,int offset){
        var pos=C.south(offset);h.setBlock(pos,Blocks.BARREL);
        return (BarrelBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
    }
    static ItemStack route(FakePlayer p,BarrelBlockEntity a,BarrelBlockEntity b){
        var card=new ItemStack(CARD.get());var r=card.getOrCreateTagElement("Route");
        r.putUUID("User",p.getUUID());r.putString("World",p.level().dimension().location().toString());
        r.putLong("A",a.getBlockPos().asLong());r.putLong("B",b.getBlockPos().asLong());return card;
    }
    @GameTest(template="flock",batch="bond")
    public static void affection(GameTestHelper h){
        var p=human(h);var other=human(h);var m=doll(h);
        h.assertTrue(Bond.score(p)==100,"initial");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WHEAT,3));
        m.mobInteract(p,InteractionHand.MAIN_HAND);m.mobInteract(p,InteractionHand.MAIN_HAND);
        h.assertTrue(m.bond.trust(p)==10&&m.bond.trust(other)==0&&Bond.score(p)==99,"personal and throttled");
        var tag=new CompoundTag();m.addAdditionalSaveData(tag);
        var loaded=Tiansuluo.MOB.get().create(h.getLevel());loaded.readAdditionalSaveData(tag);
        h.assertTrue(loaded.bond.trust(p)==10,"saved trust");
        Bond.change(p,9901);h.assertTrue(Bond.score(p)==10000&&Bond.greeting(p)==Voice.WARY,"high score");
        h.succeed();
    }
    @GameTest(template="flock",batch="bond")
    public static void lethalOnly(GameTestHelper h){
        var p=human(h);var m=doll(h);
        m.hurt(m.damageSources().playerAttack(p),30);
        h.assertTrue(Bond.score(p)==115,"one lethal entry");
        var big=h.spawn(Tiansuluo.BIG.get(),C.west(3));big.hurt(big.damageSources().playerAttack(p),1000);
        h.assertTrue(Bond.score(p)==135,"leader kill");
        var tiny=doll(h);tiny.setAge(-1200);
        tiny.hurt(tiny.damageSources().playerAttack(p),30);
        h.assertTrue(Bond.score(p)==145,"baby kill");
        h.succeed();
    }
    @GameTest(template="flock",batch="bond")
    public static void contract(GameTestHelper h){
        var p=human(h);var m=doll(h);var a=barrel(h,-3);var b=barrel(h,4);
        var card=route(p,a,b);p.getInventory().add(new ItemStack(Den.MASH.get(),2));
        m.bond.command(p,0,card);
        h.assertTrue(!m.bond.bound()&&p.getInventory().countItem(Den.MASH.get())==2,"no charge if refused");
        m.bond.adjust(p,20);
        var msg=m.bond.command(p,0,card);
        h.assertTrue(m.bond.mine(p)&&m.bond.shift==6000&&p.getInventory().countItem(Den.MASH.get())==1,msg.getString());
        m.bond.command(p,0,card);
        h.assertTrue(p.getInventory().countItem(Den.MASH.get())==1,"resume without paying twice");
        m.bond.command(human(h),5,ItemStack.EMPTY);
        h.assertTrue(m.bond.mine(p),"other player cannot dismiss");
        m.parcel(new ItemStack(Items.CARROT,7));
        m.bond.command(human(h),6,ItemStack.EMPTY);
        h.assertTrue(m.parcel().getCount()==7,"other player cannot take cargo");
        m.bond.command(p,6,ItemStack.EMPTY);m.bond.command(p,6,ItemStack.EMPTY);
        h.assertTrue(m.bond.order==Bond.WAIT&&p.getInventory().countItem(Items.CARROT)==7,"stop and retrieve only once");
        h.succeed();
    }
    @GameTest(template="flock",batch="bond")
    public static void parcelReload(GameTestHelper h){
        var p=human(h);var m=doll(h);var a=barrel(h,-3);var b=barrel(h,4);
        m.bond.set(p,Bond.HIRED,Bond.HAUL);m.bond.shift=100;
        a.setItem(0,new ItemStack(Items.POTATO,16));
        h.assertTrue(Porter.load(m.bond,a,b)&&m.parcel().getCount()==8&&a.getItem(0).getCount()==8,"eight");
        var save=new CompoundTag();m.addAdditionalSaveData(save);
        m.discard();
        var copy=Tiansuluo.MOB.get().create(h.getLevel());copy.readAdditionalSaveData(save);
        h.assertTrue(copy.bond.mine(p)&&copy.parcel().getCount()==8,"reload");
        for(int i=0;i<b.getContainerSize();i++)b.setItem(i,new ItemStack(Items.DIRT,64));
        b.setItem(0,new ItemStack(Items.POTATO,61));
        Porter.unload(copy.bond,b);
        h.assertTrue(b.getItem(0).getCount()==64&&copy.parcel().getCount()==5&&copy.bond.returning,"only deposit three");
        Porter.unload(copy.bond,a);Porter.unload(copy.bond,a);
        h.assertTrue(a.getItem(0).getCount()==13&&!copy.bond.carrying(),"return once");h.succeed();
    }
    @GameTest(template="flock",batch="bond")
    public static void pairLimit(GameTestHelper h){
        var p=human(h);
        for(int i=0;i<3;i++){
            var m=doll(h);var b=m.bond;b.adjust(p,85);b.set(p,Bond.HIRED,Bond.WAIT);
            var name=new ItemStack(Items.NAME_TAG);b.command(p,3,name);
            h.assertTrue(!name.isEmpty(),"requires a trip");
            b.completed(p);b.command(p,3,name);
            h.assertTrue((b.kind==Bond.PARTNER)==(i<2),"two companions maximum");
            b.command(p,4,new ItemStack(FRAME.get()));h.assertTrue(!b.braced(),"exclusive");
        }
        h.succeed();
    }
    @GameTest(template="flock",batch="bond")
    public static void braceControl(GameTestHelper h){
        var p=human(h);var m=doll(h);var b=m.bond;var a=barrel(h,-3);var z=barrel(h,4);
        var card=route(p,a,z);var pos=C.east(4);h.setBlock(pos,BOX.get());
        var controller=(Panel)h.getLevel().getBlockEntity(h.absolutePos(pos));controller.owner=p.getUUID();
        var r=card.getOrCreateTagElement("Route");r.putLong("Box",controller.getBlockPos().asLong());r.putUUID("Key",controller.key);
        b.command(p,4,new ItemStack(FRAME.get()));var msg=b.command(p,0,card);
        h.assertTrue(b.braced()&&b.order==Bond.HAUL&&b.power()==0&&Bond.score(p)==120,msg.getString());
        m.implantTicks(0);
        h.setBlock(pos.east(),Blocks.REDSTONE_BLOCK);
        h.assertTrue(b.power()==15,"powered");
        a.setItem(0,new ItemStack(Items.WHEAT,32));
        h.assertTrue(Porter.load(b,a,z)&&m.parcel().getCount()==16,"overload sixteen");
        Porter.unload(b,z);
        h.assertTrue(b.wear==99,"one wear");
        b.cooling=true;b.heat=100;
        for(int j=0;j<239;j++)b.tick();
        h.assertTrue(b.cooling&&b.heat==45,"overheat cooldown not skipped");
        b.tick();
        h.assertTrue(!b.cooling&&b.heat==40,"safe restart");
        controller.stop=true;h.assertTrue(b.power()==0,"override");
        b.command(p,2,ItemStack.EMPTY);
        p.setShiftKeyDown(true);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SHEARS));
        m.mobInteract(p,InteractionHand.MAIN_HAND);
        h.assertTrue(!b.bound()&&controller.bound.isEmpty()&&p.getInventory().items.stream().anyMatch(x->x.is(FRAME.get())&&x.getDamageValue()==1),"wear survives removal");
        h.succeed();
    }
    @GameTest(template="flock",batch="bond",timeoutTicks=170)
    public static void sewnImplant(GameTestHelper h){
        var p=human(h);var m=doll(h);
        var frame=new ItemStack(FRAME.get());
        m.bond.command(p,4,frame);
        h.assertTrue(frame.isEmpty() && m.implantLeft()==120 && m.badge()==2,"take one implant");
        p.setShiftKeyDown(true);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SHEARS));
        m.mobInteract(p,InteractionHand.MAIN_HAND);
        h.assertTrue(m.bond.braced(),"cannot remove mid-install");
        h.runAfterDelay(46,()->{
            h.assertTrue(m.face()==TiansuluoEntity.Face.SOBBING && m.implanting(),"placement expression");
            var tag=new CompoundTag();m.addAdditionalSaveData(tag);
            var copy=Tiansuluo.MOB.get().create(h.getLevel());copy.readAdditionalSaveData(tag);
            h.assertTrue(copy.implantLeft()==m.implantLeft()&&copy.bond.mine(p),"save during installation");
            tag.getCompound("Bonds").remove("Sewing");
            copy.readAdditionalSaveData(tag);
            h.assertTrue(!copy.implanting()&&copy.face()==TiansuluoEntity.Face.CRYING,"legacy implant");
        });
        h.runAfterDelay(127,()->{
            h.assertTrue(!m.implanting()&&m.face()==TiansuluoEntity.Face.CRYING&&m.getHealth()==m.getMaxHealth(),"persistent pain without damage");
            m.bond.fed(p);m.bond.joy=40;
        });
        h.runAfterDelay(132,()->{
            h.assertTrue(m.face()==TiansuluoEntity.Face.CRYING && Bond.score(p)==120,"no smiling or repeated charge");
            m.mobInteract(p,InteractionHand.MAIN_HAND);
            h.assertTrue(!m.bond.braced() && m.badge()==0,"remove after sewing");
        });
        h.runAfterDelay(156,()->{
            h.assertTrue(m.face()!=TiansuluoEntity.Face.CRYING,"face recovers");
            h.succeed();
        });
    }
}
