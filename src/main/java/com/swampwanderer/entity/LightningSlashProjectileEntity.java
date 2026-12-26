package com.swampwanderer.entity;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.combat.ChimeraYamatoCombat;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Electric crescent blade projectile inspired by Iron's Spellbooks' Blood Slash,
 * reworked into lightning for Chimera Rider's Yamato.
 * Deals 3.0 lightning damage and applies Electroshock (1.5s) on every 3rd hit.
 */
public class LightningSlashProjectileEntity extends Projectile {
    private static final EntityDataAccessor<Float> DATA_ROLL =
        SynchedEntityData.defineId(LightningSlashProjectileEntity.class, EntityDataSerializers.FLOAT);

    public static final int MAX_LIFE_TICKS = 16;
    private static final float SPEED = 1.45f;
    private static final float DAMAGE = 3.0f;

    private final Set<UUID> hitEntities = new HashSet<>();
    private int life = 0;

    public LightningSlashProjectileEntity(EntityType<? extends LightningSlashProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public LightningSlashProjectileEntity(Level level, LivingEntity owner, Vec3 dir, float rollDeg) {
        this(SwampWandererMod.LIGHTNING_SLASH.get(), level);
        this.setOwner(owner);
        this.entityData.set(DATA_ROLL, rollDeg);

        Vec3 d = dir.lengthSqr() > 1.0E-6 ? dir.normalize() : owner.getLookAngle().normalize();
        Vec3 spawnPos = owner.getEyePosition().add(d.scale(1.1)).add(0.0, -0.25, 0.0);
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(d.scale(SPEED));

        double horiz = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) (Mth.atan2(-d.x, d.z) * (180.0 / Math.PI));
        float pitch = (float) (Mth.atan2(d.y, horiz) * (180.0 / Math.PI));
        this.setYRot(yaw);
        this.setXRot(pitch);
        this.yRotO = yaw;
        this.xRotO = pitch;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ROLL, 0.0f);
    }

    public float getRoll() {
        return this.entityData.get(DATA_ROLL);
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;
        if (this.life > MAX_LIFE_TICKS) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);

        if (this.level().isClientSide) {
            var rng = this.random;
            this.level().addParticle(
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.35f, 0.88f, 1.0f), 0.6f),
                this.getX() + (rng.nextDouble() - 0.5) * 1.4,
                this.getY() + (rng.nextDouble() - 0.5) * 0.5,
                this.getZ() + (rng.nextDouble() - 0.5) * 1.4,
                0.0, 0.0, 0.0
            );
            return;
        }

        // Server hit detection across crescent width (~2.4 blocks)
        AABB hitBox = this.getBoundingBox().inflate(1.15, 0.75, 1.15);
        Entity owner = this.getOwner();
        List<LivingEntity> victims = this.level().getEntitiesOfClass(
            LivingEntity.class,
            hitBox,
            e -> e != owner && e.isAlive() && !e.isSpectator() && !hitEntities.contains(e.getUUID())
                && !(owner instanceof net.minecraft.server.level.ServerPlayer sp
                    && com.swampwanderer.classes.ClassAllyHelper.isAlly(sp, e))
        );
        if (!victims.isEmpty() && this.level() instanceof ServerLevel sl) {
            for (LivingEntity target : victims) {
                hitEntities.add(target.getUUID());
                int prevInv = target.invulnerableTime;
                target.invulnerableTime = 0;
                if (owner instanceof Player p) {
                    target.setLastHurtByPlayer(p);
                }
                com.swampwanderer.combat.WeaponAbilitySystem.dealDamage(
                    owner instanceof Player p ? p : null,
                    target,
                    ChimeraYamatoCombat.ABILITY_LIGHTNING_SLASH,
                    owner != null ? sl.damageSources().indirectMagic(this, owner) : sl.damageSources().lightningBolt(),
                    DAMAGE
                );
                target.invulnerableTime = prevInv;

                sl.sendParticles(
                    new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.28f, 0.85f, 1.0f), 0.65f),
                    target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                    8, 0.3, 0.4, 0.3, 0.0
                );

                // Track 3-hit Electroshock stack
                var tag = target.getPersistentData();
                long now = sl.getGameTime();
                long expire = tag.getLong(ChimeraYamatoCombat.TAG_SHOCK_EXPIRE);
                int stacks = now <= expire ? tag.getInt(ChimeraYamatoCombat.TAG_SHOCK_STACKS) : 0;
                stacks++;
                if (stacks >= 3) {
                    tag.putInt(ChimeraYamatoCombat.TAG_SHOCK_STACKS, 0);
                    tag.remove(ChimeraYamatoCombat.TAG_SHOCK_EXPIRE);
                    com.swampwanderer.combat.WeaponAbilitySystem.applyEffect(
                        owner instanceof Player p ? p : null,
                        target,
                        ChimeraYamatoCombat.ABILITY_LIGHTNING_SLASH,
                        new MobEffectInstance(
                            SwampWandererMod.ELECTROSHOCK,
                            ChimeraYamatoCombat.ELECTROSHOCK_DURATION_TICKS,
                            0,
                            false,
                            true,
                            true
                        )
                    );
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                        target,
                        new com.swampwanderer.progression.ProgressionNetwork.ElectroshockVfxPayload(
                            target.getId(),
                            ChimeraYamatoCombat.ELECTROSHOCK_DURATION_TICKS
                        )
                    );
                    var rng = sl.getRandom();
                    double tx = target.getX();
                    double ty = target.getY() + target.getBbHeight() * 0.55;
                    double tz = target.getZ();
                    for (int i = 0; i < 6; i++) {
                        com.swampwanderer.compat.IronsSpellbooksCompat.spawnSparkParticle(
                            sl,
                            tx + (rng.nextDouble() - 0.5) * 0.7, ty + (rng.nextDouble() - 0.5) * 0.9, tz + (rng.nextDouble() - 0.5) * 0.7,
                            0.18f, 0.65f, 1.0f
                        );
                    }
                    sl.playSound(
                        null,
                        target.getX(), target.getY(), target.getZ(),
                        SoundEvents.TRIDENT_THUNDER.value(),
                        SoundSource.PLAYERS,
                        0.65f,
                        1.65f
                    );
                } else {
                    tag.putInt(ChimeraYamatoCombat.TAG_SHOCK_STACKS, stacks);
                    tag.putLong(ChimeraYamatoCombat.TAG_SHOCK_EXPIRE, now + 80L); // 4s window
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.life = tag.getInt("Life");
        this.entityData.set(DATA_ROLL, tag.getFloat("Roll"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", this.life);
        tag.putFloat("Roll", this.entityData.get(DATA_ROLL));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64.0 * 64.0;
    }
}
