package dev.tiansuluo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.*;
import net.minecraftforge.registries.*;
import static net.minecraft.world.item.enchantment.Enchantment.Rarity.*;

/** Strike snapshot. No reference to a player's inventory survives a swing. */
record WhipMagic(int power,int duration,int aim,int curve,int rebound,int tame,int sweep) {
    static final DeferredRegister<Enchantment> REGISTRY=DeferredRegister.create(ForgeRegistries.ENCHANTMENTS,Tiansuluo.ID);
    private static final EnchantmentCategory WHIP=EnchantmentCategory.create("TIANSULUO_WHIP",item->item instanceof TopTools.Whip);
    static final RegistryObject<Enchantment> POWER=register("hard_lash",5,COMMON);
    static final RegistryObject<Enchantment> DURATION=register("long_spin",3,UNCOMMON);
    static final RegistryObject<Enchantment> AIM=register("guidance",3,UNCOMMON);
    static final RegistryObject<Enchantment> CURVE=register("boomerang",3,RARE);
    static final RegistryObject<Enchantment> REBOUND=register("ricochet",3,UNCOMMON);
    static final RegistryObject<Enchantment> TAME=register("taming",1,RARE);
    static final RegistryObject<Enchantment> SWEEP=register("lash_sweep",3,RARE);
    static final WhipMagic NONE=new WhipMagic(0,0,0,0,0,0,0);

    private static RegistryObject<Enchantment> register(String name,int max,Enchantment.Rarity rarity) {
        return REGISTRY.register(name,()->new Enchantment(rarity,WHIP,new EquipmentSlot[]{EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND}) {
            @Override public int getMaxLevel() { return max; }
            @Override public int getMinCost(int level) { return max==1?16:3+(level-1)*(max==5?7:10); }
            @Override public int getMaxCost(int level) { return getMinCost(level)+22; }
        });
    }
    private static int level(ItemStack stack,RegistryObject<Enchantment> key) {
        return Mth.clamp(stack.getEnchantmentLevel(key.get()),0,key.get().getMaxLevel());
    }
    static WhipMagic from(ItemStack stack) {
        if (!(stack.getItem() instanceof TopTools.Whip) || !stack.isEnchanted()) return NONE;
        return new WhipMagic(level(stack,POWER),level(stack,DURATION),level(stack,AIM),level(stack,CURVE),
            level(stack,REBOUND),level(stack,TAME),level(stack,SWEEP));
    }
    // Only ongoing effects need to be saved on a spinning entity.
    void save(CompoundTag tag) {
        tag.putIntArray("WhipEffects",new int[]{duration,curve,rebound,tame});
    }
    static WhipMagic load(CompoundTag tag) {
        int[] a=tag.getIntArray("WhipEffects");
        return a.length!=4?NONE:new WhipMagic(0,Mth.clamp(a[0],0,3),0,Mth.clamp(a[1],0,3),
            Mth.clamp(a[2],0,3),Mth.clamp(a[3],0,1),0);
    }
}
