package com.example.rpitems;

import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RpItemsMod.MODID)
public class RpItemsMod {
    public static final String MODID = "rp_items";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MODID);

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /** Item component marking a ticket as already used (absent / false = valid, unused). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> USED =
            DATA_COMPONENTS.register("used", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    /** "Билет Метро" */
    public static final DeferredItem<MetroTicketItem> METRO_TICKET =
            ITEMS.registerItem("metro_ticket", MetroTicketItem::new, new Item.Properties());

    /** Crafting components (recipes in data/rp_items/recipe). */
    public static final DeferredItem<Item> WIRE = ITEMS.registerSimpleItem("wire");
    public static final DeferredItem<Item> PLASTIC = ITEMS.registerSimpleItem("plastic");
    public static final DeferredItem<Item> MICROCHIP = ITEMS.registerSimpleItem("microchip");
    public static final DeferredItem<Item> SCREEN = ITEMS.registerSimpleItem("screen");
    public static final DeferredItem<Item> VALIDATOR_CORE = ITEMS.registerSimpleItem("validator_core");
    public static final DeferredItem<Item> REGISTER_CORE = ITEMS.registerSimpleItem("register_core");
    public static final DeferredItem<Item> TERMINAL_CORE = ITEMS.registerSimpleItem("terminal_core");

    /** Ticket validator block + its item. */
    public static final DeferredBlock<TicketValidatorBlock> TICKET_VALIDATOR =
            BLOCKS.registerBlock("ticket_validator", TicketValidatorBlock::new,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.0F, 6.0F)
                            .sound(SoundType.METAL));
    public static final DeferredItem<BlockItem> TICKET_VALIDATOR_ITEM =
            ITEMS.registerSimpleBlockItem("ticket_validator", TICKET_VALIDATOR);

    /** Cash register block ("Касса") + its item. */
    public static final DeferredBlock<CashRegisterBlock> CASH_REGISTER =
            BLOCKS.registerBlock("cash_register", CashRegisterBlock::new,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.0F, 6.0F)
                            .sound(SoundType.METAL));
    public static final DeferredItem<BlockItem> CASH_REGISTER_ITEM =
            ITEMS.registerSimpleBlockItem("cash_register", CASH_REGISTER);

    /** Payment terminal block ("Терминал"), its item and block entity. */
    public static final DeferredBlock<TerminalBlock> TERMINAL =
            BLOCKS.registerBlock("terminal", TerminalBlock::new,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.0F, 3600000.0F) // explosion-proof: it holds money
                            .sound(SoundType.METAL));
    public static final DeferredItem<BlockItem> TERMINAL_ITEM = ITEMS.registerSimpleBlockItem("terminal", TERMINAL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TerminalBlockEntity>> TERMINAL_ENTITY =
            BLOCK_ENTITIES.register("terminal",
                    () -> BlockEntityType.Builder.of(TerminalBlockEntity::new, TERMINAL.get()).build(null));

    /** Creative tab "RP-Items": contains every item / block item registered by this mod. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> RP_ITEMS_TAB =
            CREATIVE_TABS.register("rp_items", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.rp_items"))
                    .icon(() -> new ItemStack(METRO_TICKET.get()))
                    .displayItems((parameters, output) ->
                            ITEMS.getEntries().forEach(entry -> output.accept(entry.get())))
                    .build());

    public RpItemsMod(IEventBus modEventBus) {
        addOldIdAliases();
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        DATA_COMPONENTS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(RpItemsMod::registerPayloads);
        // RightClickBlock is a game event, so it goes on the NeoForge bus, not the mod bus.
        NeoForge.EVENT_BUS.addListener(CashRegisterHandler::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(TerminalHandler::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(TerminalHandler::onBreak);
    }

    /** The mod id was "transporttools": lets worlds saved with it keep their blocks and items. */
    private static void addOldIdAliases() {
        for (String name : new String[] {"ticket_validator", "cash_register"}) {
            BLOCKS.addAlias(oldId(name), newId(name));
            ITEMS.addAlias(oldId(name), newId(name));
        }
        ITEMS.addAlias(oldId("metro_ticket"), newId("metro_ticket"));
        DATA_COMPONENTS.addAlias(oldId("used"), newId("used"));
    }

    private static ResourceLocation oldId(String name) {
        return ResourceLocation.fromNamespaceAndPath("transporttools", name);
    }

    private static ResourceLocation newId(String name) {
        return ResourceLocation.fromNamespaceAndPath(MODID, name);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(OpenTerminalPayload.TYPE, OpenTerminalPayload.STREAM_CODEC, OpenTerminalPayload::handle);
        registrar.playToServer(TerminalActionPayload.TYPE, TerminalActionPayload.STREAM_CODEC,
                TerminalActionPayload::handle);
    }
}
