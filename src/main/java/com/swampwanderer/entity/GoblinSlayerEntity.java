package com.swampwanderer.entity;

import com.swampwanderer.SwampWandererMod;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Goblin Slayer Tank humanoid miniboss wearing Goblin Slayer Tier I armor and
 * paired Steel Partisan & Heater Shield. Combat runs through Epic Fight's
 * HumanoidMobPatch + HUMANOID_SPEAR_ONEHAND + GOBLIN_SLAYER_PARTISAN_COLLIDER.
 * Zero client imports — safe on dedicated server.
 */
public class GoblinSlayerEntity extends Monster {
    private final ServerBossEvent bossEvent = new ServerBossEvent(
        this.getDisplayName(),
        BossEvent.BossBarColor.BLUE,
        BossEvent.BossBarOverlay.NOTCHED_10
    );

    private int slamCd = 80;
    private int slamTelegraphTicks = 0;

    private int lungeCd = 70;
    private int lungeTelegraphTicks = 0;

    private int shieldTicks = 0;
    private float shieldGranted = 0.0f;

    public GoblinSlayerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 55;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 300.0)
            .add(Attributes.MOVEMENT_SPEED, 0.26)
            .add(Attributes.ATTACK_DAMAGE, 9.5)
            .add(Attributes.FOLLOW_RANGE, 32.0)
            .add(Attributes.ARMOR, 12.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.75);
    }

    private static boolean isEpicFightLoaded() {
        return ModList.get().isLoaded("epicfight");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.05, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.80));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private void playEfAnim(int kind) {
        if (isEpicFightLoaded()) {
            com.swampwanderer.compat.EpicFightCompat.playGoblinSlayerAnim(this, kind);
        }
    }

    private static ItemStack modItem(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, path)));
    }

    public void ensureGoblinSlayerGearEquipped() {
        if (this.getMainHandItem().isEmpty()) {
            this.equipGoblinSlayerGear();
        }
    }

    private void equipGoblinSlayerGear() {
        this.setItemSlot(EquipmentSlot.HEAD, modItem("goblin_slayer_t1_helmet"));
        this.setItemSlot(EquipmentSlot.CHEST, modItem("goblin_slayer_t1_chestplate"));
        this.setItemSlot(EquipmentSlot.LEGS, modItem("goblin_slayer_t1_leggings"));
        this.setItemSlot(EquipmentSlot.FEET, modItem("goblin_slayer_t1_boots"));
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SwampWandererMod.GOBLIN_SLAYER_PARTISAN.get()));
        // Leave OFFHAND empty so RenderGoblinSlayerPartisan mounts the custom heater shield on toolL
        this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(
        ServerLevelAccessor level,
        DifficultyInstance difficulty,
        MobSpawnType spawnType,
        @Nullable SpawnGroupData spawnGroupData
    ) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        this.equipGoblinSlayerGear();
        return data;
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
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / Math.max(1.0f, this.getMaxHealth()));
        this.ensureGoblinSlayerGearEquipped();

        if (this.slamCd > 0) this.slamCd--;
        if (this.lungeCd > 0) this.lungeCd--;

        if (this.shieldTicks > 0) {
            this.shieldTicks--;
            if (this.shieldTicks == 0 && this.shieldGranted > 0.0f) {
                this.setAbsorptionAmount(Math.max(0.0f, this.getAbsorptionAmount() - this.shieldGranted));
                this.shieldGranted = 0.0f;
            }
        }

        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || !(this.level() instanceof ServerLevel sl)) {
            this.slamTelegraphTicks = 0;
            this.lungeTelegraphTicks = 0;
            return;
        }

        double dist = this.distanceTo(target);
        boolean efLoaded = isEpicFightLoaded();

        // Active telegraph 1: Bastion Call shaft slam
        if (this.slamTelegraphTicks > 0) {
            this.slamTelegraphTicks--;
            this.getLookControl().setLookAt(target, 30.0f, 30.0f);
            sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.5, this.getZ(), 4, 0.45, 0.25, 0.45, 0.02);
            sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.1, this.getZ(), 3, 0.35, 0.35, 0.35, 0.05);
            if (this.slamTelegraphTicks == 0) {
                executeBastionCall(sl, efLoaded);
            }
            return;
        }

        // Active telegraph 2: Spear Lunge
        if (this.lungeTelegraphTicks > 0) {
            this.lungeTelegraphTicks--;
            this.getLookControl().setLookAt(target, 30.0f, 30.0f);
            sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.4, this.getZ(), 4, 0.35, 0.2, 0.35, 0.02);
            if (this.lungeTelegraphTicks == 0) {
                executeSpearLunge(sl, target, efLoaded);
            }
            return;
        }

        // Move 1: Bastion Call («Клич Бастіону») — close AoE slam + temporary absorption shield
        if (this.slamCd <= 0 && dist <= 4.2) {
            this.slamCd = 220;
            this.slamTelegraphTicks = 10;
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0f, 0.70f);
            return;
        }

        // Move 2: Spear Lunge («Списовий Прорив») — mid-range SPEAR_DASH
        if (this.lungeCd <= 0 && dist >= 4.5 && dist <= 14.0) {
            this.lungeCd = 150;
            this.lungeTelegraphTicks = 12;
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.IRON_GOLEM_STEP, SoundSource.HOSTILE, 0.9f, 0.80f);
        }
    }

    private void executeBastionCall(ServerLevel sl, boolean efLoaded) {
        double radius = 5.0;
        AABB box = this.getBoundingBox().inflate(radius, 2.0, radius);
        for (LivingEntity other : sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && !(e instanceof GoblinSlayerEntity))) {
            if (other.distanceToSqr(this) > radius * radius) {
                continue;
            }
            other.hurt(this.damageSources().mobAttack(this), 6.0f);
            other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, true, true));
            other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, true, true));
            Vec3 push = other.position().subtract(this.position());
            Vec3 flat = new Vec3(push.x, 0.0, push.z);
            if (flat.lengthSqr() > 1.0e-4) {
                flat = flat.normalize();
                other.push(flat.x * 0.55, 0.22, flat.z * 0.55);
                other.hurtMarked = true;
            }
        }

        float baseAbs = Math.max(0.0f, this.getAbsorptionAmount() - this.shieldGranted);
        this.shieldGranted = 12.0f;
        this.shieldTicks = 100;
        this.setAbsorptionAmount(baseAbs + this.shieldGranted);

        for (int i = 0; i < 20; i++) {
            double ang = (Math.PI * 2.0 * i) / 20.0;
            double px = this.getX() + Math.cos(ang) * 3.6;
            double pz = this.getZ() + Math.sin(ang) * 3.6;
            sl.sendParticles(ParticleTypes.CLOUD, px, this.getY() + 0.15, pz, 1, 0.15, 0.05, 0.15, 0.02);
            sl.sendParticles(ParticleTypes.CRIT, px, this.getY() + 0.6, pz, 1, 0.1, 0.1, 0.1, 0.08);
        }
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
            SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.65f, 0.85f);
        if (efLoaded) {
            this.playEfAnim(1);
        } else {
            this.swing(InteractionHand.MAIN_HAND, true);
        }
    }

    private void executeSpearLunge(ServerLevel sl, LivingEntity target, boolean efLoaded) {
        Vec3 diff = target.position().subtract(this.position());
        Vec3 flat = new Vec3(diff.x, 0.0, diff.z);
        if (flat.lengthSqr() < 1.0e-4) {
            flat = new Vec3(1.0, 0.0, 0.0);
        } else {
            flat = flat.normalize();
        }
        this.setYRot((float) (Math.atan2(flat.z, flat.x) * (180.0 / Math.PI)) - 90.0f);
        this.yHeadRot = this.getYRot();
        this.setDeltaMovement(flat.scale(1.05).add(0.0, 0.20, 0.0));
        this.hurtMarked = true;
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 10, 0.4, 0.2, 0.4, 0.03);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
            SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 0.95f, 0.80f);
        if (efLoaded) {
            this.playEfAnim(0);
        } else {
            this.swing(InteractionHand.MAIN_HAND, true);
            if (this.distanceTo(target) <= 3.0) {
                float baseDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
                target.hurt(this.damageSources().mobAttack(this), baseDmg * 1.15f);
            }
        }
    }
}
