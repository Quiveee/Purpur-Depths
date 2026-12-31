package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.CommandLogic;
import com.qitb.qitbcommand.network.CommandActionPayload;
import com.qitb.qitbcommand.network.SyncCommandPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public class CommandDeskScreen extends Screen {
    private SyncCommandPayload data;
    private int tab = 0; // 0=COMMAND, 1=CITIES, 2=RANKS, 3=OPS
    private int selectedCity = 0;
    private boolean confirmDismantle = false;
    private int left, top;
    private int tickCounter = 0;

    private static final int PANEL_W = 320;
    private static final int PANEL_H = 244;

    private Button kitBtn, dropBtn, cityBtn, startBtn, rerollBtn, cancelBtn, rationBtn;
    private EditBox renameBox;

    public CommandDeskScreen(SyncCommandPayload initial) {
        super(Component.literal("QitB: Continental Command"));
        this.data = initial;
        Minecraft.getInstance().    getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.35f, 0.35f));
    }

    public void updateData(SyncCommandPayload next) {
        this.data = next;
        if (selectedCity >= next.cities().size()) {
            selectedCity = Math.max(0, next.cities().size() - 1);
        }
        updateButtonStates();
    }

    @Override
    protected void init() {
        clearWidgets();
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;

        int tabW = (PANEL_W - 32 - 12) / 4;
        addRenderableWidget(Button.builder(Component.literal(tab == 0 ? "§6[CMD]" : "CMD"),
                b -> switchTab(0)).bounds(left + 16, top + 28, tabW, 18).build());
        addRenderableWidget(Button.builder(Component.literal(tab == 1 ? "§6[CITIES]" : "CITIES"),
                b -> switchTab(1)).bounds(left + 16 + (tabW + 4), top + 28, tabW, 18).build());
        addRenderableWidget(Button.builder(Component.literal(tab == 2 ? "§6[RANKS]" : "RANKS"),
                b -> switchTab(2)).bounds(left + 16 + (tabW + 4) * 2, top + 28, tabW, 18).build());
        addRenderableWidget(Button.builder(Component.literal(tab == 3 ? "§6[OPS]" : "OPS"),
                b -> switchTab(3)).bounds(left + 16 + (tabW + 4) * 3, top + 28, tabW, 18).build());

        int bx = left + 16;
        int bw = PANEL_W - 32;

        if (tab == 0) {
            int y = top + 116;
            kitBtn = addRenderableWidget(Button.builder(Component.literal("Claim Surveyor Kit"),
                    b -> send(0, 0, "")).bounds(bx, y, bw, 20).build());
            dropBtn = addRenderableWidget(Button.builder(Component.literal("Call Orbital Supply Pod"),
                    b -> send(1, 0, "")).bounds(bx, y + 23, bw, 20).build());
            cityBtn = addRenderableWidget(Button.builder(Component.literal("Found City Charter"),
                    b -> send(2, 0, "")).bounds(bx, y + 46, bw, 20).build());

            int w3 = (bw - 8) / 3;
            startBtn = addRenderableWidget(Button.builder(Component.literal("Start"),
                    b -> send(3, 0, "")).bounds(bx, y + 69, w3, 20).build());
            rerollBtn = addRenderableWidget(Button.builder(Component.literal("Reroll"),
                    b -> send(6, 0, "")).bounds(bx + w3 + 4, y + 69, w3, 20).build());
            cancelBtn = addRenderableWidget(Button.builder(Component.literal("Cancel"),
                    b -> send(4, 0, "")).bounds(bx + (w3 + 4) * 2, y + 69, w3, 20).build());
        } else if (tab == 1 && !data.cities().isEmpty()) {
            int ry = top + 150;
            addRenderableWidget(Button.builder(Component.literal("<"),
                    b -> { selectedCity = Math.max(0, selectedCity - 1); init(); })
                    .bounds(bx, ry, 24, 18).build());
            addRenderableWidget(Button.builder(Component.literal(">"),
                    b -> { selectedCity = Math.min(data.cities().size() - 1, selectedCity + 1); init(); })
                    .bounds(bx + 26, ry, 24, 18).build());

            String curName = data.cities().get(selectedCity).name();
            renameBox = new EditBox(font, bx + 56, ry, bw - 112, 18, Component.literal("City Name"));
            renameBox.setMaxLength(22);
            renameBox.setValue(curName);
            addRenderableWidget(renameBox);

            addRenderableWidget(Button.builder(Component.literal("Save"),
                    b -> send(10, selectedCity, renameBox.getValue()))
                    .bounds(bx + bw - 52, ry, 52, 18).build());

            int ay = ry + 22;
            int hw = (bw - 6) / 2;
            addRenderableWidget(Button.builder(Component.literal("Warp"),
                    b -> send(8, selectedCity, "")).bounds(bx, ay, hw / 2 - 1, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Capital"),
                    b -> send(9, selectedCity, "")).bounds(bx + hw / 2 + 1, ay, hw / 2 - 1, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Borders"),
                    b -> send(12, 0, "")).bounds(bx + hw + 6, ay, hw / 2 - 1, 18).build());
            addRenderableWidget(Button.builder(Component.literal(confirmDismantle ? "§cConfirm?" : "Dismantle"),
                    b -> {
                        if (!confirmDismantle) {
                            confirmDismantle = true;
                            init();
                        } else {
                            confirmDismantle = false;
                            send(11, selectedCity, "");
                            init();
                        }
                    }).bounds(bx + hw + 6 + hw / 2 + 1, ay, hw / 2 - 1, 18).build());
        } else if (tab == 3) {
            rationBtn = addRenderableWidget(Button.builder(Component.literal("Claim Emergency Ration Pack"),
                    b -> send(7, 0, "")).bounds(bx, top + 166, bw, 22).build());
        }

        addRenderableWidget(Button.builder(Component.literal("Close"),
                b -> onClose()).bounds(bx, top + PANEL_H - 22, bw, 16).build());

        updateButtonStates();
    }

    private void switchTab(int nextTab) {
        this.tab = nextTab;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.25f));
        this.confirmDismantle = false;
        init();
    }

    private void updateButtonStates() {
        if (tab == 0 && kitBtn != null) {
            kitBtn.active = !data.kitClaimed();
            kitBtn.setMessage(Component.literal(data.kitClaimed() ? "Surveyor Kit Claimed" : "Claim Surveyor Kit (+ Flare & Sextant)"));

            boolean dReady = data.dropCooldownSec() <= 0;
            dropBtn.active = dReady;
            dropBtn.setMessage(Component.literal(dReady ? "Call Orbital Supply Pod" : "Pod Refueling (" + data.dropCooldownSec() + "s)"));

            boolean canCity = data.cities().size() < 5;
            cityBtn.active = canCity;
            cityBtn.setMessage(Component.literal(canCity ? "Found City Charter (" + data.cities().size() + "/5)" : "All 5 City Charters Founded"));

            boolean hasC = data.contractType() != 0;
            startBtn.active = !hasC;
            cancelBtn.active = hasC;
            rerollBtn.active = hasC && (data.rerollCooldownSec() <= 0);
            rerollBtn.setMessage(Component.literal(data.rerollCooldownSec() > 0 ? data.rerollCooldownSec() + "s" : "Reroll"));
        }
        if (tab == 3 && rationBtn != null) {
            boolean rReady = data.rationCooldownSec() <= 0;
            rationBtn.active = rReady;
            rationBtn.setMessage(Component.literal(rReady ? "Claim Emergency Ration Pack" : "Rations Ready in " + data.rationCooldownSec() + "s"));
        }
    }

    @Override
    public void tick() {
        super.tick();
        tickCounter++;
        if (tickCounter % 20 == 0) {
            send(5, 0, "");
        }
    }

    private void send(int action, int index, String text) {
        PacketDistributor.sendToServer(new CommandActionPayload(action, index, text));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x77080B10);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);

        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xF214171D);
        g.fill(left, top, left + PANEL_W, top + 22, 0xFF1D222B);
        g.renderOutline(left, top, PANEL_W, PANEL_H, 0xFFDAA520);
        g.fill(left, top + 22, left + PANEL_W, top + 23, 0xFFDAA520);
        g.drawCenteredString(font, "§6§lQitB: Continental Command v2.0", width / 2, top + 7, 0xFFFFFF);

        int sx = left + 16;
        if (tab == 0) {
            g.drawString(font, "Rank: §b" + data.rankName(), sx, top + 52, 0xFFFFFF);
            g.drawString(font, "Done: §e" + data.contractsDone()
                    + "   §fPods: §a" + data.dropsCalled()
                    + "   §fCities: §6" + data.cities().size() + "/5", sx, top + 65, 0xCCCCCC);

            String tierTxt = data.contractType() == 0 ? "" : "§8[" + CommandLogic.tierName(data.contractTier()) + "] ";
            g.drawString(font, "Active: " + tierTxt + "§e" + data.contractTitle(), sx, top + 82, 0xFFFFFF);

            int barW = PANEL_W - 32;
            int barY = top + 96;
            g.fill(sx, barY, sx + barW, barY + 11, 0xFF282D37);
            g.renderOutline(sx, barY, barW, 11, 0xFF555E70);

            if (data.contractType() != 0) {
                float pct = 0f;
                String lbl;
                if (data.contractType() == 2 || data.contractType() == 3) {
                    lbl = "Target Y=" + data.contractGoal();
                    pct = 0.5f;
                } else {
                    pct = Math.min(1f, Math.max(0f, (float) ((double) data.contractProgress() / Math.max(1, data.contractGoal()))));
                    lbl = data.contractProgress() + " / " + data.contractGoal();
                }
                g.fill(sx + 1, barY + 1, sx + 1 + (int) ((barW - 2) * pct), barY + 10, 0xFF3FA74B);
                g.drawCenteredString(font, lbl, width / 2, barY + 2, 0xFFFFFF);
            } else {
                g.drawCenteredString(font, "§8No Active Contract", width / 2, barY + 2, 0x888888);
            }
        } else if (tab == 1) {
            g.drawString(font, "§6Founded City Charters (" + data.cities().size() + "/5)", sx, top + 54, 0xFFFFFF);
            String wCd = data.warpCooldownSec() > 0 ? "§c" + data.warpCooldownSec() + "s" : "§aREADY";
            g.drawString(font, "§7Relay Warp: " + wCd + "  §7| Capital gives +Regen I", sx, top + 66, 0xAAAAAA);

            List<SyncCommandPayload.CityInfo> cities = data.cities();
            if (cities.isEmpty()) {
                g.drawString(font, "§8No cities founded yet. Use CMD tab!", sx, top + 92, 0x888888);
            } else {
                var player = Minecraft.getInstance().player;
                for (int i = 0; i < cities.size(); i++) {
                    SyncCommandPayload.CityInfo c = cities.get(i);
                    boolean sel = (i == selectedCity);
                    String prefix = (sel ? "§6▶ " : "  ") + (c.capital() ? "§e★ " : "§7○ ");
                    String dist = player != null ? " §b(" + (int) Math.sqrt(player.blockPosition().distSqr(c.pos())) + "m)" : "";
                    g.drawString(font, prefix + (sel ? "§f" : "§7") + c.name() + " §8" + c.pos().getX() + "," + c.pos().getZ() + dist,
                            sx, top + 82 + i * 13, 0xFFFFFF);
                }
            }
        } else if (tab == 2) {
            g.drawString(font, "§6Empire Rank Ladder", sx, top + 54, 0xFFFFFF);
            g.drawString(font, "§fCompleted: §e" + data.contractsDone() + " contracts", sx, top + 67, 0xCCCCCC);
            drawRankRow(g, sx, top + 88, "Outpost Pioneer", "0+", "Starting Rank", data.contractsDone() >= 0);
            drawRankRow(g, sx, top + 114, "Continental Industrialist", "4+", "+4 Diamonds", data.contractsDone() >= 4);
            drawRankRow(g, sx, top + 140, "Oceanic Sovereign", "9+", "+1 Netherite Ingot", data.contractsDone() >= 9);
            drawRankRow(g, sx, top + 166, "Grand Architect", "15+", "+1 Beacon, +2 Netherite", data.contractsDone() >= 15);
        } else {
            g.drawString(font, "§6Empire Logistics & Totals", sx, top + 54, 0xFFFFFF);
            g.drawString(font, "Monsters Cleared: §c" + data.totalKills(), sx, top + 74, 0xFFFFFF);
            g.drawString(font, "Ores Extracted:   §d" + data.totalOresMined(), sx, top + 89, 0xFFFFFF);
            g.drawString(font, "Distance Marched: §a" + data.totalMeters() + "m", sx, top + 104, 0xFFFFFF);
            g.drawString(font, "Supply Pods Used: §b" + data.dropsCalled(), sx, top + 119, 0xFFFFFF);

            int nextGoal = data.contractsDone() < 4 ? 4 : (data.contractsDone() < 9 ? 9 : 15);
            float rPct = Math.min(1f, Math.max(0f, (float) ((double) data.contractsDone() / nextGoal)));
            g.drawString(font, "§7Next Rank Progress (" + data.contractsDone() + "/" + nextGoal + ")", sx, top + 138, 0xAAAAAA);
            int barW = PANEL_W - 32;
            g.fill(sx, top + 150, sx + barW, top + 159, 0xFF282D37);
            g.fill(sx + 1, top + 151, sx + 1 + (int) ((barW - 2) * rPct), top + 158, 0xFFDAA520);
        }

        for (var child : children()) {
            if (child instanceof Renderable r) {
                r.render(g, mouseX, mouseY, partialTick);
            }
        }
    }

    private void drawRankRow(GuiGraphics g, int x, int y, String name, String req, String reward, boolean unlocked) {
        String prefix = unlocked ? "§a✔ " : "§8○ ";
        g.drawString(font, prefix + (unlocked ? "§f" : "§7") + name + " §e(" + req + ")", x, y, 0xFFFFFF);
        g.drawString(font, "   §7Reward: " + reward, x, y + 10, 0xAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
