package com.swampwanderer.progression;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.compat.EpicFightSkillBridge;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Loads progression config on startup and reapplies stats/skills across player lifecycle events.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID)
public final class ProgressionEvents {
    private ProgressionEvents() {}

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        ProgressionConfigManager.load();
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ProgressionConfigManager.applyToPlayer(player);
            IronsSpellbooksCompat.unlockEldritchSpells(player);
            ProgressionNetwork.syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ProgressionConfigManager.applyToPlayer(player);
            IronsSpellbooksCompat.unlockEldritchSpells(player);
            ProgressionNetwork.syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ProgressionConfigManager.applyToPlayer(player);
            IronsSpellbooksCompat.unlockEldritchSpells(player);
            ProgressionNetwork.syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EpicFightSkillBridge.tickCoexistingSkills(player);
            PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
            if (data.getQuenCooldownTicks() > 0) {
                data.setQuenCooldownTicks(data.getQuenCooldownTicks() - 1);
            }
            if (data.getQuenShieldHp() > 0.0f && !player.hasEffect(SwampWandererMod.QUEN_SHIELD)) {
                data.setQuenShieldHp(0.0f);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasEffect(SwampWandererMod.QUEN_SHIELD)) {
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        float shield = data.getQuenShieldHp();
        if (shield <= 0.0f) {
            player.removeEffect(SwampWandererMod.QUEN_SHIELD);
            return;
        }
        float dmg = event.getAmount();
        if (dmg <= 0.0f) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (dmg < shield) {
            data.setQuenShieldHp(shield - dmg);
            event.setCanceled(true);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.3f);
            level.sendParticles(ParticleTypes.GLOW, player.getX(), player.getY() + 1.0, player.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
        } else {
            data.setQuenShieldHp(0.0f);
            player.removeEffect(SwampWandererMod.QUEN_SHIELD);
            event.setAmount(Math.max(0.0f, dmg - shield));
            level.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0f, 1.4f);
            level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.6, 0.6, 0.6, 0.12);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(3.5))) {
                if (target != player && target instanceof Enemy) {
                    Vec3 push = target.position().subtract(player.position()).normalize().scale(0.85);
                    target.push(push.x, 0.35, push.z);
                    target.hurt(level.damageSources().magic(), 4.0f);
                }
            }
        }
    }

    public static void activateQuen(ServerPlayer player) {
        if (player == null) {
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        int cd = data.getQuenCooldownTicks();
        if (cd > 0) {
            int sec = Math.max(1, (cd + 19) / 20);
            player.displayClientMessage(
                Component.translatable("message.swampwanderer.quen_cooldown", sec).withStyle(ChatFormatting.GOLD),
                true
            );
            return;
        }
        data.setQuenShieldHp(12.0f);
        data.setQuenCooldownTicks(300);
        player.addEffect(new MobEffectInstance(SwampWandererMod.QUEN_SHIELD, 20 * 30, 0, false, false, true));
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.1f);
        level.sendParticles(ParticleTypes.GLOW, player.getX(), player.getY() + 1.0, player.getZ(), 18, 0.5, 0.6, 0.5, 0.08);
        player.displayClientMessage(
            Component.translatable("message.swampwanderer.quen_activated").withStyle(ChatFormatting.YELLOW),
            true
        );
    }

    @SubscribeEvent
    public static void onPlayerDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        for (int i = 0; i < PlayerProgressionData.EXTRA_BAG_SIZE; i++) {
            ItemStack stack = data.getExtraBagStack(i);
            if (!stack.isEmpty()) {
                ItemEntity drop = new ItemEntity(
                    player.level(),
                    player.getX(),
                    player.getY() + 0.5,
                    player.getZ(),
                    stack.copy()
                );
                drop.setPickUpDelay(40);
                event.getDrops().add(drop);
                data.setExtraBagStack(i, ItemStack.EMPTY);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        EpicFightSkillBridge.clearPlayerAuxContainers(event.getEntity().getUUID());
    }
}
