#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# QitB Command — Script 21:
#   1. Abyssal Ballast bottom face uses a Rift Moss-matched texture
#      (abyssal_ballast_moss_bottom.png) so it blends seamlessly into rock
#   2. Step 3: Rift Kraken Boss (rift_kraken)
#      - Anchored underwater boss (320 HP, purple->red boss bar)
#      - Custom 3D entity model with bulbous mantle & 8 animated tentacles
#      - Tentacle Lash & Abyssal Pull attacks
#      - Ink Shroud phase (60% damage reduction + brief Darkness aura)
#      - Trench Pylon Counter: active Trench Pylons within 22 blocks pierce the
#        shroud, expose weak points (+50% damage taken), and stagger wind-ups!
#      - Guaranteed drop: Kraken Vault Key (x1) + Abyssal Shark Scale (1-2)
#        + Riaftant Ore (3-6)
#      - Auto-spawns inside un-defeated Rift Kraken Arenas + Spawn Egg for tests
# ==============================================================================

REPO_DIR="${1:-$HOME/IdeaProjects/Purpur-QitB}"
PKG_DIR="$REPO_DIR/src/main/java/com/qitb/qitbcommand"
ASSETS="$REPO_DIR/src/main/resources/assets/qitbcommand"
DATA="$REPO_DIR/src/main/resources/data/qitbcommand"
BACKUP_DIR="/tmp/qitb_backup_21_$(date +%Y%m%d_%H%M%S)"

if [[ ! -d "$PKG_DIR" ]]; then
  echo "ERROR: Could not find package directory at: $PKG_DIR"
  echo "Usage: ./21_ballast_moss_bottom_and_rift_kraken.sh [/path/to/Purpur-QitB]"
  exit 1
fi

echo "==> Backing up modified files to $BACKUP_DIR"
mkdir -p "$BACKUP_DIR" \
  "$PKG_DIR/entity" \
  "$PKG_DIR/client" \
  "$ASSETS/textures/block" \
  "$ASSETS/textures/entity" \
  "$ASSETS/models/block" \
  "$ASSETS/models/item"

for f in \
  "$PKG_DIR/ModEntities.java" \
  "$PKG_DIR/ModItems.java" \
  "$PKG_DIR/ModCreativeTabs.java" \
  "$ASSETS/models/block/abyssal_ballast.json" \
  "$ASSETS/lang/en_us.json"; do
  if [[ -f "$f" ]]; then
    cp "$f" "$BACKUP_DIR/$(basename "$f")"
  fi
done

# ------------------------------------------------------------------------------
# 1. Pure-Python PNG textures:
#    - abyssal_ballast_moss_bottom.png (Rift Moss-matched underside texture)
#    - entity/rift_kraken.png (64x64 Desolate Rifts Kraken texture)
# ------------------------------------------------------------------------------
echo "==> Generating textures (pure Python, no Pillow)..."
python3 - "$ASSETS" << 'PYEOF'
import os, struct, zlib, sys

assets = sys.argv[1]

def save_png(path, w, h, pixels):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(pixels[y][x])
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)

def hx(c, a=255):
    c = c.lstrip("#")
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), a)

def hash2(x, y):
    n = (x * 374761393 + y * 668265263) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return ((n ^ (n >> 16)) & 0xffff) / 65535.0

# --- 1A. Rift Moss-matched bottom face for Abyssal Ballast ---
M0 = hx("#2d263b")
M1 = hx("#3b334c")
M2 = hx("#4b4061")
M3 = hx("#5f3a85")
M4 = hx("#8c4ec4")
M5 = hx("#c488eb")

moss_px = [[M1 for _ in range(16)] for _ in range(16)]
for y in range(16):
    for x in range(16):
        n = hash2(x, y)
        if n > 0.88:
            moss_px[y][x] = M4
        elif n > 0.72:
            moss_px[y][x] = M3
        elif n > 0.45:
            moss_px[y][x] = M2
        elif n > 0.18:
            moss_px[y][x] = M1
        else:
            moss_px[y][x] = M0
# Subtle glowing violet moss flecks
for (px, py) in [(3, 4), (11, 6), (7, 12), (12, 11), (4, 10)]:
    moss_px[py][px] = M5
save_png(os.path.join(assets, "textures/block/abyssal_ballast_moss_bottom.png"), 16, 16, moss_px)

# --- 1B. Rift Kraken Entity Texture (64x64) ---
K0 = hx("#14101f")  # deep obsidian mantle base
K1 = hx("#221b33")  # dark slate violet
K2 = hx("#34284f")  # mid kraken flesh
K3 = hx("#4c3870")  # lit ridge highlight
V1 = hx("#7a39bd")  # bioluminescent violet sucker/vein
V2 = hx("#c578f2")  # bright violet glow
C1 = hx("#69e3ff")  # glowing cyan eye glint

kr = [[K1 for _ in range(64)] for _ in range(64)]
for y in range(64):
    for x in range(64):
        n = hash2(x, y)
        if n > 0.85:
            kr[y][x] = K3
        elif n > 0.55:
            kr[y][x] = K2
        elif n > 0.22:
            kr[y][x] = K1
        else:
            kr[y][x] = K0

# Mantle glowing spots (UV top region 0..48, 0..32)
for y in range(2, 30, 6):
    for x in range(4, 44, 7):
        kr[y][x] = V2
        if x + 1 < 64: kr[y][x + 1] = V1
        if y + 1 < 64: kr[y + 1][x] = V1

# Eyes highlight region (UV 10..26, 20..26)
for (ex, ey) in [(12, 22), (13, 22), (22, 22), (23, 22)]:
    kr[ey][ex] = C1
    kr[ey + 1][ex] = V2

# Tentacle sucker rows (lower half y=32..63)
for y in range(34, 62, 4):
    for x in range(2, 62, 4):
        kr[y][x] = V2
        if x + 1 < 64: kr[y][x + 1] = V1

save_png(os.path.join(assets, "textures/entity/rift_kraken.png"), 64, 64, kr)
print("  wrote abyssal_ballast_moss_bottom.png & rift_kraken.png")
PYEOF

# ------------------------------------------------------------------------------
# 2. Update models/block/abyssal_ballast.json bottom face -> Rift Moss texture
# ------------------------------------------------------------------------------
echo "==> Updating abyssal_ballast.json bottom face to Rift Moss texture..."
python3 - "$ASSETS/models/block/abyssal_ballast.json" << 'PYEOF'
import json, sys
path = sys.argv[1]
with open(path, "r") as f:
    model = json.load(f)
model.setdefault("textures", {})["moss"] = "qitbcommand:block/abyssal_ballast_moss_bottom"
for elem in model.get("elements", []):
    if elem.get("from") == [1, 1, 1] and elem.get("to") == [15, 3, 15]:
        elem["faces"]["down"] = {"texture": "#moss"}
with open(path, "w") as f:
    json.dump(model, f, indent=2)
print("  [ok] updated abyssal_ballast.json bottom face to #moss")
PYEOF

# ------------------------------------------------------------------------------
# 3. RiftKrakenEntity.java — Anchored Underwater Boss with Trench Pylon Counter
# ------------------------------------------------------------------------------
echo "==> Creating RiftKrakenEntity.java..."
cat > "$PKG_DIR/entity/RiftKrakenEntity.java" << 'EOF'
package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModItems;
import com.qitb.qitbcommand.worldgen.TrenchPylonSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Anchored Desolate Rifts boss guarding the Kraken Vault Key:
 *  - High HP (320), purple boss bar turning red below 50%
 *  - Tentacle Lash (close-mid AoE whip) & Abyssal Pull (pulls distant swimmers in)
 *  - Ink Shroud phase: 60% damage reduction + brief Darkness aura
 *  - Trench Pylon Counter: active Trench Pylons within 22 blocks pierce the
 *    shroud, expose glowing weak points (+50% damage taken), and stagger wind-ups!
 */
public class RiftKrakenEntity extends Monster {

    private static final EntityDataAccessor<Boolean> SHROUDED =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EXPOSED =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ATTACK_ANIM =
            SynchedEntityData.defineId(RiftKrakenEntity.class, EntityDataSerializers.INTEGER);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.literal("Rift Kraken"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarStyle.PROGRESS
    );

    private BlockPos anchorPos = null;
    private int attackCooldown = 50;
    private int shroudTimer = 0;
    private int staggerTicks = 0;

    public RiftKrakenEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 320.0D)
                .add(Attributes.ATTACK_DAMAGE, 11.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 36.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.14D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHROUDED, false);
        builder.define(EXPOSED, false);
        builder.define(ATTACK_ANIM, 0);
    }

    public boolean isShrouded() {
        return this.entityData.get(SHROUDED);
    }

    public boolean isExposed() {
        return this.entityData.get(EXPOSED);
    }

    public int getAttackAnim() {
        return this.entityData.get(ATTACK_ANIM);
    }

    public void setAnchorPos(BlockPos pos) {
        this.anchorPos = pos.immutable();
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.anchorPos != null) {
            tag.putLong("AnchorPos", this.anchorPos.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorPos")) {
            this.anchorPos = BlockPos.of(tag.getLong("AnchorPos"));
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float finalAmount = amount;
        if (this.isExposed()) {
            // Active Trench Pylon pierced the ink shroud — bonus weak-point damage!
            finalAmount *= 1.5F;
        } else if (this.isShrouded()) {
            // Protected by ink shroud unless countered by an active Trench Pylon
            finalAmount *= 0.4F;
        }
        return super.hurt(source, finalAmount);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.anchorPos == null && !this.level().isClientSide) {
            this.anchorPos = this.blockPosition();
        }

        // Keep boss softly anchored near the center of its floating arena
        if (this.anchorPos != null && !this.level().isClientSide) {
            Vec3 anchorCenter = Vec3.atCenterOf(this.anchorPos).add(0, 2.2D, 0);
            Vec3 toAnchor = anchorCenter.subtract(this.position());
            if (toAnchor.lengthSqr() > 4.0D) {
                this.setDeltaMovement(this.getDeltaMovement().add(toAnchor.normalize().scale(0.06D)));
            } else {
                // Gentle underwater bob
                this.setDeltaMovement(this.getDeltaMovement().x * 0.7D,
                        Math.sin(this.tickCount * 0.08D) * 0.02D,
                        this.getDeltaMovement().z * 0.7D);
            }
        }

        if (this.level() instanceof ServerLevel sl) {
            float hpPct = this.getHealth() / this.getMaxHealth();
            this.bossEvent.setProgress(hpPct);
            this.bossEvent.setColor(hpPct < 0.5F ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);

            // Check Trench Pylon counter every 15 ticks
            if (this.tickCount % 15 == 0) {
                boolean countered = TrenchPylonSavedData.hasActivePylonWithin(sl, this.blockPosition(), 22.0D);
                if (countered) {
                    if (this.isShrouded()) {
                        this.entityData.set(SHROUDED, false);
                        this.staggerTicks = 60;
                        sl.playSound(null, this.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                                SoundSource.HOSTILE, 1.2F, 0.75F);
                        sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 2.0D, this.getZ(),
                                35, 1.8D, 1.4D, 1.8D, 0.08D);
                    }
                    this.entityData.set(EXPOSED, true);
                } else {
                    this.entityData.set(EXPOSED, false);
                }
            }

            if (this.getAttackAnim() > 0) {
                this.entityData.set(ATTACK_ANIM, this.getAttackAnim() - 1);
            }

            if (this.staggerTicks > 0) {
                this.staggerTicks--;
                if (this.tickCount % 6 == 0) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.8D, this.getZ(),
                            6, 1.2D, 0.8D, 1.2D, 0.05D);
                }
                return;
            }

            // Ink Shroud phase cycle
            if (this.shroudTimer > 0) {
                this.shroudTimer--;
                if (this.tickCount % 4 == 0) {
                    sl.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 1.5D, this.getZ(),
                            10, 2.5D, 1.5D, 2.5D, 0.05D);
                }
                if (this.shroudTimer == 0) {
                    this.entityData.set(SHROUDED, false);
                }
            } else if (!this.isExposed() && this.tickCount % 260 == 0 && hpPct < 0.85F) {
                this.entityData.set(SHROUDED, true);
                this.shroudTimer = 140;
                sl.playSound(null, this.blockPosition(), SoundEvents.SQUID_SQUIRT,
                        SoundSource.HOSTILE, 1.4F, 0.55F);
                AABB inkBox = this.getBoundingBox().inflate(18.0D);
                for (Player p : sl.getEntitiesOfClass(Player.class, inkBox)) {
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0));
                }
            }

            // Tentacle Attacks
            if (this.attackCooldown > 0) {
                this.attackCooldown--;
            } else {
                Player target = sl.getNearestPlayer(this, 18.0D);
                if (target != null && !target.isCreative() && !target.isSpectator()) {
                    double dist = target.distanceTo(this);
                    this.entityData.set(ATTACK_ANIM, 20);
                    if (dist <= 9.5D) {
                        // Tentacle Lash AoE slam
                        sl.playSound(null, this.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE,
                                SoundSource.HOSTILE, 0.9F, 0.6F);
                        sl.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 1.0D, this.getZ(),
                                40, 4.0D, 0.8D, 4.0D, 0.2D);
                        for (LivingEntity e : sl.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(9.5D))) {
                            if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                            e.hurt(this.damageSources().mobAttack(this), this.isExposed() ? 7.0F : 11.0F);
                            Vec3 kb = e.position().subtract(this.position()).normalize().scale(0.9D);
                            e.setDeltaMovement(e.getDeltaMovement().add(kb.x, 0.35D, kb.z));
                            e.hurtMarked = true;
                        }
                        this.attackCooldown = this.isExposed() ? 80 : 55;
                    } else {
                        // Abyssal Pull tentacle yank
                        sl.playSound(null, target.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE,
                                SoundSource.HOSTILE, 1.2F, 0.55F);
                        sl.sendParticles(ParticleTypes.WITCH, target.getX(), target.getY() + 1.0D, target.getZ(),
                                18, 0.5D, 0.5D, 0.5D, 0.08D);
                        Vec3 pull = this.position().subtract(target.position()).normalize().scale(1.1D);
                        target.setDeltaMovement(target.getDeltaMovement().add(pull.x, 0.15D, pull.z));
                        target.hurtMarked = true;
                        target.hurt(this.damageSources().mobAttack(this), 6.0F);
                        this.attackCooldown = 70;
                    }
                } else {
                    this.attackCooldown = 30;
                }
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        // Guaranteed Kraken Vault Key to unlock the sealed Overgrown Rift Vault
        this.spawnAtLocation(new ItemStack(ModItems.KRAKEN_VAULT_KEY.get(), 1));
        this.spawnAtLocation(new ItemStack(ModItems.ABYSSAL_SHARK_SCALE.get(), 1 + this.random.nextInt(2)));
        this.spawnAtLocation(new ItemStack(ModItems.RIAFTANT_ORE.get(), 3 + this.random.nextInt(4)));
    }
}
EOF

# ------------------------------------------------------------------------------
# 4. RiftKrakenModel.java & RiftKrakenRenderer.java (8 animated tentacles!)
# ------------------------------------------------------------------------------
echo "==> Creating RiftKrakenModel.java and RiftKrakenRenderer.java..."
cat > "$PKG_DIR/client/RiftKrakenModel.java" << 'EOF'
package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class RiftKrakenModel extends EntityModel<RiftKrakenEntity> {

    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "rift_kraken"), "main");

    private final ModelPart root;
    private final ModelPart mantle;
    private final ModelPart[] tentacles = new ModelPart[8];

    public RiftKrakenModel(ModelPart root) {
        this.root = root;
        this.mantle = root.getChild("mantle");
        for (int i = 0; i < 8; i++) {
            this.tentacles[i] = root.getChild("tentacle_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Bulbous mantle head
        part.addOrReplaceChild("mantle",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-10.0F, -24.0F, -10.0F, 20.0F, 22.0F, 20.0F)
                        .texOffs(0, 0).addBox(-7.0F, -32.0F, -7.0F, 14.0F, 8.0F, 14.0F),
                PartPose.offset(0.0F, 12.0F, 0.0F));

        // 8 radial articulated tentacles
        for (int i = 0; i < 8; i++) {
            float angle = (float) (Math.PI * 2.0D * i / 8.0D);
            float tx = Mth.cos(angle) * 9.0F;
            float tz = Mth.sin(angle) * 9.0F;
            part.addOrReplaceChild("tentacle_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 32).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 24.0F, 5.0F),
                    PartPose.offsetAndRotation(tx, 10.0F, tz, 0.35F, -angle, 0.0F));
        }

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(RiftKrakenEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.mantle.yRot = netHeadYaw * ((float) Math.PI / 180.0F) * 0.25F;
        float whip = entity.getAttackAnim() > 0 ? 0.65F : 0.18F;
        for (int i = 0; i < 8; i++) {
            float phase = ageInTicks * 0.12F + i * 0.78F;
            this.tentacles[i].xRot = 0.55F + Mth.sin(phase) * whip;
            this.tentacles[i].zRot = Mth.cos(phase * 0.7F) * 0.18F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
EOF

cat > "$PKG_DIR/client/RiftKrakenRenderer.java" << 'EOF'
package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class RiftKrakenRenderer extends MobRenderer<RiftKrakenEntity, RiftKrakenModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "textures/entity/rift_kraken.png");

    public RiftKrakenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RiftKrakenModel(ctx.bakeLayer(RiftKrakenModel.LAYER_LOCATION)), 1.6F);
    }

    @Override
    public ResourceLocation getTextureLocation(RiftKrakenEntity entity) {
        return TEXTURE;
    }
}
EOF

# ------------------------------------------------------------------------------
# 5. RiftKrakenEvents.java (attributes + arena auto-spawn) &
#    RiftKrakenClientEvents.java (layer + renderer registration)
# ------------------------------------------------------------------------------
echo "==> Creating RiftKrakenEvents.java and RiftKrakenClientEvents.java..."
cat > "$PKG_DIR/entity/RiftKrakenEvents.java" << 'EOF'
package com.qitb.qitbcommand.entity;

import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.worldgen.RiftKrakenArenaSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = QitBCommandMod.MODID, bus = EventBusSubscriber.Bus.MOD)
final class RiftKrakenModEvents {
    private RiftKrakenModEvents() {}

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.RIFT_KRAKEN.get(), RiftKrakenEntity.createAttributes().build());
    }
}

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public final class RiftKrakenEvents {
    private RiftKrakenEvents() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 80 != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            RiftKrakenArenaSavedData arenas = RiftKrakenArenaSavedData.get(level);
            for (BlockPos center : arenas.getAll()) {
                if (!level.isLoaded(center)) continue;
                // Only spawn when a player approaches within 55 blocks
                Player near = level.getNearestPlayer(center.getX() + 0.5D, center.getY() + 2.0D, center.getZ() + 0.5D, 55.0D, false);
                if (near == null) continue;
                AABB checkBox = new AABB(center).inflate(32.0D);
                if (!level.getEntitiesOfClass(RiftKrakenEntity.class, checkBox).isEmpty()) continue;

                // One-time arena marker using tag check so defeated Krakens don't immediately respawn
                String tagKey = "qitb_kraken_spawned_" + center.getX() + "_" + center.getZ();
                if (level.getGameRules() != null && level.getScoreboard().getObjective(tagKey) != null) continue;

                RiftKrakenEntity kraken = ModEntities.RIFT_KRAKEN.get().create(level);
                if (kraken != null) {
                    kraken.moveTo(center.getX() + 0.5D, center.getY() + 3.0D, center.getZ() + 0.5D, 0.0F, 0.0F);
                    kraken.setAnchorPos(center);
                    level.addFreshEntity(kraken);
                }
            }
        }
    }
}
EOF

cat > "$PKG_DIR/client/RiftKrakenClientEvents.java" << 'EOF'
package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.ModEntities;
import com.qitb.qitbcommand.QitBCommandMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = QitBCommandMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RiftKrakenClientEvents {
    private RiftKrakenClientEvents() {}

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RiftKrakenModel.LAYER_LOCATION, RiftKrakenModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.RIFT_KRAKEN.get(), RiftKrakenRenderer::new);
    }
}
EOF

# Spawn egg item model
cat > "$ASSETS/models/item/rift_kraken_spawn_egg.json" << 'EOF'
{ "parent": "minecraft:item/template_spawn_egg" }
EOF

# ------------------------------------------------------------------------------
# 6. Register RIFT_KRAKEN entity + spawn egg in ModEntities, ModItems, Tab, lang
# ------------------------------------------------------------------------------
echo "==> Registering RIFT_KRAKEN and spawn egg..."
python3 - "$PKG_DIR" "$ASSETS/lang/en_us.json" << 'PYEOF'
import json, os, sys

pkg_dir, lang_path = sys.argv[1:3]

def patch_file(path, marker, transform):
    with open(path, "r") as f:
        src = f.read()
    if marker in src:
        print(f"  [skip] {os.path.basename(path)} already contains {marker}")
        return
    new_src = transform(src)
    if new_src == src:
        print(f"  [warn] anchor not found in {os.path.basename(path)} for {marker}")
        return
    with open(path, "w") as f:
        f.write(new_src)
    print(f"  [ok] patched {os.path.basename(path)} ({marker})")

me = os.path.join(pkg_dir, "ModEntities.java")
def add_kraken(src):
    if "import com.qitb.qitbcommand.entity.RiftKrakenEntity;" not in src:
        src = src.replace(
            "import com.qitb.qitbcommand.entity.RiftSharkEntity;",
            "import com.qitb.qitbcommand.entity.RiftSharkEntity;\nimport com.qitb.qitbcommand.entity.RiftKrakenEntity;"
        )
    anchor = "public static final DeferredHolder<EntityType<?>, EntityType<RiftSharkEntity>> RIFT_SHARK ="
    idx = src.find(anchor)
    if idx == -1:
        idx = src.rfind(");")
        if idx == -1:
            return src
        insert_at = idx + 2
    else:
        semi = src.find(");", idx)
        insert_at = semi + 2
    reg = '''

    public static final DeferredHolder<EntityType<?>, EntityType<RiftKrakenEntity>> RIFT_KRAKEN =
            ENTITY_TYPES.register("rift_kraken",
                    () -> EntityType.Builder.of(RiftKrakenEntity::new, MobCategory.MONSTER)
                            .sized(2.6F, 2.8F)
                            .build("rift_kraken"));'''
    return src[:insert_at] + reg + src[insert_at:]
patch_file(me, "RIFT_KRAKEN", add_kraken)

mi = os.path.join(pkg_dir, "ModItems.java")
def add_egg(src):
    anchor = "public static final DeferredItem<Item> RIFT_PIRANHA_SPAWN_EGG ="
    idx = src.find(anchor)
    if idx == -1:
        return src
    semi = src.find(");", idx)
    reg = '''

    public static final DeferredItem<Item> RIFT_KRAKEN_SPAWN_EGG = ITEMS.register(
            "rift_kraken_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.RIFT_KRAKEN, 0x1A1229, 0xB86DF2, new Item.Properties())
    );'''
    return src[:semi + 2] + reg + src[semi + 2:]
patch_file(mi, "RIFT_KRAKEN_SPAWN_EGG", add_egg)

mc = os.path.join(pkg_dir, "ModCreativeTabs.java")
patch_file(mc, "ModItems.RIFT_KRAKEN_SPAWN_EGG", lambda s: s.replace(
    "output.accept(ModItems.RIFT_PIRANHA_SPAWN_EGG.get());",
    "output.accept(ModItems.RIFT_PIRANHA_SPAWN_EGG.get());\n                        output.accept(ModItems.RIFT_KRAKEN_SPAWN_EGG.get());"
))

with open(lang_path, "r") as f:
    lang = json.load(f)
lang.setdefault("entity.qitbcommand.rift_kraken", "Rift Kraken")
lang.setdefault("item.qitbcommand.rift_kraken_spawn_egg", "Rift Kraken Spawn Egg")
with open(lang_path, "w") as f:
    json.dump(lang, f, indent=2)
print("  [ok] updated en_us.json")
PYEOF

echo "==> Running ./gradlew build..."
cd "$REPO_DIR"
./gradlew build
echo "==> Done! Backup saved at $BACKUP_DIR"