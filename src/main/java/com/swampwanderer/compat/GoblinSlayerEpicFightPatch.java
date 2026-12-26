package com.swampwanderer.compat;

import com.swampwanderer.entity.GoblinSlayerEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.Factions;
import yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch;

/**
 * Epic Fight biped SPEAR ONE_HAND patch for the Goblin Slayer Tank miniboss.
 * Leaves default one-hand living motions so the custom heater shield on toolL stays posed naturally.
 * Zero client imports — safe on dedicated server.
 */
public class GoblinSlayerEpicFightPatch extends HumanoidMobPatch<GoblinSlayerEntity> {
    public GoblinSlayerEpicFightPatch(GoblinSlayerEntity original) {
        super(original, Factions.NEUTRAL);
    }

    @Override
    public void onJoinWorld(GoblinSlayerEntity entity, Level level, boolean worldgen) {
        if (!level.isClientSide) {
            entity.ensureGoblinSlayerGearEquipped();
        }
        super.onJoinWorld(entity, level, worldgen);
    }

    @Override
    public void initAnimator(Animator animator) {
        this.commonAggresiveMobAnimatorInit(animator);
        this.setParentJointOfHand(InteractionHand.MAIN_HAND, this.getArmature().toolR);
        this.setParentJointOfHand(InteractionHand.OFF_HAND, this.getArmature().toolL);
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        this.commonAggressiveMobUpdateMotion(considerInaction);
    }

    public static void playSkillAnimation(GoblinSlayerEntity mob, int kind) {
        if (mob == null) {
            return;
        }
        GoblinSlayerEpicFightPatch patch =
            EpicFightCapabilities.getEntityPatch(mob, GoblinSlayerEpicFightPatch.class);
        if (patch == null) {
            return;
        }
        AnimationManager.AnimationAccessor<? extends StaticAnimation> anim = switch (kind) {
            case 0 -> Animations.SPEAR_DASH;
            case 1 -> Animations.TRIDENT_AUTO3;
            default -> null;
        };
        if (anim != null) {
            patch.playAnimationSynchronized(anim, 0.0f);
        }
    }
}
