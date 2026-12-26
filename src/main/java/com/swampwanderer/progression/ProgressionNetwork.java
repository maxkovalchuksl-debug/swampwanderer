package com.swampwanderer.progression;

import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.block.LocationBarrierBlock;
import com.swampwanderer.block.LocationBarrierBlockEntity;
import com.swampwanderer.compat.EpicFightSkillBridge;
import com.swampwanderer.compat.IronsSpellbooksCompat;
import io.netty.buffer.ByteBuf;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Network payloads and handlers for syncing progression state, category points, and Dev Menu rules.
 */
public final class ProgressionNetwork {
    private static final java.util.Map<java.util.UUID, Long> LAST_DETACH_FANG_TICK = new java.util.concurrent.ConcurrentHashMap<>();

    public static void clearPlayerRateLimits(java.util.UUID playerId) {
        if (playerId != null) {
            LAST_DETACH_FANG_TICK.remove(playerId);
        }
    }

    private static boolean isDownedBlocked(ServerPlayer player) {
        return com.swampwanderer.combat.CoopDownedSystem.isDowned(player.getUUID());
    }

    private ProgressionNetwork() {}

    public record CritFeedbackPayload(boolean backstab, float multiplier) implements CustomPacketPayload {
        public static final Type<CritFeedbackPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "crit_feedback"));

        public static final StreamCodec<ByteBuf, CritFeedbackPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            CritFeedbackPayload::backstab,
            ByteBufCodecs.FLOAT,
            CritFeedbackPayload::multiplier,
            CritFeedbackPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void sendCritFeedback(ServerPlayer player, boolean backstab, float multiplier) {
        if (player != null) {
            com.swampwanderer.combat.DummyDamageMeter.recordPlayerCrit(player);
            PacketDistributor.sendToPlayer(player, new CritFeedbackPayload(backstab, multiplier));
        }
    }

    public record SyncPayload(CompoundTag dataTag, CompoundTag configTag, String classConfigJson) implements CustomPacketPayload {
        public static final Type<SyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "sync_progression"));

        public static final StreamCodec<ByteBuf, SyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG,
            SyncPayload::dataTag,
            ByteBufCodecs.COMPOUND_TAG,
            SyncPayload::configTag,
            ByteBufCodecs.STRING_UTF8,
            SyncPayload::classConfigJson,
            SyncPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record UpgradePassivePayload(String statId) implements CustomPacketPayload {
        public static final Type<UpgradePassivePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "upgrade_passive"));

        public static final StreamCodec<ByteBuf, UpgradePassivePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            UpgradePassivePayload::statId,
            UpgradePassivePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ActiveSkillActionPayload(ResourceLocation skillId, byte action) implements CustomPacketPayload {
        public static final byte ACTION_UPGRADE = 0;
        public static final byte ACTION_EQUIP = 1;
        public static final byte ACTION_UNEQUIP = 2;
        public static final byte ACTION_UPGRADE_MAGIC = 3;

        public static final Type<ActiveSkillActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "active_skill_action"));

        public static final StreamCodec<ByteBuf, ActiveSkillActionPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC,
            ActiveSkillActionPayload::skillId,
            ByteBufCodecs.BYTE,
            ActiveSkillActionPayload::action,
            ActiveSkillActionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SaveDevConfigPayload(CompoundTag configTag) implements CustomPacketPayload {
        public static final Type<SaveDevConfigPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "save_dev_config"));

        public static final StreamCodec<ByteBuf, SaveDevConfigPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG,
            SaveDevConfigPayload::configTag,
            SaveDevConfigPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record DevActionPayload(byte action, int amount) implements CustomPacketPayload {
        public static final byte GRANT_PASSIVE_POINTS = 0;
        public static final byte GRANT_ACTIVE_POINTS = 1;
        public static final byte RESET_OWN_RANKS = 2;
        public static final byte GRANT_MAGIC_POINTS = 3;
        public static final byte GRANT_RPG_XP = 4;

        public static final Type<DevActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "dev_action"));

        public static final StreamCodec<ByteBuf, DevActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            DevActionPayload::action,
            ByteBufCodecs.VAR_INT,
            DevActionPayload::amount,
            DevActionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record EquipBuiltInSpellPayload(int slot, ResourceLocation spellId) implements CustomPacketPayload {
        public static final ResourceLocation EMPTY_ID = ResourceLocation.withDefaultNamespace("empty");
        public static final Type<EquipBuiltInSpellPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "equip_builtin_spell"));

        public static final StreamCodec<ByteBuf, EquipBuiltInSpellPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            EquipBuiltInSpellPayload::slot,
            ResourceLocation.STREAM_CODEC,
            EquipBuiltInSpellPayload::spellId,
            EquipBuiltInSpellPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CastBuiltInSpellPayload(int slot) implements CustomPacketPayload {
        public static final Type<CastBuiltInSpellPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "cast_builtin_spell"));

        public static final StreamCodec<ByteBuf, CastBuiltInSpellPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            CastBuiltInSpellPayload::slot,
            CastBuiltInSpellPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ActivateQuenPayload() implements CustomPacketPayload {
        public static final Type<ActivateQuenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "activate_quen"));

        public static final StreamCodec<ByteBuf, ActivateQuenPayload> STREAM_CODEC =
            StreamCodec.unit(new ActivateQuenPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CastWeaponAbilityPayload() implements CustomPacketPayload {
        public static final Type<CastWeaponAbilityPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "cast_weapon_ability"));

        public static final StreamCodec<ByteBuf, CastWeaponAbilityPayload> STREAM_CODEC =
            StreamCodec.unit(new CastWeaponAbilityPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CastHiveCrookSpellPayload(int spellIndex) implements CustomPacketPayload {
        public static final Type<CastHiveCrookSpellPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "cast_hive_crook_spell"));

        public static final StreamCodec<ByteBuf, CastHiveCrookSpellPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CastHiveCrookSpellPayload::spellIndex,
            CastHiveCrookSpellPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record DetachVineFangPayload() implements CustomPacketPayload {
        public static final Type<DetachVineFangPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "detach_vine_fang"));

        public static final StreamCodec<ByteBuf, DetachVineFangPayload> STREAM_CODEC =
            StreamCodec.unit(new DetachVineFangPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SetDodgeStylePayload(boolean enderstep) implements CustomPacketPayload {
        public static final Type<SetDodgeStylePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "set_dodge_style"));

        public static final StreamCodec<ByteBuf, SetDodgeStylePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            SetDodgeStylePayload::enderstep,
            SetDodgeStylePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ExtraBagClickPayload(int extraSlot, int button, boolean shiftDown) implements CustomPacketPayload {
        public static final Type<ExtraBagClickPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "extra_bag_click"));

        public static final StreamCodec<ByteBuf, ExtraBagClickPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            ExtraBagClickPayload::extraSlot,
            ByteBufCodecs.VAR_INT,
            ExtraBagClickPayload::button,
            ByteBufCodecs.BOOL,
            ExtraBagClickPayload::shiftDown,
            ExtraBagClickPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ExtraBagActionPayload(int extraSlot, int action, int param) implements CustomPacketPayload {
        public static final int ACTION_DROP_ONE = 0;
        public static final int ACTION_DROP_STACK = 1;
        public static final int ACTION_SWAP_HOTBAR = 2;
        public static final int ACTION_SWAP_OFFHAND = 3;
        public static final int ACTION_DEPOSIT_VANILLA = 4;

        public static final Type<ExtraBagActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "extra_bag_action"));

        public static final StreamCodec<ByteBuf, ExtraBagActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            ExtraBagActionPayload::extraSlot,
            ByteBufCodecs.VAR_INT,
            ExtraBagActionPayload::action,
            ByteBufCodecs.VAR_INT,
            ExtraBagActionPayload::param,
            ExtraBagActionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CurioSwapPayload(String slotIdentifier, int index, int button) implements CustomPacketPayload {
        public static final Type<CurioSwapPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "curio_swap"));

        public static final StreamCodec<ByteBuf, CurioSwapPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            CurioSwapPayload::slotIdentifier,
            ByteBufCodecs.VAR_INT,
            CurioSwapPayload::index,
            ByteBufCodecs.VAR_INT,
            CurioSwapPayload::button,
            CurioSwapPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record GodOfWarDodgePayload(boolean isDoubleTap, CompoundTag args) implements CustomPacketPayload {
        public static final Type<GodOfWarDodgePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "gow_dodge"));

        public static final StreamCodec<ByteBuf, GodOfWarDodgePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            GodOfWarDodgePayload::isDoubleTap,
            ByteBufCodecs.COMPOUND_TAG,
            GodOfWarDodgePayload::args,
            GodOfWarDodgePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record RevolverStancePayload(boolean active) implements CustomPacketPayload {
        public static final Type<RevolverStancePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "revolver_stance"));

        public static final StreamCodec<ByteBuf, RevolverStancePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            RevolverStancePayload::active,
            RevolverStancePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record LichStepVfxPayload(int entityId, double startX, double startY, double startZ, double endX, double endY, double endZ) implements CustomPacketPayload {
        public static final Type<LichStepVfxPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "lich_step_vfx"));

        public static final StreamCodec<ByteBuf, LichStepVfxPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public LichStepVfxPayload decode(ByteBuf buf) {
                return new LichStepVfxPayload(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf)
                );
            }

            @Override
            public void encode(ByteBuf buf, LichStepVfxPayload val) {
                ByteBufCodecs.VAR_INT.encode(buf, val.entityId());
                ByteBufCodecs.DOUBLE.encode(buf, val.startX());
                ByteBufCodecs.DOUBLE.encode(buf, val.startY());
                ByteBufCodecs.DOUBLE.encode(buf, val.startZ());
                ByteBufCodecs.DOUBLE.encode(buf, val.endX());
                ByteBufCodecs.DOUBLE.encode(buf, val.endY());
                ByteBufCodecs.DOUBLE.encode(buf, val.endZ());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record RevolverShootPayload(boolean charged, float yaw, float pitch) implements CustomPacketPayload {
        public static final Type<RevolverShootPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "revolver_shoot"));

        public static final StreamCodec<ByteBuf, RevolverShootPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, RevolverShootPayload::charged,
            ByteBufCodecs.FLOAT, RevolverShootPayload::yaw,
            ByteBufCodecs.FLOAT, RevolverShootPayload::pitch,
            RevolverShootPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record KatanaBackstabPayload(float yaw, float pitch) implements CustomPacketPayload {
        public static final Type<KatanaBackstabPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "katana_backstab"));

        public static final StreamCodec<ByteBuf, KatanaBackstabPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, KatanaBackstabPayload::yaw,
            ByteBufCodecs.FLOAT, KatanaBackstabPayload::pitch,
            KatanaBackstabPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record RevolverAmmoSyncPayload(int ammo, float reloadProgress) implements CustomPacketPayload {
        public static final Type<RevolverAmmoSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "revolver_ammo_sync"));

        public static final StreamCodec<ByteBuf, RevolverAmmoSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RevolverAmmoSyncPayload::ammo,
            ByteBufCodecs.FLOAT, RevolverAmmoSyncPayload::reloadProgress,
            RevolverAmmoSyncPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record RevolverShotVfxPayload(boolean charged, double startX, double startY, double startZ, double endX, double endY, double endZ) implements CustomPacketPayload {
        public static final Type<RevolverShotVfxPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "revolver_shot_vfx"));

        public static final StreamCodec<ByteBuf, RevolverShotVfxPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public RevolverShotVfxPayload decode(ByteBuf buf) {
                return new RevolverShotVfxPayload(
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf)
                );
            }

            @Override
            public void encode(ByteBuf buf, RevolverShotVfxPayload val) {
                ByteBufCodecs.BOOL.encode(buf, val.charged());
                ByteBufCodecs.DOUBLE.encode(buf, val.startX());
                ByteBufCodecs.DOUBLE.encode(buf, val.startY());
                ByteBufCodecs.DOUBLE.encode(buf, val.startZ());
                ByteBufCodecs.DOUBLE.encode(buf, val.endX());
                ByteBufCodecs.DOUBLE.encode(buf, val.endY());
                ByteBufCodecs.DOUBLE.encode(buf, val.endZ());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record BlackHoleRiftVfxPayload(boolean isEnd, double x, double y, double z, int durationTicks) implements CustomPacketPayload {
        public static final Type<BlackHoleRiftVfxPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "black_hole_rift_vfx"));

        public static final StreamCodec<ByteBuf, BlackHoleRiftVfxPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BlackHoleRiftVfxPayload::isEnd,
            ByteBufCodecs.DOUBLE, BlackHoleRiftVfxPayload::x,
            ByteBufCodecs.DOUBLE, BlackHoleRiftVfxPayload::y,
            ByteBufCodecs.DOUBLE, BlackHoleRiftVfxPayload::z,
            ByteBufCodecs.VAR_INT, BlackHoleRiftVfxPayload::durationTicks,
            BlackHoleRiftVfxPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record BackstabStatePayload(int cooldownTicks, int maxCooldownTicks, boolean locked) implements CustomPacketPayload {
        public static final Type<BackstabStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "backstab_state"));

        public static final StreamCodec<ByteBuf, BackstabStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BackstabStatePayload::cooldownTicks,
            ByteBufCodecs.VAR_INT, BackstabStatePayload::maxCooldownTicks,
            ByteBufCodecs.BOOL, BackstabStatePayload::locked,
            BackstabStatePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record QuenGuardStatePayload(boolean blocking) implements CustomPacketPayload {
        public static final Type<QuenGuardStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "quen_guard_state"));

        public static final StreamCodec<ByteBuf, QuenGuardStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, QuenGuardStatePayload::blocking,
            QuenGuardStatePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("2");
        registrar.playToClient(
            SyncPayload.TYPE,
            SyncPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    com.swampwanderer.client.ProgressionClientPayloadHandler.handleSync(payload, ctx);
                }
            }
        );
        registrar.playToClient(
            LichStepVfxPayload.TYPE,
            LichStepVfxPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.LichShadowVfxRenderer.addStepTrail(
                        payload.entityId(),
                        payload.startX(), payload.startY(), payload.startZ(),
                        payload.endX(), payload.endY(), payload.endZ()
                    ));
                }
            }
        );
        registrar.playToClient(
            RevolverAmmoSyncPayload.TYPE,
            RevolverAmmoSyncPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.LichShadowVfxRenderer.setClientAmmo(payload.ammo(), payload.reloadProgress()));
                }
            }
        );
        registrar.playToClient(
            RevolverShotVfxPayload.TYPE,
            RevolverShotVfxPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.LichShadowVfxRenderer.addShotBeam(
                        payload.charged(),
                        payload.startX(), payload.startY(), payload.startZ(),
                        payload.endX(), payload.endY(), payload.endZ()
                    ));
                }
            }
        );
        registrar.playToClient(
            BlackHoleRiftVfxPayload.TYPE,
            BlackHoleRiftVfxPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.LichShadowVfxRenderer.addBlackHoleRift(
                        payload.isEnd(),
                        payload.x(), payload.y(), payload.z(),
                        payload.durationTicks()
                    ));
                }
            }
        );
        registrar.playToClient(
            BackstabStatePayload.TYPE,
            BackstabStatePayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.LichShadowVfxRenderer.setBackstabState(
                        payload.cooldownTicks(), payload.maxCooldownTicks(), payload.locked()
                    ));
                }
            }
        );
        registrar.playToClient(
            CritFeedbackPayload.TYPE,
            CritFeedbackPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    com.swampwanderer.client.ProgressionClientPayloadHandler.handleCritFeedback(payload, ctx);
                }
            }
        );
        registrar.playToServer(
            UpgradePassivePayload.TYPE,
            UpgradePassivePayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    handleUpgradePassive(serverPlayer, payload.statId());
                }
            })
        );
        registrar.playToServer(
            ActiveSkillActionPayload.TYPE,
            ActiveSkillActionPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    handleActiveSkillAction(serverPlayer, payload.skillId(), payload.action());
                }
            })
        );
        registrar.playToServer(
            SaveDevConfigPayload.TYPE,
            SaveDevConfigPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && canUseDevMenu(serverPlayer)) {
                    ProgressionConfigManager.get().fromTag(payload.configTag());
                    ProgressionConfigManager.applyAndSyncAll(serverPlayer.getServer());
                }
            })
        );
        registrar.playToServer(
            DevActionPayload.TYPE,
            DevActionPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && canUseDevMenu(serverPlayer)) {
                    handleDevAction(serverPlayer, payload.action(), payload.amount());
                }
            })
        );
        registrar.playToServer(
            EquipBuiltInSpellPayload.TYPE,
            EquipBuiltInSpellPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    handleEquipBuiltInSpell(serverPlayer, payload.slot(), payload.spellId());
                }
            })
        );
        registrar.playToServer(
            CastBuiltInSpellPayload.TYPE,
            CastBuiltInSpellPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    IronsSpellbooksCompat.castBuiltInSlot(serverPlayer, payload.slot());
                }
            })
        );
        registrar.playToServer(
            ActivateQuenPayload.TYPE,
            ActivateQuenPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    ProgressionEvents.activateQuen(serverPlayer);
                }
            })
        );
        registrar.playToServer(
            CastWeaponAbilityPayload.TYPE,
            CastWeaponAbilityPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    IronsSpellbooksCompat.castWeaponRootSpell(serverPlayer);
                }
            })
        );
        registrar.playToServer(
            CastHiveCrookSpellPayload.TYPE,
            CastHiveCrookSpellPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    IronsSpellbooksCompat.castHiveCrookSpell(serverPlayer, payload.spellIndex());
                }
            })
        );
        registrar.playToServer(
            DetachVineFangPayload.TYPE,
            DetachVineFangPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    long now = serverPlayer.level().getGameTime();
                    Long last = LAST_DETACH_FANG_TICK.get(serverPlayer.getUUID());
                    if (last != null && now - last < 5L) {
                        return;
                    }
                    LAST_DETACH_FANG_TICK.put(serverPlayer.getUUID(), now);
                    serverPlayer.stopUsingItem();
                    for (com.swampwanderer.entity.VineFangProjectileEntity p : serverPlayer.level().getEntitiesOfClass(
                            com.swampwanderer.entity.VineFangProjectileEntity.class, serverPlayer.getBoundingBox().inflate(48.0),
                            proj -> proj.getOwnerId() == serverPlayer.getId())) {
                        p.discard();
                    }
                }
            })
        );
        registrar.playToServer(
            SetDodgeStylePayload.TYPE,
            SetDodgeStylePayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    PlayerProgressionData data = serverPlayer.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                    var center = data.getClassData().getCenterClass();
                    if (center != null && center.isMulticlass()) {
                        data.setMulticlassEnderstep(payload.enderstep());
                        syncTo(serverPlayer);
                    }
                }
            })
        );
        registrar.playToServer(
            ExtraBagClickPayload.TYPE,
            ExtraBagClickPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    handleExtraBagClick(serverPlayer, payload.extraSlot(), payload.button(), payload.shiftDown());
                }
            })
        );
        registrar.playToServer(
            ExtraBagActionPayload.TYPE,
            ExtraBagActionPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    handleExtraBagAction(serverPlayer, payload.extraSlot(), payload.action(), payload.param());
                }
            })
        );
        registrar.playToServer(
            CurioSwapPayload.TYPE,
            CurioSwapPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    handleCurioSwap(serverPlayer, payload.slotIdentifier(), payload.index(), payload.button());
                }
            })
        );
        registrar.playToServer(
            GodOfWarDodgePayload.TYPE,
            GodOfWarDodgePayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    EpicFightSkillBridge.executeGodOfWarDodge(serverPlayer, payload.isDoubleTap(), payload.args());
                }
            })
        );
        registrar.playToServer(
            RevolverStancePayload.TYPE,
            RevolverStancePayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    boolean active = payload.active()
                        && !isDownedBlocked(serverPlayer)
                        && serverPlayer.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem;
                    serverPlayer.getPersistentData().putBoolean("swampwanderer_revolver_stance", active);
                    if (active) {
                        com.swampwanderer.compat.LichKatanaCombat.interruptKatanaAttack(serverPlayer);
                    }
                }
            })
        );
        registrar.playToServer(
            RevolverShootPayload.TYPE,
            RevolverShootPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    com.swampwanderer.compat.LichKatanaCombat.handleRevolverShoot(
                        serverPlayer, payload.charged(), payload.yaw(), payload.pitch()
                    );
                }
            })
        );
        registrar.playToServer(
            KatanaBackstabPayload.TYPE,
            KatanaBackstabPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    com.swampwanderer.compat.LichKatanaCombat.handleBackstabStrike(
                        serverPlayer, payload.yaw(), payload.pitch()
                    );
                }
            })
        );
        registrar.playToServer(
            QuenGuardStatePayload.TYPE,
            QuenGuardStatePayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    boolean blocking = payload.blocking()
                        && !isDownedBlocked(serverPlayer)
                        && serverPlayer.getMainHandItem().getItem() instanceof com.swampwanderer.item.LichBlackKatanaItem;
                    serverPlayer.getPersistentData().putBoolean("swampwanderer_quen_guard_held", blocking);
                    if (blocking) {
                        com.swampwanderer.compat.LichKatanaCombat.interruptKatanaAttack(serverPlayer);
                    } else if (serverPlayer.hasEffect(SwampWandererMod.QUEN_SHIELD)) {
                        serverPlayer.removeEffect(SwampWandererMod.QUEN_SHIELD);
                        serverPlayer.getData(ProgressionAttachments.PLAYER_PROGRESSION).setQuenShieldHp(0.0f);
                    }
                }
            })
        );
        registrar.playToServer(
            SetLocationBarrierColorPayload.TYPE,
            SetLocationBarrierColorPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && LocationBarrierBlock.canConfigure(serverPlayer)) {
                    BlockPos pos = payload.pos();
                    if (serverPlayer.level().isLoaded(pos) && serverPlayer.blockPosition().distSqr(pos) <= 64.0 * 64.0) {
                        if (payload.connected()) {
                            LocationBarrierBlock.applyColorConnected(serverPlayer.level(), pos, payload.rgb());
                        } else if (serverPlayer.level().getBlockEntity(pos) instanceof LocationBarrierBlockEntity be) {
                            be.setColor(payload.rgb());
                        }
                    }
                }
            })
        );
        registrar.playToServer(
            UpgradeClassPerkPayload.TYPE,
            UpgradeClassPerkPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    com.swampwanderer.classes.ClassPerk perk = com.swampwanderer.classes.ClassPerk.byId(payload.perkId());
                    if (perk == null || !perk.isImplementedInCurrentStage()) {
                        return;
                    }
                    PlayerProgressionData data = serverPlayer.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                    com.swampwanderer.classes.ClassConfig cfg = com.swampwanderer.classes.ClassConfigManager.get();
                    if (data.getRpgLevel() < perk.requiredLevel()) {
                        return;
                    }
                    int curRank = data.getClassData().getPerkRank(perk.id());
                    if (curRank >= perk.maxRank()) {
                        return;
                    }
                    com.swampwanderer.classes.ClassPerk prereq = perk.prerequisitePerk();
                    if (prereq != null && data.getClassData().getPerkRank(prereq.id()) < 1) {
                        return;
                    }
                    int cost = perk.pointCost(cfg);
                    if (data.getSkillPoints() < cost) {
                        return;
                    }
                    data.addSkillPoints(-cost);
                    data.getClassData().setPerkRank(perk.id(), curRank + 1);
                    ProgressionConfigManager.applyToPlayer(serverPlayer);
                    syncTo(serverPlayer);
                }
            })
        );
        registrar.playToServer(
            ActivateClassSkillPayload.TYPE,
            ActivateClassSkillPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    com.swampwanderer.classes.ClassActiveSkillsHandler.handleActivate(serverPlayer, payload.slot());
                }
            })
        );
        registrar.playToServer(
            SwitchClassSlotPayload.TYPE,
            SwitchClassSlotPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    PlayerProgressionData data = serverPlayer.getData(ProgressionAttachments.PLAYER_PROGRESSION);
                    com.swampwanderer.classes.PlayerClassData cd = data.getClassData();
                    int rpgLevel = data.getRpgLevel();
                    byte slot = payload.slotType();
                    String id = payload.targetId() == null ? "" : payload.targetId().trim();

                    if (slot == SwitchClassSlotPayload.SLOT_CENTER) {
                        if (id.isEmpty()) {
                            com.swampwanderer.classes.ClassAttributeApplier.switchClassWithAntiAbuse(
                                serverPlayer, () -> cd.setCenterClass(null)
                            );
                            return;
                        }
                        com.swampwanderer.classes.ClassType next = com.swampwanderer.classes.ClassType.byId(id);
                        if (next == null || rpgLevel < next.requiredLevel()) {
                            return;
                        }
                        com.swampwanderer.classes.ClassAttributeApplier.switchClassWithAntiAbuse(
                            serverPlayer, () -> cd.setCenterClass(next)
                        );
                    } else if (slot == SwitchClassSlotPayload.SLOT_WARRIOR) {
                        if (id.isEmpty()) {
                            com.swampwanderer.classes.ClassAttributeApplier.switchClassWithAntiAbuse(
                                serverPlayer, () -> cd.setWarriorSubclass(null)
                            );
                            return;
                        }
                        com.swampwanderer.classes.SubclassType sub = com.swampwanderer.classes.SubclassType.byId(id);
                        if (sub == null || !sub.isWarriorGroup() || rpgLevel < sub.requiredLevel() || cd.isWarriorSlotLocked()) {
                            return;
                        }
                        com.swampwanderer.classes.ClassAttributeApplier.switchClassWithAntiAbuse(
                            serverPlayer, () -> cd.setWarriorSubclass(sub)
                        );
                    } else if (slot == SwitchClassSlotPayload.SLOT_MAGE) {
                        if (id.isEmpty()) {
                            com.swampwanderer.classes.ClassAttributeApplier.switchClassWithAntiAbuse(
                                serverPlayer, () -> cd.setMageSubclass(null)
                            );
                            return;
                        }
                        com.swampwanderer.classes.SubclassType sub = com.swampwanderer.classes.SubclassType.byId(id);
                        if (sub == null || !sub.isMageGroup() || rpgLevel < sub.requiredLevel() || cd.isMageSlotLocked()) {
                            return;
                        }
                        com.swampwanderer.classes.ClassAttributeApplier.switchClassWithAntiAbuse(
                            serverPlayer, () -> cd.setMageSubclass(sub)
                        );
                    }
                }
            })
        );
        registrar.playToServer(
            GrabActionPayload.TYPE,
            GrabActionPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    com.swampwanderer.combat.GrabCombatSystem.handleAction(serverPlayer, payload.action());
                }
            })
        );
        registrar.playToClient(
            GrabStatePayload.TYPE,
            GrabStatePayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.GrabClientHandler.handleStatePacket(
                        payload.holderId(),
                        payload.targetId(),
                        payload.active(),
                        payload.totalTicksLeft(),
                        payload.windowTicksLeft(),
                        payload.punched(),
                        payload.strikeRightHand()
                    ));
                }
            }
        );
        registrar.playToServer(
            YamatoActionPayload.TYPE,
            YamatoActionPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    com.swampwanderer.combat.ChimeraYamatoCombat.handleAction(serverPlayer, payload.action());
                }
            })
        );
        registrar.playToClient(
            YamatoStatePayload.TYPE,
            YamatoStatePayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.ChimeraYamatoClientHandler.handleStatePacket(
                        payload.charges(),
                        payload.progress(),
                        payload.charging()
                    ));
                }
            }
        );
        registrar.playToClient(
            ElectroshockVfxPayload.TYPE,
            ElectroshockVfxPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.ChimeraYamatoClientHandler.handleElectroshockPacket(
                        payload.entityId(),
                        payload.durationTicks()
                    ));
                }
            }
        );
        registrar.playToServer(
            BloodsandActionPayload.TYPE,
            BloodsandActionPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer && !isDownedBlocked(serverPlayer)) {
                    com.swampwanderer.combat.BloodsandBastionCombat.handleAction(serverPlayer, payload.action());
                }
            })
        );
        registrar.playToClient(
            BloodsandThrownPayload.TYPE,
            BloodsandThrownPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.BloodsandBastionClientHandler.handleThrownPacket(
                        payload.entityId(),
                        payload.thrown()
                    ));
                }
            }
        );
        registrar.playToClient(
            DummyStatsPayload.TYPE,
            DummyStatsPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.DummyDamageHudOverlay.handleStatsPacket(payload));
                }
            }
        );
        registrar.playToClient(
            CombatFeelPayload.TYPE,
            CombatFeelPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.CombatFeelClientHandler.handleCombatFeelPacket(payload));
                }
            }
        );
        registrar.playToClient(
            PostureSyncPayload.TYPE,
            PostureSyncPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.CombatFeelClientHandler.handlePosturePacket(payload));
                }
            }
        );
        registrar.playToServer(
            BerserkHeavyPayload.TYPE,
            BerserkHeavyPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp && !isDownedBlocked(sp)) {
                    com.swampwanderer.combat.BerserkHeavyAttackSystem.handleChargeInput(sp, payload.charging());
                }
            })
        );
        registrar.playToClient(
            BerserkChargeStatePayload.TYPE,
            BerserkChargeStatePayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.CombatFeelClientHandler.handleBerserkChargePacket(payload));
                }
            }
        );
        registrar.playToServer(
            StaffWheelActionPayload.TYPE,
            StaffWheelActionPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp && !isDownedBlocked(sp)) {
                    IronsSpellbooksCompat.handleStaffWheelAction(sp, payload.action(), payload.slot(), payload.spellId());
                }
            })
        );
        registrar.playToClient(
            DownedStatePayload.TYPE,
            DownedStatePayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.SwampHudOverlay.handleDownedState(payload));
                }
            }
        );
        registrar.playToServer(
            ReviveHoldPayload.TYPE,
            ReviveHoldPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp) {
                    com.swampwanderer.combat.CoopDownedSystem.handleReviveHoldInput(sp, payload.targetEntityId(), payload.holding());
                }
            })
        );
        registrar.playToClient(
            PartySyncPayload.TYPE,
            PartySyncPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.SwampHudOverlay.handlePartySync(payload.data()));
                }
            }
        );
        registrar.playToClient(
            ProcHudSyncPayload.TYPE,
            ProcHudSyncPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.SwampHudOverlay.handleProcSync(payload.data()));
                }
            }
        );
        registrar.playToClient(
            DamageNumberPayload.TYPE,
            DamageNumberPayload.STREAM_CODEC,
            (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ctx.enqueueWork(() -> com.swampwanderer.client.FloatingDamageRenderer.handleDamageNumber(payload));
                }
            }
        );
    }

    public record DownedStatePayload(int entityId, byte phase, int ticksLeft, float reviveProgress) implements CustomPacketPayload {
        public static final Type<DownedStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "downed_state"));
        public static final StreamCodec<ByteBuf, DownedStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DownedStatePayload::entityId,
            ByteBufCodecs.BYTE, DownedStatePayload::phase,
            ByteBufCodecs.VAR_INT, DownedStatePayload::ticksLeft,
            ByteBufCodecs.FLOAT, DownedStatePayload::reviveProgress,
            DownedStatePayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ReviveHoldPayload(int targetEntityId, boolean holding) implements CustomPacketPayload {
        public static final Type<ReviveHoldPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "revive_hold"));
        public static final StreamCodec<ByteBuf, ReviveHoldPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ReviveHoldPayload::targetEntityId,
            ByteBufCodecs.BOOL, ReviveHoldPayload::holding,
            ReviveHoldPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PartySyncPayload(CompoundTag data) implements CustomPacketPayload {
        public static final Type<PartySyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "party_sync"));
        public static final StreamCodec<ByteBuf, PartySyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG, PartySyncPayload::data,
            PartySyncPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ProcHudSyncPayload(CompoundTag data) implements CustomPacketPayload {
        public static final Type<ProcHudSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "proc_hud_sync"));
        public static final StreamCodec<ByteBuf, ProcHudSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG, ProcHudSyncPayload::data,
            ProcHudSyncPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record DamageNumberPayload(double x, double y, double z, float amount, byte category, boolean crit) implements CustomPacketPayload {
        public static final Type<DamageNumberPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "damage_number"));
        public static final StreamCodec<ByteBuf, DamageNumberPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, DamageNumberPayload::x,
            ByteBufCodecs.DOUBLE, DamageNumberPayload::y,
            ByteBufCodecs.DOUBLE, DamageNumberPayload::z,
            ByteBufCodecs.FLOAT, DamageNumberPayload::amount,
            ByteBufCodecs.BYTE, DamageNumberPayload::category,
            ByteBufCodecs.BOOL, DamageNumberPayload::crit,
            DamageNumberPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record StaffWheelActionPayload(byte action, int slot, String spellId) implements CustomPacketPayload {
        public static final Type<StaffWheelActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "staff_wheel_action"));
        public static final StreamCodec<ByteBuf, StaffWheelActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, StaffWheelActionPayload::action,
            ByteBufCodecs.VAR_INT, StaffWheelActionPayload::slot,
            ByteBufCodecs.STRING_UTF8, StaffWheelActionPayload::spellId,
            StaffWheelActionPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void sendCombatFeel(ServerPlayer player, byte kind, float shake, int hitstopTicks) {
        if (player != null) {
            PacketDistributor.sendToPlayer(player, new CombatFeelPayload(kind, shake, hitstopTicks));
        }
    }

    public record CombatFeelPayload(byte kind, float shake, int hitstopTicks) implements CustomPacketPayload {
        public static final Type<CombatFeelPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "combat_feel"));
        public static final StreamCodec<ByteBuf, CombatFeelPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, CombatFeelPayload::kind,
            ByteBufCodecs.FLOAT, CombatFeelPayload::shake,
            ByteBufCodecs.VAR_INT, CombatFeelPayload::hitstopTicks,
            CombatFeelPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PostureSyncPayload(int entityId, float posture, float maxPosture, boolean staggered, boolean guardBroken) implements CustomPacketPayload {
        public static final Type<PostureSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "posture_sync"));
        public static final StreamCodec<ByteBuf, PostureSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PostureSyncPayload::entityId,
            ByteBufCodecs.FLOAT, PostureSyncPayload::posture,
            ByteBufCodecs.FLOAT, PostureSyncPayload::maxPosture,
            ByteBufCodecs.BOOL, PostureSyncPayload::staggered,
            ByteBufCodecs.BOOL, PostureSyncPayload::guardBroken,
            PostureSyncPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record BerserkHeavyPayload(boolean charging) implements CustomPacketPayload {
        public static final Type<BerserkHeavyPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "berserk_heavy"));
        public static final StreamCodec<ByteBuf, BerserkHeavyPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BerserkHeavyPayload::charging,
            BerserkHeavyPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record BerserkChargeStatePayload(boolean charging, float progress, int cooldownTicks) implements CustomPacketPayload {
        public static final Type<BerserkChargeStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "berserk_charge_state"));
        public static final StreamCodec<ByteBuf, BerserkChargeStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BerserkChargeStatePayload::charging,
            ByteBufCodecs.FLOAT, BerserkChargeStatePayload::progress,
            ByteBufCodecs.VAR_INT, BerserkChargeStatePayload::cooldownTicks,
            BerserkChargeStatePayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record DummyStatsPayload(
        boolean active,
        float lastHit,
        boolean lastHitCrit,
        float totalDamage,
        float durationSec,
        float totalDps,
        float dps5s,
        float maxHit,
        boolean maxHitCrit,
        float normalDamage,
        float spellDamage,
        float weaponAbilityDamage,
        float otherDamage
    ) implements CustomPacketPayload {
        public static final Type<DummyStatsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "dummy_stats"));

        public static final StreamCodec<ByteBuf, DummyStatsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBoolean(p.active());
                buf.writeFloat(p.lastHit());
                buf.writeBoolean(p.lastHitCrit());
                buf.writeFloat(p.totalDamage());
                buf.writeFloat(p.durationSec());
                buf.writeFloat(p.totalDps());
                buf.writeFloat(p.dps5s());
                buf.writeFloat(p.maxHit());
                buf.writeBoolean(p.maxHitCrit());
                buf.writeFloat(p.normalDamage());
                buf.writeFloat(p.spellDamage());
                buf.writeFloat(p.weaponAbilityDamage());
                buf.writeFloat(p.otherDamage());
            },
            buf -> new DummyStatsPayload(
                buf.readBoolean(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat()
            )
        );

        public static DummyStatsPayload inactive() {
            return new DummyStatsPayload(false, 0.0f, false, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, false, 0.0f, 0.0f, 0.0f, 0.0f);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record BloodsandThrownPayload(int entityId, boolean thrown) implements CustomPacketPayload {
        public static final Type<BloodsandThrownPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "bloodsand_thrown"));

        public static final StreamCodec<ByteBuf, BloodsandThrownPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BloodsandThrownPayload::entityId,
            ByteBufCodecs.BOOL, BloodsandThrownPayload::thrown,
            BloodsandThrownPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record BloodsandActionPayload(byte action) implements CustomPacketPayload {
        public static final Type<BloodsandActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "bloodsand_action"));

        public static final StreamCodec<ByteBuf, BloodsandActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            BloodsandActionPayload::action,
            BloodsandActionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ElectroshockVfxPayload(int entityId, int durationTicks) implements CustomPacketPayload {
        public static final Type<ElectroshockVfxPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "electroshock_vfx"));

        public static final StreamCodec<ByteBuf, ElectroshockVfxPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ElectroshockVfxPayload::entityId,
            ByteBufCodecs.VAR_INT, ElectroshockVfxPayload::durationTicks,
            ElectroshockVfxPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record YamatoActionPayload(byte action) implements CustomPacketPayload {
        public static final Type<YamatoActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "yamato_action"));

        public static final StreamCodec<ByteBuf, YamatoActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            YamatoActionPayload::action,
            YamatoActionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record YamatoStatePayload(int charges, float progress, boolean charging) implements CustomPacketPayload {
        public static final Type<YamatoStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "yamato_state"));

        public static final StreamCodec<ByteBuf, YamatoStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, YamatoStatePayload::charges,
            ByteBufCodecs.FLOAT, YamatoStatePayload::progress,
            ByteBufCodecs.BOOL, YamatoStatePayload::charging,
            YamatoStatePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record GrabActionPayload(byte action) implements CustomPacketPayload {
        public static final Type<GrabActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "grab_action"));

        public static final StreamCodec<ByteBuf, GrabActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            GrabActionPayload::action,
            GrabActionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record GrabStatePayload(
        int holderId,
        int targetId,
        boolean active,
        int totalTicksLeft,
        int windowTicksLeft,
        boolean punched,
        boolean strikeRightHand
    ) implements CustomPacketPayload {
        public static final Type<GrabStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "grab_state"));

        public static final StreamCodec<ByteBuf, GrabStatePayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public GrabStatePayload decode(ByteBuf buf) {
                return new GrabStatePayload(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf)
                );
            }

            @Override
            public void encode(ByteBuf buf, GrabStatePayload p) {
                ByteBufCodecs.VAR_INT.encode(buf, p.holderId());
                ByteBufCodecs.VAR_INT.encode(buf, p.targetId());
                ByteBufCodecs.BOOL.encode(buf, p.active());
                ByteBufCodecs.VAR_INT.encode(buf, p.totalTicksLeft());
                ByteBufCodecs.VAR_INT.encode(buf, p.windowTicksLeft());
                ByteBufCodecs.BOOL.encode(buf, p.punched());
                ByteBufCodecs.BOOL.encode(buf, p.strikeRightHand());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record UpgradeClassPerkPayload(String perkId) implements CustomPacketPayload {
        public static final Type<UpgradeClassPerkPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "upgrade_class_perk"));

        public static final StreamCodec<ByteBuf, UpgradeClassPerkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,
            UpgradeClassPerkPayload::perkId,
            UpgradeClassPerkPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ActivateClassSkillPayload(byte slot) implements CustomPacketPayload {
        public static final Type<ActivateClassSkillPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "activate_class_skill"));

        public static final StreamCodec<ByteBuf, ActivateClassSkillPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            ActivateClassSkillPayload::slot,
            ActivateClassSkillPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SwitchClassSlotPayload(byte slotType, String targetId) implements CustomPacketPayload {
        public static final byte SLOT_CENTER = 0;
        public static final byte SLOT_WARRIOR = 1;
        public static final byte SLOT_MAGE = 2;

        public static final Type<SwitchClassSlotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "switch_class_slot"));

        public static final StreamCodec<ByteBuf, SwitchClassSlotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            SwitchClassSlotPayload::slotType,
            ByteBufCodecs.STRING_UTF8,
            SwitchClassSlotPayload::targetId,
            SwitchClassSlotPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SetLocationBarrierColorPayload(BlockPos pos, int rgb, boolean connected) implements CustomPacketPayload {
        public static final Type<SetLocationBarrierColorPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "set_location_barrier_color"));

        public static final StreamCodec<ByteBuf, SetLocationBarrierColorPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            SetLocationBarrierColorPayload::pos,
            ByteBufCodecs.INT,
            SetLocationBarrierColorPayload::rgb,
            ByteBufCodecs.BOOL,
            SetLocationBarrierColorPayload::connected,
            SetLocationBarrierColorPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static boolean canUseDevMenu(Player player) {
        if (player == null) {
            return false;
        }
        if (player.hasPermissions(2)) {
            return true;
        }
        if (player.level().isClientSide) {
            return player.isCreative();
        }
        return player.getServer() != null && player.getServer().isSingleplayer() && player.isCreative();
    }

    public static void syncTo(ServerPlayer player) {
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        Set<ResourceLocation> learned = EpicFightSkillBridge.getServerLearnedActiveIds(player);
        Set<ResourceLocation> equipped = EpicFightSkillBridge.getServerEquippedActiveIds(player);
        CompoundTag dataTag = data.writeSyncTag(learned, equipped, player.registryAccess());
        CompoundTag configTag = ProgressionConfigManager.get().toTag();
        String classConfigJson = com.swampwanderer.classes.ClassConfigManager.get().toJson();
        PacketDistributor.sendToPlayer(player, new SyncPayload(dataTag, configTag, classConfigJson));
    }

    private static void handleUpgradePassive(ServerPlayer player, String statId) {
        PassiveStat stat = PassiveStat.byId(statId);
        if (stat == null) {
            return;
        }
        ProgressionConfig config = ProgressionConfigManager.get();
        ProgressionConfig.PassiveRule rule = config.getPassiveRule(stat);
        if (!rule.enabled()) {
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        int currentRank = Math.min(data.getPassiveRank(stat), rule.maxLevel());
        if (currentRank >= rule.maxLevel()) {
            return;
        }
        int cost = rule.pointCost();
        if (data.getPassivePoints() < cost) {
            return;
        }
        data.addPassivePoints(-cost);
        data.setPassiveRank(stat, currentRank + 1);
        data.applyAttributes(player, config);
        if (stat == PassiveStat.SPELL_SLOTS) {
            IronsSpellbooksCompat.applySlotGroupSynergyBonuses(player, config);
        }
        syncTo(player);
    }

    private static void handleEquipBuiltInSpell(ServerPlayer player, int slot, ResourceLocation spellId) {
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        ProgressionConfig config = ProgressionConfigManager.get();
        int maxSlots = data.getUnlockedSpellSlotCount(config);
        boolean clear = spellId == null || EquipBuiltInSpellPayload.EMPTY_ID.equals(spellId);
        if (clear) {
            if (slot >= 0 && slot < maxSlots) {
                data.setEquippedSpellInSlot(slot, null, maxSlots);
                IronsSpellbooksCompat.applySlotGroupSynergyBonuses(player, config);
                syncTo(player);
            }
            return;
        }
        if (!IronsSpellbooksCompat.isSpellLearnedForPlayer(data, config, spellId)) {
            return;
        }
        if (slot < 0) {
            data.equipSpellInFirstFreeSlot(spellId, maxSlots);
        } else if (slot < maxSlots) {
            data.setEquippedSpellInSlot(slot, spellId, maxSlots);
            data.setSelectedSpellSlot(slot);
        }
        IronsSpellbooksCompat.applySlotGroupSynergyBonuses(player, config);
        syncTo(player);
    }

    private static void handleActiveSkillAction(ServerPlayer player, ResourceLocation skillId, byte action) {
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        ProgressionConfig config = ProgressionConfigManager.get();
        if (action == ActiveSkillActionPayload.ACTION_UPGRADE_MAGIC) {
            if (IronsSpellbooksCompat.handleAction(player, data, config, skillId, IronsSpellbooksCompat.ACTION_UPGRADE)) {
                syncTo(player);
            }
            return;
        }
        if (EpicFightSkillBridge.handleAction(player, data, config, skillId, action)) {
            syncTo(player);
        }
    }

    private static void handleDevAction(ServerPlayer player, byte action, int amount) {
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        int clamped = Math.max(0, Math.min(1000, amount));
        if (action == DevActionPayload.GRANT_PASSIVE_POINTS
            || action == DevActionPayload.GRANT_ACTIVE_POINTS
            || action == DevActionPayload.GRANT_MAGIC_POINTS) {
            data.addSkillPoints(clamped);
        } else if (action == DevActionPayload.GRANT_RPG_XP) {
            data.addRpgXp(Math.max(0, Math.min(100000, amount)));
        } else if (action == DevActionPayload.RESET_OWN_RANKS) {
            data.resetAllRanks();
            data.setSkillPoints(0);
            data.setRpgLevel(1);
            data.setRpgXp(0);
            ProgressionConfigManager.applyToPlayer(player);
        } else {
            return;
        }
        syncTo(player);
    }

    private static void handleExtraBagClick(ServerPlayer player, int extraSlot, int button, boolean shiftDown) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu) {
            return;
        }
        if (extraSlot < 0 || extraSlot >= PlayerProgressionData.EXTRA_BAG_SIZE) {
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        int unlocked = data.getUnlockedExtraBagSlots(ProgressionConfigManager.get());
        ItemStack carried = player.containerMenu.getCarried();
        ItemStack slotStack = data.getExtraBagStack(extraSlot).copy();
        if (extraSlot >= unlocked && carried.isEmpty() && slotStack.isEmpty()) {
            return;
        }
        if (extraSlot >= unlocked && !carried.isEmpty()) {
            return;
        }

        if (shiftDown) {
            if (!slotStack.isEmpty()) {
                player.getInventory().add(slotStack);
                data.setExtraBagStack(extraSlot, slotStack);
            }
        } else if (carried.isEmpty() && !slotStack.isEmpty()) {
            if (button == 1) {
                int take = (slotStack.getCount() + 1) / 2;
                ItemStack taken = slotStack.split(take);
                player.containerMenu.setCarried(taken);
                data.setExtraBagStack(extraSlot, slotStack);
            } else {
                player.containerMenu.setCarried(slotStack);
                data.setExtraBagStack(extraSlot, ItemStack.EMPTY);
            }
        } else if (!carried.isEmpty()) {
            if (slotStack.isEmpty()) {
                if (button == 1) {
                    ItemStack one = carried.split(1);
                    data.setExtraBagStack(extraSlot, one);
                    player.containerMenu.setCarried(carried);
                } else {
                    data.setExtraBagStack(extraSlot, carried.copy());
                    player.containerMenu.setCarried(ItemStack.EMPTY);
                }
            } else if (ItemStack.isSameItemSameComponents(slotStack, carried)) {
                int space = slotStack.getMaxStackSize() - slotStack.getCount();
                int move = button == 1 ? Math.min(1, space) : Math.min(carried.getCount(), space);
                if (move > 0) {
                    slotStack.grow(move);
                    carried.shrink(move);
                    data.setExtraBagStack(extraSlot, slotStack);
                    player.containerMenu.setCarried(carried);
                }
            } else if (button == 0) {
                data.setExtraBagStack(extraSlot, carried.copy());
                player.containerMenu.setCarried(slotStack);
            }
        }
        player.containerMenu.broadcastChanges();
        syncTo(player);
    }

    private static void handleExtraBagAction(ServerPlayer player, int extraSlot, int action, int param) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu) {
            return;
        }
        PlayerProgressionData data = player.getData(ProgressionAttachments.PLAYER_PROGRESSION);
        int unlocked = data.getUnlockedExtraBagSlots(ProgressionConfigManager.get());
        if (action == ExtraBagActionPayload.ACTION_DEPOSIT_VANILLA) {
            if (extraSlot >= 0 && extraSlot < 36 && unlocked > 0) {
                ItemStack src = player.getInventory().items.get(extraSlot);
                if (!src.isEmpty()) {
                    for (int i = 0; i < unlocked && !src.isEmpty(); i++) {
                        ItemStack dst = data.getExtraBagStack(i);
                        if (!dst.isEmpty() && ItemStack.isSameItemSameComponents(dst, src) && dst.getCount() < dst.getMaxStackSize()) {
                            int move = Math.min(src.getCount(), dst.getMaxStackSize() - dst.getCount());
                            dst.grow(move);
                            src.shrink(move);
                            data.setExtraBagStack(i, dst);
                        }
                    }
                    for (int i = 0; i < unlocked && !src.isEmpty(); i++) {
                        ItemStack dst = data.getExtraBagStack(i);
                        if (dst.isEmpty()) {
                            data.setExtraBagStack(i, src.copy());
                            src.setCount(0);
                        }
                    }
                    player.getInventory().setChanged();
                }
            }
            player.containerMenu.broadcastChanges();
            syncTo(player);
            return;
        }
        if (extraSlot < 0 || extraSlot >= PlayerProgressionData.EXTRA_BAG_SIZE) {
            return;
        }
        if (extraSlot >= unlocked) {
            return;
        }
        ItemStack slotStack = data.getExtraBagStack(extraSlot).copy();
        if (action == ExtraBagActionPayload.ACTION_DROP_ONE) {
            if (!slotStack.isEmpty()) {
                ItemStack dropped = slotStack.split(1);
                data.setExtraBagStack(extraSlot, slotStack);
                player.drop(dropped, false, true);
            }
        } else if (action == ExtraBagActionPayload.ACTION_DROP_STACK) {
            if (!slotStack.isEmpty()) {
                data.setExtraBagStack(extraSlot, ItemStack.EMPTY);
                player.drop(slotStack, false, true);
            }
        } else if (action == ExtraBagActionPayload.ACTION_SWAP_HOTBAR) {
            if (param >= 0 && param < 9) {
                ItemStack hotbarStack = player.getInventory().items.get(param).copy();
                player.getInventory().items.set(param, slotStack);
                data.setExtraBagStack(extraSlot, hotbarStack);
            }
        } else if (action == ExtraBagActionPayload.ACTION_SWAP_OFFHAND) {
            ItemStack offhand = player.getOffhandItem().copy();
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, slotStack);
            data.setExtraBagStack(extraSlot, offhand);
        }
        player.containerMenu.broadcastChanges();
        syncTo(player);
    }

    private static void handleCurioSwap(ServerPlayer player, String slotIdentifier, int index, int button) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu) {
            return;
        }
        if (slotIdentifier == null || slotIdentifier.isEmpty() || index < 0) {
            return;
        }
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> {
            ICurioStacksHandler stacksHandler = handler.getCurios().get(slotIdentifier);
            if (stacksHandler == null) {
                return;
            }
            IDynamicStackHandler stacks = stacksHandler.getStacks();
            if (index >= stacks.getSlots()) {
                return;
            }
            ItemStack curioStack = stacks.getStackInSlot(index).copy();
            ItemStack carried = player.containerMenu.getCarried();
            SlotContext ctx = new SlotContext(slotIdentifier, player, index, false, true);
            if (!curioStack.isEmpty()) {
                boolean canUnequip = CuriosApi.getCurio(curioStack).map(c -> c.canUnequip(ctx)).orElse(true);
                if (!canUnequip) {
                    return;
                }
            }
            if (carried.isEmpty() && !curioStack.isEmpty()) {
                stacks.setStackInSlot(index, ItemStack.EMPTY);
                player.containerMenu.setCarried(curioStack);
            } else if (!carried.isEmpty()) {
                boolean canEquip = CuriosApi.getCurio(carried).map(c -> c.canEquip(ctx)).orElse(true);
                if (!CuriosApi.isStackValid(ctx, carried) || !canEquip) {
                    return;
                }
                if (curioStack.isEmpty()) {
                    ItemStack one = carried.split(1);
                    stacks.setStackInSlot(index, one);
                    player.containerMenu.setCarried(carried);
                } else if (carried.getCount() == 1 && button == 0) {
                    stacks.setStackInSlot(index, carried.copy());
                    player.containerMenu.setCarried(curioStack);
                }
            }
            player.containerMenu.broadcastChanges();
        });
    }
}
