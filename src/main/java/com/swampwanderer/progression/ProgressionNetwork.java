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
    private ProgressionNetwork() {}

    public record SyncPayload(CompoundTag dataTag, CompoundTag configTag) implements CustomPacketPayload {
        public static final Type<SyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SwampWandererMod.MODID, "sync_progression"));

        public static final StreamCodec<ByteBuf, SyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG,
            SyncPayload::dataTag,
            ByteBufCodecs.COMPOUND_TAG,
            SyncPayload::configTag,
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
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    IronsSpellbooksCompat.castBuiltInSlot(serverPlayer, payload.slot());
                }
            })
        );
        registrar.playToServer(
            ActivateQuenPayload.TYPE,
            ActivateQuenPayload.STREAM_CODEC,
            (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    ProgressionEvents.activateQuen(serverPlayer);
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
                if (ctx.player() instanceof ServerPlayer serverPlayer) {
                    EpicFightSkillBridge.executeGodOfWarDodge(serverPlayer, payload.isDoubleTap(), payload.args());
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
        PacketDistributor.sendToPlayer(player, new SyncPayload(dataTag, configTag));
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
        if (action == DevActionPayload.GRANT_PASSIVE_POINTS) {
            data.addPassivePoints(clamped);
        } else if (action == DevActionPayload.GRANT_ACTIVE_POINTS) {
            data.addActivePoints(clamped);
        } else if (action == DevActionPayload.GRANT_MAGIC_POINTS) {
            data.addMagicPoints(clamped);
        } else if (action == DevActionPayload.RESET_OWN_RANKS) {
            data.resetAllRanks();
            data.setPassivePoints(0);
            data.setActivePoints(0);
            data.setMagicPoints(0);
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
        ItemStack carried = player.containerMenu.getCarried();
        ItemStack slotStack = data.getExtraBagStack(extraSlot).copy();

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
