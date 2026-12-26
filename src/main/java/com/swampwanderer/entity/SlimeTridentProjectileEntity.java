package com.swampwanderer.entity;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.combat.BloodsandBastionCombat;
import java.util.List;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Thrown Bloodsand Bastion (Тризубець Славути) tethered by slime from the player's hand
 * to the bottom of the trident:
 * - Pullable targets: 10.0 damage + pulled directly back to the thrower.
 * - Unpullable bosses/mini-bosses: cannot be pulled, take x3 damage (30.0).
 */
public class SlimeTridentProjectileEntity extends Projectile {
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
        SynchedEntityData.defineId(SlimeTridentProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
        SynchedEntityData.defineId(SlimeTridentProjectileEntity.class, EntityDataSerializers.BOOLEAN);

    private static final double SPEED = 1.65;
    private static final double RETURN_SPEED = 1.65;
    private static final double HOOKED_RETURN_SPEED = 0.62;
    private static final double MAX_RANGE = 22.0;
    private static final float BASE_THROW_DAMAGE = 10.0f;

    private Vec3 startPos = Vec3.ZERO;
    private UUID hookedTargetUuid = null;
    private int life = 0;

    public SlimeTridentProjectileEntity(EntityType<? extends SlimeTridentProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SlimeTridentProjectileEntity(Level level, Player owner, Vec3 dir) {
        this(SwampWandererMod.SLIME_TRIDENT.get(), level);
        this.setOwner(owner);
        this.entityData.set(DATA_OWNER_ID, owner.getId());
        this.entityData.set(DATA_RETURNING, false);

        Vec3 d = dir.lengthSqr() > 1.0E-6 ? dir.normalize() : owner.getLookAngle().normalize();
        Vec3 spawn = owner.getEyePosition().add(d.scale(1.1)).add(0.0, -0.15, 0.0);
        this.startPos = spawn;
        this.setPos(spawn.x, spawn.y, spawn.z);
        this.setDeltaMovement(d.scale(SPEED));
        orientTo(d);
    }

    private void orientTo(Vec3 d) {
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
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_RETURNING, false);
    }

    public int getOwnerEntityId() {
        return this.entityData.get(DATA_OWNER_ID);
    }

    public boolean isReturning() {
        return this.entityData.get(DATA_RETURNING);
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;
        if (this.life > 90) {
            this.discard();
            return;
        }

        Entity ownerEnt = this.level().getEntity(this.getOwnerEntityId());
        if (this.level().isClientSide) {
            Vec3 vel = this.getDeltaMovement();
            this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
            this.level().addParticle(ParticleTypes.ITEM_SLIME, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
            return;
        }

        if (!(this.level() instanceof ServerLevel sl) || !(ownerEnt instanceof Player owner) || !owner.isAlive()) {
            if (ownerEnt instanceof net.minecraft.server.level.ServerPlayer sp) {
                BloodsandBastionCombat.setTridentThrown(sp, false);
            }
            this.discard();
            return;
        }

        if (this.life > 89) {
            if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
                BloodsandBastionCombat.setTridentThrown(sp, false);
            }
            this.discard();
            return;
        }

        if (this.isReturning()) {
            boolean hasHooked = this.hookedTargetUuid != null;
            Vec3 hand = owner.getEyePosition().add(0.0, -0.35, 0.0);
            Vec3 toOwner = hand.subtract(this.position());
            double dist = toOwner.length();
            if (dist < (hasHooked ? 2.15 : 1.65)) {
                if (owner instanceof net.minecraft.server.level.ServerPlayer sp) {
                    BloodsandBastionCombat.setTridentThrown(sp, false);
                }
                this.discard();
                return;
            }
            double retSpd = hasHooked ? HOOKED_RETURN_SPEED : RETURN_SPEED;
            Vec3 stepDir = toOwner.normalize();
            this.setDeltaMovement(stepDir.scale(retSpd));
            this.setPos(this.getX() + stepDir.x * retSpd, this.getY() + stepDir.y * retSpd, this.getZ() + stepDir.z * retSpd);
            orientTo(stepDir.scale(-1.0)); // Keep prongs pointing outward while reeling back

            if (hasHooked) {
                Entity hooked = sl.getEntity(this.hookedTargetUuid);
                if (hooked instanceof LivingEntity le && le.isAlive()) {
                    Vec3 desired = new Vec3(this.getX(), Math.max(owner.getY() + 0.1, this.getY() - le.getBbHeight() * 0.35), this.getZ());
                    Vec3 pull = desired.subtract(le.position()).scale(0.45);
                    double maxPull = 0.72;
                    if (pull.lengthSqr() > maxPull * maxPull) {
                        pull = pull.normalize().scale(maxPull);
                    }
                    le.setDeltaMovement(pull);
                    le.hurtMarked = true;
                    le.fallDistance = 0.0f;
                }
            }
            return;
        }

        // Outbound flight
        Vec3 vel = this.getDeltaMovement();
        Vec3 next = this.position().add(vel);
        this.setPos(next.x, next.y, next.z);

        // Check block collision -> start returning
        if (!sl.noCollision(this, this.getBoundingBox().inflate(0.15))) {
            this.entityData.set(DATA_RETURNING, true);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.8f, 1.15f);
            sl.sendParticles(ParticleTypes.ITEM_SLIME, this.getX(), this.getY(), this.getZ(), 10, 0.25, 0.25, 0.25, 0.08);
            return;
        }

        // Check entity hit
        AABB hitBox = this.getBoundingBox().inflate(0.95);
        List<LivingEntity> victims = sl.getEntitiesOfClass(
            LivingEntity.class,
            hitBox,
            e -> e != owner && e.isAlive() && !e.isSpectator()
                && !(owner instanceof net.minecraft.server.level.ServerPlayer sp
                    && com.swampwanderer.classes.ClassAllyHelper.isAlly(sp, e))
        );
        if (!victims.isEmpty()) {
            LivingEntity target = victims.get(0);
            boolean unpullable = BloodsandBastionCombat.isUnpullable(target);
            float dmg = unpullable ? BASE_THROW_DAMAGE * 3.0f : BASE_THROW_DAMAGE;
            target.setLastHurtByPlayer(owner);
            com.swampwanderer.combat.WeaponAbilitySystem.dealDamage(
                owner, target, BloodsandBastionCombat.ABILITY_THROW,
                owner.damageSources().playerAttack(owner), dmg
            );

            sl.sendParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(), 16, 0.35, 0.45, 0.35, 0.12);
            sl.playSound(null, target.getX(), target.getY(), target.getZ(),
                unpullable ? SoundEvents.TRIDENT_THUNDER.value() : SoundEvents.SLIME_SQUISH,
                SoundSource.PLAYERS, 0.95f, unpullable ? 1.25f : 0.9f);

            if (!unpullable && target.isAlive()) {
                this.hookedTargetUuid = target.getUUID();
            }
            this.entityData.set(DATA_RETURNING, true);
            return;
        }

        if (this.startPos.distanceTo(this.position()) >= MAX_RANGE) {
            this.entityData.set(DATA_RETURNING, true);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.life = tag.getInt("Life");
        if (tag.hasUUID("Hooked")) this.hookedTargetUuid = tag.getUUID("Hooked");
        this.entityData.set(DATA_RETURNING, tag.getBoolean("Returning"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", this.life);
        if (this.hookedTargetUuid != null) tag.putUUID("Hooked", this.hookedTargetUuid);
        tag.putBoolean("Returning", this.isReturning());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }
}
