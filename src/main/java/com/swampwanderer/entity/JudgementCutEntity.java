package com.swampwanderer.entity;

import com.swampwanderer.SwampWandererMod;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * DMC5-inspired Lightning Judgement Cut sphere:
 * spins rapid intersecting electric slashes around a target within 20 blocks,
 * then detonates at tick 12 dealing 35.0 lightning damage.
 */
public class JudgementCutEntity extends Entity {
    public static final int TOTAL_TICKS = 18;
    public static final int DETONATE_TICK = 12;
    public static final float DAMAGE = 35.0f;

    private UUID ownerUuid;
    private UUID targetUuid;
    private boolean detonated = false;

    public JudgementCutEntity(EntityType<? extends JudgementCutEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public JudgementCutEntity(Level level, Player owner, LivingEntity target) {
        this(SwampWandererMod.JUDGEMENT_CUT.get(), level);
        this.ownerUuid = owner.getUUID();
        this.targetUuid = target.getUUID();
        this.setPos(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > TOTAL_TICKS) {
            this.discard();
            return;
        }

        if (this.level().isClientSide) {
            var rng = this.random;
            int count = this.tickCount == DETONATE_TICK ? 18 : 5;
            for (int i = 0; i < count; i++) {
                double rx = (rng.nextDouble() - 0.5) * 2.4;
                double ry = (rng.nextDouble() - 0.5) * 2.2;
                double rz = (rng.nextDouble() - 0.5) * 2.4;
                this.level().addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    this.getX() + rx, this.getY() + ry, this.getZ() + rz,
                    rx * 0.12, ry * 0.12, rz * 0.12
                );
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        Entity targetEnt = this.targetUuid != null ? sl.getEntity(this.targetUuid) : null;
        Player owner = this.ownerUuid != null ? sl.getPlayerByUUID(this.ownerUuid) : null;
        if (targetEnt instanceof LivingEntity target && target.isAlive()) {
            this.setPos(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ());
            if (this.tickCount == 1) {
                com.swampwanderer.combat.WeaponAbilitySystem.applyEffect(
                    owner, target, com.swampwanderer.combat.ChimeraYamatoCombat.ABILITY_JUDGEMENT_CUT,
                    new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DETONATE_TICK + 4, 4, false, false)
                );
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.9f, 1.9f);
            } else if (this.tickCount % 3 == 0 && this.tickCount < DETONATE_TICK) {
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.55f, 1.65f + (this.tickCount * 0.04f));
            }
        }

        if (!this.detonated && this.tickCount >= DETONATE_TICK) {
            this.detonated = true;
            if (targetEnt instanceof LivingEntity target && target.isAlive()
                && !(owner instanceof net.minecraft.server.level.ServerPlayer sp
                    && com.swampwanderer.classes.ClassAllyHelper.isAlly(sp, target))) {
                int prevInv = target.invulnerableTime;
                target.invulnerableTime = 0;
                if (owner != null) {
                    target.setLastHurtByPlayer(owner);
                }
                com.swampwanderer.combat.WeaponAbilitySystem.dealDamage(
                    owner, target, com.swampwanderer.combat.ChimeraYamatoCombat.ABILITY_JUDGEMENT_CUT,
                    owner != null ? sl.damageSources().indirectMagic(this, owner) : sl.damageSources().lightningBolt(), DAMAGE
                );
                target.invulnerableTime = prevInv;
                target.setDeltaMovement(Vec3.ZERO);
                target.hurtMarked = true;
            }
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(), 48, 1.2, 1.2, 1.2, 0.45);
            sl.sendParticles(ParticleTypes.FLASH, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.1f, 1.25f);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.7f, 1.55f);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
        if (tag.hasUUID("Target")) this.targetUuid = tag.getUUID("Target");
        this.detonated = tag.getBoolean("Detonated");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUuid != null) tag.putUUID("Owner", this.ownerUuid);
        if (this.targetUuid != null) tag.putUUID("Target", this.targetUuid);
        tag.putBoolean("Detonated", this.detonated);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }
}
