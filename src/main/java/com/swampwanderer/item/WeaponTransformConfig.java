package com.swampwanderer.item;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Editable JSON config (config/swampwanderer_weapon_transforms.json) for weapon
 * position, rotation, and scale in the player's right and left hands.
 */
public final class WeaponTransformConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("SwampWandererWeaponTransforms");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("swampwanderer_weapon_transforms.json");

    private static WeaponTransformConfig INSTANCE;

    public static final class HandTransform {
        public float posX;
        public float posY;
        public float posZ;
        public float rotX;
        public float rotY;
        public float rotZ;
        public float scale = 1.0f;

        public HandTransform() {}

        public HandTransform(float posX, float posY, float posZ, float rotX, float rotY, float rotZ, float scale) {
            this.posX = posX;
            this.posY = posY;
            this.posZ = posZ;
            this.rotX = rotX;
            this.rotY = rotY;
            this.rotZ = rotZ;
            this.scale = scale;
        }

        public void apply(PoseStack poseStack) {
            poseStack.translate(posX, posY, posZ);
            if (rotY != 0.0f) poseStack.mulPose(Axis.YP.rotationDegrees(rotY));
            if (rotX != 0.0f) poseStack.mulPose(Axis.XP.rotationDegrees(rotX));
            if (rotZ != 0.0f) poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));
            if (scale != 1.0f) {
                float s = Math.max(0.05f, scale);
                poseStack.scale(s, s, s);
            }
        }
    }

    public static final class WeaponPairTransform {
        public HandTransform rightHand = new HandTransform(0, 0, 0, 0, 0, 0, 1.0f);
        public HandTransform leftHand = new HandTransform(0, 0, 0, 0, 0, 0, 1.0f);

        public WeaponPairTransform() {}

        public WeaponPairTransform(HandTransform rightHand, HandTransform leftHand) {
            this.rightHand = rightHand;
            this.leftHand = leftHand;
        }
    }

    public Map<String, WeaponPairTransform> weapons = new LinkedHashMap<>();

    private static Map<String, WeaponPairTransform> defaultWeapons() {
        Map<String, WeaponPairTransform> map = new LinkedHashMap<>();
        map.put("lich_black_katana", new WeaponPairTransform(
            new HandTransform(0.0f, -1.25f / 16.0f, 0.75f / 16.0f, 0.0f, 0.0f, 0.0f, 1.0f),
            new HandTransform(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f)
        ));
        map.put("lich_walker_revolver", new WeaponPairTransform(
            new HandTransform(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f),
            new HandTransform(0.0f, 2.00f / 16.0f, 2.50f / 16.0f, 5.0f, 0.0f, 0.0f, 1.0f)
        ));
        map.put("twin_bog_iron_fangs", new WeaponPairTransform(
            new HandTransform(0.0f, 0.12f, 0.0f, 0.0f, 0.0f, 0.0f, 0.8f),
            new HandTransform(0.0f, 0.12f, 0.0f, 0.0f, 0.0f, 0.0f, 0.8f)
        ));
        map.put("chimera_yamato", new WeaponPairTransform(
            new HandTransform(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f),
            new HandTransform(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f)
        ));
        map.put("bloodsand_bastion", new WeaponPairTransform(
            new HandTransform(0.0f, 0.28f, 0.0f, 2.0f, 90.0f, 0.0f, 1.0f),
            new HandTransform(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f)
        ));
        map.put("hive_crook", new WeaponPairTransform(
            new HandTransform(0.0f, 0.06f, 0.10f, -36.0f, 180.0f, 0.0f, 1.0f),
            new HandTransform(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f)
        ));
        map.put("shadow_tanto", new WeaponPairTransform(
            new HandTransform(0.0f, -0.08f, 0.0f, 30.0f, 0.0f, 0.0f, 0.9f),
            new HandTransform(0.0f, -0.08f, 0.0f, 30.0f, 0.0f, 0.0f, 0.9f)
        ));
        map.put("gladiator_hatchets", new WeaponPairTransform(
            new HandTransform(0.0f, -0.08f, 0.0f, 0.0f, 0.0f, 0.0f, 0.92f),
            new HandTransform(0.0f, -0.08f, 0.0f, 0.0f, 0.0f, 0.0f, 0.92f)
        ));
        map.put("goblin_slayer_partisan", new WeaponPairTransform(
            new HandTransform(0.0f, 0.24f, 0.0f, 2.0f, 0.0f, 0.0f, 1.0f),
            new HandTransform(0.08f, -0.04f, -0.06f, 0.0f, 90.0f, 0.0f, 0.85f)
        ));
        return map;
    }

    public WeaponPairTransform getWeapon(String id) {
        return weapons.computeIfAbsent(id, k -> new WeaponPairTransform());
    }

    public static synchronized WeaponTransformConfig get() {
        if (INSTANCE == null) {
            INSTANCE = loadOrCreate();
        }
        return INSTANCE;
    }

    public static synchronized void save() {
        if (INSTANCE == null) {
            INSTANCE = new WeaponTransformConfig();
        }
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (IOException e) {
            LOGGER.warn("Failed to save weapon transform config at {}", CONFIG_PATH, e);
        }
    }

    public static synchronized void resetDefaults() {
        WeaponTransformConfig cfg = new WeaponTransformConfig();
        cfg.weapons = defaultWeapons();
        INSTANCE = cfg;
        save();
    }

    private static WeaponTransformConfig loadOrCreate() {
        WeaponTransformConfig cfg = new WeaponTransformConfig();
        cfg.weapons = defaultWeapons();
        try {
            if (Files.exists(CONFIG_PATH)) {
                String json = Files.readString(CONFIG_PATH);
                WeaponTransformConfig loaded = GSON.fromJson(json, WeaponTransformConfig.class);
                if (loaded != null && loaded.weapons != null && !loaded.weapons.isEmpty()) {
                    defaultWeapons().forEach(loaded.weapons::putIfAbsent);
                    cfg = loaded;
                }
            }
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(cfg));
        } catch (IOException e) {
            LOGGER.warn("Failed to load weapon transform config at {}", CONFIG_PATH, e);
        }
        return cfg;
    }
}
