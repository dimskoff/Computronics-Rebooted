package pl.asie.computronics.oc;

import li.cil.oc.api.Driver;
import li.cil.oc.api.FileSystem;
import li.cil.oc.api.Items;
import li.cil.oc.api.driver.item.Slot;
import li.cil.oc.api.internal.Drone;
import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.api.network.ManagedEnvironment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ModConfigSpec;
import pl.asie.computronics.Computronics;
import pl.asie.computronics.config.ComputronicsServerConfig;
import pl.asie.computronics.init.ModItems;
import pl.asie.computronics.item.rack.ItemRackLightBoard;
import pl.asie.computronics.oc.driver.SimpleItemDriver;
import pl.asie.computronics.oc.driver.rack.EnvironmentRackBoomBoard;
import pl.asie.computronics.oc.driver.rack.EnvironmentRackCapacitorBoard;
import pl.asie.computronics.oc.driver.rack.EnvironmentRackCoProcessor;
import pl.asie.computronics.oc.driver.rack.EnvironmentRackLightBoard;
import pl.asie.computronics.oc.driver.rack.EnvironmentRackSwitchBoard;
import pl.asie.computronics.oc.environment.*;

import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static pl.asie.computronics.oc.driver.SimpleItemDriver.TIER_2;
import static pl.asie.computronics.oc.driver.SimpleItemDriver.TIER_3;

public final class ComputronicsOCDrivers {
    private ComputronicsOCDrivers() {}

    private static Predicate<ItemStack> is(Supplier<? extends Item> item) {
        return stack -> stack.getItem() == item.get();
    }

    // Keep driver identity and slot metadata stable, even for disabled items in existing saves.
    // OC accepts null environments and will leave the stack and its component data intact.
    static BiFunction<ItemStack, EnvironmentHost, ManagedEnvironment> whenEnabled(
            ModConfigSpec.BooleanValue flag, BiFunction<ItemStack, EnvironmentHost, ManagedEnvironment> factory) {
        return (stack, host) -> {
            boolean enabled = ComputronicsServerConfig.SPEC.isLoaded() ? flag.get() : flag.getDefault();
            return enabled ? factory.apply(stack, host) : null;
        };
    }

    public static void init() {
        ComputronicsServerConfig config = ComputronicsServerConfig.SERVER;
        // Cards
        Driver.add(new SimpleItemDriver(is(ModItems.NETWORK_CARD_3),
                whenEnabled(config.enableNetworkCardTier3, (s, h) -> new EnvironmentNetworkCardTier3(h)), Slot.Card, TIER_3));
        Driver.add(new SimpleItemDriver(is(ModItems.PACKET_SNIFFER),
                whenEnabled(config.enablePacketSniffer, (s, h) -> new EnvironmentPacketSniffer(h)), Slot.Card, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.CARD_BOOM),
                whenEnabled(config.enableCardBoom, (s, h) -> new EnvironmentCardBoom(h)), Slot.Card, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.RF_JAMMER_CARD), (s, h) -> new EnvironmentRFJammerCard(h), Slot.Card, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.CARD_BEEP),
                whenEnabled(config.enableCardBeep, (s, h) -> new EnvironmentCardBeep(h)), Slot.Card, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.CARD_FX),
                whenEnabled(config.enableCardFX, (s, h) -> new EnvironmentCardFX(h)), Slot.Card, TIER_2));

        // Upgrades
        Driver.add(new SimpleItemDriver(is(ModItems.CHAT_UPGRADE),
                whenEnabled(config.enableChatUpgrade, (s, h) -> new EnvironmentChatUpgrade(h)), Slot.Upgrade, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.SPEECH_UPGRADE),
                whenEnabled(config.enableSpeechUpgrade, (s, h) -> new EnvironmentSpeechUpgrade(h)), Slot.Upgrade, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.RADAR_UPGRADE),
                whenEnabled(config.enableRadarUpgrade, (s, h) -> new EnvironmentRadarUpgrade(h)), Slot.Upgrade, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.CAMERA_UPGRADE),
                whenEnabled(config.enableCameraUpgrade, (s, h) -> new EnvironmentCameraUpgrade(h)), Slot.Upgrade, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.WINCH_UPGRADE),
                whenEnabled(config.enableWinchUpgrade, (s, h) -> new EnvironmentDroneWinch(h)), Slot.Upgrade, TIER_2,
                Drone.class::isAssignableFrom));

        // Server rack mountables
        Driver.add(new SimpleItemDriver(is(ModItems.RACK_BOARD_LIGHT),
                whenEnabled(config.enableRackLightBoard, (s, h) -> new EnvironmentRackLightBoard(h, ItemRackLightBoard.getMode(s))), Slot.RackMountable, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.RACK_BOARD_SWITCH),
                whenEnabled(config.enableRackSwitchBoard, (s, h) -> new EnvironmentRackSwitchBoard(h)), Slot.RackMountable, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.RACK_BOARD_BOOM),
                whenEnabled(config.enableRackBoom, (s, h) -> new EnvironmentRackBoomBoard(h)), Slot.RackMountable, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.RACK_BOARD_CAPACITOR),
                whenEnabled(config.enableRackCapacitor, (s, h) -> new EnvironmentRackCapacitorBoard(h)), Slot.RackMountable, TIER_2));
        Driver.add(new SimpleItemDriver(is(ModItems.RACK_BOARD_CO_PROCESSOR),
                whenEnabled(config.enableRackCoProcessor, (s, h) -> new EnvironmentRackCoProcessor(h)), Slot.RackMountable, TIER_2));

        // Tapes intentionally have no OC driver: they are only used inside the tape drive block.

        registerDisk("tape", DyeColor.YELLOW);
        registerDisk("explode", DyeColor.RED);
        registerDisk("computronics", DyeColor.CYAN);
    }

    private static void registerDisk(String name, DyeColor color) {
        var path = ResourceLocation.fromNamespaceAndPath(Computronics.MODID, "loot/" + name);
        var disk = Items.registerFloppy(name, path, color, () -> FileSystem.fromResource(path), true);
        if (disk.isEmpty()) throw new IllegalStateException("OC failed to register " + path);
    }
}
