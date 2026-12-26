package com.swampwanderer.entity;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.classes.ClassActiveSkillsHandler;
import com.swampwanderer.combat.CoopDownedSystem;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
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
 * Shadow Assassin mid-game humanoid miniboss wearing Shadow Assassin Tier I armor
 * and dual Shadow Twin Tanto blades. Avoids prolonged brawls and slips into stealth
 * or shadow-step vanish (0.5s–1.5s) at 5+ blocks, while fighting back fiercely with
 * twin blades and dodges whenever forced into close melee.
 * Zero client imports — safe on dedicated server.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class ShadowAssassinEntity extends Monster {
    private static final double STEALTH_MIN_DIST = 5.0;

    private static final EntityDataAccessor<Boolean> DATA_STEP_VANISHED =
        SynchedEntityData.defineId(ShadowAssassinEntity.class, EntityDataSerializers.BOOLEAN);

    private enum AssassinState {
        FLANK_ORBIT,
        STEALTH_STALK,
        BRIEF_MELEE,
        DISENGAGE
    }

    private final ServerBossEvent bossEvent = new ServerBossEvent(
        this.getDisplayName(),
        BossEvent.BossBarColor.PURPLE,
        BossEvent.BossBarOverlay.NOTCHED_10
    );

    private AssassinState state = AssassinState.FLANK_ORBIT;

    private int blindSpotCd = 60;
    private int retargetStealthCd = 0;
    private int smokeTicks = 0;
    private boolean ambushReady = false;
    private int ambushGraceTicks = 0;

    private int shadowStepCd = 55;
    private int stepVanishTicks = 0;
    private boolean silentStealthStep = false;

    private int evadeCd = 0;
    private int meleeBudgetTicks = 0;
    private int meleeHitsDealt = 0;
    private int meleeHitsTaken = 0;
    private int disengageTicks = 0;
    private int flankSign = 1;
    private int flankFlipTimer = 70;
    private int targetScanCd = 0;
    private int stuckTicks = 0;

    // Vanilla fallback melee/flurry state (unused when Epic Fight handles combat)
    private int flurryCd = 45;
    private int flurryHitsLeft = 0;
    private int flurryTickDelay = 0;
    private int vanillaAttackCd = 0;

    public ShadowAssassinEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 45;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STEP_VANISHED, false);
    }

    public boolean isStepVanished() {
        return this.entityData.get(DATA_STEP_VANISHED);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 200.0)
            .add(Attributes.MOVEMENT_SPEED, 0.34)
            .add(Attributes.ATTACK_DAMAGE, 9.0)
            .add(Attributes.FOLLOW_RANGE, 32.0)
            .add(Attributes.ARMOR, 0.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.35);
    }

    private static boolean isEpicFightLoaded() {
        return ModList.get().isLoaded("epicfight");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new AssassinTacticalGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::isValidAssassinTarget));
    }

    private void playEfAnim(int kind) {
        if (isEpicFightLoaded()) {
            com.swampwanderer.compat.EpicFightCompat.playShadowAssassinAnim(this, kind);
        }
    }

    private boolean isEfInAction() {
        return isEpicFightLoaded() && com.swampwanderer.compat.EpicFightCompat.isShadowAssassinInAction(this);
    }

    public boolean allowDirectMeleeAttack() {
        LivingEntity target = this.getTarget();
        if (target == null || this.smokeTicks > 0 || this.stepVanishTicks > 0 || this.disengageTicks > 0) {
            return false;
        }
        if (this.state == AssassinState.BRIEF_MELEE) {
            return true;
        }
        return this.state == AssassinState.FLANK_ORBIT && this.distanceTo(target) <= 3.5;
    }

    private static Vec3 getHorizontalLook(LivingEntity entity) {
        Vec3 look = entity.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        return flat.lengthSqr() < 1.0e-4 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
    }

    private double targetDotFromMe(LivingEntity target) {
        Vec3 toMe = new Vec3(this.getX() - target.getX(), 0.0, this.getZ() - target.getZ());
        if (toMe.lengthSqr() < 1.0e-4) {
            return 0.0;
        }
        return toMe.normalize().dot(getHorizontalLook(target));
    }

    public boolean isBehindTarget(@Nullable LivingEntity target) {
        return target != null && this.targetDotFromMe(target) < -0.25;
    }

    private boolean isTargetFacingMe(LivingEntity target) {
        return this.targetDotFromMe(target) > 0.50;
    }

    private boolean isValidAssassinTarget(@Nullable LivingEntity entity) {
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

    public void ensureShadowGearEquipped() {
        if (this.getMainHandItem().isEmpty()) {
            this.equipShadowGear();
        }
    }

    private void equipShadowGear() {
        this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SwampWandererMod.SHADOW_ASSASSIN_T1_HELMET.get()));
        this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SwampWandererMod.SHADOW_ASSASSIN_T1_CHESTPLATE.get()));
        this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SwampWandererMod.SHADOW_ASSASSIN_T1_LEGGINGS.get()));
        this.setItemSlot(EquipmentSlot.FEET, new ItemStack(SwampWandererMod.SHADOW_ASSASSIN_T1_BOOTS.get()));
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SwampWandererMod.SHADOW_TANTO.get()));
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(SwampWandererMod.SHADOW_TANTO.get()));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
    }

    private void onDealtMeleeHit() {
        if (this.state == AssassinState.BRIEF_MELEE) {
            this.meleeHitsDealt++;
        }
    }

    /**
     * Consumes the active Blind Spot ambush buff once, playing smoke/crit VFX & SFX.
     * Used by LivingDamageEvent.Pre so both Epic Fight collider hits and vanilla hits get the ambush bonus.
     */
    public boolean consumeAmbushBonus(LivingEntity target) {
        if (!this.ambushReady) {
            return false;
        }
        this.ambushReady = false;
        this.ambushGraceTicks = 0;
        this.smokeTicks = 0;
        this.removeEffect(MobEffects.INVISIBILITY);
        if (this.level() instanceof ServerLevel sl && target != null) {
            sl.sendParticles(ParticleTypes.WITCH, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 16, 0.4, 0.4, 0.4, 0.12);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.9, this.getZ(), 12, 0.5, 0.5, 0.5, 0.03);
            sl.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.0f, 1.2f);
        }
        return true;
    }

    @SubscribeEvent
    public static void onAmbushDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getSource().getEntity() instanceof ShadowAssassinEntity sa) {
            sa.onDealtMeleeHit();
            boolean behind = sa.isBehindTarget(event.getEntity());
            if (sa.consumeAmbushBonus(event.getEntity())) {
                event.setNewDamage(event.getNewDamage() * (behind ? 1.45f : 1.25f));
            } else if (behind) {
                event.setNewDamage(event.getNewDamage() * 1.20f);
                if (event.getEntity().level() instanceof ServerLevel sl) {
                    LivingEntity target = event.getEntity();
                    sl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 6, 0.25, 0.25, 0.25, 0.08);
                }
            }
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
        this.equipShadowGear();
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
    public boolean isPushable() {
        return !this.isStepVanished() && super.isPushable();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide && this.isAlive()) {
            if (this.isStepVanished()) {
                return;
            }
            if (this.isInvisible()) {
                this.level().addParticle(ParticleTypes.SMOKE,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.6,
                    this.getY() + 0.3 + this.random.nextDouble() * 1.2,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.6,
                    0.0, 0.02, 0.0);
            } else if (this.random.nextInt(4) == 0) {
                this.level().addParticle(ParticleTypes.PORTAL,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.5,
                    this.getY() + 0.2 + this.random.nextDouble() * 1.4,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.5,
                    0.0, 0.0, 0.0);
            }
        }
    }

    private void updateAssassinTarget(ServerLevel sl) {
        LivingEntity current = this.getTarget();
        boolean currentValid = this.isValidAssassinTarget(current);
        if (ClassActiveSkillsHandler.isMobTaunted(this.getUUID())) {
            if (!currentValid) {
                this.setTarget(null);
            }
            return;
        }
        if (currentValid && this.targetScanCd > 0) {
            return;
        }
        this.targetScanCd = 15;

        List<Player> candidates = sl.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(32.0), this::isValidAssassinTarget);
        Player best = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (Player p : candidates) {
            if (best == null) {
                best = p;
                bestDistSqr = this.distanceToSqr(p);
                continue;
            }
            float hpDiff = p.getHealth() - best.getHealth();
            double d2 = this.distanceToSqr(p);
            if (hpDiff < -1.5f || (Math.abs(hpDiff) <= 1.5f && d2 < bestDistSqr)) {
                best = p;
                bestDistSqr = d2;
            }
        }

        if (best == null) {
            if (!currentValid) {
                this.setTarget(null);
            }
            return;
        }

        double distToBest = this.distanceTo(best);
        if (!currentValid) {
            this.setTarget(best);
            if (this.blindSpotCd <= 0 && distToBest >= STEALTH_MIN_DIST && distToBest <= 22.0) {
                this.enterStealthStalk(sl, best, false);
            }
        } else if (best != current && best.getHealth() + 1.0f < current.getHealth()) {
            this.setTarget(best);
            if (this.smokeTicks <= 0 && this.stepVanishTicks <= 0 && this.retargetStealthCd <= 0 && distToBest >= STEALTH_MIN_DIST) {
                this.enterStealthStalk(sl, best, true);
            } else if (this.state == AssassinState.STEALTH_STALK) {
                this.smokeTicks = Math.max(this.smokeTicks, 45);
                this.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, this.smokeTicks, 0, false, false, false));
            }
        }
    }

    private void enterStealthStalk(ServerLevel sl, LivingEntity target, boolean retarget) {
        this.state = AssassinState.STEALTH_STALK;
        this.smokeTicks = 75;
        this.ambushReady = true;
        this.ambushGraceTicks = 0;
        this.silentStealthStep = false;
        this.flurryHitsLeft = 0;
        this.disengageTicks = 0;
        this.stuckTicks = 0;
        if (retarget) {
            this.retargetStealthCd = 90;
        } else {
            this.blindSpotCd = 130;
        }
        this.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 75, 0, false, false, false));
        this.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 85, 1, false, false, false));
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.9, this.getZ(), 24, 0.7, 0.6, 0.7, 0.03);
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.8, this.getZ(), 10, 0.5, 0.5, 0.5, 0.02);
        sl.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 16, 0.6, 0.6, 0.6, 0.4);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
            SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.8f, 0.65f);
    }

    private void startShadowStepVanish(ServerLevel sl, boolean fromStealth) {
        this.shadowStepCd = 115;
        this.stepVanishTicks = 10 + this.random.nextInt(21); // 0.5s – 1.5s random vanish
        this.silentStealthStep = fromStealth;
        this.flurryHitsLeft = 0;
        this.disengageTicks = 0;
        this.stuckTicks = 0;
        this.entityData.set(DATA_STEP_VANISHED, true);
        this.setInvisible(true);
        this.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, this.stepVanishTicks + 5, 0, false, false, false));
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.9, this.getZ(), 18, 0.45, 0.55, 0.45, 0.03);
        sl.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 14, 0.4, 0.5, 0.4, 0.35);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
            SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.7f, 0.8f);
    }

    private void clearStepVanish() {
        this.stepVanishTicks = 0;
        this.silentStealthStep = false;
        this.entityData.set(DATA_STEP_VANISHED, false);
        this.removeEffect(MobEffects.INVISIBILITY);
        this.setInvisible(false);
    }

    private void performCombatEvade(ServerLevel sl, LivingEntity target, boolean efLoaded) {
        if (this.evadeCd > 0) {
            return;
        }
        this.evadeCd = 45;
        this.flankSign = -this.flankSign;
        this.faceTarget(target);
        double dist = this.distanceTo(target);
        int kind = (dist < 2.8) ? 2 : (this.flankSign > 0 ? 3 : 4);
        if (efLoaded) {
            this.playEfAnim(kind);
        } else {
            Vec3 away = new Vec3(this.getX() - target.getX(), 0.0, this.getZ() - target.getZ());
            if (away.lengthSqr() < 1.0e-4) {
                away = getHorizontalLook(target).scale(-1.0);
            } else {
                away = away.normalize();
            }
            Vec3 side = new Vec3(-away.z * this.flankSign, 0.0, away.x * this.flankSign);
            Vec3 impulse = away.add(side.scale(0.8)).normalize().scale(0.55);
            this.setDeltaMovement(impulse.x, Math.max(this.getDeltaMovement().y, 0.14), impulse.z);
            this.hasImpulse = true;
        }
        sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.7, this.getZ(), 7, 0.3, 0.3, 0.3, 0.02);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
            SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.6f, 0.9f);
    }

    private void startDisengage(ServerLevel sl, LivingEntity target, boolean efLoaded, boolean playEvadeStep) {
        this.state = AssassinState.DISENGAGE;
        this.disengageTicks = 18;
        this.flurryHitsLeft = 0;
        if (playEvadeStep) {
            this.performCombatEvade(sl, target, efLoaded);
        }
    }

    private void performAmbushStrike(ServerLevel sl, LivingEntity target, boolean efLoaded) {
        boolean behind = this.isBehindTarget(target);
        this.smokeTicks = 0;
        this.blindSpotCd = Math.max(this.blindSpotCd, 130);
        this.removeEffect(MobEffects.INVISIBILITY);
        this.setInvisible(false);
        this.ambushReady = true;
        this.ambushGraceTicks = 22;
        this.faceTarget(target);

        sl.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.9, this.getZ(), 14, 0.45, 0.5, 0.45, 0.03);
        sl.sendParticles(ParticleTypes.PORTAL, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 12, 0.35, 0.4, 0.35, 0.25);

        if (efLoaded) {
            this.playEfAnim(behind ? 1 : 0);
        } else {
            this.performVanillaAmbushStrike(sl, target);
        }

        // Brief follow-up window after ambush before disengaging
        this.enterBriefMelee(22);
        this.meleeHitsDealt = 1;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / Math.max(1.0f, this.getMaxHealth()));
        this.ensureShadowGearEquipped();

        if (this.blindSpotCd > 0) this.blindSpotCd--;
        if (this.retargetStealthCd > 0) this.retargetStealthCd--;
        if (this.shadowStepCd > 0) this.shadowStepCd--;
        if (this.evadeCd > 0) this.evadeCd--;
        if (this.flurryCd > 0) this.flurryCd--;
        if (this.vanillaAttackCd > 0) this.vanillaAttackCd--;
        if (this.targetScanCd > 0) this.targetScanCd--;

        if (this.ambushGraceTicks > 0) {
            this.ambushGraceTicks--;
            if (this.ambushGraceTicks == 0 && this.smokeTicks <= 0) {
                this.ambushReady = false;
            }
        }

        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        this.updateAssassinTarget(sl);
        LivingEntity target = this.getTarget();
        if (target == null || !this.isValidAssassinTarget(target)) {
            if (this.stepVanishTicks > 0) {
                this.clearStepVanish();
            }
            this.state = AssassinState.FLANK_ORBIT;
            this.flurryHitsLeft = 0;
            this.disengageTicks = 0;
            return;
        }

        double dist = this.distanceTo(target);
        boolean efLoaded = isEpicFightLoaded();

        // Active Shadow Step vanish (0.5s – 1.5s) -> zero particles until reappearing behind target
        if (this.stepVanishTicks > 0) {
            this.getNavigation().stop();
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            this.stepVanishTicks--;
            if (this.stepVanishTicks == 0) {
                boolean fromStealth = this.silentStealthStep;
                this.clearStepVanish();
                this.executeShadowStep(sl, target, efLoaded, fromStealth);
            }
            return;
        }

        switch (this.state) {
            case STEALTH_STALK -> tickStealthStalk(sl, target, dist, efLoaded);
            case FLANK_ORBIT -> tickFlankOrbit(sl, target, dist, efLoaded);
            case BRIEF_MELEE -> tickBriefMelee(sl, target, dist, efLoaded);
            case DISENGAGE -> tickDisengage(sl, target, dist);
        }
    }

    private void tickStealthStalk(ServerLevel sl, LivingEntity target, double dist, boolean efLoaded) {
        if (this.smokeTicks > 0) {
            this.smokeTicks--;
            if (!this.hasEffect(MobEffects.INVISIBILITY) && this.smokeTicks > 0) {
                this.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, this.smokeTicks, 0, false, false, false));
            }
        }

        // Priority 1: Strike immediately when behind target
        if (dist <= 2.7 && this.isBehindTarget(target)) {
            this.performAmbushStrike(sl, target, efLoaded);
            return;
        }
        // Fallback: avoid wasting stealth if target keeps back to a wall
        if (this.smokeTicks <= 6 && dist <= 2.9) {
            this.performAmbushStrike(sl, target, efLoaded);
            return;
        }
        // Stealth Shadow Step vanish assist when far or stuck while invisible
        if (this.smokeTicks > 15 && this.smokeTicks < 60 && this.shadowStepCd <= 0 && (dist >= 7.0 || this.stuckTicks >= 18)) {
            this.startShadowStepVanish(sl, true);
            return;
        }
        if (this.smokeTicks <= 0) {
            this.removeEffect(MobEffects.INVISIBILITY);
            this.ambushReady = false;
            this.blindSpotCd = Math.max(this.blindSpotCd, 130);
            this.state = AssassinState.FLANK_ORBIT;
        }
    }

    private void tickFlankOrbit(ServerLevel sl, LivingEntity target, double dist, boolean efLoaded) {
        this.flankFlipTimer--;
        if (this.flankFlipTimer <= 0) {
            this.flankSign = -this.flankSign;
            this.flankFlipTimer = 60 + this.random.nextInt(40);
        }

        // Only go invisible at 5+ blocks distance
        if (dist >= STEALTH_MIN_DIST) {
            if (this.blindSpotCd <= 0 && dist <= 22.0) {
                this.enterStealthStalk(sl, target, false);
                return;
            }
            if (this.shadowStepCd <= 0 && dist <= 18.0) {
                this.startShadowStepVanish(sl, false);
                return;
            }
        }

        // Forced close-range melee: accept the fight with blades + occasional dodge
        if (dist <= 3.6) {
            if (this.isTargetFacingMe(target) && this.evadeCd <= 0 && this.random.nextFloat() < 0.40f) {
                this.performCombatEvade(sl, target, efLoaded);
                this.enterBriefMelee(38);
                return;
            }
            this.enterBriefMelee(45);
            return;
        }

        // Opportunistic flank/backstab punish
        if (dist <= 4.0 && !this.isTargetFacingMe(target)) {
            this.enterBriefMelee(36);
        }
    }

    private void enterBriefMelee(int budgetTicks) {
        this.state = AssassinState.BRIEF_MELEE;
        this.meleeBudgetTicks = budgetTicks;
        this.meleeHitsDealt = 0;
        this.meleeHitsTaken = 0;
    }

    private void tickBriefMelee(ServerLevel sl, LivingEntity target, double dist, boolean efLoaded) {
        this.meleeBudgetTicks--;

        // Vanilla fallback flurry / timed strike when Epic Fight is absent
        if (!efLoaded) {
            if (this.flurryHitsLeft > 0) {
                if (this.flurryTickDelay > 0) {
                    this.flurryTickDelay--;
                } else {
                    this.flurryTickDelay = 5;
                    InteractionHand hand = (this.flurryHitsLeft % 2 == 1) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                    this.swing(hand, true);
                    if (dist <= 2.6) {
                        this.faceTarget(target);
                        float baseDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
                        target.invulnerableTime = 0;
                        target.hurt(this.damageSources().mobAttack(this), baseDmg * 0.65f);
                        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                        sl.sendParticles(ParticleTypes.SMOKE, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 5, 0.25, 0.25, 0.25, 0.03);
                    }
                    sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.85f, 1.35f);
                    this.flurryHitsLeft--;
                }
            } else if (this.flurryCd <= 0 && dist <= 2.5) {
                this.flurryCd = 75;
                this.flurryHitsLeft = 3;
                this.flurryTickDelay = 0;
            } else if (this.vanillaAttackCd <= 0 && dist <= 2.7) {
                this.vanillaAttackCd = 11;
                this.swing(InteractionHand.MAIN_HAND, true);
                this.doHurtTarget(target);
            }
        }

        // Dodge mid-skirmish if hit up close
        if (this.meleeHitsTaken >= 1 && this.evadeCd <= 0 && dist <= 3.5) {
            this.performCombatEvade(sl, target, efLoaded);
        }

        // Exit skirmish and try to open 5+ blocks for stealth/teleport
        boolean shouldLeave = this.meleeBudgetTicks <= 0
            || this.meleeHitsDealt >= 3
            || this.meleeHitsTaken >= 2;
        if (shouldLeave) {
            this.flurryHitsLeft = 0;
            if (dist >= STEALTH_MIN_DIST && this.blindSpotCd <= 0) {
                this.enterStealthStalk(sl, target, false);
            } else {
                this.startDisengage(sl, target, efLoaded, true);
            }
        }
    }

    private void tickDisengage(ServerLevel sl, LivingEntity target, double dist) {
        this.disengageTicks--;
        if (this.blindSpotCd <= 0 && dist >= STEALTH_MIN_DIST) {
            this.enterStealthStalk(sl, target, false);
            return;
        }
        if (this.disengageTicks <= 0) {
            this.flankSign = -this.flankSign;
            if (this.blindSpotCd <= 0 && dist >= STEALTH_MIN_DIST) {
                this.enterStealthStalk(sl, target, false);
            } else {
                this.state = AssassinState.FLANK_ORBIT;
            }
        }
    }

    private void executeShadowStep(ServerLevel sl, LivingEntity target, boolean efLoaded, boolean fromStealth) {
        Vec3 flat = getHorizontalLook(target);
        Vec3 side = new Vec3(-flat.z, 0.0, flat.x);
        Vec3 destBase = target.position().subtract(flat.scale(1.5));
        Vec3 oldPos = this.position();
        int[] dyOrder = {0, 1, -1, 2};
        double[] sideOffsets = {0.0, 0.85, -0.85};

        for (double sOff : sideOffsets) {
            for (int dy : dyOrder) {
                double cx = destBase.x + side.x * sOff;
                double cy = destBase.y + dy;
                double cz = destBase.z + side.z * sOff;
                if (sl.noCollision(this, this.getBoundingBox().move(cx - oldPos.x, cy - oldPos.y, cz - oldPos.z))) {
                    this.teleportTo(cx, cy, cz);
                    this.faceTarget(target);
                    this.ambushReady = true;
                    this.ambushGraceTicks = 20;
                    sl.sendParticles(ParticleTypes.LARGE_SMOKE, cx, cy + 0.9, cz, 14, 0.4, 0.5, 0.4, 0.02);
                    sl.sendParticles(ParticleTypes.PORTAL, cx, cy + 1.0, cz, 20, 0.5, 0.6, 0.5, 0.4);
                    sl.playSound(null, cx, cy, cz, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.85f, 1.15f);

                    if (fromStealth) {
                        this.performAmbushStrike(sl, target, efLoaded);
                    } else {
                        if (efLoaded) {
                            this.playEfAnim(0);
                        } else {
                            this.swing(InteractionHand.MAIN_HAND, true);
                            if (this.distanceTo(target) <= 2.5) {
                                float baseDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
                                target.hurt(this.damageSources().mobAttack(this), baseDmg * 1.1f);
                                sl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
                            }
                        }
                        this.enterBriefMelee(28);
                    }
                    return;
                }
            }
        }
    }

    private void performVanillaAmbushStrike(ServerLevel sl, LivingEntity target) {
        this.swing(InteractionHand.MAIN_HAND, true);
        float baseDmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        // LivingDamageEvent.Pre applies the stealth/backstab multiplier and VFX/SFX
        target.hurt(this.damageSources().mobAttack(this), baseDmg);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return super.doHurtTarget(target);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.stepVanishTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (!hurt) {
            return false;
        }
        if (this.ambushReady && this.smokeTicks > 0 && this.random.nextFloat() < 0.35f) {
            this.removeEffect(MobEffects.INVISIBILITY);
            this.smokeTicks = 0;
            this.ambushReady = false;
            this.state = AssassinState.FLANK_ORBIT;
        }
        if (this.state == AssassinState.BRIEF_MELEE) {
            this.meleeHitsTaken++;
        } else if ((this.state == AssassinState.FLANK_ORBIT || this.state == AssassinState.DISENGAGE)
            && source.getEntity() instanceof LivingEntity attacker
            && this.distanceTo(attacker) <= 4.2
            && this.level() instanceof ServerLevel sl) {
            if (this.evadeCd <= 0) {
                this.performCombatEvade(sl, attacker, isEpicFightLoaded());
            }
            if (this.state == AssassinState.FLANK_ORBIT) {
                this.enterBriefMelee(40);
            }
        }
        return true;
    }

    /**
     * Extends Goal directly (not MeleeAttackGoal) so Epic Fight's MobPatch.selectGoalToRemove() keeps it alive.
     */
    private static final class AssassinTacticalGoal extends Goal {
        private final ShadowAssassinEntity mob;
        private int repathTimer = 0;

        private AssassinTacticalGoal(ShadowAssassinEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.mob.isValidAssassinTarget(this.mob.getTarget());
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
            this.mob.stuckTicks = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null) {
                return;
            }
            this.mob.getLookControl().setLookAt(target, 30.0f, 30.0f);

            if (this.mob.stepVanishTicks > 0 || this.mob.isEfInAction()) {
                this.mob.getNavigation().stop();
                return;
            }

            if (this.repathTimer > 0) {
                this.repathTimer--;
                return;
            }
            this.repathTimer = 3;

            Vec3 targetPos = target.position();
            Vec3 fwd = getHorizontalLook(target);
            Vec3 toMe = new Vec3(this.mob.getX() - targetPos.x, 0.0, this.mob.getZ() - targetPos.z);
            Vec3 toMeNorm = toMe.lengthSqr() < 1.0e-4 ? fwd.scale(-1.0) : toMe.normalize();
            Vec3 side = new Vec3(-fwd.z * this.mob.flankSign, 0.0, fwd.x * this.mob.flankSign);
            double dist = this.mob.distanceTo(target);

            Vec3 dest;
            double speed;
            switch (this.mob.state) {
                case STEALTH_STALK -> {
                    speed = 1.32;
                    double dot = toMeNorm.dot(fwd);
                    if (dot > 0.15) {
                        dest = targetPos.add(side.scale(3.8)).subtract(fwd.scale(1.0));
                    } else {
                        dest = targetPos.subtract(fwd.scale(1.55));
                    }
                }
                case FLANK_ORBIT -> {
                    if (dist <= 3.6) {
                        speed = 1.24;
                        dest = targetPos.subtract(fwd.scale(0.5));
                    } else {
                        speed = 1.18;
                        Vec3 tangent = new Vec3(-toMeNorm.z * this.mob.flankSign, 0.0, toMeNorm.x * this.mob.flankSign);
                        Vec3 goalDir = toMeNorm.scale(0.45).add(tangent.scale(0.70)).subtract(fwd.scale(0.45));
                        if (goalDir.lengthSqr() < 1.0e-4) {
                            goalDir = tangent;
                        }
                        dest = targetPos.add(goalDir.normalize().scale(5.4));
                    }
                }
                case BRIEF_MELEE -> {
                    speed = 1.26;
                    dest = targetPos.subtract(fwd.scale(0.4));
                }
                case DISENGAGE -> {
                    speed = 1.28;
                    Vec3 evadeSide = new Vec3(-toMeNorm.z * this.mob.flankSign, 0.0, toMeNorm.x * this.mob.flankSign);
                    dest = this.mob.position().add(toMeNorm.scale(5.2)).add(evadeSide.scale(2.2));
                }
                default -> {
                    speed = 1.1;
                    dest = targetPos;
                }
            }

            boolean started = this.mob.getNavigation().moveTo(dest.x, targetPos.y, dest.z, speed);
            double distToDestSqr = this.mob.position().distanceToSqr(dest.x, this.mob.getY(), dest.z);
            if ((!started || this.mob.getNavigation().isDone()) && distToDestSqr > 4.0) {
                this.mob.stuckTicks += 3;
                if (this.mob.stuckTicks >= 12) {
                    this.mob.flankSign = -this.mob.flankSign;
                    this.mob.stuckTicks = 0;
                }
            } else {
                this.mob.stuckTicks = 0;
            }
        }
    }
}
