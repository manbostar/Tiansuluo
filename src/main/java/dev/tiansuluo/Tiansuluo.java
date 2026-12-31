package dev.tiansuluo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.GeckoLib;

@Mod(Tiansuluo.ID)
public final class Tiansuluo {
    public static final String ID = "tiansuluo";
    private static final net.minecraftforge.common.ForgeConfigSpec.Builder SERVER = new net.minecraftforge.common.ForgeConfigSpec.Builder();
    public static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue ALLOW_DETAIL=SERVER
        .comment("Allow clients to display expressive cooking and plush damage visuals.").define("allowCruelVisuals",true);
    private static final net.minecraftforge.common.ForgeConfigSpec.Builder CLIENT = new net.minecraftforge.common.ForgeConfigSpec.Builder();
    public static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue DETAIL=CLIENT
        .comment("Show expressive dishes, plush remnants and stuffing effects. Toggle with the bound key.").define("cruelVisuals",true);
    public static boolean detailed(){return DETAIL.get() && ALLOW_DETAIL.get();}
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue SPREAD_FIRE = SERVER
        .comment("Allow burning Tiansuluo to ignite the ground while fleeing. Requires doFireTick and mobGriefing.")
        .define("burningTrail", true);
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue BREAK_BLOCKS = SERVER
        .comment("Allow roe micro-explosions to damage terrain.")
        .define("roeBlockDamage", true);
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue VOICES = SERVER
        .comment("Play Tiansuluo voice lines for mobs, remains, dolls and held guns.")
        .define("voices", true);
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue STEAL_CROPS=SERVER
        .comment("Adults can nibble ripe crops when mobGriefing also allows it.").define("stealCrops",true);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue DISPATCH_DELAY=SERVER
        .comment("Ticks before the next burrow forager leaves after a trip.").defineInRange("burrowDispatchTicks",600,100,72000);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue FORAGE_RANGE=SERVER.defineInRange("forageRadius",6,2,12);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue RAID_DELAY=SERVER.defineInRange("cropCooldownTicks",400,40,72000);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue MEAL_DELAY=SERVER.defineInRange("mealCooldownTicks",30,1,1200);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue DIGEST_TICKS=SERVER.defineInRange("digestTicks",1200,40,72000);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue REST_TICKS=SERVER.defineInRange("stuffedRestTicks",300,20,12000);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue FAT_PENALTY=SERVER.defineInRange("maximumFatSlowdown",.5,0,.95);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue COTTON_BURN=SERVER.defineInRange("brownCottonFuelTicks",3200,0,32000);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue FELT_HITS=SERVER.defineInRange("topFeltHits",3,1,12);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue WHIP_DELAY=SERVER.defineInRange("whipCooldownTicks",6,2,40);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue AIM_DEGREES=SERVER
        .comment("Maximum initial heading correction in degrees. Zero turns it off.")
        .defineInRange("topAssistDegrees",5.0,0.0,12.0);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue TOP_DAMAGE=SERVER.defineInRange("topBaseDamage",6.0,0.0,40.0);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue HEAVY_HIT=SERVER.defineInRange("heavyTopMultiplier",2.0,1.0,4.0);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue IRON_BONUS=SERVER.defineInRange("ironRingDamage",5.0,0.0,30.0);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue DIAMOND_BONUS=SERVER.defineInRange("diamondRingDamage",8.0,0.0,30.0);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue REACH=SERVER.defineInRange("bladeExtraReach",.36,0.0,1.0);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue RECALL=SERVER.defineInRange("topRecallRange",24,4,48);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue RECALL_BONUS=SERVER.defineInRange("topRecallBonus",40,0,80);
    static int recallRange(){return RECALL.get()+RECALL_BONUS.get();}
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue BALLAST=SERVER.defineInRange("ironWeightMultiplier",1.2,1.0,3.0);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue BURN_SECONDS=SERVER.defineInRange("bladeFireSeconds",4,1,12);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue COOL_TIME=SERVER.defineInRange("bladeCooldownTicks",60,10,600);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue DIZZY_AFTER=SERVER.defineInRange("dizzyTicks",40,10,600);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue LASH_BONUS=SERVER.defineInRange("spinPerLashLevel",14,1,20);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue TAME_FACTOR=SERVER.defineInRange("tameDamageFactor",.20,0.,1.);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue INHERIT=SERVER.defineInRange("inheritFormPercent",70,0,100);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue DRIFT=SERVER.defineInRange("maxMutationDrift",25,0,60);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue STABILITY_LOSS=SERVER.defineInRange("stabilityLossPerGeneration",8,0,100);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue MOUSE_SPEED=SERVER.defineInRange("mouseSpeedBonus",.40,0.,1.);
    static final net.minecraftforge.common.ForgeConfigSpec.DoubleValue TONGUE_REACH=SERVER.defineInRange("tongueReach",5.,2.,7.);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue WILD_VARIANTS=SERVER.defineInRange("wildVariantPercent",16,0,100);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue HATCH_VARIANTS=SERVER.defineInRange("hatchVariantPercent",24,0,100);
    private static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,ID);
    public static final RegistryObject<net.minecraft.world.inventory.MenuType<LineageMenu>> LINEAGE=MENUS.register("lineage",
        ()->new net.minecraft.world.inventory.MenuType<>(LineageMenu::new,net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    public static final RegistryObject<net.minecraft.world.inventory.MenuType<TopMenu>> FITTING=MENUS.register("top_fitting",
        ()->new net.minecraft.world.inventory.MenuType<>(TopMenu::new,net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final RegistryObject<EntityType<TiansuluoEntity>> MOB = TYPES.register("tiansuluo",
        () -> EntityType.Builder.of(TiansuluoEntity::new, MobCategory.CREATURE)
            .sized(.6f, .7f).clientTrackingRange(8).build(ID + ":tiansuluo"));
    public static final RegistryObject<Item> SPAWN_EGG = ITEMS.register("tiansuluo_spawn_egg",
        () -> new ForgeSpawnEggItem(MOB, 0xffd452, 0xeb7926, new Item.Properties()){
            @Override public net.minecraft.network.chat.Component getName(net.minecraft.world.item.ItemStack stack){
                var v=eggVariant(stack);
                int bits=Lineage.mask(stack.getTagElement("EntityTag"),"Traits",v.bit());
                if(Integer.bitCount(bits)>1)return net.minecraft.network.chat.Component.translatable(
                    "egg.tiansuluo.mixed",Lineage.tier(Integer.bitCount(bits)),Lineage.summary(bits));
                return v==TiansuluoEntity.Variant.NORMAL?super.getName(stack):
                    net.minecraft.network.chat.Component.translatable("egg.tiansuluo."+v.key());
            }
        });
    public static final RegistryObject<EntityType<BigTiansuluoEntity>> BIG = TYPES.register("big_tiansuluo",
        () -> EntityType.Builder.of(BigTiansuluoEntity::new, MobCategory.CREATURE)
            .sized(1.28f, 1.8f).clientTrackingRange(10).build(ID + ":big_tiansuluo"));
    public static final RegistryObject<Item> BIG_EGG = ITEMS.register("big_tiansuluo_spawn_egg",
        () -> new ForgeSpawnEggItem(BIG, 0xe69b20, 0x812d28, new Item.Properties()));
    public static final RegistryObject<Item> TOP_CORE = loot("top_core");
    public static final RegistryObject<Item> WHIP_LEATHER = loot("whip_leather");
    public static final RegistryObject<Item> IRON_RING=basic("iron_ring");
    public static final RegistryObject<Item> DIAMOND_RING=basic("diamond_ring");
    public static final RegistryObject<Item> FIRE_RING=basic("flame_ring");
    public static final RegistryObject<Item> BALLAST_RING=basic("heavy_ring");
    public static final RegistryObject<Item> SPRING=basic("spring_base");
    public static final RegistryObject<Item> WHIP=ITEMS.register("whip",TopTools.Whip::new);
    public static final RegistryObject<Item> POUCH=ITEMS.register("top_pouch",TopTools.Pouch::new);
    public static final RegistryObject<EntityType<SpinningTop>> TOP=TYPES.register("spinning_top",
        () -> EntityType.Builder.<SpinningTop>of(SpinningTop::new,MobCategory.MISC)
            .sized(.75f,.64f).clientTrackingRange(8).updateInterval(1).setShouldReceiveVelocityUpdates(true)
            .build(ID+":spinning_top"));
    public static final RegistryObject<Item> BROWN_COTTON=ITEMS.register("brown_cotton",BrownCotton::new);
    public static final RegistryObject<Item> HIDE=basic("plush_hide");
    public static final RegistryObject<Item> ELASTIC=basic("elastic_fibre");
    public static final RegistryObject<Item> MOON=ITEMS.register("moon_fleece",Lineage.Moon::new);
    public static final RegistryObject<Item> HOOK=ITEMS.register("living_hook",LivingHook::new);
    public static final RegistryObject<Item> FLUFF = basic("tiansuluo_fluff");
    public static final RegistryObject<Item> EGG = ITEMS.register("roe_egg",EggBall.Roe::new);
    public static final RegistryObject<Item> SWORD = ITEMS.register("tiansuluo_sword",LivingSword::new);
    public static final RegistryObject<Item> PROD = ITEMS.register("electric_prod",Prod::new);
    public static final RegistryObject<EntityType<EggBall>> BALL = TYPES.register("egg_ball",
        () -> EntityType.Builder.<EggBall>of(EggBall::new,MobCategory.MISC)
            .sized(.42f,.42f).clientTrackingRange(6).updateInterval(2).build(ID+":egg_ball"));

    public static final RegistryObject<Item> ALKALI = ITEMS.register("alkali_bucket",
        () -> new Item(new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
    public static final RegistryObject<Item> SOAKED = basic("soaked_felt");
    public static final RegistryObject<Item> HARDENED = basic("hardened_felt");
    public static final RegistryObject<Item> AMMO = ITEMS.register("roe_ammo",
        () -> new Item(new Item.Properties().stacksTo(64)));
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, ID);
    static final RegistryObject<RecipeSerializer<AlkaliRecipe>> MIXING =
        SERIALIZERS.register("alkali_mixing", AlkaliRecipe.Serializer::new);

    public static final RegistryObject<Item> GUN = ITEMS.register("tiansuluo_gun",
        () -> new TiansuluoGun(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<EntityType<RoeProjectileEntity>> PROJECTILE = TYPES.register("roe_projectile",
        () -> EntityType.Builder.<RoeProjectileEntity>of(RoeProjectileEntity::new, MobCategory.MISC)
            .sized(.2f, .2f).clientTrackingRange(8).updateInterval(1).build(ID + ":roe_projectile"));

    public static final RegistryObject<EntityType<Remains>> REMAINS = TYPES.register("remains",
        () -> EntityType.Builder.<Remains>of(Remains::new,MobCategory.MISC)
            .sized(.4f,.32f).fireImmune().noSave().noSummon().clientTrackingRange(5)
            .updateInterval(1).setShouldReceiveVelocityUpdates(true).build(ID+":remains"));

    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue GENERATE_BURROWS=SERVER.define("generateBurrows",true);
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue OUTPOSTS=SERVER.define("generateRiverOutposts",true);
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue MANORS=SERVER.define("generateManors",true);
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue MISSIONS=SERVER.define("villageMissions",true);
    static final net.minecraftforge.common.ForgeConfigSpec.IntValue MISSION_CHANCE=SERVER.defineInRange("missionPercent",20,0,100);
    static final RegistryObject<Item> DEED=ITEMS.register("manor_deed",()->new Item(new Item.Properties().stacksTo(1)));
    static final RegistryObject<Item> SECRET=ITEMS.register("hidden_accounts",()->new Item(new Item.Properties().stacksTo(1)));
    static final RegistryObject<Item> LEDGER=ITEMS.register("grain_accounts",()->new Item(new Item.Properties().stacksTo(1)));
    static final RegistryObject<Item> SEAL=ITEMS.register("manor_seal",()->new Item(new Item.Properties().stacksTo(1)));
    static final RegistryObject<Item> PASS=ITEMS.register("river_pass",()->new Item(new Item.Properties()));
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue GENERATE_GATES=SERVER.define("generateWaterGates",true);
    static final net.minecraftforge.common.ForgeConfigSpec.BooleanValue VILLAGER_ENEMIES=SERVER.define("villagerEnemiesAttackTiansuluo",true);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,ID);
    static final RegistryObject<Block> RESIDENT_POST=BLOCKS.register("resident_post",ResidentPost::new);
    private static final DeferredRegister<BlockEntityType<?>> DISPLAYS=
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,ID);
    public static final RegistryObject<Trophy> HEAD=trophy("doll_head",Trophy.Form.HEAD);
    public static final RegistryObject<Trophy> SHELL=trophy("torn_shell",Trophy.Form.SHELL);
    public static final RegistryObject<Trophy> MAT=trophy("flat_doll",Trophy.Form.MAT);
    public static final RegistryObject<Trophy> FRAGMENT=trophy("doll_fragment",Trophy.Form.FRAGMENT);
    public static final RegistryObject<Trophy> STATUE=trophy("doll_statue",Trophy.Form.STATUE);
    public static final RegistryObject<Trophy> RUG=trophy("big_tiansuluo_rug",Trophy.Form.RUG);
    public static final RegistryObject<BlockEntityType<Trophy.Display>> DISPLAY=DISPLAYS.register("doll_display",
        () -> BlockEntityType.Builder.of(Trophy.Display::new,HEAD.get(),SHELL.get(),MAT.get(),FRAGMENT.get(),STATUE.get(),RUG.get()).build(null));

    private static RegistryObject<Trophy> trophy(String key,Trophy.Form form) {
        var block=BLOCKS.register(key,()->form==Trophy.Form.FRAGMENT ? new Trophy.Fragment() :
            form==Trophy.Form.HEAD ? new Trophy.Head() : form==Trophy.Form.RUG ? new Trophy.Rug() : new Trophy(form));
        ITEMS.register(key,()->form==Trophy.Form.HEAD ? new Trophy.HeadItem(block.get()) : (form==Trophy.Form.FRAGMENT || form==Trophy.Form.RUG)
            ? new TrophyItem(block.get()) : new BlockItem(block.get(),new Item.Properties()));
        return block;
    }

    // A direct hit drops its loot just before the projectile detonates.
    private static final class TrophyItem extends BlockItem {
        TrophyItem(Block block) { super(block,new Item.Properties()); }
        @Override public boolean canBeHurtBy(net.minecraft.world.damagesource.DamageSource source) {
            return !source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) && super.canBeHurtBy(source);
        }
    }

    private static RegistryObject<Item> loot(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()) {
            @Override public boolean canBeHurtBy(net.minecraft.world.damagesource.DamageSource source) {
                return !source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) && super.canBeHurtBy(source);
            }
        });
    }

    private static RegistryObject<Item> basic(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    public Tiansuluo(FMLJavaModLoadingContext context) {
        GeckoLib.initialize();
        context.registerConfig(net.minecraftforge.fml.config.ModConfig.Type.CLIENT, CLIENT.build());
        Kitchen.register(BLOCKS,ITEMS,DISPLAYS);
        context.registerConfig(net.minecraftforge.fml.config.ModConfig.Type.SERVER, SERVER.build());
        IEventBus bus = context.getModEventBus();
        Den.register(bus);
        BondTools.register(bus);
        Burrow.TYPES.register(bus);
        Voice.EVENTS.register(bus);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Trophy::onPunch);
        BLOCKS.register(bus);
        DISPLAYS.register(bus);
        WildGear.register(ITEMS);
        ITEMS.register(bus);
        MENUS.register(bus);
        WhipMagic.REGISTRY.register(bus);
        TYPES.register(bus);
        SERIALIZERS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::spawnPlacements);
        bus.addListener(this::creative);
    }

    private void spawnPlacements(net.minecraftforge.event.entity.SpawnPlacementRegisterEvent event) {
        event.register(BIG.get(), net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            (type, level, reason, pos, rng) -> level.canSeeSky(pos) && !level.getLevel().isCloseToVillage(pos,2)
                && level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                && level.getFluidState(pos).isEmpty() && level.getMaxLocalRawBrightness(pos)>8,
            net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(MOB.get(), net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            (type, level, reason, pos, rng) ->
                (level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                    || level.getBiome(pos).is(net.minecraft.world.level.biome.Biomes.RIVER) && level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.SAND))
                    && level.getFluidState(pos).isEmpty() && level.getMaxLocalRawBrightness(pos) > 8,
            net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(BIG.get(), BigTiansuluoEntity.attributes().build());
        event.put(MOB.get(), TiansuluoEntity.attributes().build());
    }

    public static TiansuluoEntity.Variant eggVariant(net.minecraft.world.item.ItemStack stack){
        var tag=stack.getTagElement("EntityTag");
        return tag==null?TiansuluoEntity.Variant.NORMAL:TiansuluoEntity.Variant.parse(tag.getString("Variant"));
    }
    public static net.minecraft.world.item.ItemStack variantEgg(TiansuluoEntity.Variant v){
        var egg=new net.minecraft.world.item.ItemStack(SPAWN_EGG.get());
        egg.getOrCreateTagElement("EntityTag").putString("Variant",v.key());
        return egg;
    }
    static void mixedEggs(net.minecraft.world.item.CreativeModeTab.Output out){
        for(int tier=2;tier<=Lineage.LIMIT;tier++)for(int mask=1;mask<=Lineage.ALL;mask++){
            if(!Lineage.valid(mask)||Integer.bitCount(mask)!=tier)continue;
            var egg=variantEgg(Lineage.first(mask));
            Lineage.founder(mask).write(egg.getOrCreateTagElement("EntityTag"));
            // Keep the old ten crosses on the shelf. All further combinations are searchable.
            if(mask<16)out.accept(egg);
            else out.accept(egg,net.minecraft.world.item.CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
        }
    }
    private void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG.get());
            event.accept(BIG_EGG.get());
            // Preserve the original egg-by-type mapping, including the dispenser behaviour.
            for(var variant:TiansuluoEntity.Variant.values())if(variant!=TiansuluoEntity.Variant.NORMAL){
                event.accept(variantEgg(variant));
            }
            mixedEggs(event);
        }
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(HEAD.get());
            event.accept(Trophy.Head.stack(true));
            event.accept(SHELL.get());
            event.accept(MAT.get());
            event.accept(FRAGMENT.get());
            event.accept(STATUE.get());
            event.accept(RUG.get());
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {event.accept(POUCH.get());event.accept(HOOK.get());WildGear.tools(event);}
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(WHIP.get());
            event.accept(IRON_RING.get());
            event.accept(DIAMOND_RING.get());
            event.accept(FIRE_RING.get());
            event.accept(BALLAST_RING.get());
            event.accept(SPRING.get());
            event.accept(GUN.get());
            event.accept(SWORD.get());
            event.accept(PROD.get());
            event.accept(AMMO.get());
        }
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            WildGear.materials(event);
            event.accept(TOP_CORE.get());
            event.accept(WHIP_LEATHER.get());
            event.accept(FLUFF.get());event.accept(ELASTIC.get());event.accept(MOON.get());
            event.accept(BROWN_COTTON.get());
            event.accept(Den.SPIT.get());
            event.accept(Den.MASH.get());
            event.accept(SECRET.get());event.accept(LEDGER.get());event.accept(DEED.get());event.accept(PASS.get());event.accept(SEAL.get());
            event.accept(HIDE.get());
            event.accept(EGG.get());
            event.accept(ALKALI.get());
            event.accept(SOAKED.get());
            event.accept(HARDENED.get());
            event.accept(AMMO.get());
        }
    }
}
