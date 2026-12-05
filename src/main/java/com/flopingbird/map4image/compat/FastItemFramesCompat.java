package com.flopingbird.map4image.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Predicate;

/**
 * Compatibility layer for "Fast Item Frames" (fastitemframes, by Fuzs).
 *
 * Fast Item Frames replaces item frame ENTITIES with item frame BLOCKS. Every such block has an
 * ItemFrameBlockEntity that holds a hidden, never-spawned ItemFrame entity ("entity representation").
 * That representation is a normal ItemFrame object (getItem/setItem/setRotation/getDirection/getPos all work),
 * it is just not part of the world's entity list. So level.getEntitiesOfClass(ItemFrame.class, ...) never finds it.
 *
 * This class finds frames at a block position either as a real entity (vanilla frames) or as the
 * representation of a Fast Item Frames block entity. Fast Item Frames is accessed via reflection only,
 * so Map4Image keeps working without it and needs no extra build dependency.
 */
public final class FastItemFramesCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MOD_ID = "fastitemframes";
    private static final String BLOCK_ENTITY_CLASS = "fuzs.fastitemframes.world.level.block.entity.ItemFrameBlockEntity";

    private static boolean initialized = false;
    private static boolean available = false;
    private static Class<?> blockEntityClass;
    private static Method getEntityRepresentation;
    private static Method markUpdated;

    private FastItemFramesCompat() {}

    private static synchronized boolean isAvailable() {
        if (initialized) return available;
        ModList modList = ModList.get();
        if (modList == null) return false; // too early, try again later
        initialized = true;
        if (!modList.isLoaded(MOD_ID)) return false;
        try {
            blockEntityClass = Class.forName(BLOCK_ENTITY_CLASS, true, FastItemFramesCompat.class.getClassLoader());
            getEntityRepresentation = blockEntityClass.getMethod("getEntityRepresentation");
            markUpdated = blockEntityClass.getMethod("markUpdated");
            available = true;
            LOGGER.info("Map4Image: Fast Item Frames detected, super maps will also work on item frame blocks.");
        } catch (Throwable t) {
            LOGGER.error("Map4Image: Fast Item Frames is installed, but its API could not be accessed (version mismatch?).", t);
        }
        return available;
    }

    private static ItemFrame getRepresentation(BlockEntity blockEntity) {
        if (blockEntity == null || !isAvailable() || !blockEntityClass.isInstance(blockEntity)) return null;
        try {
            Object result = getEntityRepresentation.invoke(blockEntity);
            return result instanceof ItemFrame frame ? frame : null;
        } catch (Throwable t) {
            LOGGER.error("Map4Image: could not read Fast Item Frames block entity", t);
            return null;
        }
    }

    /**
     * Finds an item frame at the given block position that faces the given direction and matches the filter.
     * Checks real item frame entities first, then Fast Item Frames blocks.
     *
     * @param direction the unit vector of the frame's facing (Direction#getNormal)
     * @return the frame, or null if there is none
     */
    public static ItemFrame findFrame(Level level, BlockPos pos, Vec3i direction, Predicate<ItemFrame> filter) {
        List<ItemFrame> entities = level.getEntitiesOfClass(ItemFrame.class, new AABB(pos));
        for (ItemFrame frame : entities) {
            if (frame.getDirection().getNormal().equals(direction) && filter.test(frame)) return frame;
        }
        ItemFrame representation = getRepresentation(level.getBlockEntity(pos));
        if (representation != null && representation.getDirection().getNormal().equals(direction) && filter.test(representation)) {
            return representation;
        }
        return null;
    }

    /**
     * Must be called after the content or rotation of a frame was changed by code.
     * For Fast Item Frames blocks this syncs the block state (map flag), marks the chunk dirty and
     * sends the update to clients. Does nothing for normal item frame entities.
     */
    public static void markUpdated(ItemFrame frame) {
        Level level = frame.level();
        if (level.isClientSide || !isAvailable()) return;
        BlockEntity blockEntity = level.getBlockEntity(frame.getPos());
        if (getRepresentation(blockEntity) != frame) return; // not a Fast Item Frames representation
        try {
            markUpdated.invoke(blockEntity);
        } catch (Throwable t) {
            LOGGER.error("Map4Image: could not update Fast Item Frames block entity", t);
        }
    }
}
