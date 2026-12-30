#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/quivee/IdeaProjects/Purpur-QitB"
PKG_DIR="$PROJECT_DIR/src/main/java/com/qitb/qitbcommand"
RES_ROOT="$PROJECT_DIR/src/main/resources"
ASSETS="$RES_ROOT/assets/qitbcommand"
DATA="$RES_ROOT/data/qitbcommand"
BACKUP_DIR="/tmp/qitb_part16_backup_$(date +%Y%m%d_%H%M%S)"

mkdir -p "$BACKUP_DIR" "$ASSETS/textures/item" "$ASSETS/models/item" "$DATA/recipe"

echo "==> Backing up modified files to $BACKUP_DIR"
for f in \
  "$ASSETS/models/item/void_trench_sabre.json" \
  "$PKG_DIR/VoidTrenchSabreItem.java" \
  "$PKG_DIR/entity/RiftSharkEntity.java" \
  "$PKG_DIR/RiftRelayCrateBlock.java" \
  "$PKG_DIR/ModItems.java" \
  "$PKG_DIR/ModCreativeTabs.java" \
  "$ASSETS/lang/en_us.json"; do
  if [[ -f "$f" ]]; then
    rel="${f#$PROJECT_DIR/}"
    mkdir -p "$BACKUP_DIR/$(dirname "$rel")"
    cp -a "$f" "$BACKUP_DIR/$rel"
    echo "  backed up: $rel"
  fi
done

# ---------------------------------------------------------
# 1. Flip Void-Trench Sabre 180 deg in hand so cutting edge faces forward
# ---------------------------------------------------------
python3 - "$ASSETS/models/item/void_trench_sabre.json" << 'PYEOF'
import json, sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    model = json.load(f)

disp = model.get("display", {})
for key, new_y in [
    ("firstperson_righthand", 90),
    ("firstperson_lefthand", -90),
    ("thirdperson_righthand", 90),
    ("thirdperson_lefthand", -90),
]:
    if key in disp and "rotation" in disp[key]:
        rot = list(disp[key]["rotation"])
        rot[1] = new_y
        disp[key]["rotation"] = rot

with open(path, "w", encoding="utf-8") as f:
    json.dump(model, f)
print("  flipped void_trench_sabre.json 180 deg in hand (edge faces forward)")
PYEOF

# ---------------------------------------------------------
# 2. Full Hadal Armor Set cuts Void-Trench Sabre cooldowns by 70%
# ---------------------------------------------------------
python3 - "$PKG_DIR/VoidTrenchSabreItem.java" << 'PYEOF'
import sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    src = f.read()

old_cd = "        int cooldown = dash ? DASH_COOLDOWN_TICKS : SIPHON_COOLDOWN_TICKS;"
new_cd = """        int cooldown = dash ? DASH_COOLDOWN_TICKS : SIPHON_COOLDOWN_TICKS;
        if (HadalRiftArmorItem.hasFullSet(sp)) {
            cooldown = Math.max(10, Math.round(cooldown * 0.30F)); // 70% shorter with full Hadal set
        }"""
if "HadalRiftArmorItem.hasFullSet" not in src:
    assert old_cd in src, "cooldown anchor not found in VoidTrenchSabreItem.java"
    src = src.replace(old_cd, new_cd, 1)
    src = src.replace(
        'tooltip.add(Component.literal("Slipstream Edge: underwater mining & Dolphin\'s Grace on hit")',
        'tooltip.add(Component.literal("Full Hadal Set: -70% ability cooldowns").withStyle(ChatFormatting.AQUA));\n'
        '        tooltip.add(Component.literal("Slipstream Edge: underwater mining & Dolphin\'s Grace on hit")',
        1
    )
    with open(path, "w", encoding="utf-8") as f:
        f.write(src)
    print("  added -70% cooldown reduction for full Hadal set to VoidTrenchSabreItem.java")
else:
    print("  VoidTrenchSabreItem.java already has Hadal set cooldown reduction")
PYEOF

# ---------------------------------------------------------
# 3. Rift Shark guaranteed drop: 1-3 Abyssal Shark Scales
# ---------------------------------------------------------
python3 - "$PKG_DIR/entity/RiftSharkEntity.java" << 'PYEOF'
import sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    src = f.read()
if "ABYSSAL_SHARK_SCALE" not in src:
    anchor = "        this.spawnAtLocation(new ItemStack((ItemLike) ModItems.RIFTFANG.get()));"
    assert anchor in src, "dropCustomDeathLoot anchor not found in RiftSharkEntity.java"
    src = src.replace(
        anchor,
        anchor + "\n        this.spawnAtLocation(new ItemStack(ModItems.ABYSSAL_SHARK_SCALE.get(), 1 + this.random.nextInt(3)));",
        1
    )
    with open(path, "w", encoding="utf-8") as f:
        f.write(src)
    print("  added guaranteed 1-3 Abyssal Shark Scale drop to RiftSharkEntity.java")
else:
    print("  RiftSharkEntity.java already drops Abyssal Shark Scale")
PYEOF

# ---------------------------------------------------------
# 4. Rift Relay Crate drops Rift Smithing Template (65% chance)
# ---------------------------------------------------------
python3 - "$PKG_DIR/RiftRelayCrateBlock.java" << 'PYEOF'
import sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    src = f.read()
if "RIFT_SMITHING_TEMPLATE" not in src:
    anchor = "        if (r.nextFloat() < 0.45F) {"
    insert = """        if (r.nextFloat() < 0.65F) {
            popResource(sl, pos, new ItemStack(ModItems.RIFT_SMITHING_TEMPLATE.get(), 1));
        }
"""
    assert anchor in src, "dropRelayLoot anchor not found in RiftRelayCrateBlock.java"
    src = src.replace(anchor, insert + anchor, 1)
    with open(path, "w", encoding="utf-8") as f:
        f.write(src)
    print("  added Rift Smithing Template drop (65%) to RiftRelayCrateBlock.java")
else:
    print("  RiftRelayCrateBlock.java already drops Rift Smithing Template")
PYEOF

# ---------------------------------------------------------
# 5. AbyssalSlasherItem.java (placeholder sword: 9 dmg, 1.6 atk spd, 2 strong abilities)
# ---------------------------------------------------------
cat > "$PKG_DIR/AbyssalSlasherItem.java" << 'EOF'
package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class AbyssalSlasherItem extends SwordItem {
    public static final int CLEAVE_COOLDOWN_TICKS = 120; // 6s
    public static final int SURGE_COOLDOWN_TICKS = 200;  // 10s
    private static final String CLEAVE_READY = "qitb_slasher_cleave_ready";
    private static final String SURGE_READY = "qitb_slasher_surge_ready";

    public AbyssalSlasherItem(Properties properties) {
        // Netherite base: 1 (player) + 4 (netherite) + 4 = 9 attack damage; 4.0 - 2.4 = 1.6 attack speed
        super(Tiers.NETHERITE, properties.rarity(Rarity.EPIC).attributes(
                SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.4F)
        ));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.consume(stack);
        }

        boolean surge = sp.isShiftKeyDown();
        String key = surge ? SURGE_READY : CLEAVE_READY;
        String name = surge ? "Trench Surge" : "Abyssal Cleave";
        int cooldown = surge ? SURGE_COOLDOWN_TICKS : CLEAVE_COOLDOWN_TICKS;

        CompoundTag data = sp.getPersistentData();
        long now = sp.level().getGameTime();
        long left = data.getLong(key) - now;
        if (left > 0 && left <= cooldown) {
            sp.displayClientMessage(Component.literal(
                    "§5" + name + " §7recharging: " + String.format("%.1f", left / 20.0F) + "s"), true);
            return InteractionResultHolder.fail(stack);
        }

        data.putLong(key, now + cooldown);
        ServerLevel sl = sp.serverLevel();
        if (surge) {
            castTrenchSurge(sl, sp);
        } else {
            castAbyssalCleave(sl, sp);
        }
        sp.swing(hand, true);
        stack.hurtAndBreak(surge ? 2 : 1, sp, LivingEntity.getSlotForHand(hand));
        return InteractionResultHolder.consume(stack);
    }

    private static void castAbyssalCleave(ServerLevel sl, ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getLookAngle().normalize();
        for (double d = 1.5D; d <= 10.0D; d += 0.6D) {
            Vec3 p = eye.add(look.scale(d));
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y - 0.2D, p.z, 1, 0.3, 0.1, 0.3, 0.0);
            sl.sendParticles(ParticleTypes.PORTAL, p.x, p.y, p.z, 5, 0.4, 0.25, 0.4, 0.1);
            sl.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 2, 0.3, 0.2, 0.3, 0.02);
        }

        AABB box = new AABB(eye, eye.add(look.scale(10.0D))).inflate(2.0D);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != sp && e.isAlive())) {
            Vec3 center = target.getBoundingBox().getCenter();
            double proj = center.subtract(eye).dot(look);
            if (proj < 0.0D || proj > 10.5D) continue;
            if (eye.add(look.scale(proj)).distanceTo(center) > 2.4D) continue;

            target.hurt(sl.damageSources().indirectMagic(sp, sp), 10.0F);
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
        }
        sl.playSound(null, sp.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.65F, 1.35F);
    }

    private static void castTrenchSurge(ServerLevel sl, ServerPlayer sp) {
        Vec3 origin = sp.position().add(0.0D, 0.8D, 0.0D);
        for (int i = 0; i < 36; i++) {
            double a = (Math.PI * 2.0D * i) / 36.0D;
            double rx = origin.x + Math.cos(a) * 5.0D;
            double rz = origin.z + Math.sin(a) * 5.0D;
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, rx, origin.y, rz, 3, 0.3, 0.5, 0.3, 0.12);
            sl.sendParticles(ParticleTypes.END_ROD, rx, origin.y, rz, 1, 0.2, 0.3, 0.2, 0.05);
        }

        AABB area = sp.getBoundingBox().inflate(10.0D, 4.0D, 10.0D);
        for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area, e -> e != sp && e.isAlive())) {
            target.hurt(sl.damageSources().indirectMagic(sp, sp), 12.0F);
            Vec3 away = target.position().subtract(sp.position()).normalize();
            target.push(away.x * 1.1D, 0.45D, away.z * 1.1D);
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
        }
        sp.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, 1));
        sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 1));
        sl.playSound(null, sp.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.85F, 0.75F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Placeholder Relic Blade").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.literal("Right-Click: Abyssal Cleave (6s)").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal(" 10m slash, 10 magic dmg + Wither II").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Sneak + Right-Click: Trench Surge (10s)").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal(" 10m shockwave, 12 magic dmg, knockback + shield").withStyle(ChatFormatting.GRAY));
    }
}
EOF

# ---------------------------------------------------------
# 6. Register items in ModItems & ModCreativeTabs
# ---------------------------------------------------------
python3 - "$PKG_DIR" << 'PYEOF'
import os, sys
pkg_dir = sys.argv[1]

mi = os.path.join(pkg_dir, "ModItems.java")
with open(mi, "r", encoding="utf-8") as f:
    s = f.read()
if "ABYSSAL_SHARK_SCALE" not in s:
    s = s[:s.rfind("}")] + """
    public static final DeferredItem<Item> ABYSSAL_SHARK_SCALE = ITEMS.registerSimpleItem(
            "abyssal_shark_scale", new Item.Properties()
    );

    public static final DeferredItem<Item> RIFT_SMITHING_TEMPLATE = ITEMS.registerSimpleItem(
            "rift_smithing_template", new Item.Properties()
    );

    public static final DeferredItem<Item> ABYSSAL_SLASHER = ITEMS.register(
            "abyssal_slasher",
            () -> new AbyssalSlasherItem(new Item.Properties().durability(2031))
    );
}
"""
    with open(mi, "w", encoding="utf-8") as f:
        f.write(s)
    print("  registered ABYSSAL_SHARK_SCALE, RIFT_SMITHING_TEMPLATE, ABYSSAL_SLASHER in ModItems.java")

mt = os.path.join(pkg_dir, "ModCreativeTabs.java")
with open(mt, "r", encoding="utf-8") as f:
    s = f.read()
if "ABYSSAL_SHARK_SCALE" not in s:
    s = s.replace(
        "output.accept(ModItems.VOID_TRENCH_SABRE.get());",
        "output.accept(ModItems.VOID_TRENCH_SABRE.get());\n"
        "                        output.accept(ModItems.ABYSSAL_SLASHER.get());\n"
        "                        output.accept(ModItems.ABYSSAL_SHARK_SCALE.get());\n"
        "                        output.accept(ModItems.RIFT_SMITHING_TEMPLATE.get());",
        1
    )
    with open(mt, "w", encoding="utf-8") as f:
        f.write(s)
    print("  added 3 new items to ModCreativeTabs.java")
PYEOF

# ---------------------------------------------------------
# 7. Generate textures (pure Python, zero dependencies)
# ---------------------------------------------------------
python3 - "$ASSETS/textures/item" << 'PYEOF'
import os, struct, sys, zlib

out = sys.argv[1]

def write_png(path, w, h, px):
    raw = bytearray()
    for row in px:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))
    def ch(t, d):
        return struct.pack("!I", len(d)) + t + d + struct.pack("!I", zlib.crc32(t + d) & 0xFFFFFFFF)
    data = b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack("!IIBBBBB", w, h, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(bytes(raw), 9)) + ch(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(data)

def hx(c):
    c = c.lstrip("#")
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), 255)

T = (0, 0, 0, 0)
M0, M1, M2, M3, M4, M5 = hx("#363242"), hx("#383445"), hx("#423d50"), hx("#4b465a"), hx("#544f65"), hx("#5e5870")
V0, V1, V2, V3, V4, V5, V6 = hx("#3a205a"), hx("#4c2876"), hx("#5e3490"), hx("#8c44c0"), hx("#b040c8"), hx("#d890e8"), hx("#f0c8f8")
K0, K1, K2 = hx("#0a080f"), hx("#14101C"), hx("#261f33")
P1, P2 = hx("#9B4DFF"), hx("#d890e8")

def from_ascii(rows, pal):
    return [[pal.get(c, T) for c in r] for r in rows]

# 1. Abyssal Shark Scale
PAL_SC = {'.':T, '0':M0, '1':M1, '2':M2, '3':M3, '4':M5, 'v':V0, 'p':V2, 'm':V3, 'l':V5, 'w':V6}
write_png(os.path.join(out, "abyssal_shark_scale.png"), 16, 16, from_ascii([
    "................",
    ".......00.......",
    "......0340......",
    ".....023440.....",
    "....012mwm20....",
    "...012plwlp20...",
    "...0123pmp320...",
    "..012233432210..",
    "..012212321210..",
    "..011201210210..",
    "...0110010010...",
    "....01000010....",
    ".....00..00.....",
    "................",
    "................",
    "................",
], PAL_SC))

# 2. Rift Smithing Template (classic vanilla smithing tablet silhouette in Desolate Rifts palette + glowing violet rune!)
PAL_T = {'.':T, '0':M0, '1':M1, '2':M2, '3':M3, '4':M4, '5':M5, 'v':V0, 'u':V1, 'p':V2, 'm':V3, 'b':V4, 'l':V5, 'w':V6}
write_png(os.path.join(out, "rift_smithing_template.png"), 16, 16, from_ascii([
    "................",
    "....00000000....",
    "...0455555540...",
    "..043222222340..",
    "..0322mwwm2230..",
    "..032pblwbp230..",
    "..022u3pp3u220..",
    "..022211112220..",
    "..0221mbbm1220..",
    "..0221u11u1220..",
    "..032122221230..",
    "..032111111230..",
    "..043222222340..",
    "...0000000000...",
    "................",
    "................",
], PAL_T))

# 3. Abyssal Slasher (placeholder greatsword silhouette: matte obsidian + glowing purple core)
PAL_S = {'.':T, 'k':K0, 'o':K1, 'h':K2, 'p':P1, 'l':P2, 'w':V6, 'm':M3, '0':M0}
write_png(os.path.join(out, "abyssal_slasher.png"), 16, 16, from_ascii([
    ".............kww",
    "............kwlo",
    "...........kwpok",
    "..........kopok.",
    ".........kopok..",
    "........kopok...",
    ".......kopok....",
    "......kopok.....",
    "..0..kopok......",
    "..m0.kpok.......",
    "...mmpok........",
    "....0mm0........",
    "...0h0.0m.......",
    "..0h0...0.......",
    "pk00............",
    "kk..............",
], PAL_S))

print("  generated abyssal_shark_scale.png, rift_smithing_template.png, abyssal_slasher.png")
PYEOF

# Item models
for name in abyssal_shark_scale rift_smithing_template; do
cat > "$ASSETS/models/item/${name}.json" << EOF
{
  "parent": "minecraft:item/generated",
  "textures": {
    "layer0": "qitbcommand:item/${name}"
  }
}
EOF
done

cat > "$ASSETS/models/item/abyssal_slasher.json" << 'EOF'
{
  "parent": "minecraft:item/handheld",
  "textures": {
    "layer0": "qitbcommand:item/abyssal_slasher"
  }
}
EOF

# Lang entries
python3 - "$ASSETS/lang/en_us.json" << 'PYEOF'
import json, sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    lang = json.load(f)
lang.update({
    "item.qitbcommand.abyssal_shark_scale": "Abyssal Shark Scale",
    "item.qitbcommand.rift_smithing_template": "Rift Smithing Template",
    "item.qitbcommand.abyssal_slasher": "Abyssal Slasher"
})
with open(path, "w", encoding="utf-8") as f:
    json.dump(lang, f, indent=2, ensure_ascii=False)
print("  updated en_us.json")
PYEOF

echo "==> Running ./gradlew build"
cd "$PROJECT_DIR"
./gradlew build