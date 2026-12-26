package com.swampwanderer.entity.boss;

import com.swampwanderer.entity.ForgottenSwampWandererEntity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BossSkillScheduler {
    private final ForgottenSwampWandererEntity boss;

    public int animationLockTicks = 0;
    public int recoveryTicks = 0;
    public int skillCooldownTicks = 40;

    private final EnumMap<BossSkill, Integer> skillCooldowns = new EnumMap<>(BossSkill.class);

    public int clawSwipeCd = 0;
    public int dualSlashCd = 0;
    public int rangedPokeCooldown = 28;
    public int rangedPunishIcd = 0;

    public BossSkill lastUsedSkill = null;
    public final Map<UUID, Double> threatMap = new HashMap<>();

    public BossSkillScheduler(ForgottenSwampWandererEntity boss) {
        this.boss = boss;
        for (BossSkill s : BossSkill.values()) {
            this.skillCooldowns.put(s, 0);
        }
    }

    public int getCooldown(BossSkill skill) {
        return this.skillCooldowns.getOrDefault(skill, 0);
    }

    public boolean isReady(BossSkill skill) {
        return this.getCooldown(skill) <= 0;
    }

    public void tickTimers() {
        if (this.animationLockTicks > 0) {
            --this.animationLockTicks;
        }
        if (this.animationLockTicks == 0 && this.skillCooldownTicks > 0) {
            --this.skillCooldownTicks;
        }
        this.reduceActiveSkillCooldowns(1);
    }

    public void tickSecondaryCooldowns() {
        if (this.rangedPunishIcd > 0) --this.rangedPunishIcd;
        if (this.clawSwipeCd > 0) --this.clawSwipeCd;
        if (this.dualSlashCd > 0) --this.dualSlashCd;
    }

    public void applyRegularSkillCooldowns(BossSkill skill) {
        int fireBonus = this.boss.isOnFire() ? 10 : 0;
        this.skillCooldownTicks = this.boss.isPhase2() ? 60 : 80;
        int baseCd = this.boss.isPhase2() ? skill.cdPhase2 : skill.cdPhase1;
        if (baseCd > 0) {
            this.skillCooldowns.put(skill, Math.max(0, baseCd - fireBonus));
        }
    }

    public void reduceActiveSkillCooldowns(int amount) {
        for (BossSkill s : BossSkill.values()) {
            int cur = this.skillCooldowns.getOrDefault(s, 0);
            if (cur > 0) {
                this.skillCooldowns.put(s, Math.max(0, cur - amount));
            }
        }
    }

    public void onPlayerHitBoss(UUID playerId, float damage) {
        this.threatMap.merge(playerId, (double) damage, Double::sum);
        if (this.skillCooldownTicks > 0) {
            this.skillCooldownTicks = Math.max(0, this.skillCooldownTicks - 8);
        }
        this.reduceActiveSkillCooldowns(4);
    }

    public void onFireIgnite() {
        this.reduceActiveSkillCooldowns(10);
    }

    public void updateThreatTable() {
        if (this.boss.tickCount % 20 == 0) {
            Iterator<Map.Entry<UUID, Double>> it = this.threatMap.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Double> entry = it.next();
                double decayed = entry.getValue() * 0.85;
                if (decayed < 0.1) {
                    it.remove();
                } else {
                    entry.setValue(decayed);
                }
            }
        }
        if (com.swampwanderer.classes.ClassActiveSkillsHandler.isMobTaunted(this.boss.getUUID())) {
            LivingEntity cur = this.boss.getTarget();
            if (cur != null && cur.isAlive() && !cur.isSpectator()
                && !(cur instanceof Player cp && com.swampwanderer.combat.CoopDownedSystem.isDowned(cp.getUUID()))) {
                return;
            }
        }
        List<Player> players = this.boss.getValidPlayersInRange(32.0);
        if (players.isEmpty()) {
            this.boss.setTarget(null);
            return;
        }
        Player top = players.stream()
            .max(Comparator.<Player>comparingDouble(p -> this.threatMap.getOrDefault(p.getUUID(), 0.0))
                .thenComparingDouble(p -> -this.boss.distanceToSqr(p)))
            .orElse(players.get(0));
        this.boss.setTarget(top);
    }

    public Player pickOffTargetPlayer(List<Player> players, Player mainTarget) {
        List<Player> others = players.stream().filter(p -> p != mainTarget).toList();
        if (others.isEmpty() || this.boss.getRandom().nextFloat() >= 0.38f) {
            return mainTarget;
        }
        return others.stream()
            .max(Comparator.comparingDouble(p -> {
                double score = 0.0;
                if (p.getHealth() < p.getMaxHealth() * 0.5f) score += 2.0;
                if (this.boss.distanceToSqr(p) > 36.0) score += 1.5;
                return score;
            }))
            .orElse(mainTarget);
    }

    public BossSkill selectNextWeightedSkill(LivingEntity target, double dist, boolean elevated, Player validSakuraTarget) {
        Map<BossSkill, Integer> pool = new LinkedHashMap<>();
        if (this.boss.isPhase2() && validSakuraTarget != null && this.isReady(BossSkill.SAKURA_BLOOM)) {
            pool.put(BossSkill.SAKURA_BLOOM, BossSkill.SAKURA_BLOOM.weight);
        }
        if (this.isReady(BossSkill.ROOT_LASH) && dist <= 24.0) {
            pool.put(BossSkill.ROOT_LASH, BossSkill.ROOT_LASH.weight);
        }
        if (this.boss.isPhase2() && !elevated && this.isReady(BossSkill.IMPALE_RAM) && dist > 5.0 && dist <= 22.0) {
            pool.put(BossSkill.IMPALE_RAM, BossSkill.IMPALE_RAM.weight);
        }
        if (!elevated && this.isReady(BossSkill.AOE_SWEEP) && dist <= 6.0) {
            pool.put(BossSkill.AOE_SWEEP, BossSkill.AOE_SWEEP.weight);
        }
        if (!this.boss.isPhase2() && this.isReady(BossSkill.TOXIC_SPIT) && dist <= 26.0) {
            pool.put(BossSkill.TOXIC_SPIT, BossSkill.TOXIC_SPIT.weight);
        }
        if (this.isReady(BossSkill.PETAL_NOVA) && dist <= 20.0) {
            pool.put(BossSkill.PETAL_NOVA, BossSkill.PETAL_NOVA.weight);
        }
        if (pool.size() > 1 && this.lastUsedSkill != null) {
            pool.remove(this.lastUsedSkill);
        }
        return pickWeighted(pool, this.boss.getRandom());
    }

    private static BossSkill pickWeighted(Map<BossSkill, Integer> weights, RandomSource random) {
        int total = 0;
        for (int w : weights.values()) total += w;
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        int acc = 0;
        for (Map.Entry<BossSkill, Integer> entry : weights.entrySet()) {
            acc += entry.getValue();
            if (roll < acc) return entry.getKey();
        }
        return null;
    }
}
