package com.ton618;

import com.ton618.entity.ShipEntity;
import com.ton618.item.ShipKeyItem;
import com.ton618.item.Ton618Item;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Everything the mod adds to the game registries. */
public final class ModContent {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Ton618Mod.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Ton618Mod.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, Ton618Mod.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Ton618Mod.MODID);

    public static final RegistryObject<Item> TON_618 = ITEMS.register("ton_618",
            () -> new Ton618Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> SHIP_KEY = ITEMS.register("ship_key",
            () -> new ShipKeyItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    /** Not obtainable: only used to draw the ship. */
    public static final RegistryObject<Item> SHIP_MODEL = ITEMS.register("ship_model",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<EntityType<ShipEntity>> SHIP = ENTITIES.register("ship",
            () -> EntityType.Builder.<ShipEntity>of(ShipEntity::new, MobCategory.MISC)
                    .sized(1.8F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune()
                    .build("ship"));

    public static final RegistryObject<MobEffect> FROZEN = EFFECTS.register("frozen", FrozenEffect::new);

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.ton618"))
                    .icon(() -> new ItemStack(TON_618.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(TON_618.get());
                        output.accept(SHIP_KEY.get());
                    })
                    .build());

    private ModContent() {
    }

    public static Holder<MobEffect> frozenEffect() {
        return FROZEN.getHolder().orElseThrow();
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        EFFECTS.register(modBus);
        TABS.register(modBus);
    }

    private static final class FrozenEffect extends MobEffect {
        private FrozenEffect() {
            super(MobEffectCategory.HARMFUL, 0x9FE8FF);
        }
    }
}
