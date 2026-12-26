package com.example.rpitems;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One terminal, saved with the chunk. Only the player who placed it can become its owner (seller),
 * so only that player can ever set the price and withdraw.
 */
public class TerminalBlockEntity extends BlockEntity {
    private UUID placer;
    private UUID owner;
    private String ownerName = "";
    private int price;
    private int sum;

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(RpItemsMod.TERMINAL_ENTITY.get(), pos, state);
    }

    public UUID placer() {
        return placer;
    }

    public void setPlacer(UUID id) {
        placer = id;
        setChanged();
    }

    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public int price() {
        return price;
    }

    public int sum() {
        return sum;
    }

    public void setOwner(UUID id, String name) {
        owner = id;
        ownerName = name;
        setChanged();
    }

    public void setPrice(int value) {
        price = Math.max(0, value);
        setChanged();
    }

    public void setSum(int value) {
        sum = Math.max(0, value);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (placer != null) {
            tag.putUUID("placer", placer);
        }
        if (owner != null) {
            tag.putUUID("owner", owner);
            tag.putString("ownerName", ownerName);
        }
        tag.putInt("price", price);
        tag.putInt("sum", sum);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        placer = tag.hasUUID("placer") ? tag.getUUID("placer") : null;
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        price = tag.getInt("price");
        sum = tag.getInt("sum");
    }
}
