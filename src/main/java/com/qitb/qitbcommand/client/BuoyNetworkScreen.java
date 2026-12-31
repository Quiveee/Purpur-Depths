package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.network.BuoyWarpPayload;
import com.qitb.qitbcommand.network.OpenBuoyNetworkPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class BuoyNetworkScreen extends Screen {
    private static final int LIST_ROW_HEIGHT = 22;
    private static final int LIST_ROW_GAP = 3;
    private double listScrollOffset = 0.0D;
    private int listLeft;
    private int listTop;
    private int listWidth;
    private int listHeight;
    private long cooldownDeadlineNanos;
    private final java.util.List<net.minecraft.client.gui.components.Button> nodeButtons = new java.util.ArrayList<>();
    private final java.util.List<Integer> nodeButtonBaseY = new java.util.ArrayList<>();
    private long cooldownEndNanos = 0L;

    public void syncLiveCooldownTicks(int ticks) {
        this.cooldownEndNanos = ticks > 0
                ? System.nanoTime() + ticks * 50_000_000L
                : 0L;
    }

    private int remainingCooldownTenths() {
        long rem = this.cooldownEndNanos - System.nanoTime();
        if (rem <= 0L) {
            return 0;
        }
        return (int) Math.ceil(rem / 100_000_000.0D);
    }

    private String formatLiveCooldown() {
        int tenths = this.remainingCooldownTenths();
        if (tenths <= 0) {
            return "§a✦ Relay Ready — Click any Buoy node to warp";
        }
        int whole = tenths / 10;
        int frac = tenths % 10;
        return "§e✦ Relay recharging: " + whole + "." + frac + "s";
    }


    private final OpenBuoyNetworkPayload data;
    private int mapLeft;
    private int mapTop;
    private int mapSize;
    private int selectedIndex = -1;
    private Button warpButton;
    private final List<int[]> nodeScreenCoords = new ArrayList<>();

    public BuoyNetworkScreen(OpenBuoyNetworkPayload data) {
        super(Component.literal("Bioluminescent Buoy Relay Map"));
        this.syncLiveCooldownTicks(data.cooldownTicksRemaining());
        this.data = data;
        if (data.nodes().size() > 1) {
            this.selectedIndex = data.nodes().size() - 1;
        }
    }

    public static void open(OpenBuoyNetworkPayload payload) {
        Minecraft.getInstance().setScreen(new BuoyNetworkScreen(payload));
    }

    private static String nodeLabel(int index) {
        if (index >= 0 && index < 26) {
            return String.valueOf((char) ('A' + index));
        }
        return "B" + (index + 1);
    }

    @Override
    protected void init() {
        this.mapSize = Math.min(220, Math.min(this.width - 170, this.height - 86));
        this.mapSize = Math.max(120, this.mapSize);
        int totalWidth = this.mapSize + 148;
        this.mapLeft = (this.width - totalWidth) / 2;
        this.mapTop = (this.height - this.mapSize) / 2 + 6;

        int sideX = this.mapLeft + this.mapSize + 12;
        int btnY = this.mapTop;
        int maxButtons = Math.min(data.nodes().size(), 6);
        for (int i = 0; i < maxButtons; i++) {
            final int idx = i;
            BlockPos pos = data.nodes().get(idx);
            boolean isOrigin = pos.equals(data.origin());
            String text = isOrigin
                    ? nodeLabel(idx) + " (Here)"
                    : nodeLabel(idx) + " · " + data.hops()[idx] + " hop" + (data.hops()[idx] == 1 ? "" : "s");
            Button b = Button.builder(Component.literal(text), btn -> {
                this.selectedIndex = idx;
                this.refreshWarpButton();
            }).bounds(sideX, btnY, 134, 20).build();
            this.addRenderableWidget(b);
            btnY += 23;
        }

        this.warpButton = Button.builder(Component.literal("Warp"), btn -> this.triggerWarp())
                .bounds(sideX, this.mapTop + this.mapSize - 44, 134, 20)
                .build();
        this.addRenderableWidget(this.warpButton);

        this.addRenderableWidget(Button.builder(Component.literal("Close"), btn -> this.onClose())
                .bounds(sideX, this.mapTop + this.mapSize - 20, 134, 20)
                .build());

        this.computeNodeCoords();
        this.refreshWarpButton();
    }

    private void computeNodeCoords() {
        this.nodeScreenCoords.clear();
        double spanX = Math.max(1.0D, data.maxX() - data.minX());
        double spanZ = Math.max(1.0D, data.maxZ() - data.minZ());
        int pad = 16;
        int inner = Math.max(1, this.mapSize - pad * 2);
        for (BlockPos pos : data.nodes()) {
            double u = (pos.getX() - data.minX()) / spanX;
            double v = (pos.getZ() - data.minZ()) / spanZ;
            int sx = this.mapLeft + pad + (int) Math.round(u * inner);
            int sy = this.mapTop + pad + (int) Math.round(v * inner);
            this.nodeScreenCoords.add(new int[]{sx, sy});
        }
    }

    private void refreshWarpButton() {
        if (this.warpButton == null) {
            return;
        }
        boolean valid = selectedIndex >= 0
                && selectedIndex < data.nodes().size()
                && !data.nodes().get(selectedIndex).equals(data.origin())
                && data.cooldownSeconds() <= 0;
        this.warpButton.active = valid;
        if (data.cooldownSeconds() > 0) {
            this.warpButton.setMessage(Component.literal("Recharging (" + data.cooldownSeconds() + "s)"));
        } else if (selectedIndex >= 0 && selectedIndex < data.nodes().size()
                && !data.nodes().get(selectedIndex).equals(data.origin())) {
            this.warpButton.setMessage(Component.literal("Warp to " + nodeLabel(selectedIndex)));
        } else {
            this.warpButton.setMessage(Component.literal("Select a Buoy"));
        }
    }

    private void triggerWarp() {
        if (selectedIndex < 0 || selectedIndex >= data.nodes().size()) {
            return;
        }
        BlockPos dest = data.nodes().get(selectedIndex);
        if (dest.equals(data.origin()) || data.cooldownSeconds() > 0) {
            return;
        }
        PacketDistributor.sendToServer(new BuoyWarpPayload(data.origin(), dest));
                    this.syncLiveCooldownTicks(120);
        this.onClose();
    }

    private void drawLine(GuiGraphics g, int x0, int y0, int x1, int y1, int argb) {
        int dx = x1 - x0;
        int dy = y1 - y0;
        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        if (steps == 0) {
            g.fill(x0, y0, x0 + 2, y0 + 2, argb);
            return;
        }
        for (int s = 0; s <= steps; s += 2) {
            int px = x0 + (dx * s) / steps;
            int py = y0 + (dy * s) / steps;
            g.fill(px - 1, py - 1, px + 1, py + 1, argb);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        String liveStatus = this.formatLiveCooldown();
        g.drawCenteredString(this.font, liveStatus, this.width / 2, 22, 0xFFFFFF);

        super.render(g, mouseX, mouseY, partialTick);

        g.drawCenteredString(this.font,
                Component.literal("Bioluminescent Buoy Network (" + data.nodes().size() + " connected)"),
                this.width / 2, this.mapTop - 18, 0xFF8BE9FD);

        // Outer map frame
        g.fill(this.mapLeft - 2, this.mapTop - 2,
                this.mapLeft + this.mapSize + 2, this.mapTop + this.mapSize + 2, 0xFF282046);

        // Top-down sampled terrain/ocean map grid
        int grid = Math.max(1, data.mapGridSize());
        for (int gz = 0; gz < grid; gz++) {
            int y0 = this.mapTop + (gz * this.mapSize) / grid;
            int y1 = this.mapTop + ((gz + 1) * this.mapSize) / grid;
            for (int gx = 0; gx < grid; gx++) {
                int x0 = this.mapLeft + (gx * this.mapSize) / grid;
                int x1 = this.mapLeft + ((gx + 1) * this.mapSize) / grid;
                int idx = gz * grid + gx;
                int rgb = idx < data.mapColors().length ? data.mapColors()[idx] : 0x16122E;
                g.fill(x0, y0, x1, y1, 0xFF000000 | rgb);
            }
        }

        // Draw every connected edge in the graph (A-B, B-C, C-D...)
        for (int i = 0; i < data.edgeFrom().length; i++) {
            int a = data.edgeFrom()[i];
            int b = data.edgeTo()[i];
            if (a < nodeScreenCoords.size() && b < nodeScreenCoords.size()) {
                int[] pa = nodeScreenCoords.get(a);
                int[] pb = nodeScreenCoords.get(b);
                this.drawLine(g, pa[0], pa[1], pb[0], pb[1], 0xCC5CE1E6);
            }
        }

        // Draw every buoy node and its letter label
        for (int i = 0; i < nodeScreenCoords.size(); i++) {
            int[] pt = nodeScreenCoords.get(i);
            BlockPos pos = data.nodes().get(i);
            boolean isOrigin = pos.equals(data.origin());
            boolean isSelected = i == this.selectedIndex;
            int radius = isSelected ? 6 : 5;
            int fill = isOrigin ? 0xFFFFD166 : (isSelected ? 0xFFFF4D9E : 0xFF6EF5EB);
            g.fill(pt[0] - radius - 1, pt[1] - radius - 1,
                    pt[0] + radius + 1, pt[1] + radius + 1, 0xFF0B0918);
            g.fill(pt[0] - radius, pt[1] - radius, pt[0] + radius, pt[1] + radius, fill);
            g.drawCenteredString(this.font, nodeLabel(i), pt[0], pt[1] - radius - 10, 0xFFFFFFFF);
        }

        if (selectedIndex >= 0 && selectedIndex < data.nodes().size()) {
            BlockPos sel = data.nodes().get(selectedIndex);
            int dist = Mth.floor(Math.sqrt(sel.distSqr(data.origin())));
            String info = nodeLabel(selectedIndex) + ": (" + sel.getX() + ", " + sel.getY() + ", " + sel.getZ()
                    + ") · " + dist + "m";
            g.drawString(this.font, info, this.mapLeft, this.mapTop + this.mapSize + 6, 0xFFD8D0F5, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = 0; i < nodeScreenCoords.size(); i++) {
                int[] pt = nodeScreenCoords.get(i);
                double dx = mouseX - pt[0];
                double dy = mouseY - pt[1];
                if (dx * dx + dy * dy <= 100.0D) {
                    if (this.selectedIndex == i && !data.nodes().get(i).equals(data.origin())) {
                        this.triggerWarp();
                    } else {
                        this.selectedIndex = i;
                        this.refreshWarpButton();
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private long remainingCooldownMillis() {
        long rem = this.cooldownDeadlineNanos - System.nanoTime();
        return rem > 0L ? rem / 1_000_000L : 0L;
    }

    private String formatCooldownLabel() {
        long ms = remainingCooldownMillis();
        if (ms <= 0L) {
            return "Ready";
        }
        return String.format(java.util.Locale.ROOT, "Recharging (%.1fs)", ms / 1000.0D);
    }

    private void layoutScrollableButtons() {
        if (this.nodeButtons.isEmpty()) {
            return;
        }
        int step = LIST_ROW_HEIGHT + LIST_ROW_GAP;
        int totalHeight = this.nodeButtons.size() * step - LIST_ROW_GAP;
        int maxScroll = Math.max(0, totalHeight - this.listHeight);
        if (this.listScrollOffset < 0.0D) {
            this.listScrollOffset = 0.0D;
        } else if (this.listScrollOffset > maxScroll) {
            this.listScrollOffset = maxScroll;
        }
        int scrollPx = (int) Math.round(this.listScrollOffset);
        for (int i = 0; i < this.nodeButtons.size(); i++) {
            net.minecraft.client.gui.components.Button btn = this.nodeButtons.get(i);
            int y = this.listTop + i * step - scrollPx;
            btn.setY(y);
            boolean visible = (y + btn.getHeight() > this.listTop) && (y < this.listTop + this.listHeight);
            btn.visible = visible;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.nodeButtons.isEmpty()
                && mouseX >= this.listLeft - 6
                && mouseX <= this.listLeft + this.listWidth + 10
                && mouseY >= this.listTop
                && mouseY <= this.listTop + this.listHeight) {
            this.listScrollOffset -= scrollY * (LIST_ROW_HEIGHT + LIST_ROW_GAP);
            this.layoutScrollableButtons();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

}
