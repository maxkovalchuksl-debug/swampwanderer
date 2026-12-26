package com.swampwanderer.entity;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.classes.ClassActiveSkillsHandler;
import com.swampwanderer.combat.CoopDownedSystem;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Gladiator mid-game Berserker humanoid miniboss wearing Gladiator Tier I armor
 * and dual Gladiator Twin Hatchets. Opposite of ShadowAssassin: relentless straight-line
 * frontline brawler with zero flanking/retreating, anti-flank spinning cleave, and
 * hyper-aggressive Epic Fight dual-hatchet combos (vanilla fallback otherwise).
 * Zero client imports — safe on dedicated server.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class GladiatorEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_FURY =
        SynchedEntityData.defineId(GladiatorEntity.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
        this.getDisplayName(),
        BossEvent.BossBarColor.RED,
        BossEvent.BossBarOverlay.NOTCHED_10
    );

    private int furyCd = 45;
    private int furyTicks = 0;

    private int chargeCd = 45;
    private int chargeTelegraphTicks = 0;

    private int backCleaveCd = 0;
    private int targetScanCd = 0;
    private int challengerLockTicks = 0;

    // Vanilla fallback melee state (unused when Epic Fight handles combat)
    private int vanillaAttackCd = 0;
    private int vanillaComboStep = 0;

    public GladiatorEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 50;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FURY, false);
    }

    public boolean isFuryActive() {
        return this.entityData.get(DATA_FURY);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 240.0)
            .add(Attributes.MOVEMENT_SPEED, 0.31)
            .add(Attributes.ATTACK_DAMAGE, 10.5)
            .add(Attributes.FOLLOW_RANGE, 32.0)
            .add(Attributes.ARMOR, 0.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.50);
    }

    private static boolean isEpicFightLoaded() {
        return ModList.get().isLoaded("epicfight");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new GladiatorBrawlerGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::isValidGladiatorTarget));
    }

    private void playEfAnim(int kind) {
        if (isEpicFightLoaded()) {
            com.swampwanderer.compat.EpicFightCompat.playGladiatorAnim(this, kind);
        }
    }

    private boolean isEfInAction() {
        return isEpicFightLoaded() && com.swampwanderer.compat.EpicFightCompat.isGladiatorInAction(this);
    }

    public boolean allowDirectMeleeAttack() {
        return this.chargeTelegraphTicks <= 0
            && this.getTarget() != null
            && this.isValidGladiatorTarget(this.getTarget());
    }

    private static Vec3 getHorizontalLook(LivingEntity entity) {
        Vec3 look = entity.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        return flat.lengthSqr() < 1.0e-4 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
    }

    private double dotFromMyLook(LivingEntity target) {
        Vec3 toTarget = new Vec3(target.getX() - this.getX(), 0.0, target.getZ() - this.getZ());
        if (toTarget.lengthSqr() < 1.0e-4) {
            return 1.0;
        }
        return toTarget.normalize().dot(getHorizontalLook(this));
    }

    private boolean isTargetBehindMe(LivingEntity target) {
        return this.dotFromMyLook(target) < -0.20;
    }

    private boolean isHeadOnClash(LivingEntity target) {
        return this.dotFromMyLook(target) > 0.45;
    }

    private boolean isValidGladiatorTarget(@Nullable LivingEntity entity) {
        if (entity == null || !entity.isAlive() || entity.isSpectator()) {
            return false;
        }
        if (entity instanceof Player player) {
            if (player.isCreative() || CoopDownedSystem.isDowned(player.getUUID())) {
                return false;
            }
        }
        return this.distanceToSqr(entity) <= 32.0 * 32.0;
    }

    private void faceTarget(LivingEntity target) {
        this.getLookControl().setLookAt(target, 180.0f, 30.0f);
        float yaw = (float) (Math.atan2(target.getZ() - this.getZ(), target.getX() - this.getX()) * (180.0 / Math.PI)) - 90.0f;
        this.setYRot(yaw);
        this.yHeadRot = yaw;
        this.yBodyRot = yaw;
    }

    private static ItemStack modItem(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, path)));
    }

    public void ensureGladiatorGearEquipped() {
        if (this.getMainHandItem().isEmpty()) {
            this.equipGladiatorGear();
        }
    }

    private void equipGladiatorGear() {
        this.setItemSlot(EquipmentSlot.HEAD, modItem("gladiator_t1_helmet"));
        this.setItemSlot(EquipmentSlot.CHEST, modItem("gladiator_t1_chestplate"));
        this.setItemSlot(EquipmentSlot.LEGS, modItem("gladiator_t1_leggings"));
        this.setItemSlot(EquipmentSlot.FEET, modItem("gladiator_t1_boots"));
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SwampWandererMod.GLADIATOR_HATCHETS.get()));
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(SwampWandererMod.GLADIATOR_HATCHETS.get()));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
    }

    @SubscribeEvent
    public static void onFuryDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getSource().getEntity() instanceof GladiatorEntity atk) {
            float dmg = event.getNewDamage();
            if (atk.furyTicks > 0) {
                dmg *= 1.15f;
            }
            if (atk.isHeadOnClash(event.getEntity())) {
                dmg *= 1.10f;
            }
            event.setNewDamage(dmg);
        }
        if (event.getEntity() instanceof GladiatorEntity vic && vic.furyTicks > 0) {
            event.setNewDamage(event.getNewDamage() * 1.10f);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt
            && !this.level().isClientSide
            && source.getEntity() instanceof Player attacker
            && this.isValidGladiatorTarget(attacker)
            && this.distanceTo(attacker) <= 6.5
            && !ClassActiveSkillsHandler.isMobTaunted(this.getUUID())) {
            // Immediately squares up against whoever challenges him in close melee
            this.setTarget(attacker);
            this.challengerLockTicks = 60;
            this.faceTarget(attacker);
        }
        return hurt;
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
        this.equipGladiatorGear();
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
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide && this.isAlive() && this.isFuryActive()) {
            if (this.random.nextInt(2) == 0) {
                this.level().addParticle(ParticleTypes.FLAME,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.7,
                    this.getY() + 0.3 + this.random.nextDouble() * 1.4,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.7,
                    0.0, 0.03, 0.0);
            }
            if (this.random.nextInt(5) == 0) {
                this.level().addParticle(ParticleTypes.CRIT,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.6,
                    this.getY() + 0.6 + this.random.nextDouble() * 1.0,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.6,
                    0.0, 0.05, 0.0);
            }
        }
    }

    private void updateGladiatorTarget(ServerLevel sl) {
        LivingEntity current = this.getTarget();
        boolean currentValid = this.isValidGladiatorTarget(current);
        if (ClassActiveSkillsHandler.isMobTaunted(this.getUUID())) {
            if (!currentValid) {
                this.setTarget(null);
            }
            return;
        }
        if (currentValid && (this.targetScanCd > 0 || this.challengerLockTicks > 0)) {
            return;
        }
        this.targetScanCd = 15;

        List<Player> candidates = sl.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(32.0), this::isValidGladiatorTarget);
        Player best = null;
        double bestScore = Double.MAX_VALUE;
        for (Player p : candidates) {
            double dist = this.distanceTo(p);
            double score = (dist < 4.5) ? (dist - p.getHealth() / 40.0) : dist;
            if (best == null || score < bestScore) {
                best = p;
                bestScore = score;
            }
        }

        if (best == null) {
            if (!currentValid) {
                this.setTarget(null);
            }
            return;
        }

        if (!currentValid) {
            this.setTarget(best);
        } else if (best != current && this.distanceTo(best) + 2.5 < this.distanceTo(current)) {
            this.setTarget(best);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / Math.max(1.0f, this.getMaxHealth()));
        this.ensureGladiatorGearEquipped();
        if (this.furyCd > 0) this.furyCd--;
        if (this.chargeCd > 0) this.chargeCd--;
        if (this.backCleaveCd > 0) this.backCleaveCd--;
        if (this.targetScanCd > 0) this.targetScanCd--;
        if (this.challengerLockTicks > 0) this.challengerLockTicks--;
        if (this.vanillaAttackCd > 0) this.vanillaAttackCd--;

        if (this.furyTicks > 0) {
            this.furyTicks--;
            if (this.furyTicks == 0) {
                this.entityData.set(DATA_FURY, false);
            }
        }

        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        this.updateGladiatorTarget(sl);
        LivingEntity target = this.getTarget();
        if (target == null || !this.isValidGladiatorTarget(target)) {
            this.chargeTelegraphTicks = 0;
            return;
        }

        double dist = this.distanceTo(target);
        boolean efLoaded = isEpicFightLoaded();

        // Active Arena Charge telegraph -> lunge + SWORD_DUAL_DASH
        if (this.chargeTelegraphTicks > 0) {
            this.chargeTelegraphTicks--;
            this.faceTarget(target);
            sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.6, this.getZ(), 5, 0.4, 0.4, 0.4, 0.04);
            sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.4, this.getZ(), 4, 0.35, 0.2, 0.35, 0.02);
            if (this.chargeTelegraphTicks == 0) {
                this.executeArenaCharge(sl, target, efLoaded);
            }
            return;
        }

        // Move 1: Fury Flurry («Шквал Люті») — +15% outgoing dmg, +10% incoming dmg, Speed I for 6s
        if (this.furyCd <= 0 && this.furyTicks <= 0 && dist <= 16.0) {
            this.furyCd = (this.getHealth() <= this.getMaxHealth() * 0.5f) ? 130 : 180;
            this.furyTicks = 120;
            this.entityData.set(DATA_FURY, true);
            this.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 0, false, false, false));
            sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 1.0, this.getZ(), 24, 0.65, 0.65, 0.65, 0.06);
            sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.0, this.getZ(), 16, 0.55, 0.55, 0.55, 0.12);
            sl.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.9, this.getZ(), 6, 0.4, 0.4, 0.4, 0.04);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.85f, 1.15f);
            return;
        }

        // Move 2: Anti-Flank Spinning Cleave («Відсіч») — snaps around and smashes anyone trying to backstab
        if (this.backCleaveCd <= 0 && dist <= 3.8 && this.isTargetBehindMe(target)) {
            this.backCleaveCd = 70;
            this.faceTarget(target);
            for (int i = 0; i < 8; i++) {
                double ang = (Math.PI * 2.0 * i) / 8.0;
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    this.getX() + Math.cos(ang) * 1.6,
                    this.getY() + 1.0,
                    this.getZ() + Math.sin(ang) * 1.6,
                    1, 0.0, 0.0, 0.0, 0.0);
                sl.sendParticles(ParticleTypes.FLAME,
                    this.getX() + Math.cos(ang) * 1.5,
                    this.getY() + 0.8,
                    this.getZ() + Math.sin(ang) * 1.5,
                    2, 0.15, 0.15, 0.15, 0.03);
            }
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.1f, 0.75f);
            if (efLoaded) {
                this.playEfAnim(2);
            } else {
                float baseDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
                List<LivingEntity> nearby = sl.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(3.5),
                    e -> e != this && this.isValidGladiatorTarget(e));
                for (LivingEntity e : nearby) {
                    if (this.distanceTo(e) <= 3.5) {
                        e.hurt(this.damageSources().mobAttack(this), baseDmg * 1.15f);
                        Vec3 push = new Vec3(e.getX() - this.getX(), 0.0, e.getZ() - this.getZ());
                        if (push.lengthSqr() > 1.0e-4) {
                            push = push.normalize().scale(0.55);
                            e.push(push.x, 0.18, push.z);
                            e.hurtMarked = true;
                        }
                    }
                }
            }
            return;
        }

        // Move 3: Relentless Arena Charge («Ривок Арени») — punishes kiting immediately
        if (this.chargeCd <= 0 && dist >= 3.8 && dist <= 16.0) {
            this.chargeCd = (this.furyTicks > 0) ? 60 : 85;
            this.chargeTelegraphTicks = 8;
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 0.9f, 0.75f);
            return;
        }

        // Vanilla fallback direct melee (fast relentless dual-hatchet combo)
        if (!efLoaded && this.vanillaAttackCd <= 0 && dist <= 2.7) {
            boolean heavy = (this.vanillaComboStep % 3 == 2);
            InteractionHand hand = (this.vanillaComboStep % 2 == 0) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            this.vanillaComboStep++;
            this.vanillaAttackCd = (this.furyTicks > 0) ? 10 : 13;
            this.faceTarget(target);
            this.swing(hand, true);
            float baseDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
            target.hurt(this.damageSources().mobAttack(this), heavy ? baseDmg * 1.20f : baseDmg);
            if (heavy) {
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                sl.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 6, 0.25, 0.25, 0.25, 0.03);
            }
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.85f, heavy ? 0.75f : 1.05f);
        }
    }

    private void executeArenaCharge(ServerLevel sl, LivingEntity target, boolean efLoaded) {
        Vec3 diff = target.position().subtract(this.position());
        Vec3 flat = new Vec3(diff.x, 0.0, diff.z);
        if (flat.lengthSqr() < 1.0e-4) {
            flat = new Vec3(1.0, 0.0, 0.0);
        } else {
            flat = flat.normalize();
        }
        this.faceTarget(target);
        this.setDeltaMovement(flat.scale(1.28).add(0.0, 0.22, 0.0));
        this.hurtMarked = true;
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 10, 0.4, 0.2, 0.4, 0.03);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
            SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.95f, 0.85f);
        if (efLoaded) {
            this.playEfAnim(0);
        } else {
            this.swing(InteractionHand.MAIN_HAND, true);
            if (this.distanceTo(target) <= 3.0) {
                float baseDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
                target.hurt(this.damageSources().mobAttack(this), baseDmg * 1.20f);
                target.push(flat.x * 0.65, 0.20, flat.z * 0.65);
                target.hurtMarked = true;
            }
        }
    }

    /**
     * Extends Goal directly (not MeleeAttackGoal) so Epic Fight's MobPatch.selectGoalToRemove() keeps it alive.
     * Strict straight-line frontal pursuit: zero orbiting, zero flanking, zero retreating.
     */
    private static final class GladiatorBrawlerGoal extends Goal {
        private final GladiatorEntity mob;
        private int repathTimer = 0;

        private GladiatorBrawlerGoal(GladiatorEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.mob.isValidGladiatorTarget(this.mob.getTarget());
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void start() {
            this.repathTimer = 0;
        }

        @Override
        public void stop() {
            this.mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null) {
                return;
            }
            this.mob.getLookControl().setLookAt(target, 45.0f, 45.0f);

            if (this.mob.chargeTelegraphTicks > 0 || this.mob.isEfInAction()) {
                this.mob.getNavigation().stop();
                return;
            }

            if (this.repathTimer > 0) {
                this.repathTimer--;
                return;
            }
            this.repathTimer = 3;

            double speed = this.mob.isFuryActive() ? 1.34 : 1.22;
            this.mob.getNavigation().moveTo(target, speed);
        }
    }
}
