package com.swampwanderer.compat;

import com.swampwanderer.entity.ShadowAssassinEntity;
import net.minecraft.world.level.Level;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.Factions;
import yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch;
import yesman.epicfight.world.entity.ai.goal.AnimatedAttackGoal;
import yesman.epicfight.world.entity.ai.goal.CombatBehaviors;

/**
 * Epic Fight biped dual-dagger patch for the Shadow Assassin miniboss.
 * Uses responsive dual-tanto combos when forced into close range while keeping
 * movement/stealth/disengage controlled by ShadowAssassinEntity.
 * Zero client imports — safe on dedicated server.
 */
public class ShadowAssassinEpicFightPatch extends HumanoidMobPatch<ShadowAssassinEntity> {
    private static final CombatBehaviors.Builder<HumanoidMobPatch<?>> ASSASSIN_BEHAVIORS =
        CombatBehaviors.<HumanoidMobPatch<?>>builder()
            .newBehaviorSeries(
                CombatBehaviors.BehaviorSeries.<HumanoidMobPatch<?>>builder()
                    .weight(100.0F)
                    .cooldown(12)
                    .canBeInterrupted(true)
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.DAGGER_DUAL_AUTO1)
                        .withinEyeHeight()
                        .withinDistance(0.0, 2.8))
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.DAGGER_DUAL_AUTO2)
                        .withinEyeHeight()
                        .withinDistance(0.0, 2.8))
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.DAGGER_DUAL_AUTO3)
                        .withinEyeHeight()
                        .withinDistance(0.0, 2.9))
            )
            .newBehaviorSeries(
                CombatBehaviors.BehaviorSeries.<HumanoidMobPatch<?>>builder()
                    .weight(85.0F)
                    .cooldown(18)
                    .canBeInterrupted(true)
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.BIPED_MOB_DAGGER_TWOHAND1)
                        .withinEyeHeight()
                        .withinDistance(0.0, 2.8))
            )
            .newBehaviorSeries(
                CombatBehaviors.BehaviorSeries.<HumanoidMobPatch<?>>builder()
                    .weight(75.0F)
                    .cooldown(35)
                    .canBeInterrupted(true)
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.DAGGER_DUAL_DASH)
                        .withinEyeHeight()
                        .withinDistance(2.2, 4.2))
            );

    public ShadowAssassinEpicFightPatch(ShadowAssassinEntity original) {
        super(original, Factions.NEUTRAL);
    }

    @Override
    public void onJoinWorld(ShadowAssassinEntity entity, Level level, boolean worldgen) {
        if (!level.isClientSide) {
            entity.ensureShadowGearEquipped();
        }
        super.onJoinWorld(entity, level, worldgen);
    }

    @Override
    public void initAnimator(Animator animator) {
        this.commonAggresiveMobAnimatorInit(animator);
        animator.addLivingAnimation(LivingMotions.IDLE, Animations.BIPED_HOLD_DUAL_WEAPON);
        animator.addLivingAnimation(LivingMotions.RUN, Animations.BIPED_RUN_DUAL);
        animator.addLivingAnimation(LivingMotions.CHASE, Animations.BIPED_RUN_DUAL);
        this.setParentJointOfHand(net.minecraft.world.InteractionHand.MAIN_HAND, this.getArmature().toolR);
        this.setParentJointOfHand(net.minecraft.world.InteractionHand.OFF_HAND, this.getArmature().toolL);
    }

    @Override
    public void setAIAsInfantry(boolean isRanged) {
        final ShadowAssassinEntity assassin = this.getOriginal();
        this.original.goalSelector.addGoal(0, new AnimatedAttackGoal<HumanoidMobPatch<?>>(this, ASSASSIN_BEHAVIORS.build(this)) {
            @Override
            public boolean canUse() {
                return assassin.allowDirectMeleeAttack() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return assassin.allowDirectMeleeAttack() && super.canContinueToUse();
            }
        });
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        this.commonAggressiveMobUpdateMotion(considerInaction);
    }

    public static boolean isInAction(ShadowAssassinEntity mob) {
        if (mob == null) {
            return false;
        }
        ShadowAssassinEpicFightPatch patch =
            EpicFightCapabilities.getEntityPatch(mob, ShadowAssassinEpicFightPatch.class);
        return patch != null && patch.getEntityState().inaction();
    }

    public static void playSkillAnimation(ShadowAssassinEntity mob, int kind) {
        if (mob == null) {
            return;
        }
        ShadowAssassinEpicFightPatch patch =
            EpicFightCapabilities.getEntityPatch(mob, ShadowAssassinEpicFightPatch.class);
        if (patch == null) {
            return;
        }
        AnimationManager.AnimationAccessor<? extends StaticAnimation> anim = switch (kind) {
            case 0 -> Animations.DAGGER_DUAL_DASH;
            case 1 -> Animations.DAGGER_DUAL_AUTO3;
            case 2 -> Animations.BIPED_STEP_BACKWARD;
            case 3 -> Animations.BIPED_STEP_LEFT;
            case 4 -> Animations.BIPED_STEP_RIGHT;
            default -> null;
        };
        if (anim != null) {
            patch.playAnimationSynchronized(anim, 0.0f);
        }
    }
}
