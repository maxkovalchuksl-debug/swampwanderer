package com.swampwanderer.compat;

import com.swampwanderer.entity.GladiatorEntity;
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
 * Epic Fight biped dual-sword patch for the Gladiator miniboss.
 * Uses relentless straight-line frontal dual-hatchet combos with zero flanking/retreat.
 * Zero client imports — safe on dedicated server.
 */
public class GladiatorEpicFightPatch extends HumanoidMobPatch<GladiatorEntity> {
    private static final CombatBehaviors.Builder<HumanoidMobPatch<?>> GLADIATOR_BEHAVIORS =
        CombatBehaviors.<HumanoidMobPatch<?>>builder()
            .newBehaviorSeries(
                CombatBehaviors.BehaviorSeries.<HumanoidMobPatch<?>>builder()
                    .weight(100.0F)
                    .cooldown(10)
                    .canBeInterrupted(false)
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.SWORD_DUAL_AUTO1)
                        .withinEyeHeight()
                        .withinDistance(0.0, 2.8))
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.SWORD_DUAL_AUTO2)
                        .withinEyeHeight()
                        .withinDistance(0.0, 2.8))
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.SWORD_DUAL_AUTO3)
                        .withinEyeHeight()
                        .withinDistance(0.0, 3.0))
            )
            .newBehaviorSeries(
                CombatBehaviors.BehaviorSeries.<HumanoidMobPatch<?>>builder()
                    .weight(85.0F)
                    .cooldown(14)
                    .canBeInterrupted(false)
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.BIPED_MOB_SWORD_DUAL1)
                        .withinEyeHeight()
                        .withinDistance(0.0, 2.8))
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.BIPED_MOB_SWORD_DUAL2)
                        .withinEyeHeight()
                        .withinDistance(0.0, 2.8))
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.BIPED_MOB_SWORD_DUAL3)
                        .withinEyeHeight()
                        .withinDistance(0.0, 3.0))
            )
            .newBehaviorSeries(
                CombatBehaviors.BehaviorSeries.<HumanoidMobPatch<?>>builder()
                    .weight(95.0F)
                    .cooldown(32)
                    .canBeInterrupted(false)
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.SWORD_DUAL_DASH)
                        .withinEyeHeight()
                        .withinDistance(2.8, 6.2))
            )
            .newBehaviorSeries(
                CombatBehaviors.BehaviorSeries.<HumanoidMobPatch<?>>builder()
                    .weight(70.0F)
                    .cooldown(60)
                    .canBeInterrupted(false)
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .animationBehavior(Animations.DANCING_EDGE)
                        .withinEyeHeight()
                        .withinDistance(0.0, 3.2))
            );

    public GladiatorEpicFightPatch(GladiatorEntity original) {
        super(original, Factions.NEUTRAL);
    }

    @Override
    public void onJoinWorld(GladiatorEntity entity, Level level, boolean worldgen) {
        if (!level.isClientSide) {
            entity.ensureGladiatorGearEquipped();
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
        final GladiatorEntity gladiator = this.getOriginal();
        this.original.goalSelector.addGoal(0, new AnimatedAttackGoal<HumanoidMobPatch<?>>(this, GLADIATOR_BEHAVIORS.build(this)) {
            @Override
            public boolean canUse() {
                return gladiator.allowDirectMeleeAttack() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return gladiator.allowDirectMeleeAttack() && super.canContinueToUse();
            }
        });
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        this.commonAggressiveMobUpdateMotion(considerInaction);
    }

    public static boolean isInAction(GladiatorEntity mob) {
        if (mob == null) {
            return false;
        }
        GladiatorEpicFightPatch patch =
            EpicFightCapabilities.getEntityPatch(mob, GladiatorEpicFightPatch.class);
        return patch != null && patch.getEntityState().inaction();
    }

    public static void playSkillAnimation(GladiatorEntity mob, int kind) {
        if (mob == null) {
            return;
        }
        GladiatorEpicFightPatch patch =
            EpicFightCapabilities.getEntityPatch(mob, GladiatorEpicFightPatch.class);
        if (patch == null) {
            return;
        }
        AnimationManager.AnimationAccessor<? extends StaticAnimation> anim = switch (kind) {
            case 0 -> Animations.SWORD_DUAL_DASH;
            case 1 -> Animations.SWORD_DUAL_AUTO3;
            case 2 -> Animations.DANCING_EDGE;
            default -> null;
        };
        if (anim != null) {
            patch.playAnimationSynchronized(anim, 0.0f);
        }
    }
}
