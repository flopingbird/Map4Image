package com.flopingbird.map4image.mixin;

import com.flopingbird.map4image.compat.FastItemFramesCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static com.flopingbird.map4image.GenerateMapArt.createPreviewMap;
import static com.flopingbird.map4image.utils.TagUtils.*;

/**
 * Minecraft 1.21.1 version (rebuilt from the compiled 0.2.1 jar for 1.20.5-1.21.1).
 * Change vs. the original: neighbouring item frames are looked up through FastItemFramesCompat, which finds
 * normal item frame entities AND Fast Item Frames blocks. The placement/removal logic itself is unchanged.
 */
@Mixin(ItemFrame.class)
public abstract class ItemFrameMixin {

    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void itemFrameFiller(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack item = player.getItemInHand(hand);

        if (item.getItem() != Items.FILLED_MAP || item.get(DataComponents.CUSTOM_DATA) == null || !item.get(DataComponents.CUSTOM_DATA).contains("height")) return;
        int width = item.get(DataComponents.CUSTOM_DATA).copyTag().getInt("width");
        int height = item.get(DataComponents.CUSTOM_DATA).copyTag().getInt("height");
        int[][] mapIds = new int[height][width];
        int currentMapID = item.get(DataComponents.MAP_ID).id() - height * width;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                mapIds[y][x] = currentMapID;
                currentMapID++;
            }
        }

        ItemFrame interactedItemFrame = (ItemFrame) (Object) this;
        Level level = interactedItemFrame.level();
        BlockPos topLeftItemFramePosition = interactedItemFrame.getPos();
        Vec3i direction = interactedItemFrame.getDirection().getNormal();

        int yDirec = direction.getY();
        Vec3i widthDirection, heightDirection;
        if (yDirec != 0) { // on da floor or ceiling
            //player is assumed to be facing top left item frame standing where bottom of image is suppose to reside
            Vec3 playerPos = player.position();
            Vec3 itemFrameToPlayerXZPlane = new Vec3(playerPos.x - topLeftItemFramePosition.getX(), 0, playerPos.z - topLeftItemFramePosition.getZ());
            if (Math.abs(itemFrameToPlayerXZPlane.x) > Math.abs(itemFrameToPlayerXZPlane.z)) heightDirection = new Vec3i((int) (itemFrameToPlayerXZPlane.x / Math.abs(itemFrameToPlayerXZPlane.x)), 0, 0);
            else heightDirection = new Vec3i(0, 0, (int) (itemFrameToPlayerXZPlane.z / Math.abs(itemFrameToPlayerXZPlane.z)));
            heightDirection = heightDirection.multiply(yDirec);
            widthDirection = new Vec3i(heightDirection.getZ(), 0, -heightDirection.getX()).multiply(yDirec);
        } else {
            widthDirection = new Vec3i(direction.getZ(), 0, -direction.getX());
            heightDirection = new Vec3i(0, -1, 0);
        }
        ItemFrame[][] itemFrames = new ItemFrame[height][width];

        boolean failed = false;
        blockCheck:
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                BlockPos currentItemFrameBlockPos = topLeftItemFramePosition.offset(widthDirection.multiply(x).offset(heightDirection.multiply(y)));
                // finds normal item frame entities as well as Fast Item Frames blocks
                ItemFrame found = FastItemFramesCompat.findFrame(level, currentItemFrameBlockPos, direction, frame -> frame.getItem().is(Items.AIR));
                if (found == null) { failed = true; break blockCheck; }
                itemFrames[y][x] = found;
            }
        }

        if (failed) {
            player.displayClientMessage(Component.literal("The map you are currently trying to place does not have valid placement. (" + width + "x" + height + ")"), true);
            cir.setReturnValue(InteractionResult.FAIL);
            return;
        }

        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) {
                ItemStack mapItem = new ItemStack(Items.FILLED_MAP);
                mapItem.set(DataComponents.MAP_ID, new MapId(mapIds[y][x]));
                CompoundTag tagPos = new CompoundTag();
                tagPos.put("parentMapPos", blockPosToTag(topLeftItemFramePosition));
                mapItem.set(DataComponents.CUSTOM_DATA, CustomData.of(tagPos));
                if (x == 0 && y == 0) {
                    CompoundTag sizeTag = mapItem.get(DataComponents.CUSTOM_DATA).copyTag();
                    sizeTag.putInt("width", width);
                    sizeTag.putInt("height", height);
                    if (yDirec != 0) {
                        sizeTag.put("heightDirection", directionToTag(heightDirection));
                        sizeTag.put("widthDirection", directionToTag(widthDirection));
                    }
                    mapItem.set(DataComponents.CUSTOM_DATA, CustomData.of(sizeTag));
                }
                itemFrames[y][x].setItem(mapItem, false);
                //rotation if statement logic hell
                int additionalRotation = 0;
                if (yDirec == -1 && widthDirection.getZ() == 0) additionalRotation = 2;
                if (heightDirection.getY() == -1 || heightDirection.getZ() == 1) {
                    itemFrames[y][x].setRotation(0 + additionalRotation);
                } else if (heightDirection.getZ() == 0) {
                    if (heightDirection.getX() == 1) {
                        itemFrames[y][x].setRotation(3 + additionalRotation);
                    } else itemFrames[y][x].setRotation(1 + additionalRotation);
                } else itemFrames[x][y].setRotation(2 + additionalRotation);

                // Fast Item Frames blocks must be told that their content changed (block state, saving, client sync).
                // The clicked frame is skipped: Fast Item Frames updates it itself after interact() returned SUCCESS.
                if (itemFrames[y][x] != interactedItemFrame) FastItemFramesCompat.markUpdated(itemFrames[y][x]);
            }
        cir.setReturnValue(InteractionResult.SUCCESS);
        item.consume(1, player);
    }

    @Inject(method = "dropItem(Lnet/minecraft/world/entity/Entity;Z)V", at = @At("HEAD"))
    private void itemFrameFilledRemover(Entity entity, boolean dropItem, CallbackInfo ci) {
        ItemFrame interactedItemFrame = (ItemFrame) (Object) this;
        if (interactedItemFrame.getItem().get(DataComponents.CUSTOM_DATA) == null || !interactedItemFrame.getItem().get(DataComponents.CUSTOM_DATA).contains("parentMapPos")) return;
        Level level = interactedItemFrame.level();
        BlockPos blockPosOfParent = tagToBlockPos(interactedItemFrame.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getCompound("parentMapPos"));
        Vec3i direction = interactedItemFrame.getDirection().getNormal();
        // finds normal item frame entities as well as Fast Item Frames blocks
        ItemFrame parentItemFrame = FastItemFramesCompat.findFrame(level, blockPosOfParent, direction, frame -> true);
        if (parentItemFrame == null || parentItemFrame.getItem().get(DataComponents.CUSTOM_DATA) == null || !parentItemFrame.getItem().get(DataComponents.CUSTOM_DATA).copyTag().contains("width")) return;
        int width = parentItemFrame.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getInt("width"), height = parentItemFrame.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getInt("height");
        ItemFrame[][] itemFrames = new ItemFrame[height][width];
        Vec3i widthDirection, heightDirection;
        if (direction.getY() == 0) {
            widthDirection = new Vec3i(direction.getZ(), 0, -direction.getX());
            heightDirection = new Vec3i(0, -1, 0);
        } else {
            widthDirection = tagToDirection(parentItemFrame.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getCompound("widthDirection"));
            heightDirection = tagToDirection(parentItemFrame.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getCompound("heightDirection"));
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                BlockPos currentItemFrameBlockPos = blockPosOfParent.offset(widthDirection.multiply(x).offset(heightDirection.multiply(y)));
                ItemFrame found = FastItemFramesCompat.findFrame(level, currentItemFrameBlockPos, direction,
                        frame -> frame.getItem().get(DataComponents.CUSTOM_DATA) != null && frame.getItem().get(DataComponents.CUSTOM_DATA).contains("parentMapPos"));
                if (found == null) return;
                itemFrames[y][x] = found;
            }
        }

        ItemStack itemDropped = createPreviewMap(width * height + parentItemFrame.getItem().get(DataComponents.MAP_ID).id(), width, height);

        for (ItemFrame[] itemFrameRow : itemFrames)
            for (ItemFrame itemFrame : itemFrameRow) {
                itemFrame.setItem(ItemStack.EMPTY);
                // The frame that is being removed right now is skipped: Fast Item Frames handles that one itself,
                // and re-setting its block state while it is being broken could undo the removal.
                if (itemFrame != interactedItemFrame) FastItemFramesCompat.markUpdated(itemFrame);
            }

        interactedItemFrame.spawnAtLocation(itemDropped);
    }
}
