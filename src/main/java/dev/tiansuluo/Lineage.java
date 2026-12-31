package dev.tiansuluo;

import dev.tiansuluo.TiansuluoEntity.Variant;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

/** A fixed-size family snapshot. -1 means unknown ancestor, 0 is a known ordinary form. */
record Lineage(int traits, int generation, int streak, int stability, int parent, int grand, int legacyYield) {
    static final String KEY="TslLine";
    static final int ALL=java.util.Arrays.stream(Variant.values()).mapToInt(Variant::bit).reduce(0,(a,b)->a|b);
    private static final int SIZE=Variant.GIANT.bit()|Variant.DWARF.bit();
    static final int LIMIT=3;
    private static final Variant[] FORMS=Variant.values();

    Lineage {
        if(!valid(traits))throw new IllegalArgumentException("Invalid traits");
        generation=Mth.clamp(generation,0,9999);
        streak=traits==0?0:Mth.clamp(streak,0,generation);
        stability=Mth.clamp(stability,0,100);
        parent=valid(parent)?parent:-1;
        grand=valid(grand)?grand:-1;
        legacyYield=Integer.bitCount(traits)==1?Mth.clamp(legacyYield,0,LIMIT):0;
    }
    static boolean valid(int mask){return mask>=0 && mask<=ALL && (mask&SIZE)!=SIZE && Integer.bitCount(mask)<=LIMIT;}
    static Lineage founder(int traits){return new Lineage(traits,0,0,100,-1,-1,0);}
    static Variant first(int mask){
        for(var v:FORMS)if((mask&v.bit())!=0)return v;
        return Variant.NORMAL;
    }
    static Component name(Variant kind){return Component.translatable("form.tiansuluo."+kind.key());}
    static Component summary(int mask){
        if(mask<=0)return name(Variant.NORMAL);
        if(Integer.bitCount(mask)==1)return name(first(mask));
        var result=Component.empty();
        for(var v:FORMS)if((mask&v.bit())!=0){
            if(!result.getSiblings().isEmpty())result.append(" + ");
            result.append(Component.translatable("trait.tiansuluo."+v.key()));
        }
        return result;
    }
    int rank(){return Integer.bitCount(traits);}
    int yieldLevel(){return Math.max(rank(),legacyYield);}
    static String tier(int n){return switch(n){case 3->"III";case 2->"II";case 1->"I";default->"—";};}
    Component report(){
        return Component.translatable("tip.tiansuluo.lineage",summary(traits),tier(rank()),generation,streak);
    }
    // Store names in the world, reserving numeric bits only for short-lived sync and calculation.
    private static ListTag names(int mask){
        var list=new ListTag();
        for(var v:FORMS)if((mask&v.bit())!=0)list.add(StringTag.valueOf(v.key()));
        return list;
    }
    void write(CompoundTag t){
        t.put("Traits",names(traits));
        t.putString("Variant",first(traits).key());
        t.putInt("Generation",generation);t.putInt("SameForm",streak);
        t.putInt("Tier",rank());t.putInt("Stability",stability);
        if(legacyYield>1)t.putInt("LegacyYield",legacyYield);
        if(parent>=0){
            t.putString("Parent",first(parent).key());
            t.put("ParentTraits",names(parent));
        }
        if(grand>=0)t.put("GrandTraits",names(grand));
    }
    static int mask(CompoundTag t,String key,int fallback){
        if(t==null||!t.contains(key,Tag.TAG_LIST))return fallback;
        var list=t.getList(key,Tag.TAG_STRING);
        int result=0;
        for(int i=0;i<list.size() && Integer.bitCount(result)<LIMIT;i++){
            int next=result|Variant.parse(list.getString(i)).bit();
            if(valid(next))result=next;
        }
        return result==0 && fallback>0?fallback:result;
    }
    static int parentOf(CompoundTag t){
        return mask(t,"ParentTraits",t.contains("Parent",Tag.TAG_STRING)?Variant.parse(t.getString("Parent")).bit():-1);
    }
    static Lineage read(CompoundTag t){
        int bits=mask(t,"Traits",Variant.parse(t.getString("Variant")).bit());
        int old=t.getInt(t.contains("Traits",Tag.TAG_LIST)?"LegacyYield":"Tier");
        return new Lineage(bits,t.getInt("Generation"),t.getInt("SameForm"),
            t.contains("Stability",Tag.TAG_ANY_NUMERIC)?t.getInt("Stability"):100,
            parentOf(t),mask(t,"GrandTraits",-1),old>1?old:0);
    }
    private static int pick(int mask,RandomSource rng){
        int n=rng.nextInt(Integer.bitCount(mask));
        while(n-->0)mask&=mask-1;
        return Integer.lowestOneBit(mask);
    }
    record Odds(int keep,int add,int lose,int swap){}
    Odds odds(){
        if(traits==0){
            int first=Tiansuluo.HATCH_VARIANTS.get();
            return new Odds(100-first,first,0,0);
        }
        int base=Tiansuluo.INHERIT.get();
        int drift=Math.min(base,(100-stability)*Tiansuluo.DRIFT.get()/100);
        if(base==100)drift=0;
        int keep=base-drift,lose=(100-base)/3;
        int add=rank()<LIMIT?(100-base)/2+drift:0;
        return new Odds(keep,add,lose,100-keep-add-lose);
    }
    // Exclude the old traits on a swap, but allow a change of size if that slot was vacated.
    private int choices(int remaining){
        int pool=ALL&~traits;
        return (remaining&SIZE)==0?pool:pool&~SIZE;
    }
    Lineage child(RandomSource rng){
        var odds=odds();
        int roll=rng.nextInt(100);
        int result=traits;
        if(roll>=odds.keep()){
            if(roll<odds.keep()+odds.add())result|=pick(choices(result),rng);
            else {
                result^=pick(traits,rng);
                // Pick from the original complement so replacements always change one trait.
                if(roll>=odds.keep()+odds.add()+odds.lose())result|=pick(choices(result),rng);
            }
        }
        return new Lineage(result,generation+1,result==traits?streak+1:0,
            stability-Tiansuluo.STABILITY_LOSS.get(),traits,parent,0);
    }
    ItemStack lay(TiansuluoEntity m){
        var egg=new ItemStack(Tiansuluo.EGG.get());
        child(m.getRandom()).write(egg.getOrCreateTagElement(KEY));
        return egg;
    }
    static boolean marked(CompoundTag t){
        return t!=null&&(t.contains("Traits",Tag.TAG_LIST)||t.contains("Variant",Tag.TAG_STRING));
    }
    void clip(TiansuluoEntity m){
        if(m.isBaby()||traits==0)return;
        int amount=yieldLevel();
        WildGear.drop(m,amount);
        if(amount>1)m.spawnAtLocation(new ItemStack(Tiansuluo.FLUFF.get(),amount-1));
        if(m.longTongue())m.spawnAtLocation(new ItemStack(Tiansuluo.ELASTIC.get(),amount));
        if(m.albino())m.spawnAtLocation(new ItemStack(Tiansuluo.MOON.get(),amount));
    }
    static final class Moon extends Item {
        Moon(){super(new Properties());}
        @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag f){
            lines.add(Component.translatable("tip.tiansuluo.moon"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand h){
            var s=p.getItemInHand(h);
            var egg=p.getItemInHand(h==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
            var t=egg.is(Tiansuluo.EGG.get())?egg.getTagElement(KEY):null;
            if(!w.isClientSide){
                if(!marked(t))p.displayClientMessage(Component.translatable("tip.tiansuluo.unmarked"),true);
                else LineageMenu.inspect(p,read(t),true);
            }
            return InteractionResultHolder.sidedSuccess(s,w.isClientSide);
        }
    }
}
