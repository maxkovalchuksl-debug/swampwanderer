package com.swampwanderer.combat;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.classes.ClassActiveSkillsHandler;
import com.swampwanderer.classes.ClassAllyHelper;
import com.swampwanderer.classes.ClassDuelistHandler;
import com.swampwanderer.classes.PlayerClassData;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import com.swampwanderer.progression.ProgressionAttachments;
import com.swampwanderer.progression.ProgressionNetwork;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-side sync for Phase 5 HUD overlays:
 * - Role-tailored Party HUD (#12, #44)
 * - Proc & Cooldown Bar (#26)
 * - Floating Damage Numbers (#16)
 * Zero client imports — safe on dedicated server.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class CombatHudSyncSystem {
    public static final byte DMG_CAT_NORMAL = 0;
    public static final byte DMG_CAT_SPELL = 1;
    public static final byte DMG_CAT_WEAPON_ABILITY = 2;
    public static final byte DMG_CAT_OTHER = 3;
    public static final byte DMG_CAT_HEAL = 4;

    private static final Set<UUID> HAD_PARTY = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> HAD_PROCS = ConcurrentHashMap.newKeySet();

    private CombatHudSyncSystem() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int tc = server.getTickCount();
        if (tc % 10 == 0) {
            syncPartyHuds(server);
        }
        if (tc % 5 == 0) {
            syncProcBars(server);
        }
    }

    private static void syncPartyHuds(MinecraftServer server) {
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            ListTag members = new ListTag();
            int count = 0;
            for (ServerPlayer cand : viewer.serverLevel().getPlayers(p -> p != viewer)) {
                if (!cand.isAlive() && !CoopDownedSystem.isDowned(cand.getUUID())) {
                    continue;
                }
                if (!ClassAllyHelper.isAlly(viewer, cand)) {
                    continue;
                }
                if (count >= 8) {
                    break;
                }
                CompoundTag m = new CompoundTag();
                m.putString("name", cand.getScoreboardName());
                m.putInt("id", cand.getId());
                m.putFloat("hp", cand.getHealth());
                m.putFloat("maxHp", Math.max(1.0f, cand.getMaxHealth()));
                m.putFloat("abs", cand.getAbsorptionAmount());
                m.putFloat("mana", IronsSpellbooksCompat.getMana(cand));
                m.putFloat("maxMana", IronsSpellbooksCompat.getMaxMana(cand));

                PlayerClassData cd = cand.getData(ProgressionAttachments.PLAYER_PROGRESSION).getClassData();
                m.putString("cls", cd.getCenterClass() != null ? cd.getCenterClass().id() : "");
                String sub = "";
                if (cd.getActiveWarriorSubclass() != null) {
                    sub = cd.getActiveWarriorSubclass().id();
                } else if (cd.getActiveMageSubclass() != null) {
                    sub = cd.getActiveMageSubclass().id();
                }
                m.putString("sub", sub);
                m.putByte("downed", CoopDownedSystem.getDownedPhase(cand.getUUID()));
                m.putInt("downTicks", CoopDownedSystem.getDownedTicksLeft(cand));
                m.putInt("aggro", ThreatSystem.countHostilesTargeting(cand));

                int buffs = 0;
                int debuffs = 0;
                for (MobEffectInstance eff : cand.getActiveEffects()) {
                    MobEffectCategory cat = eff.getEffect().value().getCategory();
                    if (cat == MobEffectCategory.BENEFICIAL) {
                        buffs++;
                    } else if (cat == MobEffectCategory.HARMFUL) {
                        debuffs++;
                    }
                }
                m.putInt("buffs", buffs);
                m.putInt("debuffs", debuffs);
                m.putDouble("x", cand.getX());
                m.putDouble("y", cand.getY());
                m.putDouble("z", cand.getZ());
                members.add(m);
                count++;
            }

            UUID vid = viewer.getUUID();
            if (count > 0) {
                HAD_PARTY.add(vid);
                CompoundTag tag = new CompoundTag();
                tag.put("members", members);
                PacketDistributor.sendToPlayer(viewer, new ProgressionNetwork.PartySyncPayload(tag));
            } else if (HAD_PARTY.remove(vid)) {
                CompoundTag empty = new CompoundTag();
                empty.put("members", new ListTag());
                PacketDistributor.sendToPlayer(viewer, new ProgressionNetwork.PartySyncPayload(empty));
            }
        }
    }

    private static void syncProcBars(MinecraftServer server) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            long now = sp.level().getGameTime();
            ListTag entries = new ListTag();

            // Active class skill buffs
            for (Map.Entry<String, Long> e : ClassActiveSkillsHandler.getActiveBuffRemainingTicks(sp).entrySet()) {
                String badge = switch (e.getKey()) {
                    case "rage" -> "RG";
                    case "taunt" -> "TN";
                    case "bastion" -> "BS";
                    case "overload" -> "OV";
                    case "stone" -> "PS";
                    case "not_today" -> "NT";
                    default -> "BF";
                };
                entries.add(makeEntry(e.getKey(), badge, 0, e.getValue().intValue(), false));
            }

            // Duelist & Battle Mage stacks/procs
            for (ClassDuelistHandler.HudProcSnapshot snap : ClassDuelistHandler.collectHudProcs(sp)) {
                entries.add(makeEntry(snap.id(), snap.badge(), snap.stacks(), snap.ticksLeft(), snap.isCooldown()));
            }

            // Sekiro Guard Counter & Perfect Dodge buffs
            int gc = PostureCombatSystem.getGuardCounterTicksLeft(sp);
            if (gc > 0) {
                entries.add(makeEntry("guard_counter", "GC", 0, gc, false));
            }
            int pd = PostureCombatSystem.getPerfectDodgeTicksLeft(sp);
            if (pd > 0) {
                entries.add(makeEntry("perfect_dodge", "PD", 0, pd, false));
            }
            if (sp.hasEffect(SwampWandererMod.QUEN_SHIELD)) {
                MobEffectInstance eff = sp.getEffect(SwampWandererMod.QUEN_SHIELD);
                entries.add(makeEntry("quen", "QN", 0, eff != null ? eff.getDuration() : 20, false));
            }
            if (sp.hasEffect(SwampWandererMod.VISCOUS_ARMOR)) {
                MobEffectInstance eff = sp.getEffect(SwampWandererMod.VISCOUS_ARMOR);
                entries.add(makeEntry("viscous", "VA", 0, eff != null ? eff.getDuration() : 20, false));
            }

            // Berserk charged heavy cooldown
            int bhCd = BerserkHeavyAttackSystem.getCooldownTicksLeft(sp);
            if (bhCd > 0) {
                entries.add(makeEntry("berserk_heavy_cd", "BH", 0, bhCd, true));
            }

            // Class skill cooldowns
            PlayerClassData cd = sp.getData(ProgressionAttachments.PLAYER_PROGRESSION).getClassData();
            for (Map.Entry<String, Long> e : cd.getSkillCooldownsView().entrySet()) {
                long rem = e.getValue() - now;
                if (rem > 0L) {
                    String badge = shortenPerkBadge(e.getKey());
                    entries.add(makeEntry("cd_" + e.getKey(), badge, 0, (int) Math.min(Integer.MAX_VALUE, rem), true));
                }
            }

            UUID pid = sp.getUUID();
            if (!entries.isEmpty()) {
                HAD_PROCS.add(pid);
                CompoundTag tag = new CompoundTag();
                tag.put("entries", entries);
                PacketDistributor.sendToPlayer(sp, new ProgressionNetwork.ProcHudSyncPayload(tag));
            } else if (HAD_PROCS.remove(pid)) {
                CompoundTag empty = new CompoundTag();
                empty.put("entries", new ListTag());
                PacketDistributor.sendToPlayer(sp, new ProgressionNetwork.ProcHudSyncPayload(empty));
            }
        }
    }

    private static CompoundTag makeEntry(String id, String badge, int stacks, int ticksLeft, boolean isCd) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putString("badge", badge);
        t.putInt("stacks", stacks);
        t.putInt("ticks", ticksLeft);
        t.putBoolean("cd", isCd);
        return t;
    }

    private static String shortenPerkBadge(String perkId) {
        if (perkId == null || perkId.isEmpty()) {
            return "CD";
        }
        String tail = perkId.contains(":") ? perkId.substring(perkId.indexOf(':') + 1) : perkId;
        if (tail.startsWith("rage")) return "RG";
        if (tail.startsWith("taunt")) return "TN";
        if (tail.startsWith("bastion")) return "BS";
        if (tail.startsWith("overload")) return "OV";
        if (tail.startsWith("revive")) return "RV";
        if (tail.startsWith("stone")) return "PS";
        if (tail.startsWith("not_today")) return "NT";
        if (tail.startsWith("blade_dance")) return "BD";
        if (tail.startsWith("arcane_blade")) return "AB";
        return tail.length() >= 2 ? tail.substring(0, 2).toUpperCase() : tail.toUpperCase();
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getNewDamage() < 0.1f) {
            return;
        }
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim) {
            return;
        }
        byte cat = classifyDamage(source);
        boolean crit = (cat == DMG_CAT_NORMAL || cat == DMG_CAT_WEAPON_ABILITY)
            && DummyDamageMeter.wasRecentCrit(attacker);

        ProgressionNetwork.DamageNumberPayload payload = new ProgressionNetwork.DamageNumberPayload(
            victim.getX(),
            victim.getY() + victim.getBbHeight() * 0.78,
            victim.getZ(),
            event.getNewDamage(),
            cat,
            crit
        );
        PacketDistributor.sendToPlayer(attacker, payload);
        if (victim instanceof ServerPlayer vp) {
            PacketDistributor.sendToPlayer(vp, payload);
        }
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || !(target instanceof ServerPlayer sp) || event.getAmount() < 0.5f) {
            return;
        }
        ProgressionNetwork.DamageNumberPayload payload = new ProgressionNetwork.DamageNumberPayload(
            sp.getX(),
            sp.getY() + sp.getBbHeight() * 0.85,
            sp.getZ(),
            event.getAmount(),
            DMG_CAT_HEAL,
            false
        );
        PacketDistributor.sendToPlayer(sp, payload);
    }

    private static byte classifyDamage(DamageSource source) {
        if (WeaponAbilitySystem.isWeaponAbility(source)) {
            return DMG_CAT_WEAPON_ABILITY;
        }
        if (source.getClass().getName().endsWith("SpellDamageSource")
            || source.typeHolder().unwrapKey()
                .map(k -> "irons_spellbooks".equals(k.location().getNamespace()))
                .orElse(false)) {
            return DMG_CAT_SPELL;
        }
        if (source.is(DamageTypes.MAGIC)
            || source.is(DamageTypes.INDIRECT_MAGIC)
            || source.is(DamageTypes.WITHER)
            || source.is(DamageTypes.ON_FIRE)
            || source.is(DamageTypes.IN_FIRE)
            || source.getDirectEntity() instanceof AreaEffectCloud) {
            return DMG_CAT_OTHER;
        }
        return DMG_CAT_NORMAL;
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        HAD_PARTY.remove(id);
        HAD_PROCS.remove(id);
    }
}
