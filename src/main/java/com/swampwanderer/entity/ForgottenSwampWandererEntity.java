package com.swampwanderer.entity;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import com.swampwanderer.entity.boss.BossAbilityExecutor;
import com.swampwanderer.entity.boss.BossCombatUtils;
import com.swampwanderer.entity.boss.BossSkill;
import com.swampwanderer.entity.boss.BossSkillScheduler;
import com.swampwanderer.entity.boss.BossTwinComboHandler;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class ForgottenSwampWandererEntity extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Boolean> PHASE2 = SynchedEntityData.defineId(ForgottenSwampWandererEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> ACTIVE_ANIM = SynchedEntityData.defineId(ForgottenSwampWandererEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ANIM_SEQ = SynchedEntityData.defineId(ForgottenSwampWandererEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ACTIVE_ANIM_SPEED = SynchedEntityData.defineId(ForgottenSwampWandererEntity.class, EntityDataSerializers.FLOAT);

    private static final ResourceLocation PHASE2_SPEED_ID = ResourceLocation.fromNamespaceAndPath("swampwanderer", "phase2_speed");
    private static final ResourceLocation PHASE2_DAMAGE_ID = ResourceLocation.fromNamespaceAndPath("swampwanderer", "phase2_damage");
    private static final ResourceLocation FIRE_FRENZY_SPEED_ID = ResourceLocation.fromNamespaceAndPath("swampwanderer", "fire_frenzy_speed");
    private static final ResourceLocation MIRE_SPEED_ID = ResourceLocation.fromNamespaceAndPath("swampwanderer", "mire_zone_speed");

    public static final DustParticleOptions CRIMSON_GLINT = new DustParticleOptions(new Vector3f(0.56f, 0.26f, 0.35f), 1.2f);
    public static final DustParticleOptions AMBER_GLINT = new DustParticleOptions(new Vector3f(0.64f, 0.48f, 0.19f), 1.2f);
    public static final DustParticleOptions SAKURA_PETAL = new DustParticleOptions(new Vector3f(0.92f, 0.45f, 0.65f), 1.3f);
    public static final DustParticleOptions BOG_SPORE = new DustParticleOptions(new Vector3f(0.18f, 0.42f, 0.16f), 1.4f);
    public static final DustParticleOptions ROOT_BROWN = new DustParticleOptions(new Vector3f(0.36f, 0.24f, 0.14f), 1.25f);

    private static final int DEATH_ANIM_TICKS = 114;
    private static final RawAnimation IDLE_P1_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation IDLE_P2_ANIM = RawAnimation.begin().thenLoop("idle_phase2");
    private static final RawAnimation WALK_P1_ANIM = RawAnimation.begin().thenLoop("walk_phase1");
    private static final RawAnimation RUN_P2_ANIM = RawAnimation.begin().thenLoop("run_phase2");
    private static final RawAnimation AMBIENT_SWAY_ANIM = RawAnimation.begin().thenLoop("ambient_sway");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
        Component.translatable("entity.swampwanderer.forgotten_swamp_wanderer"),
        BossEvent.BossBarColor.PURPLE,
        BossEvent.BossBarOverlay.NOTCHED_6
    );

    private final BossSkillScheduler scheduler = new BossSkillScheduler(this);
    private final BossTwinComboHandler comboHandler = new BossTwinComboHandler(this, this.scheduler);
    private final BossAbilityExecutor abilityExecutor = new BossAbilityExecutor(this, this.scheduler, this.comboHandler);

    private BossSkill currentSkill = null;
    private int activeAbilityTicks = 0;
    public boolean abilityExecuted = false;

    public Player sakuraPreviewTarget = null;
    private int phase2TransitionTicks = 0;
    private int elevatedTicks = 0;
    private boolean wasOnFire = false;
    private boolean lastClawLeft = false;
    private boolean lastSpitLeft = false;

    public Vec3 ramDir = Vec3.ZERO;
    public boolean defensiveDash = false;
    public LivingEntity impaledTarget = null;
    public LivingEntity abilityTargetOverride = null;

    public Player sakuraTarget = null;
    public int sakuraTicksRemaining = 0;
    public double rollingDamageTaken = 0.0;
    public int rollingDamageTimer = 0;

    private int budCooldownTicks = 200;
    private int pendingBudTicks = 0;
    private double pendingBudX = 0.0;
    private double pendingBudY = 0.0;
    private double pendingBudZ = 0.0;

    private int sporeCharge = 0;
    private int ticksSinceLastHit = 0;

    // Client-side animation tracking
    private final Map<String, RawAnimation> actionAnimCache = new HashMap<>();
    private int lastClientAnimSeq = -1;
    private int clientMoveGraceTicks = 0;
    private boolean rootedNoAi = false;
    public float smoothedHeadYaw = 0.0f;
    public float smoothedHeadPitch = 0.0f;

    public ForgottenSwampWandererEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 150;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 1000.0)
            .add(Attributes.ARMOR, 10.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
            .add(Attributes.FOLLOW_RANGE, 40.0)
            .add(Attributes.MOVEMENT_SPEED, 0.26)
            .add(Attributes.ATTACK_DAMAGE, 20.0)
            .add(NeoForgeMod.SWIM_SPEED, 2.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE2, false);
        builder.define(ACTIVE_ANIM, "");
        builder.define(ANIM_SEQ, 0);
        builder.define(ACTIVE_ANIM_SPEED, 1.0f);
    }

    public boolean isPhase2() {
        return this.entityData.get(PHASE2);
    }

    public String getActiveAnim() {
        return this.entityData.get(ACTIVE_ANIM);
    }

    public int getAnimSeq() {
        return this.entityData.get(ANIM_SEQ);
    }

    public float getActiveAnimSpeed() {
        return this.entityData.get(ACTIVE_ANIM_SPEED);
    }

    public BossSkill getCurrentSkill() {
        return this.currentSkill;
    }

    public int getActiveAbilityTicks() {
        return this.activeAbilityTicks;
    }

    public int decrementActiveAbilityTicks() {
        return --this.activeAbilityTicks;
    }

    private void syncAnim(String animName, float speed) {
        this.entityData.set(ACTIVE_ANIM, animName);
        this.entityData.set(ACTIVE_ANIM_SPEED, speed);
        this.entityData.set(ANIM_SEQ, this.getAnimSeq() + 1);
    }

    public void clearCurrentSkill() {
        this.currentSkill = null;
        this.activeAbilityTicks = 0;
        this.entityData.set(ACTIVE_ANIM, "");
        this.entityData.set(ACTIVE_ANIM_SPEED, 1.0f);
    }

    public void startSkill(BossSkill skill) {
        String animKey = skill.animName;
        if (skill == BossSkill.CLAW_SWIPE) {
            animKey = this.lastClawLeft ? skill.animName : skill.leftAnimName;
            this.lastClawLeft = !this.lastClawLeft;
        } else if (skill == BossSkill.TOXIC_SPIT) {
            animKey = this.lastSpitLeft ? skill.animName : skill.leftAnimName;
            this.lastSpitLeft = !this.lastSpitLeft;
        }
        this.currentSkill = skill;
        this.activeAbilityTicks = skill.durationTicks;
        this.abilityExecuted = false;
        this.impaledTarget = null;
        this.abilityTargetOverride = null;
        this.sakuraPreviewTarget = null;
        this.defensiveDash = false;
        this.syncAnim(animKey, skill.animSpeed);
        if (skill.regularSkill) {
            this.scheduler.lastUsedSkill = skill;
            this.scheduler.animationLockTicks = skill.durationTicks;
            this.scheduler.applyRegularSkillCooldowns(skill);
        }
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (!(target instanceof Player player) || player.isCreative() || player.isSpectator()) {
            return false;
        }
        return super.canAttack(target);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effectInstance) {
        if (effectInstance.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
            return false;
        }
        return super.canBeAffected(effectInstance);
    }

    @Override
    public void animateHurt(float yaw) {
    }

    public void faceTargetDirectly(LivingEntity target) {
        if (target == null) return;
        this.getLookControl().setLookAt(target, 90.0f, 90.0f);
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz > 1.0E-4) {
            float angle = (float) (Mth.atan2(dz, dx) * 57.29577951308232) - 90.0f;
            this.yHeadRot = Mth.rotLerp(0.4f, this.yHeadRot, angle);
            this.yBodyRot = Mth.rotLerp(0.35f, this.yBodyRot, angle);
            this.setYRot(this.yBodyRot);
        }
    }

    @Override
    public int getMaxHeadYRot() {
        return 40;
    }

    @Override
    public int getMaxHeadXRot() {
        return 30;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            double dx = this.getX() - this.xo;
            double dz = this.getZ() - this.zo;
            if (dx * dx + dz * dz > 1.0E-4 || this.walkAnimation.speed() > 0.05f) {
                this.clientMoveGraceTicks = 4;
            } else if (this.clientMoveGraceTicks > 0) {
                --this.clientMoveGraceTicks;
            }
        } else {
            if (!this.isPhase2() && this.getHealth() <= this.getMaxHealth() * 0.5f && this.isAlive()) {
                IronsSpellbooksCompat.breakRoots(this);
                if (this.rootedNoAi) {
                    this.setNoAi(false);
                    this.rootedNoAi = false;
                }
                this.triggerPhase2Transition();
            }
            boolean rooted = IronsSpellbooksCompat.isRooted(this);
            if (rooted) {
                this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
                this.activeAbilityTicks = 0;
                this.scheduler.animationLockTicks = 0;
                this.pendingBudTicks = 0;
                this.sakuraTicksRemaining = 0;
                this.getNavigation().stop();
                if (!this.isNoAi()) {
                    this.setNoAi(true);
                    this.rootedNoAi = true;
                }
            } else if (this.rootedNoAi) {
                this.setNoAi(false);
                this.rootedNoAi = false;
            }
            this.yBodyRot = Mth.rotLerp(0.18f, this.yBodyRot, this.yHeadRot);
            if (!this.getActiveEffects().isEmpty()) {
                List<Holder<MobEffect>> harmful = this.getActiveEffects().stream()
                    .map(MobEffectInstance::getEffect)
                    .filter(h -> h.value().getCategory() == MobEffectCategory.HARMFUL)
                    .toList();
                for (Holder<MobEffect> h : harmful) {
                    this.removeEffect(h);
                }
            }
        }
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!this.level().isClientSide()) {
            this.pendingBudTicks = 0;
            for (ExplosiveBudEntity bud : this.level().getEntitiesOfClass(
                    ExplosiveBudEntity.class, this.getBoundingBox().inflate(64.0))) {
                bud.discard();
            }
        }
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (this.deathTime >= DEATH_ANIM_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isEffectiveAi() && this.isInWater()) {
            float speed = (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
            this.moveRelative(speed * 0.9f, travelVector);
            this.move(MoverType.SELF, this.getDeltaMovement());
            Vec3 vel = this.getDeltaMovement();
            double dy = this.horizontalCollision ? 0.28 : Math.max(vel.y, -0.05);
            this.setDeltaMovement(vel.x * 0.91, dy, vel.z * 0.91);
            this.calculateEntityAnimation(false);
            return;
        }
        super.travel(travelVector);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return !IronsSpellbooksCompat.isRooted(ForgottenSwampWandererEntity.this)
                    && ForgottenSwampWandererEntity.this.phase2TransitionTicks <= 0
                    && ForgottenSwampWandererEntity.this.scheduler.recoveryTicks <= 0
                    && ForgottenSwampWandererEntity.this.scheduler.animationLockTicks <= 0
                    && super.canUse();
            }

            @Override
            protected void checkAndPerformAttack(LivingEntity target) {
                if (IronsSpellbooksCompat.isRooted(ForgottenSwampWandererEntity.this)
                    || ForgottenSwampWandererEntity.this.scheduler.animationLockTicks > 0
                    || ForgottenSwampWandererEntity.this.activeAbilityTicks > 0
                    || ForgottenSwampWandererEntity.this.phase2TransitionTicks > 0
                    || ForgottenSwampWandererEntity.this.scheduler.recoveryTicks > 0) {
                    return;
                }
                double maxRangeSqr = ForgottenSwampWandererEntity.this.isPhase2() ? 20.25 : 16.0;
                if (this.mob.distanceToSqr(target) > maxRangeSqr) {
                    return;
                }
                if (this.canPerformAttack(target)) {
                    if (ForgottenSwampWandererEntity.this.isPhase2() && ForgottenSwampWandererEntity.this.scheduler.dualSlashCd <= 0) {
                        ForgottenSwampWandererEntity.this.startSkill(BossSkill.TWIN_COMBO_1);
                    } else if (!ForgottenSwampWandererEntity.this.isPhase2() && ForgottenSwampWandererEntity.this.scheduler.clawSwipeCd <= 0) {
                        ForgottenSwampWandererEntity.this.startSkill(BossSkill.CLAW_SWIPE);
                        ForgottenSwampWandererEntity.this.scheduler.clawSwipeCd = 36;
                    }
                }
            }
        });
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return this.mob.getLastHurtByMob() instanceof Player && super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // Static delegates preserved for projectile classes
    public static void applyClampedKnockback(LivingEntity target, double x, double z, double strength) {
        BossCombatUtils.applyClampedKnockback(target, x, z, strength);
    }

    public static Vec3 clampTurnDirection(Vec3 cur, Vec3 target, double maxAngleRad, double minDot) {
        return BossCombatUtils.clampTurnDirection(cur, target, maxAngleRad, minDot);
    }

    public static Vec3 steerSoftHoming(Vec3 vel, Vec3 pos, LivingEntity target, int tick, int maxTicks, double maxTurnRad) {
        return BossCombatUtils.steerSoftHoming(vel, pos, target, tick, maxTicks, maxTurnRad);
    }

    private void applyPhase2Modifiers() {
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(PHASE2_SPEED_ID)) {
            speed.addTransientModifier(new AttributeModifier(PHASE2_SPEED_ID, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        AttributeInstance dmg = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null && !dmg.hasModifier(PHASE2_DAMAGE_ID)) {
            dmg.addTransientModifier(new AttributeModifier(PHASE2_DAMAGE_ID, -5.0, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    public boolean hasActiveExplosiveBud() {
        return !this.level().getEntitiesOfClass(ExplosiveBudEntity.class, this.getBoundingBox().inflate(48.0), LivingEntity::isAlive).isEmpty();
    }

    public List<Player> getValidPlayersInRange(double range) {
        return this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(range),
            p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                && !com.swampwanderer.combat.CoopDownedSystem.isDowned(p.getUUID())
                && this.distanceToSqr(p) <= range * range);
    }

    @Override
    protected void customServerAiStep() {
        if (IronsSpellbooksCompat.isRooted(this)) {
            this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
            this.activeAbilityTicks = 0;
            this.scheduler.animationLockTicks = 0;
            this.pendingBudTicks = 0;
            this.sakuraTicksRemaining = 0;
            this.getNavigation().stop();
            return;
        }
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        this.scheduler.updateThreatTable();

        boolean onFire = this.isOnFire();
        if (onFire && !this.wasOnFire) {
            this.scheduler.onFireIgnite();
        }
        this.wasOnFire = onFire;

        if (!this.isPhase2() && this.getHealth() <= this.getMaxHealth() * 0.5f && this.isAlive()) {
            this.triggerPhase2Transition();
        }
        this.updateEnvironmentalSpeedModifiers(onFire);
        this.tickActiveSakuraAura();

        if (this.phase2TransitionTicks > 0) {
            this.tickPhase2Transition();
            return;
        }

        // Circuit A: independent Lotus every 10.0s (200 ticks), never interrupts boss animations
        this.tickIndependentPhase2Bud(this.getTarget());
        this.scheduler.tickTimers();

        ++this.ticksSinceLastHit;
        if (this.ticksSinceLastHit >= 40) {
            if (this.sporeCharge > 0) --this.sporeCharge;
            this.ticksSinceLastHit = 0;
        }
        if (this.sporeCharge >= 4 && this.sporeCharge <= 7 && this.tickCount % 3 == 0 && this.level() instanceof ServerLevel sl) {
            int count = this.sporeCharge - 2;
            sl.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, this.getX(), this.getY() + 1.4, this.getZ(), count, 0.55, 0.5, 0.55, 0.02);
            sl.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, -8769910), this.getX(), this.getY() + 1.4, this.getZ(), count, 0.5, 0.45, 0.5, 0.02);
        }

        if (this.scheduler.recoveryTicks > 0) {
            --this.scheduler.recoveryTicks;
            return;
        }

        LivingEntity target = this.getTarget();
        this.scheduler.tickSecondaryCooldowns();
        this.comboHandler.tickComboDecay();

        if (this.rollingDamageTimer > 0) {
            --this.rollingDamageTimer;
            if (this.rollingDamageTimer == 0) this.rollingDamageTaken = 0.0;
        }

        this.elevatedTicks = target != null && target.getY() - this.getY() > 2.2 ? this.elevatedTicks + 1 : 0;
        boolean elevated = this.elevatedTicks > 50;

        if (IronsSpellbooksCompat.isRooted(this)) {
            this.activeAbilityTicks = 0;
            this.scheduler.animationLockTicks = 0;
            this.getNavigation().stop();
            return;
        }

        if (this.activeAbilityTicks > 0) {
            this.abilityExecutor.handleActiveSkillTick(target);
            return;
        }
        if (this.scheduler.animationLockTicks > 0) {
            return;
        }

        Player punishTarget;
        if (this.scheduler.skillCooldownTicks <= 0 && this.scheduler.rangedPunishIcd <= 0 && target != null && target.isAlive()
            && (punishTarget = this.abilityExecutor.findRangedPunishTarget()) != null) {
            this.abilityExecutor.triggerRangedPunish(punishTarget);
            return;
        }

        if (target != null && target.isAlive() && this.scheduler.skillCooldownTicks > 0) {
            double distSqr = this.distanceToSqr(target);
            this.faceTargetDirectly(target);
            if (distSqr > 16.0) {
                this.getNavigation().moveTo(target, 1.15);
            }
            if (distSqr > 100.0 && distSqr <= 784.0 && --this.scheduler.rangedPokeCooldown <= 0) {
                this.scheduler.rangedPokeCooldown = 28;
                this.abilityExecutor.fireRangedPoke(target);
            }
        }

        if (target != null && target.isAlive() && this.scheduler.skillCooldownTicks <= 0 && this.scheduler.animationLockTicks <= 0) {
            double dist = Math.sqrt(this.distanceToSqr(target));
            Player sakuraChoice = this.sakuraTicksRemaining <= 0 && this.scheduler.isReady(BossSkill.SAKURA_BLOOM)
                ? this.abilityExecutor.findValidSakuraTarget(target)
                : null;
            BossSkill chosen = this.scheduler.selectNextWeightedSkill(target, dist, elevated, sakuraChoice);
            if (chosen != null) {
                this.startSkill(chosen);
                if (chosen == BossSkill.AOE_SWEEP && dist <= 4.5) {
                    Vec3 delta = this.position().subtract(target.position());
                    Vec3 flat = new Vec3(delta.x, 0.0, delta.z);
                    Vec3 backstep = flat.lengthSqr() > 1.0E-4
                        ? flat.normalize().yRot((this.random.nextBoolean() ? 1.0f : -1.0f) * 0.45f)
                        : this.getLookAngle().scale(-1.0);
                    this.setDeltaMovement(backstep.x * 0.35, 0.16, backstep.z * 0.35);
                    this.hurtMarked = true;
                }
                if (chosen == BossSkill.SAKURA_BLOOM) {
                    this.sakuraPreviewTarget = sakuraChoice;
                }
                if (chosen == BossSkill.IMPALE_RAM && target instanceof Player mainPlayer) {
                    List<Player> candidates = this.getValidPlayersInRange(12.0).stream()
                        .filter(p -> p != mainPlayer && this.distanceToSqr(p) >= 64.0)
                        .toList();
                    if (!candidates.isEmpty() && this.random.nextFloat() < 0.45f) {
                        this.abilityTargetOverride = candidates.get(this.random.nextInt(candidates.size()));
                    }
                }
            }
        }
    }

    private void triggerPhase2Transition() {
        this.entityData.set(PHASE2, true);
        int ticks = BossSkill.PHASE2_TRANSITION.durationTicks;
        this.phase2TransitionTicks = ticks;
        this.activeAbilityTicks = ticks;
        this.scheduler.animationLockTicks = ticks;
        this.currentSkill = BossSkill.PHASE2_TRANSITION;
        this.syncAnim(BossSkill.PHASE2_TRANSITION.animName, BossSkill.PHASE2_TRANSITION.animSpeed);
        this.playSound(SoundEvents.WARDEN_ROAR, 1.5f, 0.8f);
        this.applyPhase2Modifiers();
        for (Player p : this.getValidPlayersInRange(6.0)) {
            BossCombatUtils.applyClampedKnockback(p, this.getX(), this.getZ(), 1.4);
        }
        if (this.level() instanceof ServerLevel sl) {
            for (int i = 0; i < 24; ++i) {
                double angle = Math.PI * 2 * (double) i / 24.0;
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX() + Math.cos(angle) * 3.5, this.getY() + 1.0, this.getZ() + Math.sin(angle) * 3.5, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    private void tickPhase2Transition() {
        --this.phase2TransitionTicks;
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 1.6, this.getZ(), 4, 0.6, 0.7, 0.6, 0.03);
        }
        if (this.phase2TransitionTicks == 0) {
            this.scheduler.animationLockTicks = 0;
            this.clearCurrentSkill();
            this.scheduler.skillCooldownTicks = 60;
        }
    }

    private void updateEnvironmentalSpeedModifiers(boolean onFire) {
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (onFire) {
            if (!speed.hasModifier(FIRE_FRENZY_SPEED_ID)) {
                speed.addTransientModifier(new AttributeModifier(FIRE_FRENZY_SPEED_ID, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            if (this.tickCount % 3 == 0 && this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 2.4, this.getZ(), 2, 0.3, 0.3, 0.3, 0.02);
            }
        } else if (speed.hasModifier(FIRE_FRENZY_SPEED_ID)) {
            speed.removeModifier(FIRE_FRENZY_SPEED_ID);
        }
        boolean inMire = !this.level().getEntitiesOfClass(SinkingMireZoneEntity.class, this.getBoundingBox().inflate(5.0, 1.5, 5.0),
            z -> z.distanceToSqr(this) <= 25.0).isEmpty();
        if (inMire && !speed.hasModifier(MIRE_SPEED_ID)) {
            speed.addTransientModifier(new AttributeModifier(MIRE_SPEED_ID, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!inMire && speed.hasModifier(MIRE_SPEED_ID)) {
            speed.removeModifier(MIRE_SPEED_ID);
        }
    }

    private void tickActiveSakuraAura() {
        if (this.sakuraTicksRemaining <= 0) return;
        if (this.sakuraTarget == null || !this.sakuraTarget.isAlive() || this.sakuraTarget.isCreative() || this.sakuraTarget.isSpectator()) {
            this.sakuraTarget = null;
            this.sakuraTicksRemaining = 0;
            return;
        }
        --this.sakuraTicksRemaining;
        if (this.level() instanceof ServerLevel sl) {
            for (int i = 0; i < 8; ++i) {
                double angle = (double) this.tickCount * 0.3 + Math.PI * 2 * (double) i / 8.0;
                sl.sendParticles(i % 2 == 0 ? ParticleTypes.CHERRY_LEAVES : SAKURA_PETAL,
                    this.sakuraTarget.getX() + Math.cos(angle) * 0.95,
                    this.sakuraTarget.getY() + (double) this.sakuraTarget.getBbHeight() + 0.25 + Math.sin((double) this.tickCount * 0.25) * 0.2,
                    this.sakuraTarget.getZ() + Math.sin(angle) * 0.95,
                    1, 0.0, 0.02, 0.0, 0.01);
            }
        }
        if (this.sakuraTicksRemaining % 10 == 0) {
            float dmg = (this.sakuraTarget.getMaxHealth() * 0.4f + 5.0f) / 4.0f;
            this.sakuraTarget.hurt(this.damageSources().magic(), dmg);
            this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0f, 1.2f);
        }
        if (this.sakuraTicksRemaining == 0) {
            this.sakuraTarget = null;
        }
    }

    private void tickIndependentPhase2Bud(LivingEntity target) {
        if (this.pendingBudTicks > 0) {
            --this.pendingBudTicks;
            if (this.level() instanceof ServerLevel sl) {
                double progress = (10.0 - (double) this.pendingBudTicks) / 10.0;
                double px = Mth.lerp(progress, this.getX(), this.pendingBudX);
                double pz = Mth.lerp(progress, this.getZ(), this.pendingBudZ);
                double py = (double) this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(px), (int) Math.floor(pz)) + 0.15;
                sl.sendParticles(AMBER_GLINT, px, py, pz, 4, 0.2, 0.05, 0.2, 0.02);
                sl.sendParticles(CRIMSON_GLINT, px, py + 0.1, pz, 3, 0.2, 0.05, 0.2, 0.02);
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MUD.defaultBlockState()), px, py, pz, 2, 0.2, 0.1, 0.2, 0.04);
            }
            if (this.pendingBudTicks == 0 && !this.hasActiveExplosiveBud()) {
                ExplosiveBudEntity bud = new ExplosiveBudEntity((EntityType<? extends PathfinderMob>) SwampWandererMod.EXPLOSIVE_BUD.get(), this.level());
                bud.setPos(this.pendingBudX, this.pendingBudY, this.pendingBudZ);
                this.level().addFreshEntity(bud);
                this.playSound(SoundEvents.CREEPER_PRIMED, 1.3f, 0.9f);
            }
            return;
        }
        if (target == null || !target.isAlive() || this.distanceToSqr(target) > 1024.0) return;
        if (this.budCooldownTicks > 0) --this.budCooldownTicks;
        if (this.budCooldownTicks <= 0 && !this.hasActiveExplosiveBud()) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double dist = 6.0 + this.random.nextDouble() * 8.0;
            this.pendingBudX = target.getX() + Math.cos(angle) * dist;
            this.pendingBudZ = target.getZ() + Math.sin(angle) * dist;
            this.pendingBudY = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(this.pendingBudX), (int) Math.floor(this.pendingBudZ));
            this.pendingBudTicks = 10;
            this.playSound(SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.6f);
            this.budCooldownTicks = 200;
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() == this || source.getDirectEntity() == this) return false;
        if (this.phase2TransitionTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (BossCombatUtils.isFireOrFireSpellDamage(source)) {
            amount *= 1.5f;
            if (amount > 0.0f && !this.isOnFire()) this.igniteForSeconds(5.0f);
        }
        if (this.currentSkill == BossSkill.AOE_SWEEP && !this.abilityExecuted) {
            amount *= 0.5f;
        }
        boolean hit = super.hurt(source, amount);
        if (hit && source.getEntity() instanceof Player player && this.canAttack(player)) {
            this.scheduler.onPlayerHitBoss(player.getUUID(), amount);
            if (source.isDirect() && !IronsSpellbooksCompat.isRooted(this)) {
                ++this.sporeCharge;
                this.ticksSinceLastHit = 0;
                if (this.sporeCharge >= 8) {
                    this.sporeCharge = 0;
                    this.abilityExecutor.triggerSporeOverloadCounterPulse();
                }
            }
            if (!IronsSpellbooksCompat.isRooted(this)
                && this.distanceToSqr(player) <= 30.25 && this.phase2TransitionTicks <= 0 && this.scheduler.animationLockTicks <= 0) {
                if (this.rollingDamageTimer <= 0) {
                    this.rollingDamageTaken = 0.0;
                    this.rollingDamageTimer = 40;
                }
                this.rollingDamageTaken += amount;
                if (this.rollingDamageTaken >= 40.0 && this.activeAbilityTicks <= 0) {
                    this.abilityExecutor.triggerComboBreaker(player);
                }
            }
        }
        return hit;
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
        tag.putBoolean("Phase2", this.isPhase2());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("Phase2")) {
            this.entityData.set(PHASE2, true);
            this.budCooldownTicks = 200;
            this.applyPhase2Modifiers();
        }
    }

    private RawAnimation getCachedActionAnim(String animName) {
        return this.actionAnimCache.computeIfAbsent(animName, k -> RawAnimation.begin().thenPlayAndHold(k));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // 1. Ambient sway (body_flowers, chest_roots; stopped during actions & death)
        controllers.add(new AnimationController<>(this, "ambient_controller", 6, state -> {
            if (this.isDeadOrDying() || !this.getActiveAnim().isEmpty()) {
                return PlayState.STOP;
            }
            return state.setAndContinue(AMBIENT_SWAY_ANIM);
        }));

        // 2. Unified main controller (death + all skill/combo/transition animations via ANIM_SEQ + smooth walk/run/idle)
        controllers.add(new AnimationController<>(this, "main_controller", 3, state -> {
            if (this.isDeadOrDying()) {
                state.setControllerSpeed(1.0f);
                return state.setAndContinue(DEATH_ANIM);
            }
            String active = this.getActiveAnim();
            if (!active.isEmpty()) {
                int seq = this.getAnimSeq();
                if (seq != this.lastClientAnimSeq) {
                    this.lastClientAnimSeq = seq;
                    state.getController().forceAnimationReset();
                }
                state.setControllerSpeed(this.getActiveAnimSpeed());
                return state.setAndContinue(this.getCachedActionAnim(active));
            }
            boolean moving = state.isMoving() || this.clientMoveGraceTicks > 0;
            boolean p2 = this.isPhase2();
            if (moving && p2) {
                state.setControllerSpeed(this.isOnFire() ? 1.45f : 1.25f);
            } else {
                state.setControllerSpeed(1.0f);
            }
            if (moving) {
                return state.setAndContinue(p2 ? RUN_P2_ANIM : WALK_P1_ANIM);
            }
            return state.setAndContinue(p2 ? IDLE_P2_ANIM : IDLE_P1_ANIM);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
