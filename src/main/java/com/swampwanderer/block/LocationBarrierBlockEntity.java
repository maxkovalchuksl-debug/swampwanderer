package com.swampwanderer.block;

import com.swampwanderer.SwampWandererMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity storing the custom RGB color of a Location Barrier block.
 */
public class LocationBarrierBlockEntity extends BlockEntity {
    public static final int DEFAULT_COLOR = 0xCD34FF;
    private int color = DEFAULT_COLOR;

    public LocationBarrierBlockEntity(BlockPos pos, BlockState state) {
        super(SwampWandererMod.LOCATION_BARRIER_BE.get(), pos, state);
    }

    public int getColor() {
        return this.color & 0xFFFFFF;
    }

    public void setColor(int rgb) {
        int clean = rgb & 0xFFFFFF;
        if (this.color != clean) {
            this.color = clean;
            setChanged();
            if (this.level != null && !this.level.isClientSide) {
                BlockState state = getBlockState();
                this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Color", this.color);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Color")) {
            this.color = tag.getInt("Color") & 0xFFFFFF;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("Color", this.color);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
