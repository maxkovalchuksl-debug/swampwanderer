package com.swampwanderer.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.item.ArmorBalanceConfig;
import com.swampwanderer.item.WeaponBalanceConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Main Mod Configuration Dev Menu (F8), styled identically to the Inventory UI reference.
 * 3-column layout: Left (Weapon/Armor selector + slot scope) | Center (2 live 3D previews) | Right (keyboard-editable stats).
 */
public class SwampDevConfigScreen extends Screen {
    private enum Category { WEAPONS, ARMOR }
    private enum ArmorScope {
        FULL_SET("Сет 4/4", -1),
        HELMET("Шолом", 0),
        CHEST("Нагруд.", 1),
        LEGS("Поножі", 2),
        BOOTS("Чоботи", 3);

        final String label;
        final int slotIdx;
        ArmorScope(String label, int slotIdx) { this.label = label; this.slotIdx = slotIdx; }
    }

    private record WeaponItem(String id, String label, Supplier<? extends Item> item) {}
    private record ArmorItemEntry(
        String id,
        String label,
        Supplier<ArmorBalanceConfig.TierStats> stats,
        Supplier<? extends Item> helmet,
        Supplier<? extends Item> chest,
        Supplier<? extends Item> legs,
        Supplier<? extends Item> boots
    ) {}
    private record FieldEntry(String label, EditBox box, int slotX, int slotY, int slotW, int slotH) {}

    private static final int PAD = 10;
    private static final int LEFT_W = 148;
    private static final int RIGHT_W = 212;
    private static final int TOP_BAR_H = 26;
    private static final int TOP_Y = 30;
    private static final int FIELD_STEP = 20;

    private Category category = Category.WEAPONS;
    private ArmorScope armorScope = ArmorScope.FULL_SET;
    private int selectedWeapon = 0;
    private int selectedArmor = 0;
    private int listScroll = 0;
    private int fieldsScroll = 0;
    private int maxListRowsVisible = 6;
    private int totalListItems = 0;
    private int totalFieldsCount = 0;
    private int visibleFieldsCount = 6;
    private int listAreaTopY = 0;
    private int listAreaH = 0;

    private final List<WeaponItem> weaponItems = new ArrayList<>();
    private final List<ArmorItemEntry> armorItems = new ArrayList<>();
    private final List<FieldEntry> fieldEntries = new ArrayList<>();

    private float previewYaw = 25.0f;
    private float itemSpin = 0.0f;
    private boolean draggingPreview = false;

    public SwampDevConfigScreen() {
        super(Component.literal("SW Dev Config"));
        initCatalog();
    }

    private void initCatalog() {
        weaponItems.add(new WeaponItem("lich_black_katana", "Катана Ліча", SwampWandererMod.LICH_BLACK_KATANA));
        weaponItems.add(new WeaponItem("lich_walker_revolver", "Револьвер Ліча", SwampWandererMod.LICH_WALKER_REVOLVER));
        weaponItems.add(new WeaponItem("twin_bog_iron_fangs", "Болотні Ікла", SwampWandererMod.TWIN_BOG_IRON_FANGS));
        weaponItems.add(new WeaponItem("chimera_yamato", "Ямато Хімери", SwampWandererMod.CHIMERA_YAMATO));
        weaponItems.add(new WeaponItem("bloodsand_bastion", "Бастіон Пісків", SwampWandererMod.BLOODSAND_BASTION));
        weaponItems.add(new WeaponItem("hive_crook", "Посох Вулика", SwampWandererMod.HIVE_CROOK));
        weaponItems.add(new WeaponItem("shadow_tanto", "Тіньове Танто", SwampWandererMod.SHADOW_TANTO));
        weaponItems.add(new WeaponItem("gladiator_hatchets", "Топірики Гладіатора", SwampWandererMod.GLADIATOR_HATCHETS));
        weaponItems.add(new WeaponItem("goblin_slayer_partisan", "Партизан Вбивці", SwampWandererMod.GOBLIN_SLAYER_PARTISAN));

        armorItems.add(new ArmorItemEntry("apprentice_mage", "Учень-Маг (Старт)", () -> ArmorBalanceConfig.get().apprenticeMage,
            SwampWandererMod.APPRENTICE_MAGE_HELMET, SwampWandererMod.APPRENTICE_MAGE_CHESTPLATE,
            SwampWandererMod.APPRENTICE_MAGE_LEGGINGS, SwampWandererMod.APPRENTICE_MAGE_BOOTS));

        armorItems.add(new ArmorItemEntry("assassin_t1", "Асасин T1", () -> ArmorBalanceConfig.get().assassinT1,
            SwampWandererMod.SHADOW_ASSASSIN_T1_HELMET, SwampWandererMod.SHADOW_ASSASSIN_T1_CHESTPLATE,
            SwampWandererMod.SHADOW_ASSASSIN_T1_LEGGINGS, SwampWandererMod.SHADOW_ASSASSIN_T1_BOOTS));
        armorItems.add(new ArmorItemEntry("assassin_t2", "Асасин T2", () -> ArmorBalanceConfig.get().assassinT2,
            SwampWandererMod.SHADOW_ASSASSIN_T2_HELMET, SwampWandererMod.SHADOW_ASSASSIN_T2_CHESTPLATE,
            SwampWandererMod.SHADOW_ASSASSIN_T2_LEGGINGS, SwampWandererMod.SHADOW_ASSASSIN_T2_BOOTS));
        armorItems.add(new ArmorItemEntry("assassin_t3", "Асасин T3", () -> ArmorBalanceConfig.get().assassinT3,
            SwampWandererMod.SHADOW_ASSASSIN_T3_HELMET, SwampWandererMod.SHADOW_ASSASSIN_T3_CHESTPLATE,
            SwampWandererMod.SHADOW_ASSASSIN_T3_LEGGINGS, SwampWandererMod.SHADOW_ASSASSIN_T3_BOOTS));

        armorItems.add(new ArmorItemEntry("blight_t1", "Покрови Скверни T1", () -> ArmorBalanceConfig.get().blightT1,
            SwampWandererMod.BLIGHT_SHROUD_T1_HELMET, SwampWandererMod.BLIGHT_SHROUD_T1_CHESTPLATE,
            SwampWandererMod.BLIGHT_SHROUD_T1_LEGGINGS, SwampWandererMod.BLIGHT_SHROUD_T1_BOOTS));
        armorItems.add(new ArmorItemEntry("blight_t2", "Покрови Скверни T2", () -> ArmorBalanceConfig.get().blightT2,
            SwampWandererMod.BLIGHT_SHROUD_T2_HELMET, SwampWandererMod.BLIGHT_SHROUD_T2_CHESTPLATE,
            SwampWandererMod.BLIGHT_SHROUD_T2_LEGGINGS, SwampWandererMod.BLIGHT_SHROUD_T2_BOOTS));

        armorItems.add(new ArmorItemEntry("alchemist_t1", "Алхімік T1", () -> ArmorBalanceConfig.get().alchemistT1,
            SwampWandererMod.PLAGUE_ALCHEMIST_T1_HELMET, SwampWandererMod.PLAGUE_ALCHEMIST_T1_CHESTPLATE,
            SwampWandererMod.PLAGUE_ALCHEMIST_T1_LEGGINGS, SwampWandererMod.PLAGUE_ALCHEMIST_T1_BOOTS));
        armorItems.add(new ArmorItemEntry("alchemist_t2", "Алхімік T2", () -> ArmorBalanceConfig.get().alchemistT2,
            SwampWandererMod.PLAGUE_ALCHEMIST_T2_HELMET, SwampWandererMod.PLAGUE_ALCHEMIST_T2_CHESTPLATE,
            SwampWandererMod.PLAGUE_ALCHEMIST_T2_LEGGINGS, SwampWandererMod.PLAGUE_ALCHEMIST_T2_BOOTS));
        armorItems.add(new ArmorItemEntry("alchemist_t3", "Алхімік T3", () -> ArmorBalanceConfig.get().alchemistT3,
            SwampWandererMod.PLAGUE_ALCHEMIST_T3_HELMET, SwampWandererMod.PLAGUE_ALCHEMIST_T3_CHESTPLATE,
            SwampWandererMod.PLAGUE_ALCHEMIST_T3_LEGGINGS, SwampWandererMod.PLAGUE_ALCHEMIST_T3_BOOTS));

        armorItems.add(new ArmorItemEntry("healer_t1", "Хілер T1", () -> ArmorBalanceConfig.get().healerT1,
            SwampWandererMod.SANCTUARY_HEALER_T1_HELMET, SwampWandererMod.SANCTUARY_HEALER_T1_CHESTPLATE,
            SwampWandererMod.SANCTUARY_HEALER_T1_LEGGINGS, SwampWandererMod.SANCTUARY_HEALER_T1_BOOTS));
        armorItems.add(new ArmorItemEntry("healer_t2", "Хілер T2", () -> ArmorBalanceConfig.get().healerT2,
            SwampWandererMod.SANCTUARY_HEALER_T2_HELMET, SwampWandererMod.SANCTUARY_HEALER_T2_CHESTPLATE,
            SwampWandererMod.SANCTUARY_HEALER_T2_LEGGINGS, SwampWandererMod.SANCTUARY_HEALER_T2_BOOTS));
        armorItems.add(new ArmorItemEntry("healer_t3", "Хілер T3", () -> ArmorBalanceConfig.get().healerT3,
            SwampWandererMod.SANCTUARY_HEALER_T3_HELMET, SwampWandererMod.SANCTUARY_HEALER_T3_CHESTPLATE,
            SwampWandererMod.SANCTUARY_HEALER_T3_LEGGINGS, SwampWandererMod.SANCTUARY_HEALER_T3_BOOTS));

        var elem = SwampWandererMod.ELEMENTAL_ARMOR_ITEMS;
        String[] elemLabels = {"Піромант", "Електромант", "Кріомант"};
        int ei = 0;
        for (int e = 0; e < 3; e++) {
            for (int t = 1; t <= 3; t++) {
                final int ee = e, tt = t;
                if (ei + 3 < elem.size()) {
                    Supplier<ArmorBalanceConfig.TierStats> st = () -> switch (ee) {
                        case 0 -> ArmorBalanceConfig.get().getPyromancer(tt);
                        case 1 -> ArmorBalanceConfig.get().getElectromancer(tt);
                        default -> ArmorBalanceConfig.get().getCryomancer(tt);
                    };
                    armorItems.add(new ArmorItemEntry(
                        elemLabels[e] + "_t" + t,
                        elemLabels[e] + " T" + t,
                        st, elem.get(ei), elem.get(ei + 1), elem.get(ei + 2), elem.get(ei + 3)
                    ));
                    ei += 4;
                }
            }
        }
    }

    @Override
    protected void init() {
        this.clearWidgets();
        fieldEntries.clear();

        int leftX = PAD;
        int rightX = this.width - RIGHT_W - PAD;
        int panelBottom = this.height - 8;
        int bottomBtnY = panelBottom - 24;

        // Top tab bar matching Inventory UI
        int tabX = PAD;
        int tabH = 20;
        addRenderableWidget(ThemedDevButton.createTab(tabX, 4, 96, tabH, "Конфіг моду", b -> {}, true));
        tabX += 100;
        addRenderableWidget(ThemedDevButton.createTab(tabX, 4, 108, tabH, "Позиції зброї", b -> {
            if (minecraft != null) minecraft.setScreen(new WeaponPositionDevScreen());
        }, false));
        tabX += 112;
        addRenderableWidget(ThemedDevButton.createTab(tabX, 4, 72, tabH, "Закрити", b -> this.onClose(), false));

        // Left: Category toggle (Weapons / Armor)
        int catW = (LEFT_W - 14) / 2;
        int catY = TOP_Y + 23;
        addRenderableWidget(ThemedDevButton.create(leftX + 5, catY, catW, 18, (category == Category.WEAPONS ? "▸ " : "") + "Зброя", b -> {
            category = Category.WEAPONS;
            listScroll = 0;
            fieldsScroll = 0;
            rebuildWidgets();
        }, category == Category.WEAPONS));
        addRenderableWidget(ThemedDevButton.create(leftX + 5 + catW + 4, catY, catW, 18, (category == Category.ARMOR ? "▸ " : "") + "Броня", b -> {
            category = Category.ARMOR;
            listScroll = 0;
            fieldsScroll = 0;
            rebuildWidgets();
        }, category == Category.ARMOR));

        int listStartY = catY + 23;
        if (category == Category.ARMOR) {
            ArmorScope[] scopes = ArmorScope.values();
            int sw = (LEFT_W - 14) / 3;
            for (int i = 0; i < scopes.length; i++) {
                final ArmorScope sc = scopes[i];
                int sx = leftX + 5 + (i % 3) * (sw + 2);
                int sy = listStartY + (i / 3) * 18;
                boolean act = (armorScope == sc);
                addRenderableWidget(ThemedDevButton.create(sx, sy, sw, 16, (act ? "▸" : "") + sc.label, b -> {
                    armorScope = sc;
                    rebuildWidgets();
                }, act));
            }
            listStartY += 40;
        }

        // Left: Scrollable item/set list
        totalListItems = (category == Category.WEAPONS) ? weaponItems.size() : armorItems.size();
        listAreaTopY = listStartY;
        listAreaH = Math.max(40, bottomBtnY - 6 - listStartY);
        maxListRowsVisible = Math.max(3, listAreaH / 19);
        listScroll = Math.max(0, Math.min(listScroll, Math.max(0, totalListItems - maxListRowsVisible)));
        int itemBtnW = (totalListItems > maxListRowsVisible) ? (LEFT_W - 16) : (LEFT_W - 10);
        for (int row = 0; row < maxListRowsVisible && listScroll + row < totalListItems; row++) {
            final int idx = listScroll + row;
            String label = (category == Category.WEAPONS) ? weaponItems.get(idx).label() : armorItems.get(idx).label();
            boolean active = (category == Category.WEAPONS) ? (idx == selectedWeapon) : (idx == selectedArmor);
            addRenderableWidget(ThemedDevButton.create(leftX + 5, listStartY + row * 19, itemBtnW, 17, (active ? "▸ " : "") + label, b -> {
                if (category == Category.WEAPONS) selectedWeapon = idx;
                else selectedArmor = idx;
                fieldsScroll = 0;
                rebuildWidgets();
            }, active));
        }

        // Right: Editable config fields (with space for thin vertical gold scrollbar)
        int fieldsTopY = TOP_Y + 24;
        int fieldsMaxY = bottomBtnY - 6;
        visibleFieldsCount = Math.max(3, (fieldsMaxY - fieldsTopY) / FIELD_STEP);
        totalFieldsCount = countCurrentFields();
        fieldsScroll = Math.max(0, Math.min(fieldsScroll, Math.max(0, totalFieldsCount - visibleFieldsCount)));

        int fieldW = (totalFieldsCount > visibleFieldsCount) ? (RIGHT_W - 20) : (RIGHT_W - 14);
        int fy = fieldsTopY - fieldsScroll * FIELD_STEP;
        if (category == Category.WEAPONS) {
            buildWeaponFields(rightX + 7, fieldW, fy, fieldsTopY, fieldsMaxY);
        } else {
            buildArmorFields(rightX + 7, fieldW, fy, fieldsTopY, fieldsMaxY);
        }

        // Bottom Save / Reset buttons inside right panel
        int btnW = (RIGHT_W - 16) / 2;
        addRenderableWidget(ThemedDevButton.create(rightX + 6, bottomBtnY, btnW, 19, "Зберегти", b -> {
            if (category == Category.WEAPONS) WeaponBalanceConfig.save();
            else ArmorBalanceConfig.save();
            if (minecraft != null && minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.literal("§aКонфіг збережено!"), true);
            }
        }, false));
        addRenderableWidget(ThemedDevButton.create(rightX + 10 + btnW, bottomBtnY, btnW, 19, "Скинути", b -> {
            if (category == Category.WEAPONS) WeaponBalanceConfig.resetDefaults();
            else ArmorBalanceConfig.resetDefaults();
            rebuildWidgets();
        }, false));

        // Left bottom close button
        addRenderableWidget(ThemedDevButton.create(leftX + 5, bottomBtnY, LEFT_W - 10, 19, "Закрити", b -> this.onClose(), false));
    }

    private int countCurrentFields() {
        if (category == Category.ARMOR) {
            return 12;
        }
        String id = weaponItems.get(selectedWeapon).id();
        if ("lich_black_katana".equals(id)) return 7;
        if ("lich_walker_revolver".equals(id)) return 9;
        if ("chimera_yamato".equals(id)) return 4;
        if ("bloodsand_bastion".equals(id)) return 5;
        if ("hive_crook".equals(id)) return 7;
        if ("shadow_tanto".equals(id)) return 8;
        if ("gladiator_hatchets".equals(id)) return 8;
        return 6;
    }

    private void buildWeaponFields(int x, int w, int startY, int minY, int maxY) {
        WeaponBalanceConfig wc = WeaponBalanceConfig.get();
        String id = weaponItems.get(selectedWeapon).id();
        int y = startY;
        if ("lich_black_katana".equals(id)) {
            y = addNumField("Урон катани", x, y, w, minY, maxY, wc.katanaDamage, v -> wc.katanaDamage = v);
            y = addNumField("Швидк. атаки", x, y, w, minY, maxY, wc.katanaAttackSpeed, v -> wc.katanaAttackSpeed = v);
            y = addNumField("Урон Backstab", x, y, w, minY, maxY, wc.backstabDamage, v -> wc.backstabDamage = v);
            y = addNumField("Дальн. Backstab", x, y, w, minY, maxY, wc.backstabRange, v -> wc.backstabRange = v);
            y = addNumField("КД Backstab (т)", x, y, w, minY, maxY, wc.backstabCooldownTicks, v -> wc.backstabCooldownTicks = (int) Math.round(v));
            y = addNumField("Квен мана/с", x, y, w, minY, maxY, wc.quenManaPerSecond, v -> wc.quenManaPerSecond = v);
            addNumField("Квен множ. урону", x, y, w, minY, maxY, wc.quenDamageManaMultiplier, v -> wc.quenDamageManaMultiplier = v);
        } else if ("lich_walker_revolver".equals(id)) {
            y = addNumField("Урон звич.", x, y, w, minY, maxY, wc.revolverNormalDamage, v -> wc.revolverNormalDamage = v);
            y = addNumField("Урон зарядж.", x, y, w, minY, maxY, wc.revolverChargedDamage, v -> wc.revolverChargedDamage = v);
            y = addNumField("Дистанція", x, y, w, minY, maxY, wc.revolverRange, v -> wc.revolverRange = v);
            y = addNumField("Патронів", x, y, w, minY, maxY, wc.revolverMaxAmmo, v -> wc.revolverMaxAmmo = (int) Math.round(v));
            y = addNumField("Перезар. (урон)", x, y, w, minY, maxY, wc.revolverReloadDamage, v -> wc.revolverReloadDamage = v);
            y = addNumField("КД звич. (т)", x, y, w, minY, maxY, wc.revolverNormalCooldownTicks, v -> wc.revolverNormalCooldownTicks = (int) Math.round(v));
            y = addNumField("КД зарядж. (т)", x, y, w, minY, maxY, wc.revolverChargedCooldownTicks, v -> wc.revolverChargedCooldownTicks = (int) Math.round(v));
            y = addNumField("Мана зарядж. %", x, y, w, minY, maxY, wc.revolverChargedManaPct * 100.0, v -> wc.revolverChargedManaPct = net.minecraft.util.Mth.clamp(v / 100.0, 0.0, 1.0));
            addNumField("Стан (тіки)", x, y, w, minY, maxY, wc.revolverChargedStunTicks, v -> wc.revolverChargedStunTicks = (int) Math.round(v));
        } else if ("chimera_yamato".equals(id)) {
            y = addNumField("Урон Ямато", x, y, w, minY, maxY, wc.chimeraYamatoDamage, v -> wc.chimeraYamatoDamage = v);
            y = addNumField("Швидк. атаки", x, y, w, minY, maxY, wc.chimeraYamatoAttackSpeed, v -> wc.chimeraYamatoAttackSpeed = v);
            y = addNumField("Дальність", x, y, w, minY, maxY, wc.chimeraYamatoRange, v -> wc.chimeraYamatoRange = v);
            addNumField("Урон блискавки", x, y, w, minY, maxY, wc.chimeraYamatoLightningDamage, v -> wc.chimeraYamatoLightningDamage = v);
        } else if ("bloodsand_bastion".equals(id)) {
            y = addNumField("Урон тризуба", x, y, w, minY, maxY, wc.bloodsandBastionDamage, v -> wc.bloodsandBastionDamage = v);
            y = addNumField("Швидк. атаки", x, y, w, minY, maxY, wc.bloodsandBastionAttackSpeed, v -> wc.bloodsandBastionAttackSpeed = v);
            y = addNumField("Дальність", x, y, w, minY, maxY, wc.bloodsandBastionRange, v -> wc.bloodsandBastionRange = v);
            y = addNumField("Броня (+)", x, y, w, minY, maxY, wc.bloodsandBastionArmor, v -> wc.bloodsandBastionArmor = v);
            addNumField("Стійкість відкид.", x, y, w, minY, maxY, wc.bloodsandBastionKnockbackRes, v -> wc.bloodsandBastionKnockbackRes = v);
        } else if ("hive_crook".equals(id)) {
            y = addNumField("Урон посоха", x, y, w, minY, maxY, wc.hiveCrookDamage, v -> wc.hiveCrookDamage = v);
            y = addNumField("Швидк. атаки", x, y, w, minY, maxY, wc.hiveCrookAttackSpeed, v -> wc.hiveCrookAttackSpeed = v);
            y = addNumField("Сила Природи", x, y, w, minY, maxY, wc.hiveCrookNatureSpellPower, v -> wc.hiveCrookNatureSpellPower = v);
            y = addNumField("Сила Заклять", x, y, w, minY, maxY, wc.hiveCrookSpellPower, v -> wc.hiveCrookSpellPower = v);
            y = addNumField("Макс. мана (+)", x, y, w, minY, maxY, wc.hiveCrookMaxMana, v -> wc.hiveCrookMaxMana = v);
            y = addNumField("Реген мани", x, y, w, minY, maxY, wc.hiveCrookManaRegen, v -> wc.hiveCrookManaRegen = v);
            addNumField("Зменш. КД", x, y, w, minY, maxY, wc.hiveCrookCooldownReduction, v -> wc.hiveCrookCooldownReduction = v);
        } else if ("shadow_tanto".equals(id)) {
            y = addNumField("Урон танто", x, y, w, minY, maxY, wc.shadowTantoDamage, v -> wc.shadowTantoDamage = v);
            y = addNumField("Швидк. атаки", x, y, w, minY, maxY, wc.shadowTantoAttackSpeed, v -> wc.shadowTantoAttackSpeed = v);
            y = addNumField("Мана «Сліпої»", x, y, w, minY, maxY, wc.shadowTantoBlindSpotManaCost, v -> wc.shadowTantoBlindSpotManaCost = v);
            y = addNumField("КД (тіки)", x, y, w, minY, maxY, wc.shadowTantoBlindSpotCooldownTicks, v -> wc.shadowTantoBlindSpotCooldownTicks = (int) Math.max(0, Math.round(v)));
            y = addNumField("Дим (тіки)", x, y, w, minY, maxY, wc.shadowTantoSmokeDurationTicks, v -> wc.shadowTantoSmokeDurationTicks = (int) Math.max(0, Math.round(v)));
            y = addNumField("Швидк. (тіки)", x, y, w, minY, maxY, wc.shadowTantoSpeedDurationTicks, v -> wc.shadowTantoSpeedDurationTicks = (int) Math.max(0, Math.round(v)));
            y = addNumField("Вікно (тіки)", x, y, w, minY, maxY, wc.shadowTantoAmbushWindowTicks, v -> wc.shadowTantoAmbushWindowTicks = (int) Math.max(0, Math.round(v)));
            addNumField("Бонус засідки", x, y, w, minY, maxY, wc.shadowTantoAmbushBonusPct, v -> wc.shadowTantoAmbushBonusPct = Math.max(0.0, v));
        } else if ("gladiator_hatchets".equals(id)) {
            y = addNumField("Урон топіриків", x, y, w, minY, maxY, wc.gladiatorHatchetsDamage, v -> wc.gladiatorHatchetsDamage = v);
            y = addNumField("Швидк. атаки", x, y, w, minY, maxY, wc.gladiatorHatchetsAttackSpeed, v -> wc.gladiatorHatchetsAttackSpeed = v);
            y = addNumField("Мана «Люті»", x, y, w, minY, maxY, wc.gladiatorHatchetsFuryManaCost, v -> wc.gladiatorHatchetsFuryManaCost = v);
            y = addNumField("КД (тіки)", x, y, w, minY, maxY, wc.gladiatorHatchetsFuryCooldownTicks, v -> wc.gladiatorHatchetsFuryCooldownTicks = (int) Math.max(0, Math.round(v)));
            y = addNumField("Тривал. (тіки)", x, y, w, minY, maxY, wc.gladiatorHatchetsFuryDurationTicks, v -> wc.gladiatorHatchetsFuryDurationTicks = (int) Math.max(0, Math.round(v)));
            y = addNumField("+Швидк. (%)", x, y, w, minY, maxY, wc.gladiatorHatchetsFuryAtkSpeedBonusPct, v -> wc.gladiatorHatchetsFuryAtkSpeedBonusPct = Math.max(0.0, v));
            y = addNumField("+Урон (%)", x, y, w, minY, maxY, wc.gladiatorHatchetsFuryDamageBonusPct, v -> wc.gladiatorHatchetsFuryDamageBonusPct = Math.max(0.0, v));
            addNumField("+Вхідний (%)", x, y, w, minY, maxY, wc.gladiatorHatchetsFuryIncomingVulnPct, v -> wc.gladiatorHatchetsFuryIncomingVulnPct = Math.max(0.0, v));
        } else if ("goblin_slayer_partisan".equals(id)) {
            y = addNumField("Урон партизана", x, y, w, minY, maxY, wc.goblinSlayerPartisanDamage, v -> wc.goblinSlayerPartisanDamage = v);
            y = addNumField("Швидк. атаки", x, y, w, minY, maxY, wc.goblinSlayerPartisanAttackSpeed, v -> wc.goblinSlayerPartisanAttackSpeed = v);
            y = addNumField("Дальність", x, y, w, minY, maxY, wc.goblinSlayerPartisanRange, v -> wc.goblinSlayerPartisanRange = v);
            y = addNumField("Броня (+)", x, y, w, minY, maxY, wc.goblinSlayerPartisanArmor, v -> wc.goblinSlayerPartisanArmor = v);
            y = addNumField("Стійк. відкид.", x, y, w, minY, maxY, wc.goblinSlayerPartisanKnockbackRes, v -> wc.goblinSlayerPartisanKnockbackRes = v);
            y = addNumField("Мана «Кличу»", x, y, w, minY, maxY, wc.goblinSlayerPartisanCallManaCost, v -> wc.goblinSlayerPartisanCallManaCost = v);
            y = addNumField("КД (тіки)", x, y, w, minY, maxY, wc.goblinSlayerPartisanCallCooldownTicks, v -> wc.goblinSlayerPartisanCallCooldownTicks = (int) Math.max(0, Math.round(v)));
            y = addNumField("Радіус (бл.)", x, y, w, minY, maxY, wc.goblinSlayerPartisanCallRadius, v -> wc.goblinSlayerPartisanCallRadius = Math.max(1.0, v));
            y = addNumField("Дебаф (тіки)", x, y, w, minY, maxY, wc.goblinSlayerPartisanCallDebuffTicks, v -> wc.goblinSlayerPartisanCallDebuffTicks = (int) Math.max(0, Math.round(v)));
            y = addNumField("Щит/ворог (HP)", x, y, w, minY, maxY, wc.goblinSlayerPartisanCallShieldPerEnemy, v -> wc.goblinSlayerPartisanCallShieldPerEnemy = Math.max(0.0, v));
            y = addNumField("Макс. щит (HP)", x, y, w, minY, maxY, wc.goblinSlayerPartisanCallShieldMax, v -> wc.goblinSlayerPartisanCallShieldMax = Math.max(0.0, v));
            addNumField("Тривал. щита (т)", x, y, w, minY, maxY, wc.goblinSlayerPartisanCallShieldDurationTicks, v -> wc.goblinSlayerPartisanCallShieldDurationTicks = (int) Math.max(0, Math.round(v)));
        } else {
            y = addNumField("Урон ікл", x, y, w, minY, maxY, wc.twinFangsDamage, v -> wc.twinFangsDamage = v);
            y = addNumField("Швидк. атаки", x, y, w, minY, maxY, wc.twinFangsAttackSpeed, v -> wc.twinFangsAttackSpeed = v);
            y = addNumField("Бонус комбо", x, y, w, minY, maxY, wc.twinFangsComboBonusPerStack, v -> wc.twinFangsComboBonusPerStack = v);
            y = addNumField("Макс. стаків", x, y, w, minY, maxY, wc.twinFangsMaxComboStacks, v -> wc.twinFangsMaxComboStacks = (int) Math.round(v));
            y = addNumField("Вікно комбо (т)", x, y, w, minY, maxY, wc.twinFangsComboWindowTicks, v -> wc.twinFangsComboWindowTicks = (int) Math.round(v));
            addNumField("Зріз броні (%)", x, y, w, minY, maxY, wc.twinFangsArmorShredPct, v -> wc.twinFangsArmorShredPct = v);
        }
    }

    private void buildArmorFields(int x, int w, int startY, int minY, int maxY) {
        ArmorBalanceConfig.TierStats s = armorItems.get(selectedArmor).stats().get();
        double div = (armorScope == ArmorScope.FULL_SET) ? 1.0 : 4.0;
        int y = startY;
        y = addNumField("Міцність", x, y, w, minY, maxY, s.durability, v -> s.durability = Math.max(1, (int) Math.round(v)));
        y = addNumField("Броня (Armor)", x, y, w, minY, maxY, s.armor / div, v -> s.armor = (div == 1.0 ? v : v * 4.0));
        y = addNumField("Toughness", x, y, w, minY, maxY, s.toughness / div, v -> s.toughness = (div == 1.0 ? v : v * 4.0));
        y = addNumField("HP (+)", x, y, w, minY, maxY, s.maxHealth / div, v -> s.maxHealth = (div == 1.0 ? v : v * 4.0));
        y = addNumField("Magic Resist", x, y, w, minY, maxY, s.magicResist / div, v -> s.magicResist = (div == 1.0 ? v : v * 4.0));
        y = addNumField("Швидк. руху %", x, y, w, minY, maxY, s.moveSpeedPct * 100.0 / div, v -> s.moveSpeedPct = (v / 100.0) * div);
        y = addNumField("Швидк. атаки %", x, y, w, minY, maxY, s.attackSpeedPct * 100.0 / div, v -> s.attackSpeedPct = (v / 100.0) * div);
        y = addNumField("Макс. мана", x, y, w, minY, maxY, s.maxMana / div, v -> s.maxMana = (div == 1.0 ? v : v * 4.0));
        y = addNumField("Реген мани %", x, y, w, minY, maxY, s.manaRegenPct * 100.0 / div, v -> s.manaRegenPct = (v / 100.0) * div);
        y = addNumField("CDR %", x, y, w, minY, maxY, s.cdrPct * 100.0 / div, v -> s.cdrPct = (v / 100.0) * div);
        y = addNumField("Опір отруті %", x, y, w, minY, maxY, s.poisonWitherReductionPct * 100.0, v -> s.poisonWitherReductionPct = v / 100.0);
        addNumField("Стихія %", x, y, w, minY, maxY, s.elementalSpellPowerPct * 100.0 / div, v -> s.elementalSpellPowerPct = (v / 100.0) * div);
    }

    private int addNumField(String label, int x, int y, int totalW, int minY, int maxY, double value, Consumer<Double> setter) {
        int slotH = 16;
        if (y >= minY && y + slotH <= maxY) {
            int slotW = 70;
            int slotX = x + totalW - slotW;
            EditBox box = new EditBox(this.font, slotX + 4, y + 4, slotW - 8, 10, Component.literal(label));
            box.setBordered(false);
            box.setMaxLength(12);
            box.setTextColor(0xFFFFEA8A);
            box.setTextColorUneditable(0xFF9E9886);
            box.setValue(String.format(Locale.ROOT, (value == Math.rint(value)) ? "%.0f" : "%.2f", value));
            box.setResponder(txt -> {
                try {
                    double v = Double.parseDouble(txt.replace(',', '.'));
                    if (Double.isFinite(v)) setter.accept(v);
                } catch (NumberFormatException ignored) {}
            });
            addRenderableWidget(box);
            fieldEntries.add(new FieldEntry(label, box, slotX, y, slotW, slotH));
        }
        return y + FIELD_STEP;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int panel = InventoryThemeConfig.getPanelRgb();
        int r = Math.max(0, ((panel >> 16) & 0xFF) - 8);
        int gr = Math.max(0, ((panel >> 8) & 0xFF) - 8);
        int b = Math.max(0, (panel & 0xFF) - 8);
        g.fill(0, 0, this.width, this.height, 0xF0000000 | (r << 16) | (gr << 8) | b);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        itemSpin += partialTick * 1.1f;

        int border = InventoryThemeConfig.border();
        int accent = InventoryThemeConfig.accent();

        int leftX = PAD;
        int centerX = PAD + LEFT_W + 8;
        int centerW = this.width - LEFT_W - RIGHT_W - PAD * 2 - 16;
        int rightX = this.width - RIGHT_W - PAD;
        int panelH = this.height - TOP_Y - 8;
        int bottomBtnY = this.height - 32;

        // Top bar backdrop
        g.fill(0, 0, this.width, TOP_BAR_H, InventoryThemeConfig.panelBottom());
        g.hLine(0, this.width, TOP_BAR_H, border);
        String topHint = "Конфігурація моду";
        g.drawString(this.font, topHint, this.width - this.font.width(topHint) - PAD, 9, InventoryThemeConfig.textDim(), false);

        // Left panel
        ThemedDevButton.drawPanel(g, this.font, leftX, TOP_Y, LEFT_W, panelH, "Каталог");
        if (totalListItems > maxListRowsVisible) {
            ThemedDevButton.drawScrollbar(g, leftX + LEFT_W - 8, listAreaTopY, listAreaH, listScroll, maxListRowsVisible, totalListItems);
        }

        // Right panel
        String scopeTitle = (category == Category.WEAPONS)
            ? weaponItems.get(selectedWeapon).label()
            : armorItems.get(selectedArmor).label() + " · " + armorScope.label;
        ThemedDevButton.drawPanel(g, this.font, rightX, TOP_Y, RIGHT_W, panelH, scopeTitle);

        // Field labels + custom dark bronze/gold slot frames behind borderless EditBoxes
        for (FieldEntry fe : fieldEntries) {
            g.drawString(this.font, fe.label(), rightX + 7, fe.slotY() + 4, 0xFFF2EBD8, true);
            int outline = fe.box().isFocused() ? accent : InventoryThemeConfig.slotBorder();
            g.fill(fe.slotX(), fe.slotY(), fe.slotX() + fe.slotW(), fe.slotY() + fe.slotH(), InventoryThemeConfig.slotBg());
            g.renderOutline(fe.slotX(), fe.slotY(), fe.slotW(), fe.slotH(), outline);
        }
        if (totalFieldsCount > visibleFieldsCount) {
            int fieldsTopY = TOP_Y + 24;
            int fieldsH = Math.max(40, bottomBtnY - 6 - fieldsTopY);
            ThemedDevButton.drawScrollbar(g, rightX + RIGHT_W - 8, fieldsTopY, fieldsH, fieldsScroll, visibleFieldsCount, totalFieldsCount);
        }

        // Center 2 live 3D previews
        int boxH1 = Math.max(76, panelH / 2 - 4);
        int boxH2 = Math.max(88, panelH - boxH1 - 8);
        int boxY2 = TOP_Y + boxH1 + 8;

        // Box 1: Standalone 3D item preview (scissored cleanly below header divider)
        ThemedDevButton.drawPanel(g, this.font, centerX, TOP_Y, centerW, boxH1, "Прев'ю окремо");
        g.fill(centerX + 4, TOP_Y + 21, centerX + centerW - 4, TOP_Y + boxH1 - 4, InventoryThemeConfig.slotBg());
        g.renderOutline(centerX + 4, TOP_Y + 21, centerW - 8, boxH1 - 25, InventoryThemeConfig.slotBorder());
        g.enableScissor(centerX + 5, TOP_Y + 22, centerX + centerW - 5, TOP_Y + boxH1 - 5);
        renderStandaloneItem(g, centerX + centerW / 2.0f, TOP_Y + 21 + (boxH1 - 25) * 0.56f, Math.min(centerW, boxH1 - 22) * 0.34f);
        g.disableScissor();

        // Box 2: 3D Player preview wearing/holding selected equipment
        ThemedDevButton.drawPanel(g, this.font, centerX, boxY2, centerW, boxH2, "На гравці");
        g.fill(centerX + 4, boxY2 + 21, centerX + centerW - 4, boxY2 + boxH2 - 4, InventoryThemeConfig.slotBg());
        g.renderOutline(centerX + 4, boxY2 + 21, centerW - 8, boxH2 - 25, InventoryThemeConfig.slotBorder());
        renderPlayerWithPreviewGear(g, centerX + centerW / 2.0f, boxY2 + boxH2 - 12.0f, Math.max(26, (int) ((boxH2 - 24) * 0.42f)));

        super.render(g, mouseX, mouseY, partialTick);
    }

    private ItemStack getPreviewStack() {
        if (category == Category.WEAPONS) {
            return new ItemStack(weaponItems.get(selectedWeapon).item().get());
        }
        ArmorItemEntry a = armorItems.get(selectedArmor);
        return switch (armorScope) {
            case HELMET -> new ItemStack(a.helmet().get());
            case LEGS -> new ItemStack(a.legs().get());
            case BOOTS -> new ItemStack(a.boots().get());
            default -> new ItemStack(a.chest().get());
        };
    }

    private void renderStandaloneItem(GuiGraphics g, float cx, float cy, float size) {
        if (minecraft == null) return;
        ItemStack stack = getPreviewStack();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 150.0f);
        ps.scale(size, -size, size);
        ps.mulPose(Axis.YP.rotationDegrees(itemSpin));
        MultiBufferSource.BufferSource buf = minecraft.renderBuffers().bufferSource();
        RenderSystem.enableDepthTest();
        minecraft.getItemRenderer().renderStatic(
            stack,
            category == Category.WEAPONS ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.GUI,
            LightTexture.FULL_BRIGHT,
            OverlayTexture.NO_OVERLAY,
            ps,
            buf,
            minecraft.level,
            0
        );
        buf.endBatch();
        ps.popPose();
    }

    private void renderPlayerWithPreviewGear(GuiGraphics g, float cx, float cy, int scale) {
        if (minecraft == null || minecraft.player == null) return;
        var p = minecraft.player;
        ItemStack oldMain = p.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack oldH = p.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack oldC = p.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack oldL = p.getItemBySlot(EquipmentSlot.LEGS);
        ItemStack oldB = p.getItemBySlot(EquipmentSlot.FEET);
        try {
            if (category == Category.WEAPONS) {
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weaponItems.get(selectedWeapon).item().get()));
            } else {
                ArmorItemEntry a = armorItems.get(selectedArmor);
                if (armorScope == ArmorScope.FULL_SET || armorScope == ArmorScope.HELMET) p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(a.helmet().get()));
                if (armorScope == ArmorScope.FULL_SET || armorScope == ArmorScope.CHEST) p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(a.chest().get()));
                if (armorScope == ArmorScope.FULL_SET || armorScope == ArmorScope.LEGS) p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(a.legs().get()));
                if (armorScope == ArmorScope.FULL_SET || armorScope == ArmorScope.BOOTS) p.setItemSlot(EquipmentSlot.FEET, new ItemStack(a.boots().get()));
            }
            InventoryScreen.renderEntityInInventory(
                g, cx, cy, scale,
                new Vector3f(0.0f, 0.0f, 0.0f),
                new Quaternionf().rotateZ((float) Math.PI).rotateY((float) Math.toRadians(previewYaw)),
                new Quaternionf(),
                p
            );
        } finally {
            p.setItemSlot(EquipmentSlot.MAINHAND, oldMain);
            p.setItemSlot(EquipmentSlot.HEAD, oldH);
            p.setItemSlot(EquipmentSlot.CHEST, oldC);
            p.setItemSlot(EquipmentSlot.LEGS, oldL);
            p.setItemSlot(EquipmentSlot.FEET, oldB);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int dir = scrollY > 0 ? -1 : 1;
        if (mouseX < PAD + LEFT_W + 6) {
            listScroll = Math.max(0, Math.min(Math.max(0, totalListItems - maxListRowsVisible), listScroll + dir));
            rebuildWidgets();
            return true;
        }
        if (mouseX > this.width - RIGHT_W - PAD - 6) {
            fieldsScroll = Math.max(0, Math.min(Math.max(0, totalFieldsCount - visibleFieldsCount), fieldsScroll + dir));
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        int centerX = PAD + LEFT_W + 8;
        int centerW = this.width - LEFT_W - RIGHT_W - PAD * 2 - 16;
        if (button == 0 && mouseX >= centerX && mouseX <= centerX + centerW) {
            draggingPreview = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingPreview) {
            previewYaw += (float) dragX * 0.9f;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingPreview = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
