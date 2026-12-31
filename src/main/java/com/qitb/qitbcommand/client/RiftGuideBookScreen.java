package com.qitb.qitbcommand.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

import java.util.List;

public final class RiftGuideBookScreen {
    private static final List<Component> PAGES = List.of(
            Component.literal(
                    "QitB Field Manual\n\n" +
                    "Guide to the Desolate Rifts — massive bioluminescent ocean trenches carved deep into the Overworld.\n\n" +
                    "Trial Chambers are blocked inside the Rift. Expect heavy darkness, deep-sea currents, and hostile swarms."
            ),
            Component.literal(
                    "Flora & Oxygen\n\n" +
                    "• Rift Floater: Floats >=5 blocks above terrain. Pop it for +3.5 air & Floater Membrane.\n" +
                    "• Void Kelp: Swaying trench kelp used in diving elixirs.\n" +
                    "• Rift Tendril: Grows upward from the seabed; used in armor & buoys."
            ),
            Component.literal(
                    "Waypoints & Tonics\n\n" +
                    "• Bioluminescent Buoy: Crafted from Membrane + Tendril + Riaftant Ore. Light 12 waypoint that restores air in 5m.\n" +
                    "• Hadal Breath Tonic: Membrane + Void Kelp + Bottle. Grants Water Breathing, Night Vision & Dolphin's Grace."
            ),
            Component.literal(
                    "Hadal Rift Gear\n\n" +
                    "• Mask: Underwater Night Vision + highlights hostiles (16m).\n" +
                    "• Shell: -30% aquatic/corrosive damage & dimmed aggro.\n" +
                    "• Greaves: +Swim Speed & bubble drag resistance.\n" +
                    "• Treads: Faster swim + slight land speed boost."
            ),
            Component.literal(
                    "Hadal Veil\n\n" +
                    "Full Set Bonus:\n" +
                    "• Steady air restore near light >= 7.\n" +
                    "• Press [G] for a 6m forward Blink (6s cooldown)."
            ),
            Component.literal(
                    "Void-Trench Sabre\n\n" +
                    "Passive: faster underwater mining, Dolphin's Grace.\n\n" +
                    "Right-Click:\n" +
                    "Siphon Rift. Cast again within 1.5s for a 3-hit combo (4, 4, 6 dmg). Then 5s cooldown."
            ),
            Component.literal(
                    "Trench Dash\n\n" +
                    "Sneak + Right-Click (8s).\n\n" +
                    "A lunging slash. You cannot be hurt for the first 0.5s."
            ),
            Component.literal(
                    "Void Execution\n\n" +
                    "Hits fill the charge meter.\n\n" +
                    "At full charge, dash through a siphoned foe: +6 to +14 dmg.\n\n" +
                    "A kill resets Siphon Rift."
            ),
            Component.literal(
                    "Loot & Structures\n\n" +
                    "• Salvage Crate: Common trench/ruin supplies.\n" +
                    "• Rift Relay Crate (Ships): Riaftant Ore, Diamonds, Tonics, Scrap!\n" +
                    "• Vault Relic Crate (Hidden Vault): 6-10 Ore, Scrap, Enchanted Apple, Upgrade Template, Totem/Trident chance!"
            ),
            Component.literal(
                    "Compasses & Wildlife\n\n" +
                    "• Salvage Sonar: Pings nearby crates.\n" +
                    "• Trench Compass: Rift Relay Crates & Sunken Rift Ships.\n" +
                    "• Vault Compass: Expensive compass locking Vaults up to 4000m.\n\n" +
                    "Tip: Popping floaters or opening crates alerts nearby Rift Piranha packs!"
            )
    );

    public static void open() {
        BookViewScreen.BookAccess access = new BookViewScreen.BookAccess(PAGES);
        Minecraft.getInstance().setScreen(new BookViewScreen(access));
    }

    private RiftGuideBookScreen() {}
}
