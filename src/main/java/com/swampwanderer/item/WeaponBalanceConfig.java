package com.swampwanderer.item;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Editable JSON config (config/swampwanderer_weapons.json) for weapon balance numbers.
 */
public final class WeaponBalanceConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("SwampWandererWeaponConfig");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("swampwanderer_weapons.json");

    private static WeaponBalanceConfig INSTANCE;
    private static int VERSION = 1;

    public static int getVersion() {
        return VERSION;
    }

    // Lich Black Katana
    public double katanaDamage = 32.0;
    public double katanaAttackSpeed = 1.6;
    public double backstabDamage = 33.0;
    public double backstabRange = 36.0;
    public int backstabCooldownTicks = 60;
    public double quenManaPerSecond = 10.0;
    public double quenDamageManaMultiplier = 2.0;

    // Lich Walker Revolver
    public double revolverNormalDamage = 27.0;
    public double revolverChargedDamage = 53.0;
    public double revolverRange = 50.0;
    public int revolverMaxAmmo = 6;
    public int revolverReloadTicks = 40;
    public int revolverNormalCooldownTicks = 8;
    public int revolverChargedCooldownTicks = 24;
    public double revolverChargedManaCost = 50.0;
    public double revolverChargedManaPct = 0.25;
    public double revolverReloadDamage = 100.0;
    public int revolverChargedStunTicks = 40;

    // Twin Bog-Iron Fangs
    public double twinFangsDamage = 6.0;
    public double twinFangsAttackSpeed = 2.0;
    public double twinFangsComboBonusPerStack = 0.20;
    public int twinFangsMaxComboStacks = 5;
    public int twinFangsComboWindowTicks = 60;
    public double twinFangsArmorShredPct = 0.10;

    // Chimera Rider's Yamato
    public double chimeraYamatoDamage = 14.0;
    public double chimeraYamatoAttackSpeed = 1.5;
    public double chimeraYamatoRange = 0.5;
    public double chimeraYamatoLightningDamage = 3.0;

    // Bloodsand Bastion (Тризубець Славути)
    public double bloodsandBastionDamage = 20.0;
    public double bloodsandBastionAttackSpeed = 1.2;
    public double bloodsandBastionRange = 1.0;
    public double bloodsandBastionArmor = 2.0;
    public double bloodsandBastionKnockbackRes = 0.15;

    // The Hive-Crook (Bee Queen Staff)
    public double hiveCrookDamage = 7.0;
    public double hiveCrookAttackSpeed = 1.3;
    public double hiveCrookNatureSpellPower = 0.20;
    public double hiveCrookSpellPower = 0.10;
    public double hiveCrookMaxMana = 75.0;
    public double hiveCrookManaRegen = 0.15;
    public double hiveCrookCooldownReduction = 0.10;

    // Shadow Twin Tanto (Shadow Assassin miniboss weapon)
    public double shadowTantoDamage = 12.0;
    public double shadowTantoAttackSpeed = 2.1;
    public double shadowTantoBlindSpotManaCost = 20.0;
    public int shadowTantoBlindSpotCooldownTicks = 240;
    public int shadowTantoSmokeDurationTicks = 60;
    public int shadowTantoSpeedDurationTicks = 80;
    public int shadowTantoAmbushWindowTicks = 100;
    public double shadowTantoAmbushBonusPct = 0.25;

    // Gladiator Twin Hatchets (Gladiator miniboss Berserker weapon)
    public double gladiatorHatchetsDamage = 14.0;
    public double gladiatorHatchetsAttackSpeed = 1.65;
    public double gladiatorHatchetsFuryManaCost = 25.0;
    public int gladiatorHatchetsFuryCooldownTicks = 280;
    public int gladiatorHatchetsFuryDurationTicks = 100;
    public double gladiatorHatchetsFuryAtkSpeedBonusPct = 0.30;
    public double gladiatorHatchetsFuryDamageBonusPct = 0.15;
    public double gladiatorHatchetsFuryIncomingVulnPct = 0.10;

    // Goblin Slayer Partisan & Shield (Goblin Slayer Tank miniboss weapon)
    public double goblinSlayerPartisanDamage = 12.5;
    public double goblinSlayerPartisanAttackSpeed = 1.25;
    public double goblinSlayerPartisanRange = 0.75;
    public double goblinSlayerPartisanArmor = 2.0;
    public double goblinSlayerPartisanKnockbackRes = 0.10;
    public double goblinSlayerPartisanCallManaCost = 25.0;
    public int goblinSlayerPartisanCallCooldownTicks = 280;
    public double goblinSlayerPartisanCallRadius = 5.0;
    public int goblinSlayerPartisanCallDebuffTicks = 60;
    public double goblinSlayerPartisanCallShieldPerEnemy = 4.0;
    public double goblinSlayerPartisanCallShieldMax = 12.0;
    public int goblinSlayerPartisanCallShieldDurationTicks = 120;

    public static synchronized WeaponBalanceConfig get() {
        if (INSTANCE == null) {
            INSTANCE = loadOrCreate();
        }
        return INSTANCE;
    }

    public static synchronized void save() {
        if (INSTANCE == null) {
            INSTANCE = new WeaponBalanceConfig();
        }
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (IOException e) {
            LOGGER.warn("Failed to save weapon balance config at {}", CONFIG_PATH, e);
        }
        VERSION++;
    }

    public static synchronized void resetDefaults() {
        INSTANCE = new WeaponBalanceConfig();
        save();
    }

    private static WeaponBalanceConfig loadOrCreate() {
        WeaponBalanceConfig cfg = new WeaponBalanceConfig();
        try {
            if (Files.exists(CONFIG_PATH)) {
                String json = Files.readString(CONFIG_PATH);
                WeaponBalanceConfig loaded = GSON.fromJson(json, WeaponBalanceConfig.class);
                if (loaded != null) {
                    cfg = loaded;
                }
            }
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(cfg));
        } catch (IOException e) {
            LOGGER.warn("Failed to load weapon balance config at {}", CONFIG_PATH, e);
        }
        return cfg;
    }
}
