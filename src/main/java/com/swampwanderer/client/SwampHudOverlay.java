package com.swampwanderer.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.classes.PlayerClassData;
import com.swampwanderer.classes.SubclassType;
import com.swampwanderer.combat.CombatCoreConfig;
import com.swampwanderer.item.BloodsandBastionItem;
import com.swampwanderer.item.ChimeraYamatoItem;
import com.swampwanderer.item.HiveCrookItem;
import com.swampwanderer.item.LichBlackKatanaItem;
import com.swampwanderer.item.TwinBogIronFangsItem;
import com.swampwanderer.progression.ProgressionNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

/**
 * Client HUD overlay for Phase 4 & 5:
 * - Role-tailored Party HUD (#12) + Healer starter passive critical/downed highlight (#44)
 * - Proc & Cooldown Bar (#26)
 * - Contextual Weapon Key Hints (#42)
 * - Two-phase Downed HUD banner & RMB revive hold input (#15)
 * Uses strictly InventoryThemeConfig colors.
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class SwampHudOverlay {
    public record PartyMemberView(
        String name, int entityId, float hp, float maxHp, float absorption,
        float mana, float maxMana, String cls, String sub,
        byte downedPhase, int downedTicks, int aggroCount,
        int buffs, int debuffs, double x, double y, double z
    ) {}

    public record ProcEntry(String id, String badge, int stacks, int ticksLeft, boolean isCooldown) {}

    private record ClientDownedInfo(byte phase, int ticksLeft, float reviveProgress, long updatedAtMs) {}

    private static final Map<Integer, ClientDownedInfo> DOWNED_ENTITIES = new ConcurrentHashMap<>();
    private static volatile List<PartyMemberView> PARTY_MEMBERS = List.of();
    private static volatile List<ProcEntry> PROC_ENTRIES = List.of();

    private static int revivingTargetId = -1;

    private SwampHudOverlay() {}

    public static void handleDownedState(ProgressionNetwork.DownedStatePayload payload) {
        if (payload.phase() == 0) {
            DOWNED_ENTITIES.remove(payload.entityId());
        } else {
            DOWNED_ENTITIES.put(
                payload.entityId(),
                new ClientDownedInfo(payload.phase(), payload.ticksLeft(), payload.reviveProgress(), System.currentTimeMillis())
            );
        }
    }

    public static void handlePartySync(CompoundTag data) {
        List<PartyMemberView> next = new ArrayList<>();
        if (data != null && data.contains("members", Tag.TAG_LIST)) {
            ListTag list = data.getList("members", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag m = list.getCompound(i);
                next.add(new PartyMemberView(
                    m.getString("name"),
                    m.getInt("id"),
                    m.getFloat("hp"),
                    Math.max(1.0f, m.getFloat("maxHp")),
                    m.getFloat("abs"),
                    m.getFloat("mana"),
                    Math.max(0.0f, m.getFloat("maxMana")),
                    m.getString("cls"),
                    m.getString("sub"),
                    m.getByte("downed"),
                    m.getInt("downTicks"),
                    m.getInt("aggro"),
                    m.getInt("buffs"),
                    m.getInt("debuffs"),
                    m.getDouble("x"),
                    m.getDouble("y"),
                    m.getDouble("z")
                ));
            }
        }
        PARTY_MEMBERS = next;
    }

    public static void handleProcSync(CompoundTag data) {
        List<ProcEntry> next = new ArrayList<>();
        if (data != null && data.contains("entries", Tag.TAG_LIST)) {
            ListTag list = data.getList("entries", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag e = list.getCompound(i);
                next.add(new ProcEntry(
                    e.getString("id"),
                    e.getString("badge"),
                    e.getInt("stacks"),
                    e.getInt("ticks"),
                    e.getBoolean("cd")
                ));
            }
        }
        PROC_ENTRIES = next;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        DOWNED_ENTITIES.clear();
        PARTY_MEMBERS = List.of();
        PROC_ENTRIES = List.of();
        revivingTargetId = -1;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            revivingTargetId = -1;
            return;
        }
        long nowMs = System.currentTimeMillis();
        DOWNED_ENTITIES.entrySet().removeIf(e -> nowMs - e.getValue().updatedAtMs() > 3500L);

        int desiredReviveTarget = -1;
        if (mc.screen == null && mc.options.keyUse.isDown() && !DOWNED_ENTITIES.containsKey(mc.player.getId())) {
            Player aimed = findAimedDownedAlly(mc);
            if (aimed != null) {
                desiredReviveTarget = aimed.getId();
            }
        }
        if (desiredReviveTarget != revivingTargetId) {
            if (revivingTargetId != -1) {
                PacketDistributor.sendToServer(new ProgressionNetwork.ReviveHoldPayload(revivingTargetId, false));
            }
            if (desiredReviveTarget != -1) {
                PacketDistributor.sendToServer(new ProgressionNetwork.ReviveHoldPayload(desiredReviveTarget, true));
            }
            revivingTargetId = desiredReviveTarget;
        }
    }

    private static Player findAimedDownedAlly(Minecraft mc) {
        if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof Player p && p != mc.player) {
            if (DOWNED_ENTITIES.containsKey(p.getId()) && mc.player.distanceToSqr(p) <= 3.8 * 3.8) {
                return p;
            }
        }
        Player closest = null;
        double best = 3.6 * 3.6;
        for (Player p : mc.level.players()) {
            if (p == mc.player || !DOWNED_ENTITIES.containsKey(p.getId())) {
                continue;
            }
            double d2 = mc.player.distanceToSqr(p);
            if (d2 <= best) {
                best = d2;
                closest = p;
            }
        }
        return closest;
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen instanceof HudLayoutEditorScreen) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        ClientHudConfig cfg = ClientHudConfig.get();
        PlayerClassData cd = ProgressionClientState.getClassData();

        if (cfg.showPartyHud && cfg.layout(ClientHudConfig.W_PARTY).enabled && !PARTY_MEMBERS.isEmpty()) {
            renderPartyHud(g, mc.font, sw, sh, cfg, cd);
        }
        if (cfg.showProcBar && cfg.layout(ClientHudConfig.W_PROCS).enabled && !PROC_ENTRIES.isEmpty()) {
            renderProcBar(g, mc.font, sw, sh, cfg);
        }
        if (cfg.showKeyHints && cfg.layout(ClientHudConfig.W_HINTS).enabled && mc.screen == null) {
            renderKeyHints(g, mc, sw, sh, cfg, cd);
        }
        renderDownedOverlay(g, mc, sw, sh);
    }

    private static void renderPartyHud(GuiGraphics g, Font font, int sw, int sh, ClientHudConfig cfg, PlayerClassData cd) {
        List<PartyMemberView> list = PARTY_MEMBERS;
        boolean isHealerOrAlch = !cfg.partyHudCompact
            && (cd.isSubclassActive(SubclassType.HEALER) || cd.isSubclassActive(SubclassType.ALCHEMIST));
        boolean isTank = !cfg.partyHudCompact && cd.isSubclassActive(SubclassType.TANK);
        boolean isHealer = cd.isSubclassActive(SubclassType.HEALER);

        int cardW = isHealerOrAlch ? 124 : (isTank ? 118 : 106);
        int cardH = isHealerOrAlch ? 34 : (isTank ? 24 : 20);
        int gap = 3;
        int totalH = list.size() * (cardH + gap) - gap;

        ClientHudConfig.WidgetLayout wl = cfg.layout(ClientHudConfig.W_PARTY);
        float scale = Mth.clamp(wl.scale, 0.6f, 1.6f);
        int scaledW = Math.round(cardW * scale);
        int scaledH = Math.round(totalH * scale);
        int[] pos = cfg.resolvePos(ClientHudConfig.W_PARTY, sw, sh, scaledW, scaledH);

        float pulse = 0.5f + 0.5f * Mth.sin((System.currentTimeMillis() % 1200L) / 1200.0f * (float) (Math.PI * 2.0));
        double critRatio = CombatCoreConfig.get().healerCriticalHpRatio;

        g.pose().pushPose();
        g.pose().translate(pos[0], pos[1], 0);
        g.pose().scale(scale, scale, 1.0f);

        int cy = 0;
        for (PartyMemberView m : list) {
            float hpFrac = Mth.clamp(m.hp() / m.maxHp(), 0.0f, 1.0f);
            boolean critical = m.downedPhase() > 0 || hpFrac <= critRatio;
            boolean highlightHealer = isHealer && critical;

            int bgTop = InventoryThemeConfig.withAlpha(
                highlightHealer ? InventoryThemeConfig.statusNegativeBg() : InventoryThemeConfig.panelTop(), 0xD8
            );
            int bgBot = InventoryThemeConfig.withAlpha(InventoryThemeConfig.panelBottom(), 0xD8);
            int borderCol;
            if (m.downedPhase() > 0) {
                borderCol = pulse > 0.5f ? InventoryThemeConfig.statusNegative() : InventoryThemeConfig.accent();
            } else if (highlightHealer) {
                borderCol = pulse > 0.5f ? InventoryThemeConfig.statusNegative() : InventoryThemeConfig.statusWarning();
            } else {
                borderCol = InventoryThemeConfig.border();
            }

            g.fillGradient(0, cy, cardW, cy + cardH, bgTop, bgBot);
            g.fill(0, cy, cardW, cy + 1, borderCol);
            g.fill(0, cy + cardH - 1, cardW, cy + cardH, borderCol);
            g.fill(0, cy, 1, cy + cardH, borderCol);
            g.fill(cardW - 1, cy, cardW, cy + cardH, borderCol);

            // Role tag + Name
            String roleTag = shortRoleTag(m.sub(), m.cls());
            int nameColor = m.downedPhase() > 0 ? InventoryThemeConfig.statusNegative()
                : (highlightHealer ? InventoryThemeConfig.statusWarning() : InventoryThemeConfig.textBright());
            String displayName = m.name().length() > 11 ? m.name().substring(0, 10) + "…" : m.name();
            g.drawString(font, "[" + roleTag + "] ", 3, cy + 3, InventoryThemeConfig.accent(), false);
            int nameX = 3 + font.width("[" + roleTag + "] ");
            g.drawString(font, displayName, nameX, cy + 3, nameColor, false);

            // Status badges on top right
            if (m.downedPhase() > 0) {
                String tag = m.downedPhase() == 2 ? "KO!" : "↓" + (m.downedTicks() / 20) + "s";
                g.drawString(font, tag, cardW - font.width(tag) - 3, cy + 3, InventoryThemeConfig.statusNegative(), false);
            } else if (isTank && m.aggroCount() > 0) {
                String tag = "!" + m.aggroCount();
                g.drawString(font, tag, cardW - font.width(tag) - 3, cy + 3, InventoryThemeConfig.statusWarning(), false);
            } else if (isHealer && critical) {
                String tag = "!";
                g.drawString(font, tag, cardW - font.width(tag) - 3, cy + 3, InventoryThemeConfig.statusNegative(), false);
            }

            // HP bar
            int barX = 3;
            int barW = cardW - 6;
            int hpY = cy + 13;
            g.fill(barX, hpY, barX + barW, hpY + 4, InventoryThemeConfig.hpBarTrack());
            int fillW = Math.round(barW * hpFrac);
            if (fillW > 0) {
                g.fillGradient(barX, hpY, barX + fillW, hpY + 4, InventoryThemeConfig.hpBarTop(), InventoryThemeConfig.hpBarBottom());
            }
            if (m.absorption() > 0.1f) {
                int absW = Math.min(barW, Math.round(barW * (m.absorption() / m.maxHp())));
                g.fill(barX, hpY, barX + absW, hpY + 1, InventoryThemeConfig.absorptionBar());
            }

            if (isHealerOrAlch) {
                // Mana bar
                int manaY = cy + 19;
                float manaFrac = m.maxMana() > 0.1f ? Mth.clamp(m.mana() / m.maxMana(), 0.0f, 1.0f) : 0.0f;
                g.fill(barX, manaY, barX + barW, manaY + 3, InventoryThemeConfig.manaBarTrack());
                if (manaFrac > 0.0f) {
                    g.fillGradient(barX, manaY, barX + Math.round(barW * manaFrac), manaY + 3, InventoryThemeConfig.manaBarTop(), InventoryThemeConfig.manaBarBottom());
                }
                // Numeric HP & Buff/Debuff counts
                String hpTxt = Math.round(m.hp()) + "/" + Math.round(m.maxHp());
                g.drawString(font, hpTxt, 3, cy + 24, InventoryThemeConfig.hpText(), false);
                String fxTxt = "+" + m.buffs() + " -" + m.debuffs();
                int fxCol = m.debuffs() > 0 ? InventoryThemeConfig.statusNegative() : InventoryThemeConfig.statusPositive();
                g.drawString(font, fxTxt, cardW - font.width(fxTxt) - 3, cy + 24, fxCol, false);
            } else if (isTank) {
                String status = m.aggroCount() > 0
                    ? ProgressionLocalization.tr("hud.swampwanderer.party.aggro", m.aggroCount()).getString()
                    : Math.round(m.hp()) + "/" + Math.round(m.maxHp());
                int stCol = m.aggroCount() > 0 ? InventoryThemeConfig.statusWarning() : InventoryThemeConfig.textDim();
                g.drawString(font, status, 3, cy + 16, stCol, false);
            }

            cy += cardH + gap;
        }
        g.pose().popPose();
    }

    private static String shortRoleTag(String sub, String cls) {
        if (sub != null && !sub.isEmpty()) {
            return switch (sub) {
                case "tank" -> "TN";
                case "berserk" -> "BR";
                case "assassin" -> "AS";
                case "healer" -> "HL";
                case "alchemist" -> "AL";
                case "elemental_mage" -> "EM";
                default -> sub.substring(0, Math.min(2, sub.length())).toUpperCase(Locale.ROOT);
            };
        }
        if (cls != null && !cls.isEmpty()) {
            return switch (cls) {
                case "warrior" -> "WR";
                case "mage" -> "MG";
                case "duelist" -> "DL";
                case "battle_mage" -> "BM";
                default -> cls.substring(0, Math.min(2, cls.length())).toUpperCase(Locale.ROOT);
            };
        }
        return "--";
    }

    private static void renderProcBar(GuiGraphics g, Font font, int sw, int sh, ClientHudConfig cfg) {
        List<ProcEntry> list = PROC_ENTRIES;
        int tile = 20;
        int gap = 3;
        int count = Math.min(list.size(), 10);
        int totalW = count * (tile + gap) - gap;
        int totalH = tile + 9;

        ClientHudConfig.WidgetLayout wl = cfg.layout(ClientHudConfig.W_PROCS);
        float scale = Mth.clamp(wl.scale, 0.6f, 1.6f);
        int[] pos = cfg.resolvePos(ClientHudConfig.W_PROCS, sw, sh, Math.round(totalW * scale), Math.round(totalH * scale));

        g.pose().pushPose();
        g.pose().translate(pos[0], pos[1], 0);
        g.pose().scale(scale, scale, 1.0f);

        for (int i = 0; i < count; i++) {
            ProcEntry e = list.get(i);
            int x = i * (tile + gap);
            int borderCol = e.isCooldown() ? InventoryThemeConfig.statusNegative() : InventoryThemeConfig.accent();
            int bgCol = e.isCooldown() ? InventoryThemeConfig.panelAlt() : InventoryThemeConfig.statusPositiveBg();
            g.fill(x, 0, x + tile, tile, InventoryThemeConfig.withAlpha(bgCol, 0xDF));
            g.fill(x, 0, x + tile, 1, borderCol);
            g.fill(x, tile - 1, x + tile, tile, borderCol);
            g.fill(x, 0, x + 1, tile, borderCol);
            g.fill(x + tile - 1, 0, x + tile, tile, borderCol);

            if (e.isCooldown()) {
                g.fill(x + 1, 1, x + tile - 1, tile - 1, InventoryThemeConfig.cooldownSweepDark());
            }

            int txtCol = e.isCooldown() ? InventoryThemeConfig.textDim() : InventoryThemeConfig.textBright();
            g.drawCenteredString(font, e.badge(), x + tile / 2, 6, txtCol);

            if (e.stacks() > 0) {
                String st = String.valueOf(e.stacks());
                g.drawString(font, st, x + tile - font.width(st) - 1, tile - 8, InventoryThemeConfig.accent(), false);
            }

            float secs = e.ticksLeft() / 20.0f;
            String tm = secs >= 10.0f ? Math.round(secs) + "s" : String.format(Locale.ROOT, "%.1f", secs);
            g.drawCenteredString(font, tm, x + tile / 2, tile + 1, e.isCooldown() ? InventoryThemeConfig.statusNegative() : InventoryThemeConfig.text());
        }
        g.pose().popPose();
    }

    private enum HintAction {
        QUEN, BACKSTAB, REVOLVER, SHADOW_STEP,
        GUARD, VISCOUS_ARMOR, TRIDENT_THROW,
        YAMATO_CHARGE, JUDGEMENT_CUT,
        SPELL_WHEEL, SPELL_CAST,
        FANG_HOOK, ROOT_PULL,
        BERSERK_HEAVY
    }

    private enum HintInput {
        LMB, RMB, M4, M5, RMB_LMB, SHIFT_RMB, ALT, V_KEY, G_KEY
    }

    private record IconHint(HintAction action, HintInput input) {}

    private static ResourceLocation guiTex(String name) {
        return ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "textures/gui/" + name);
    }

    private static final ResourceLocation TEX_BACKSTAB = guiTex("hud_backstab.png");
    private static final ResourceLocation TEX_REVOLVER = guiTex("revolver_cylinder_6.png");
    private static final ResourceLocation TEX_SHADOW_STEP = guiTex("spec_sub_assassin.png");
    private static final ResourceLocation TEX_DEFENSE = guiTex("magic_cat_defense.png");
    private static final ResourceLocation TEX_VISCOUS = guiTex("spec_perk_tank_1.png");
    private static final ResourceLocation TEX_TRIDENT = guiTex("spec_perk_warrior_1.png");
    private static final ResourceLocation TEX_YAMATO = guiTex("spec_perk_duelist_1.png");
    private static final ResourceLocation TEX_CRIT = guiTex("hud_crit.png");
    private static final ResourceLocation TEX_SPELL_WHEEL = guiTex("magic_cat_all.png");
    private static final ResourceLocation TEX_SPELL_CAST = guiTex("magic_cat_attack.png");
    private static final ResourceLocation TEX_ROOT = guiTex("weapon_ability_root.png");
    private static final ResourceLocation TEX_BERSERK = guiTex("spec_sub_berserk.png");

    private static void renderKeyHints(GuiGraphics g, Minecraft mc, int sw, int sh, ClientHudConfig cfg, PlayerClassData cd) {
        List<IconHint> hints = buildIconHints(mc.player.getMainHandItem(), cd);
        if (hints.isEmpty()) {
            return;
        }
        int tileW = 18;
        int tileH = 22;
        int gap = 2;
        int pad = 2;
        int boxW = hints.size() * tileW + (hints.size() - 1) * gap + pad * 2;
        int boxH = tileH + pad * 2;

        ClientHudConfig.WidgetLayout wl = cfg.layout(ClientHudConfig.W_HINTS);
        float scale = Mth.clamp(wl.scale, 0.6f, 1.6f);
        int[] pos = cfg.resolvePos(ClientHudConfig.W_HINTS, sw, sh, Math.round(boxW * scale), Math.round(boxH * scale));

        g.pose().pushPose();
        g.pose().translate(pos[0], pos[1], 300.0f);
        g.pose().scale(scale, scale, 1.0f);

        g.fillGradient(0, 0, boxW, boxH,
            InventoryThemeConfig.withAlpha(InventoryThemeConfig.panelTop(), 0xC8),
            InventoryThemeConfig.withAlpha(InventoryThemeConfig.panelBottom(), 0xC8)
        );
        int border = InventoryThemeConfig.borderSoft(0xC0);
        g.fill(0, 0, boxW, 1, border);
        g.fill(0, boxH - 1, boxW, boxH, border);
        g.fill(0, 0, 1, boxH, border);
        g.fill(boxW - 1, 0, boxW, boxH, border);

        int slotBg = InventoryThemeConfig.withAlpha(InventoryThemeConfig.slotBg(), 0xB0);
        int slotBr = InventoryThemeConfig.borderSoft(0x70);
        for (int i = 0; i < hints.size(); i++) {
            IconHint hint = hints.get(i);
            int tx = pad + i * (tileW + gap);
            int ty = pad;
            g.fill(tx, ty, tx + tileW, ty + tileH, slotBg);
            g.fill(tx, ty, tx + tileW, ty + 1, slotBr);
            g.fill(tx, ty + tileH - 1, tx + tileW, ty + tileH, slotBr);
            g.fill(tx, ty, tx + 1, ty + tileH, slotBr);
            g.fill(tx + tileW - 1, ty, tx + tileW, ty + tileH, slotBr);

            drawActionIcon(g, hint.action(), tx + 3, ty + 1);
            drawInputIcon(g, hint.input(), tx, ty + 13, tileW);
        }
        g.pose().popPose();
    }

    private static List<IconHint> buildIconHints(ItemStack main, PlayerClassData cd) {
        List<IconHint> hints = new ArrayList<>();
        String itemPath = main.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(main.getItem()).getPath();
        if (main.getItem() instanceof LichBlackKatanaItem) {
            hints.add(new IconHint(HintAction.QUEN, HintInput.RMB));
            hints.add(new IconHint(HintAction.BACKSTAB, HintInput.M5));
            hints.add(new IconHint(HintAction.REVOLVER, HintInput.RMB_LMB));
            hints.add(new IconHint(HintAction.SHADOW_STEP, HintInput.ALT));
        } else if (main.getItem() instanceof BloodsandBastionItem) {
            hints.add(new IconHint(HintAction.GUARD, HintInput.RMB));
            hints.add(new IconHint(HintAction.VISCOUS_ARMOR, HintInput.SHIFT_RMB));
            hints.add(new IconHint(HintAction.TRIDENT_THROW, HintInput.M4));
        } else if (main.getItem() instanceof ChimeraYamatoItem) {
            hints.add(new IconHint(HintAction.YAMATO_CHARGE, HintInput.M4));
            hints.add(new IconHint(HintAction.JUDGEMENT_CUT, HintInput.M5));
        } else if (main.getItem() instanceof HiveCrookItem || itemPath.contains("staff")) {
            hints.add(new IconHint(HintAction.SPELL_WHEEL, HintInput.M4));
            hints.add(new IconHint(HintAction.SPELL_CAST, HintInput.M5));
        } else if (main.getItem() instanceof TwinBogIronFangsItem) {
            hints.add(new IconHint(HintAction.FANG_HOOK, HintInput.RMB));
            hints.add(new IconHint(HintAction.ROOT_PULL, HintInput.M4));
        } else {
            hints.add(new IconHint(HintAction.GUARD, HintInput.RMB));
            hints.add(new IconHint(HintAction.SPELL_CAST, HintInput.V_KEY));
        }
        if (cd.isSubclassActive(SubclassType.BERSERK)) {
            hints.add(new IconHint(HintAction.BERSERK_HEAVY, HintInput.G_KEY));
        }
        return hints;
    }

    private static void drawActionIcon(GuiGraphics g, HintAction action, int x, int y) {
        if (action == HintAction.FANG_HOOK) {
            int acc = InventoryThemeConfig.accent();
            int hi = InventoryThemeConfig.textBright();
            // Twin curved fang/hook pixel icon (12x12)
            g.fill(x + 2, y + 1, x + 4, y + 4, hi);
            g.fill(x + 1, y + 4, x + 3, y + 7, hi);
            g.fill(x + 2, y + 7, x + 5, y + 9, acc);
            g.fill(x + 4, y + 9, x + 5, y + 11, acc);
            g.fill(x + 8, y + 1, x + 10, y + 4, hi);
            g.fill(x + 9, y + 4, x + 11, y + 7, hi);
            g.fill(x + 7, y + 7, x + 10, y + 9, acc);
            g.fill(x + 7, y + 9, x + 8, y + 11, acc);
            return;
        }
        ResourceLocation tex = switch (action) {
            case BACKSTAB -> TEX_BACKSTAB;
            case REVOLVER -> TEX_REVOLVER;
            case SHADOW_STEP -> TEX_SHADOW_STEP;
            case GUARD, QUEN -> TEX_DEFENSE;
            case VISCOUS_ARMOR -> TEX_VISCOUS;
            case TRIDENT_THROW -> TEX_TRIDENT;
            case YAMATO_CHARGE -> TEX_YAMATO;
            case JUDGEMENT_CUT -> TEX_CRIT;
            case SPELL_WHEEL -> TEX_SPELL_WHEEL;
            case SPELL_CAST -> TEX_SPELL_CAST;
            case ROOT_PULL -> TEX_ROOT;
            case BERSERK_HEAVY -> TEX_BERSERK;
            case FANG_HOOK -> TEX_ROOT;
        };
        RenderSystem.enableBlend();
        g.blit(tex, x, y, 0, 0, 12, 12, 12, 12);
        RenderSystem.disableBlend();
        if (action == HintAction.QUEN) {
            int acc = InventoryThemeConfig.accent();
            g.fill(x + 3, y, x + 9, y + 1, acc);
            g.fill(x, y + 3, x + 1, y + 8, acc);
            g.fill(x + 11, y + 3, x + 12, y + 8, acc);
            g.fill(x + 4, y + 11, x + 8, y + 12, acc);
        }
    }

    private static void drawInputIcon(GuiGraphics g, HintInput input, int tx, int y, int tileW) {
        int acc = InventoryThemeConfig.accent();
        switch (input) {
            case LMB -> drawMouseIcon(g, tx + (tileW - 9) / 2, y, true, false, false, false);
            case RMB -> drawMouseIcon(g, tx + (tileW - 9) / 2, y, false, true, false, false);
            case M4 -> drawMouseIcon(g, tx + (tileW - 9) / 2, y, false, false, true, false);
            case M5 -> drawMouseIcon(g, tx + (tileW - 9) / 2, y, false, false, false, true);
            case RMB_LMB -> drawMouseIcon(g, tx + (tileW - 9) / 2, y, true, true, false, false);
            case SHIFT_RMB -> {
                int sx = tx + 1;
                drawKeycap(g, sx, y, 7, 8);
                // Hollow upward Shift arrow glyph
                g.fill(sx + 3, y + 1, sx + 4, y + 2, acc);
                g.fill(sx + 2, y + 2, sx + 5, y + 3, acc);
                g.fill(sx + 1, y + 3, sx + 6, y + 4, acc);
                g.fill(sx + 2, y + 4, sx + 5, y + 6, acc);
                drawMouseIcon(g, tx + 9, y - 1, false, true, false, false);
            }
            case ALT -> {
                int kx = tx + (tileW - 11) / 2;
                drawKeycap(g, kx, y, 11, 8);
                // Option/Alt stepped bar glyph
                g.fill(kx + 2, y + 2, kx + 4, y + 3, acc);
                g.fill(kx + 4, y + 3, kx + 5, y + 4, acc);
                g.fill(kx + 5, y + 4, kx + 6, y + 5, acc);
                g.fill(kx + 6, y + 5, kx + 9, y + 6, acc);
                g.fill(kx + 6, y + 2, kx + 9, y + 3, acc);
            }
            case V_KEY -> {
                int kx = tx + (tileW - 9) / 2;
                drawKeycap(g, kx, y, 9, 8);
                // Pixel V glyph (5x5)
                g.fill(kx + 2, y + 1, kx + 3, y + 4, acc);
                g.fill(kx + 6, y + 1, kx + 7, y + 4, acc);
                g.fill(kx + 3, y + 4, kx + 4, y + 5, acc);
                g.fill(kx + 5, y + 4, kx + 6, y + 5, acc);
                g.fill(kx + 4, y + 5, kx + 5, y + 6, acc);
            }
            case G_KEY -> {
                int kx = tx + (tileW - 9) / 2;
                drawKeycap(g, kx, y, 9, 8);
                // Pixel G glyph (5x5)
                g.fill(kx + 3, y + 1, kx + 7, y + 2, acc);
                g.fill(kx + 2, y + 2, kx + 3, y + 5, acc);
                g.fill(kx + 3, y + 5, kx + 7, y + 6, acc);
                g.fill(kx + 6, y + 3, kx + 7, y + 5, acc);
                g.fill(kx + 5, y + 3, kx + 6, y + 4, acc);
            }
        }
    }

    private static void drawKeycap(GuiGraphics g, int x, int y, int w, int h) {
        int top = InventoryThemeConfig.border();
        int bot = InventoryThemeConfig.panelBottom();
        int mid = InventoryThemeConfig.panelTop();
        g.fill(x, y, x + w, y + h, mid);
        g.fill(x, y, x + w, y + 1, top);
        g.fill(x, y, x + 1, y + h - 1, top);
        g.fill(x, y + h - 1, x + w, y + h, bot);
        g.fill(x + w - 1, y + 1, x + w, y + h, bot);
    }

    private static void drawMouseIcon(GuiGraphics g, int mx, int my, boolean litLmb, boolean litRmb, boolean litM4, boolean litM5) {
        int br = InventoryThemeConfig.border();
        int body = InventoryThemeConfig.panelAlt();
        int dim = InventoryThemeConfig.textDim();
        int acc = InventoryThemeConfig.accent();

        // Outer body outline (6x9 shifted +2 right so thumb buttons sit cleanly on left edge)
        g.fill(mx + 2, my, mx + 8, my + 1, br);
        g.fill(mx + 2, my + 8, mx + 8, my + 9, br);
        g.fill(mx + 1, my + 1, mx + 2, my + 8, br);
        g.fill(mx + 8, my + 1, mx + 9, my + 8, br);
        g.fill(mx + 2, my + 1, mx + 8, my + 8, body);

        // Split LMB / RMB zones
        g.fill(mx + 2, my + 1, mx + 4, my + 4, litLmb ? acc : dim);
        g.fill(mx + 5, my + 1, mx + 8, my + 4, litRmb ? acc : dim);
        g.fill(mx + 4, my + 1, mx + 5, my + 4, body);
        g.fill(mx + 2, my + 4, mx + 8, my + 5, br);

        // Left-side thumb buttons: upper = M5, lower = M4
        g.fill(mx, my + 2, mx + 1, my + 4, litM5 ? acc : dim);
        g.fill(mx, my + 5, mx + 1, my + 7, litM4 ? acc : dim);
    }

    private static void renderDownedOverlay(GuiGraphics g, Minecraft mc, int sw, int sh) {
        ClientDownedInfo self = DOWNED_ENTITIES.get(mc.player.getId());
        if (self != null) {
            int boxW = 190;
            int boxH = 28;
            int x = (sw - boxW) / 2;
            int y = sh / 2 + 46;
            g.fillGradient(x, y, x + boxW, y + boxH,
                InventoryThemeConfig.withAlpha(InventoryThemeConfig.statusNegativeBg(), 0xE8),
                InventoryThemeConfig.withAlpha(InventoryThemeConfig.panelBottom(), 0xE8)
            );
            int border = self.phase() == 2 ? InventoryThemeConfig.statusNegative() : InventoryThemeConfig.accent();
            g.fill(x, y, x + boxW, y + 1, border);
            g.fill(x, y + boxH - 1, x + boxW, y + boxH, border);
            g.fill(x, y, x + 1, y + boxH, border);
            g.fill(x + boxW - 1, y, x + boxW, y + boxH, border);

            String key = self.phase() == 2 ? "hud.swampwanderer.downed.phase2" : "hud.swampwanderer.downed.phase1";
            Component title = ProgressionLocalization.tr(key, Math.max(0, self.ticksLeft() / 20));
            g.drawCenteredString(mc.font, title, sw / 2, y + 5, InventoryThemeConfig.textBright());

            int barX = x + 10;
            int barW = boxW - 20;
            int barY = y + 18;
            g.fill(barX, barY, barX + barW, barY + 4, InventoryThemeConfig.slotBg());
            float frac = self.reviveProgress() > 0.01f
                ? Mth.clamp(self.reviveProgress(), 0.0f, 1.0f)
                : Mth.clamp(self.ticksLeft() / 300.0f, 0.0f, 1.0f);
            int fillCol = self.reviveProgress() > 0.01f ? InventoryThemeConfig.statusPositive() : InventoryThemeConfig.statusNegative();
            g.fill(barX, barY, barX + Math.round(barW * frac), barY + 4, fillCol);
            return;
        }

        if (mc.screen == null) {
            Player aimed = findAimedDownedAlly(mc);
            if (aimed != null) {
                ClientDownedInfo info = DOWNED_ENTITIES.get(aimed.getId());
                if (info != null) {
                    String key = info.phase() == 2 ? "hud.swampwanderer.downed.prompt_healer" : "hud.swampwanderer.downed.prompt_ally";
                    g.drawCenteredString(mc.font, ProgressionLocalization.tr(key), sw / 2, sh / 2 + 18, InventoryThemeConfig.accent());
                    if (info.reviveProgress() > 0.01f) {
                        int barW = 80;
                        int bx = (sw - barW) / 2;
                        int by = sh / 2 + 30;
                        g.fill(bx, by, bx + barW, by + 4, InventoryThemeConfig.slotBg());
                        g.fill(bx, by, bx + Math.round(barW * Mth.clamp(info.reviveProgress(), 0.0f, 1.0f)), by + 4, InventoryThemeConfig.statusPositive());
                    }
                }
            }
        }
    }

    // Healer starter passive (#44): world marker diamond above critical/downed allies
    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (!ProgressionClientState.getClassData().isSubclassActive(SubclassType.HEALER)) {
            return;
        }
        List<PartyMemberView> list = PARTY_MEMBERS;
        if (list.isEmpty()) {
            return;
        }
        double critRatio = CombatCoreConfig.get().healerCriticalHpRatio;
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.lines());

        boolean drew = false;
        float bob = 0.14f * Mth.sin((System.currentTimeMillis() % 1000L) / 1000.0f * (float) (Math.PI * 2.0));
        for (PartyMemberView m : list) {
            boolean critical = m.downedPhase() > 0 || (m.hp() / m.maxHp()) <= critRatio;
            if (!critical) {
                continue;
            }
            Entity live = mc.level.getEntity(m.entityId());
            double wx = live != null ? live.getX() : m.x();
            double wy = (live != null ? live.getY() + live.getBbHeight() : m.y() + 1.8) + 0.55 + bob;
            double wz = live != null ? live.getZ() : m.z();

            int col = m.downedPhase() > 0 ? InventoryThemeConfig.statusNegative() : InventoryThemeConfig.statusWarning();
            float r = ((col >> 16) & 0xFF) / 255.0f;
            float gr = ((col >> 8) & 0xFF) / 255.0f;
            float b = (col & 0xFF) / 255.0f;

            ps.pushPose();
            ps.translate(wx - cam.x, wy - cam.y, wz - cam.z);
            Matrix4f mat = ps.last().pose();
            float s = 0.28f;
            drawLine(vc, mat, 0, s, 0, s, 0, 0, r, gr, b);
            drawLine(vc, mat, s, 0, 0, 0, -s, 0, r, gr, b);
            drawLine(vc, mat, 0, -s, 0, -s, 0, 0, r, gr, b);
            drawLine(vc, mat, -s, 0, 0, 0, s, 0, r, gr, b);
            drawLine(vc, mat, 0, s, 0, 0, 0, s, r, gr, b);
            drawLine(vc, mat, 0, 0, s, 0, -s, 0, r, gr, b);
            drawLine(vc, mat, 0, -s, 0, 0, 0, -s, r, gr, b);
            drawLine(vc, mat, 0, 0, -s, 0, s, 0, r, gr, b);
            ps.popPose();
            drew = true;
        }
        if (drew) {
            buffers.endBatch(RenderType.lines());
        }
    }

    private static void drawLine(VertexConsumer vc, Matrix4f mat, float x1, float y1, float z1, float x2, float y2, float z2, float r, float g, float b) {
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, 1.0f).setNormal(0.0f, 1.0f, 0.0f);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, 1.0f).setNormal(0.0f, 1.0f, 0.0f);
    }
}
