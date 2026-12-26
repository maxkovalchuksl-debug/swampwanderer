package com.swampwanderer.compat;

import com.swampwanderer.SwampBalance;
import java.util.function.Function;
import com.swampwanderer.item.TwinBogIronFangsItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.property.AnimationProperty.AttackAnimationProperty;
import yesman.epicfight.api.animation.types.AirSlashAnimation;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.ComboAttackAnimation;
import yesman.epicfight.api.animation.types.DashAttackAnimation;
import yesman.epicfight.api.animation.types.MovementAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.collider.Collider;
import yesman.epicfight.api.collider.MultiOBBCollider;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.registry.WeaponCapabilityPresetRegistryEvent;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.gameasset.ColliderPreset;
import yesman.epicfight.registry.entries.EpicFightParticles;
import yesman.epicfight.registry.entries.EpicFightSounds;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.CapabilityItem.Styles;
import yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories;
import yesman.epicfight.world.capabilities.item.WeaponCapability;

/**
 * Registers custom Epic Fight animations and weapon capability preset
 * for Twin Bog-Iron Fangs without modifying any built-in Epic Fight animations.
 */
public final class EpicFightCompat {
    // Extended dual-blade collider matching the ~1.6-block Twin Bog-Iron Fangs reach
    private static final Collider TWIN_FANGS_COLLIDER =
        new MultiOBBCollider(3, 0.45, 0.45, 0.90, 0.0, 0.0, -0.80);
    // Tight close-range dagger collider for Shadow Twin Tanto (0.80-block reach from hand joint)
    private static final Collider SHADOW_TANTO_COLLIDER =
        new MultiOBBCollider(3, 0.35, 0.35, 0.45, 0.0, 0.0, -0.35);
    // Compact wide battle-hatchet collider for Gladiator Twin Hatchets (1.14-block reach from hand joint)
    private static final Collider GLADIATOR_HATCHETS_COLLIDER =
        new MultiOBBCollider(3, 0.42, 0.42, 0.62, 0.0, 0.0, -0.52);
    // Steel Partisan spear reach collider (1.65-block reach from hand joint)
    private static final Collider GOBLIN_SLAYER_PARTISAN_COLLIDER =
        new MultiOBBCollider(3, 0.42, 0.42, 0.90, 0.0, 0.0, -0.75);

    public static AnimationManager.AnimationAccessor<StaticAnimation> TWIN_FANGS_IDLE;
    public static AnimationManager.AnimationAccessor<MovementAnimation> TWIN_FANGS_WALK;
    public static AnimationManager.AnimationAccessor<MovementAnimation> TWIN_FANGS_RUN;
    public static AnimationManager.AnimationAccessor<ComboAttackAnimation> TWIN_FANGS_AUTO1;
    public static AnimationManager.AnimationAccessor<ComboAttackAnimation> TWIN_FANGS_AUTO2;
    public static AnimationManager.AnimationAccessor<ComboAttackAnimation> TWIN_FANGS_AUTO3;
    public static AnimationManager.AnimationAccessor<ComboAttackAnimation> TWIN_FANGS_AUTO4;
    public static AnimationManager.AnimationAccessor<DashAttackAnimation> TWIN_FANGS_DASH;
    public static AnimationManager.AnimationAccessor<AirSlashAnimation> TWIN_FANGS_AIRSLASH;
    public static AnimationManager.AnimationAccessor<StaticAnimation> TWIN_FANGS_THROW_R;
    public static AnimationManager.AnimationAccessor<StaticAnimation> TWIN_FANGS_THROW_L;

    public static AnimationManager.AnimationAccessor<StaticAnimation> LICH_KATANA_IDLE;
    public static AnimationManager.AnimationAccessor<MovementAnimation> LICH_KATANA_WALK;
    public static AnimationManager.AnimationAccessor<MovementAnimation> LICH_KATANA_RUN;
    public static AnimationManager.AnimationAccessor<StaticAnimation> LICH_KATANA_GUARD;
    public static AnimationManager.AnimationAccessor<StaticAnimation> LICH_REVOLVER_AIMING;
    public static AnimationManager.AnimationAccessor<StaticAnimation> GRAB_HOLD_RIGHT;
    public static AnimationManager.AnimationAccessor<StaticAnimation> GRAB_HOLD_LEFT;
    public static AnimationManager.AnimationAccessor<StaticAnimation> GRAB_PUNCH_RIGHT;
    public static AnimationManager.AnimationAccessor<StaticAnimation> GRAB_PUNCH_LEFT;
    public static AnimationManager.AnimationAccessor<ComboAttackAnimation> LICH_KATANA_AUTO1;
    public static AnimationManager.AnimationAccessor<ComboAttackAnimation> LICH_KATANA_AUTO2;
    public static AnimationManager.AnimationAccessor<ComboAttackAnimation> LICH_KATANA_AUTO3;
    public static AnimationManager.AnimationAccessor<DashAttackAnimation> LICH_KATANA_DASH;
    public static AnimationManager.AnimationAccessor<AirSlashAnimation> LICH_KATANA_AIRSLASH;

    @SuppressWarnings("removal")
    public static final Function<Item, CapabilityItem.Builder<?>> TWIN_FANGS_PRESET = (item) ->
        WeaponCapability.builder()
            .category(WeaponCategories.DAGGER)
            .styleProvider((entityPatch) -> Styles.TWO_HAND)
            .collider(TWIN_FANGS_COLLIDER)
            .hitSound(EpicFightSounds.BLADE_HIT)
            .swingSound(EpicFightSounds.WHOOSH)
            .hitParticle(EpicFightParticles.HIT_BLADE)
            .canBePlacedOffhand(true)
            .newStyleCombo(
                Styles.TWO_HAND,
                Animations.DAGGER_DUAL_AUTO1,
                Animations.DAGGER_DUAL_AUTO2,
                Animations.DAGGER_DUAL_AUTO3,
                Animations.DAGGER_DUAL_AUTO4,
                Animations.DAGGER_DUAL_DASH,
                Animations.DAGGER_DUAL_AIR_SLASH
            )
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.IDLE, Animations.BIPED_HOLD_DUAL_WEAPON)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.RUN, Animations.BIPED_RUN_DUAL)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.CHASE, Animations.BIPED_RUN_DUAL)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.BLOCK, Animations.SWORD_DUAL_GUARD)
            .weaponCombinationPredicator((entityPatch) -> true)
            .comboCancel((style) -> false);

    @SuppressWarnings("removal")
    public static final Function<Item, CapabilityItem.Builder<?>> SHADOW_TANTO_PRESET = (item) ->
        WeaponCapability.builder()
            .category(WeaponCategories.DAGGER)
            .styleProvider((entityPatch) -> Styles.TWO_HAND)
            .collider(SHADOW_TANTO_COLLIDER)
            .hitSound(EpicFightSounds.BLADE_HIT)
            .swingSound(EpicFightSounds.WHOOSH)
            .hitParticle(EpicFightParticles.HIT_BLADE)
            .canBePlacedOffhand(true)
            .newStyleCombo(
                Styles.TWO_HAND,
                Animations.DAGGER_DUAL_AUTO1,
                Animations.DAGGER_DUAL_AUTO2,
                Animations.DAGGER_DUAL_AUTO3,
                Animations.DAGGER_DUAL_AUTO4,
                Animations.DAGGER_DUAL_DASH,
                Animations.DAGGER_DUAL_AIR_SLASH
            )
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.IDLE, Animations.BIPED_HOLD_DUAL_WEAPON)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.RUN, Animations.BIPED_RUN_DUAL)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.CHASE, Animations.BIPED_RUN_DUAL)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.BLOCK, Animations.SWORD_DUAL_GUARD)
            .weaponCombinationPredicator((entityPatch) -> true)
            .comboCancel((style) -> false);

    @SuppressWarnings("removal")
    public static final Function<Item, CapabilityItem.Builder<?>> GLADIATOR_HATCHETS_PRESET = (item) ->
        WeaponCapability.builder()
            .category(WeaponCategories.SWORD)
            .styleProvider((entityPatch) -> Styles.TWO_HAND)
            .collider(GLADIATOR_HATCHETS_COLLIDER)
            .hitSound(EpicFightSounds.BLADE_HIT)
            .swingSound(EpicFightSounds.WHOOSH)
            .hitParticle(EpicFightParticles.HIT_BLADE)
            .canBePlacedOffhand(true)
            .newStyleCombo(
                Styles.TWO_HAND,
                Animations.SWORD_DUAL_AUTO1,
                Animations.SWORD_DUAL_AUTO2,
                Animations.SWORD_DUAL_AUTO3,
                Animations.SWORD_DUAL_DASH,
                Animations.SWORD_DUAL_AIR_SLASH
            )
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.IDLE, Animations.BIPED_HOLD_DUAL_WEAPON)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.RUN, Animations.BIPED_RUN_DUAL)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.CHASE, Animations.BIPED_RUN_DUAL)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.BLOCK, Animations.SWORD_DUAL_GUARD)
            .weaponCombinationPredicator((entityPatch) -> true)
            .comboCancel((style) -> false);

    @SuppressWarnings("removal")
    public static final Function<Item, CapabilityItem.Builder<?>> GOBLIN_SLAYER_PARTISAN_PRESET = (item) ->
        WeaponCapability.builder()
            .category(WeaponCategories.SPEAR)
            .styleProvider((entityPatch) -> Styles.ONE_HAND)
            .collider(GOBLIN_SLAYER_PARTISAN_COLLIDER)
            .hitSound(EpicFightSounds.BLADE_HIT)
            .swingSound(EpicFightSounds.WHOOSH)
            .hitParticle(EpicFightParticles.HIT_BLADE)
            .canBePlacedOffhand(false)
            .newStyleCombo(
                Styles.ONE_HAND,
                Animations.TRIDENT_AUTO1,
                Animations.TRIDENT_AUTO2,
                Animations.TRIDENT_AUTO3,
                Animations.SPEAR_DASH,
                Animations.SPEAR_ONEHAND_AIR_SLASH
            )
            .livingMotionModifier(Styles.ONE_HAND, LivingMotions.BLOCK, Animations.SPEAR_GUARD)
            .comboCancel((style) -> false);

    public static final Function<Item, CapabilityItem.Builder<?>> LICH_KATANA_REVOLVER_PRESET = (item) ->
        WeaponCapability.builder()
            .category(WeaponCategories.SWORD)
            .styleProvider((entityPatch) -> Styles.TWO_HAND)
            .collider(ColliderPreset.UCHIGATANA)
            .hitSound(EpicFightSounds.BLADE_HIT)
            .swingSound(EpicFightSounds.WHOOSH)
            .hitParticle(EpicFightParticles.HIT_BLADE)
            .canBePlacedOffhand(true)
            .newStyleCombo(
                Styles.TWO_HAND,
                LICH_KATANA_AUTO1,
                LICH_KATANA_AUTO2,
                LICH_KATANA_AUTO3,
                LICH_KATANA_DASH,
                LICH_KATANA_AIRSLASH
            )
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.IDLE, LICH_KATANA_IDLE)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.WALK, LICH_KATANA_WALK)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.RUN, LICH_KATANA_RUN)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.CHASE, LICH_KATANA_RUN)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.BLOCK, LICH_KATANA_GUARD)
            .livingMotionModifier(Styles.TWO_HAND, LivingMotions.AIM, LICH_REVOLVER_AIMING)
            .innateSkill(Styles.TWO_HAND, (itemStack) -> null)
            .weaponCombinationPredicator((entityPatch) -> true)
            .comboCancel((style) -> false);

    private EpicFightCompat() {}

    public static void playFangThrowAnimation(ServerPlayer player, boolean leftHand) {
        if (player == null) {
            return;
        }
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        if (patch != null) {
            AnimationManager.AnimationAccessor<? extends StaticAnimation> anim = leftHand ? TWIN_FANGS_THROW_L : TWIN_FANGS_THROW_R;
            if (anim != null) {
                patch.playAnimationSynchronized(anim, 0.0f);
            }
        }
    }

    public static void stopFangThrowAnimation(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        if (patch != null) {
            boolean holdingFangs = player.getMainHandItem().getItem() instanceof TwinBogIronFangsItem;
            AnimationManager.AnimationAccessor<? extends StaticAnimation> idle =
                holdingFangs ? Animations.BIPED_HOLD_DUAL_WEAPON : Animations.BIPED_IDLE;
            if (idle != null) {
                patch.playAnimationSynchronized(idle, 0.10f);
            }
        }
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(EpicFightCompat::registerAnimations);
        modBus.addListener(EpicFightCompat::onCommonSetup);
        EpicFightEventHooks.Registry.WEAPON_CAPABILITY_PRESET.registerEvent(EpicFightCompat::registerWeaponPresets);
        EpicFightEventHooks.Registry.ENTITY_PATCH.registerEvent(e -> {
            e.registerEntityPatch(com.swampwanderer.SwampWandererMod.SHADOW_ASSASSIN.get(), ShadowAssassinEpicFightPatch::new);
            e.registerEntityPatch(com.swampwanderer.SwampWandererMod.GLADIATOR.get(), GladiatorEpicFightPatch::new);
            e.registerEntityPatch(com.swampwanderer.SwampWandererMod.GOBLIN_SLAYER.get(), GoblinSlayerEpicFightPatch::new);
        });
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            ClientHooks.register();
        }
    }

    private static void onCommonSetup(net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            Armatures.registerEntityTypeArmature(com.swampwanderer.SwampWandererMod.SHADOW_ASSASSIN.get(), Armatures.BIPED);
            Armatures.registerEntityTypeArmature(com.swampwanderer.SwampWandererMod.GLADIATOR.get(), Armatures.BIPED);
            Armatures.registerEntityTypeArmature(com.swampwanderer.SwampWandererMod.GOBLIN_SLAYER.get(), Armatures.BIPED);
        });
    }

    public static void playShadowAssassinAnim(com.swampwanderer.entity.ShadowAssassinEntity mob, int kind) {
        ShadowAssassinEpicFightPatch.playSkillAnimation(mob, kind);
    }

    public static boolean isShadowAssassinInAction(com.swampwanderer.entity.ShadowAssassinEntity mob) {
        return ShadowAssassinEpicFightPatch.isInAction(mob);
    }

    public static void playGladiatorAnim(com.swampwanderer.entity.GladiatorEntity mob, int kind) {
        GladiatorEpicFightPatch.playSkillAnimation(mob, kind);
    }

    public static boolean isGladiatorInAction(com.swampwanderer.entity.GladiatorEntity mob) {
        return GladiatorEpicFightPatch.isInAction(mob);
    }

    public static void playGoblinSlayerAnim(com.swampwanderer.entity.GoblinSlayerEntity mob, int kind) {
        GoblinSlayerEpicFightPatch.playSkillAnimation(mob, kind);
    }

    private static final class ClientHooks {
        private static float getAimPitch(net.minecraft.world.entity.LivingEntity entity, float partialTicks) {
            if (entity == net.minecraft.client.Minecraft.getInstance().player
                    && com.swampwanderer.client.ShoulderSurfingCompat.isShoulderSurfingActive()) {
                return com.swampwanderer.client.ShoulderSurfingCompat.getCameraPitch(entity.getViewXRot(partialTicks));
            }
            var cam = yesman.epicfight.api.client.camera.EpicFightCameraAPI.getInstance();
            if (entity == net.minecraft.client.Minecraft.getInstance().player && cam.isTPSMode()) {
                return net.minecraft.util.Mth.lerp(partialTicks, cam.getCameraXRotO(), cam.getCameraXRot());
            }
            return entity.getViewXRot(partialTicks);
        }

        private static float getAimYaw(net.minecraft.world.entity.LivingEntity entity, float partialTicks) {
            if (entity == net.minecraft.client.Minecraft.getInstance().player
                    && com.swampwanderer.client.ShoulderSurfingCompat.isShoulderSurfingActive()) {
                return com.swampwanderer.client.ShoulderSurfingCompat.getCameraYaw(entity.getViewYRot(partialTicks));
            }
            var cam = yesman.epicfight.api.client.camera.EpicFightCameraAPI.getInstance();
            if (entity == net.minecraft.client.Minecraft.getInstance().player && cam.isTPSMode()) {
                return net.minecraft.util.Mth.lerp(partialTicks, cam.getCameraYRotO(), cam.getCameraYRot());
            }
            return entity.getViewYRot(partialTicks);
        }

        private static void register() {
            yesman.epicfight.api.client.event.EpicFightClientEventHooks.Registry.PATCHED_ITEM.registerEvent(e -> {
                e.addItemRenderer(
                    ResourceLocation.fromNamespaceAndPath("swampwanderer", "twin_fangs"),
                    com.swampwanderer.client.RenderTwinFangs::new
                );
                e.addItemRenderer(
                    ResourceLocation.fromNamespaceAndPath("swampwanderer", "lich_katana_revolver"),
                    com.swampwanderer.client.RenderLichKatanaRevolver::new
                );
                e.addItemRenderer(
                    ResourceLocation.fromNamespaceAndPath("swampwanderer", "chimera_yamato"),
                    com.swampwanderer.client.RenderChimeraYamato::new
                );
                e.addItemRenderer(
                    ResourceLocation.fromNamespaceAndPath("swampwanderer", "bloodsand_bastion"),
                    com.swampwanderer.client.RenderBloodsandBastion::new
                );
                e.addItemRenderer(
                    ResourceLocation.fromNamespaceAndPath("swampwanderer", "hive_crook"),
                    com.swampwanderer.client.RenderHiveCrook::new
                );
                e.addItemRenderer(
                    ResourceLocation.fromNamespaceAndPath("swampwanderer", "shadow_tanto"),
                    com.swampwanderer.client.RenderShadowTanto::new
                );
                e.addItemRenderer(
                    ResourceLocation.fromNamespaceAndPath("swampwanderer", "gladiator_hatchets"),
                    com.swampwanderer.client.RenderGladiatorHatchets::new
                );
                e.addItemRenderer(
                    ResourceLocation.fromNamespaceAndPath("swampwanderer", "goblin_slayer_partisan"),
                    com.swampwanderer.client.RenderGoblinSlayerPartisan::new
                );
            });
            yesman.epicfight.api.client.event.EpicFightClientEventHooks.Registry.ADD_PATCHED_ENTITY.registerEvent(e -> {
                e.addPatchedEntityRenderer(
                    com.swampwanderer.SwampWandererMod.SHADOW_ASSASSIN.get(),
                    entityType -> new yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer<
                        com.swampwanderer.entity.ShadowAssassinEntity,
                        ShadowAssassinEpicFightPatch,
                        net.minecraft.client.model.HumanoidModel<com.swampwanderer.entity.ShadowAssassinEntity>,
                        com.swampwanderer.client.ShadowAssassinRenderer,
                        yesman.epicfight.client.mesh.HumanoidMesh
                    >(
                        yesman.epicfight.api.client.model.Meshes.BIPED,
                        e.getContext(),
                        entityType
                    ) {
                        @Override
                        public void render(
                            com.swampwanderer.entity.ShadowAssassinEntity entity,
                            ShadowAssassinEpicFightPatch patch,
                            com.swampwanderer.client.ShadowAssassinRenderer renderer,
                            net.minecraft.client.renderer.MultiBufferSource buffer,
                            com.mojang.blaze3d.vertex.PoseStack poseStack,
                            int packedLight,
                            float partialTicks
                        ) {
                            if (entity.isInvisible()) {
                                return;
                            }
                            super.render(entity, patch, renderer, buffer, poseStack, packedLight, partialTicks);
                        }
                    }
                );
                e.addPatchedEntityRenderer(
                    com.swampwanderer.SwampWandererMod.GLADIATOR.get(),
                    entityType -> new yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer<
                        com.swampwanderer.entity.GladiatorEntity,
                        GladiatorEpicFightPatch,
                        net.minecraft.client.model.HumanoidModel<com.swampwanderer.entity.GladiatorEntity>,
                        com.swampwanderer.client.GladiatorRenderer,
                        yesman.epicfight.client.mesh.HumanoidMesh
                    >(
                        yesman.epicfight.api.client.model.Meshes.BIPED,
                        e.getContext(),
                        entityType
                    )
                );
                e.addPatchedEntityRenderer(
                    com.swampwanderer.SwampWandererMod.GOBLIN_SLAYER.get(),
                    entityType -> new yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer<
                        com.swampwanderer.entity.GoblinSlayerEntity,
                        GoblinSlayerEpicFightPatch,
                        net.minecraft.client.model.HumanoidModel<com.swampwanderer.entity.GoblinSlayerEntity>,
                        com.swampwanderer.client.GoblinSlayerRenderer,
                        yesman.epicfight.client.mesh.HumanoidMesh
                    >(
                        yesman.epicfight.api.client.model.Meshes.BIPED,
                        e.getContext(),
                        entityType
                    )
                );
                org.slf4j.LoggerFactory.getLogger("SwampWandererEF")
                    .info("Registered Epic Fight PHumanoidRenderer for shadow_assassin, gladiator and goblin_slayer");
            });
            yesman.epicfight.api.client.event.EpicFightClientEventHooks.Entity.MODIFY_PLAYER_LIVING_MOTION_COMPOSITE.registerEvent((event) -> {
                var player = event.getPlayerPatch().getOriginal();
                if (player != null && player.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem) {
                    boolean aiming = (player == net.minecraft.client.Minecraft.getInstance().player)
                        ? com.swampwanderer.client.InventoryTabsHandler.isLichRevolverStanceHeld()
                        : player.getPersistentData().getBoolean("swampwanderer_revolver_stance");
                    if (aiming) {
                        event.setMotion(LivingMotions.AIM);
                    }
                }
            });
        }
    }

    private static float sampleKeyframes(float[] times, float[] values, float t) {
        if (t <= times[0]) return values[0];
        int last = times.length - 1;
        if (t >= times[last]) return values[last];
        for (int i = 0; i < last; i++) {
            if (t <= times[i + 1]) {
                float span = Math.max(0.0001f, times[i + 1] - times[i]);
                float frac = (t - times[i]) / span;
                return net.minecraft.util.Mth.lerp(frac, values[i], values[i + 1]);
            }
        }
        return values[last];
    }

    private static float grabEaseOut(float t) {
        float u = 1.0f - net.minecraft.util.Mth.clamp(t, 0.0f, 1.0f);
        return 1.0f - u * u * u;
    }

    private static float grabEaseInOut(float t) {
        t = net.minecraft.util.Mth.clamp(t, 0.0f, 1.0f);
        return t < 0.5f ? 4.0f * t * t * t : 1.0f - (float) Math.pow(-2.0f * t + 2.0f, 3) * 0.5f;
    }

    private static void registerAnimations(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder("swampwanderer", EpicFightCompat::buildAnimations);
    }

    private static void buildAnimations(AnimationManager.AnimationBuilder builder) {
        TWIN_FANGS_IDLE = builder.nextAccessor(
            "biped/living/twin_fangs_idle",
            (accessor) -> new StaticAnimation(true, accessor, Armatures.BIPED)
        );
        TWIN_FANGS_WALK = builder.nextAccessor(
            "biped/living/twin_fangs_walk",
            (accessor) -> new MovementAnimation(true, accessor, Armatures.BIPED)
        );
        TWIN_FANGS_RUN = builder.nextAccessor(
            "biped/living/twin_fangs_run",
            (accessor) -> new MovementAnimation(true, accessor, Armatures.BIPED)
        );
        TWIN_FANGS_AUTO1 = builder.nextAccessor(
            "biped/combat/twin_fangs_auto1",
            (accessor) -> (ComboAttackAnimation) new ComboAttackAnimation(
                0.06f, 0.10f, 0.24f, 0.26f,
                null,
                Armatures.BIPED.get().toolR,
                accessor,
                Armatures.BIPED
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, SwampBalance.AUTO_ATTACK_BASIS_SPEED)
        );
        TWIN_FANGS_AUTO2 = builder.nextAccessor(
            "biped/combat/twin_fangs_auto2",
            (accessor) -> (ComboAttackAnimation) new ComboAttackAnimation(
                0.06f, 0.10f, 0.24f, 0.26f,
                InteractionHand.OFF_HAND,
                null,
                Armatures.BIPED.get().toolL,
                accessor,
                Armatures.BIPED
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, SwampBalance.AUTO_ATTACK_BASIS_SPEED)
        );
        TWIN_FANGS_AUTO3 = builder.nextAccessor(
            "biped/combat/twin_fangs_auto3",
            (accessor) -> (ComboAttackAnimation) new ComboAttackAnimation(
                0.06f,
                accessor,
                Armatures.BIPED,
                new AttackAnimation.Phase(
                    0.0f, 0.12f, 0.12f, 0.28f, 0.30f, Float.MAX_VALUE,
                    InteractionHand.MAIN_HAND,
                    AttackAnimation.JointColliderPair.of(Armatures.BIPED.get().toolR, null),
                    AttackAnimation.JointColliderPair.of(Armatures.BIPED.get().toolL, null)
                )
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, SwampBalance.AUTO3_BASIS_SPEED)
        );
        TWIN_FANGS_AUTO4 = builder.nextAccessor(
            "biped/combat/twin_fangs_auto4",
            (accessor) -> (ComboAttackAnimation) new ComboAttackAnimation(
                0.06f,
                accessor,
                Armatures.BIPED,
                new AttackAnimation.Phase(
                    0.0f, 0.16f, 0.16f, 0.34f, 0.38f, Float.MAX_VALUE,
                    InteractionHand.MAIN_HAND,
                    AttackAnimation.JointColliderPair.of(Armatures.BIPED.get().toolR, null),
                    AttackAnimation.JointColliderPair.of(Armatures.BIPED.get().toolL, null)
                )
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, SwampBalance.AUTO4_BASIS_SPEED)
        );
        TWIN_FANGS_DASH = builder.nextAccessor(
            "biped/combat/twin_fangs_dash",
            (accessor) -> (DashAttackAnimation) new DashAttackAnimation(
                0.06f,
                accessor,
                Armatures.BIPED,
                new AttackAnimation.Phase(
                    0.0f, 0.10f, 0.10f, 0.28f, 0.34f, Float.MAX_VALUE,
                    InteractionHand.MAIN_HAND,
                    AttackAnimation.JointColliderPair.of(Armatures.BIPED.get().toolR, null),
                    AttackAnimation.JointColliderPair.of(Armatures.BIPED.get().toolL, null)
                )
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, SwampBalance.DASH_BASIS_SPEED)
        );
        TWIN_FANGS_AIRSLASH = builder.nextAccessor(
            "biped/combat/twin_fangs_airslash",
            (accessor) -> (AirSlashAnimation) new AirSlashAnimation(
                0.06f, 0.12f, 0.28f, 0.32f,
                ColliderPreset.DUAL_SWORD_AIR_SLASH,
                Armatures.BIPED.get().torso,
                accessor,
                Armatures.BIPED
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, SwampBalance.AIRSLASH_BASIS_SPEED)
        );
        TWIN_FANGS_THROW_R = builder.nextAccessor(
            "biped/combat/twin_fangs_throw_r",
            (accessor) -> new StaticAnimation(0.08f, true, accessor, Armatures.BIPED)
        );
        TWIN_FANGS_THROW_L = builder.nextAccessor(
            "biped/combat/twin_fangs_throw_l",
            (accessor) -> new StaticAnimation(0.08f, true, accessor, Armatures.BIPED)
        );

        LICH_KATANA_IDLE = builder.nextAccessor(
            "biped/living/lich_katana_idle",
            (accessor) -> new StaticAnimation(true, accessor, Armatures.BIPED)
        );
        LICH_KATANA_WALK = builder.nextAccessor(
            "biped/living/lich_katana_walk",
            (accessor) -> new MovementAnimation(true, accessor, Armatures.BIPED)
        );
        LICH_KATANA_RUN = builder.nextAccessor(
            "biped/living/lich_katana_run",
            (accessor) -> new MovementAnimation(true, accessor, Armatures.BIPED)
        );
        LICH_KATANA_GUARD = builder.nextAccessor(
            "biped/skill/lich_katana_guard",
            (accessor) -> new StaticAnimation(true, accessor, Armatures.BIPED)
        );
        LICH_REVOLVER_AIMING = builder.nextAccessor(
            "biped/skill/lich_revolver_aiming",
            (accessor) -> new StaticAnimation(0.12f, true, accessor, Armatures.BIPED)
                .addProperty(
                    yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty.POSE_MODIFIER,
                    (animation, pose, entitypatch, time, partialTicks) -> {
                        var entity = entitypatch.getOriginal();
                        if (entity == null || !pose.hasTransform("Arm_L")) {
                            return;
                        }
                        float pitch = entity.getViewXRot(partialTicks);
                        float viewYaw = entity.getViewYRot(partialTicks);
                        if (entity.level().isClientSide
                                && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                            pitch = ClientHooks.getAimPitch(entity, partialTicks);
                            viewYaw = ClientHooks.getAimYaw(entity, partialTicks);
                        }
                        pitch = net.minecraft.util.Mth.clamp(pitch, -80.0f, 80.0f);
                        float relYaw = net.minecraft.util.Mth.clamp(
                            net.minecraft.util.Mth.wrapDegrees(viewYaw - entitypatch.getYRot()),
                            -75.0f,
                            75.0f
                        );
                        pose.orElseEmpty("Arm_L").rotation()
                            .mul(new org.joml.Quaternionf().rotateY((float) Math.toRadians(-relYaw)))
                            .mul(new org.joml.Quaternionf().rotateX((float) Math.toRadians(pitch)));
                    }
                )
        );
        GRAB_HOLD_RIGHT = builder.nextAccessor(
            "biped/skill/grab_hold_right",
            (accessor) -> new StaticAnimation(0.06f, true, accessor, Armatures.BIPED)
        );
        GRAB_HOLD_LEFT = builder.nextAccessor(
            "biped/skill/grab_hold_left",
            (accessor) -> new StaticAnimation(0.06f, true, accessor, Armatures.BIPED)
        );
        GRAB_PUNCH_RIGHT = builder.nextAccessor(
            "biped/skill/grab_punch_right",
            (accessor) -> new StaticAnimation(0.02f, false, accessor, Armatures.BIPED)
        );
        GRAB_PUNCH_LEFT = builder.nextAccessor(
            "biped/skill/grab_punch_left",
            (accessor) -> new StaticAnimation(0.02f, false, accessor, Armatures.BIPED)
        );
        LICH_KATANA_AUTO1 = builder.nextAccessor(
            "biped/combat/lich_katana_auto1",
            (accessor) -> (ComboAttackAnimation) new ComboAttackAnimation(
                0.05f, 0.15f, 0.25f, 0.25f,
                null,
                Armatures.BIPED.get().toolR,
                accessor,
                Armatures.BIPED
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, 1.6f)
        );
        LICH_KATANA_AUTO2 = builder.nextAccessor(
            "biped/combat/lich_katana_auto2",
            (accessor) -> (ComboAttackAnimation) new ComboAttackAnimation(
                0.05f, 0.20f, 0.30f, 0.30f,
                null,
                Armatures.BIPED.get().toolR,
                accessor,
                Armatures.BIPED
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, 1.6f)
        );
        LICH_KATANA_AUTO3 = builder.nextAccessor(
            "biped/combat/lich_katana_auto3",
            (accessor) -> (ComboAttackAnimation) new ComboAttackAnimation(
                0.10f, 0.15f, 0.25f, 0.50f,
                null,
                Armatures.BIPED.get().toolR,
                accessor,
                Armatures.BIPED
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, 1.6f)
        );
        LICH_KATANA_DASH = builder.nextAccessor(
            "biped/combat/lich_katana_dash",
            (accessor) -> (DashAttackAnimation) new DashAttackAnimation(
                0.10f, 0.05f, 0.05f, 0.15f, 0.60f,
                null,
                Armatures.BIPED.get().toolR,
                accessor,
                Armatures.BIPED,
                true
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, 1.6f)
        );
        LICH_KATANA_AIRSLASH = builder.nextAccessor(
            "biped/combat/lich_katana_airslash",
            (accessor) -> (AirSlashAnimation) new AirSlashAnimation(
                0.08f, 0.14f, 0.28f, 0.45f,
                ColliderPreset.UCHIGATANA,
                Armatures.BIPED.get().torso,
                accessor,
                Armatures.BIPED
            ).addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, 2.0f)
        );
    }

    private static void registerWeaponPresets(WeaponCapabilityPresetRegistryEvent event) {
        event.getTypeEntry().put(
            ResourceLocation.fromNamespaceAndPath("swampwanderer", "twin_fangs"),
            TWIN_FANGS_PRESET
        );
        event.getTypeEntry().put(
            ResourceLocation.fromNamespaceAndPath("swampwanderer", "shadow_tanto"),
            SHADOW_TANTO_PRESET
        );
        event.getTypeEntry().put(
            ResourceLocation.fromNamespaceAndPath("swampwanderer", "gladiator_hatchets"),
            GLADIATOR_HATCHETS_PRESET
        );
        event.getTypeEntry().put(
            ResourceLocation.fromNamespaceAndPath("swampwanderer", "goblin_slayer_partisan"),
            GOBLIN_SLAYER_PARTISAN_PRESET
        );
        event.getTypeEntry().put(
            ResourceLocation.fromNamespaceAndPath("swampwanderer", "lich_katana_revolver"),
            LICH_KATANA_REVOLVER_PRESET
        );
    }
}
