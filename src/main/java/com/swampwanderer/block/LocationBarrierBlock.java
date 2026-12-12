package com.swampwanderer.block;

import com.mojang.serialization.MapCodec;
import com.swampwanderer.SwampWandererMod;
import com.swampwanderer.client.LocationBarrierColorScreen;
import com.swampwanderer.item.LocationBarrierWandItem;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Unbreakable Location Barrier block: blocks all entities, projectiles, Ender Pearls,
 * and Epic Fight rolls/dashes across the entire Y height axis (above and below the block).
 */
@EventBusSubscriber(modid = SwampWandererMod.MODID)
public class LocationBarrierBlock extends BaseEntityBlock {
    public static final MapCodec<LocationBarrierBlock> CODEC = simpleCodec(LocationBarrierBlock::new);

    // Tracks last known safe XZ per player (separate key for client vs server in singleplayer)
    private static final Map<UUID, double[]> LAST_SAFE_SERVER = new HashMap<>();
    private static final Map<UUID, double[]> LAST_SAFE_CLIENT = new HashMap<>();

    public LocationBarrierBlock() {
        this(BlockBehaviour.Properties.of()
            .noOcclusion()
            .lightLevel(state -> 10)
            .strength(-1.0f, 3600000.0f)
            .noLootTable()
            .sound(SoundType.AMETHYST));
    }

    public LocationBarrierBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LocationBarrierBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack,
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hitResult
    ) {
        if (!canConfigure(player) || !(stack.getItem() instanceof LocationBarrierWandItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide && level.getBlockEntity(pos) instanceof LocationBarrierBlockEntity be) {
            ClientOnly.openColorScreen(pos, be.getColor());
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean canConfigure(Player player) {
        return player != null && (player.isCreative() || player.hasPermissions(2));
    }

    public static void applyColorConnected(Level level, BlockPos origin, int rgb) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        HashSet<BlockPos> visited = new HashSet<>();
        queue.add(origin);
        visited.add(origin);
        int limit = 512;
        while (!queue.isEmpty() && visited.size() <= limit) {
            BlockPos current = queue.poll();
            if (level.getBlockEntity(current) instanceof LocationBarrierBlockEntity be) {
                be.setColor(rgb);
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (!visited.contains(next) && level.getBlockState(next).getBlock() instanceof LocationBarrierBlock) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
    }

    public static List<VoxelShape> collectColumnBarriers(Level level, AABB sweptBox) {
        int minX = Mth.floor(sweptBox.minX);
        int maxX = Mth.floor(sweptBox.maxX);
        int minZ = Mth.floor(sweptBox.minZ);
        int maxZ = Mth.floor(sweptBox.maxZ);
        List<VoxelShape> result = Collections.emptyList();
        double minY = level.getMinBuildHeight();
        double maxY = level.getMaxBuildHeight();
        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                if (hasBarrierInColumn(level, bx, bz)) {
                    if (result.isEmpty()) {
                        result = new ArrayList<>(4);
                    }
                    result.add(Shapes.box(bx, minY, bz, bx + 1.0, maxY, bz + 1.0));
                }
            }
        }
        return result;
    }

    @SubscribeEvent
    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (player == null || player.isSpectator()) {
            return;
        }
        Level level = player.level();
        if (!overlapsBarrierColumn(level, player.getBoundingBox())) {
            Map<UUID, double[]> map = level.isClientSide ? LAST_SAFE_CLIENT : LAST_SAFE_SERVER;
            map.put(player.getUUID(), new double[]{player.getX(), player.getZ()});
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player == null || player.isSpectator()) {
            return;
        }
        Level level = player.level();
        Map<UUID, double[]> map = level.isClientSide ? LAST_SAFE_CLIENT : LAST_SAFE_SERVER;
        double[] safe = map.get(player.getUUID());
        AABB box = player.getBoundingBox();

        boolean overlapping = overlapsBarrierColumn(level, box);
        boolean crossed = safe != null && segmentCrossesBarrier(level, safe[0], safe[1], player.getX(), player.getZ(), player.getBbWidth() * 0.45);

        if (overlapping || crossed) {
            if (safe != null && !overlapsBarrierColumnAt(level, player, safe[0], safe[1])) {
                player.setPos(safe[0], player.getY(), safe[1]);
                Vec3 vel = player.getDeltaMovement();
                player.setDeltaMovement(0.0, vel.y, 0.0);
            } else {
                pushOutShortest(level, player);
            }
        } else {
            map.put(player.getUUID(), new double[]{player.getX(), player.getZ()});
        }
    }

    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity == null || entity instanceof Player) {
            return;
        }
        if (entity instanceof Projectile projectile) {
            Level level = projectile.level();
            if (overlapsBarrierColumn(level, projectile.getBoundingBox())
                || segmentCrossesBarrier(level, projectile.xo, projectile.zo, projectile.getX(), projectile.getZ(), 0.15)
                || segmentCrossesBarrier(level, projectile.getX(), projectile.getZ(),
                    projectile.getX() + projectile.getDeltaMovement().x,
                    projectile.getZ() + projectile.getDeltaMovement().z, 0.15)) {
                projectile.setDeltaMovement(Vec3.ZERO);
                if (!level.isClientSide) {
                    projectile.discard();
                }
            }
        } else if (overlapsBarrierColumn(entity.level(), entity.getBoundingBox())) {
            pushOutShortest(entity.level(), entity);
        }
    }

    @SubscribeEvent
    public static void onEnderPearlTeleport(EntityTeleportEvent.EnderPearl event) {
        if (shouldCancelTeleport(event.getEntity(), event.getTargetX(), event.getTargetZ())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onChorusFruitTeleport(EntityTeleportEvent.ChorusFruit event) {
        if (shouldCancelTeleport(event.getEntity(), event.getTargetX(), event.getTargetZ())) {
            event.setCanceled(true);
        }
    }

    private static boolean shouldCancelTeleport(Entity entity, double targetX, double targetZ) {
        if (entity == null || (entity instanceof Player p && p.isSpectator())) {
            return false;
        }
        Level level = entity.level();
        double radius = Math.max(0.35, entity.getBbWidth() * 0.5);
        return overlapsBarrierColumnAt(level, entity, targetX, targetZ)
            || segmentCrossesBarrier(level, entity.getX(), entity.getZ(), targetX, targetZ, radius);
    }

    private static boolean overlapsBarrierColumnAt(Level level, Entity entity, double x, double z) {
        double half = entity.getBbWidth() * 0.5;
        AABB test = new AABB(x - half, entity.getY(), z - half, x + half, entity.getY() + entity.getBbHeight(), z + half);
        return overlapsBarrierColumn(level, test);
    }

    private static boolean overlapsBarrierColumn(Level level, AABB box) {
        int minX = Mth.floor(box.minX + 1.0E-4);
        int maxX = Mth.floor(box.maxX - 1.0E-4);
        int minZ = Mth.floor(box.minZ + 1.0E-4);
        int maxZ = Mth.floor(box.maxZ - 1.0E-4);
        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                if (hasBarrierInColumn(level, bx, bz)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean segmentCrossesBarrier(Level level, double x0, double z0, double x1, double z1, double radius) {
        double dx = x1 - x0;
        double dz = z1 - z0;
        double dist = Math.hypot(dx, dz);
        if (dist < 1.0E-4) {
            return false;
        }
        int steps = Math.max(1, Mth.ceil(dist / 0.15));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double sx = x0 + dx * t;
            double sz = z0 + dz * t;
            int minX = Mth.floor(sx - radius);
            int maxX = Mth.floor(sx + radius);
            int minZ = Mth.floor(sz - radius);
            int maxZ = Mth.floor(sz + radius);
            for (int bx = minX; bx <= maxX; bx++) {
                for (int bz = minZ; bz <= maxZ; bz++) {
                    if (hasBarrierInColumn(level, bx, bz)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void pushOutShortest(Level level, Entity player) {
        AABB box = player.getBoundingBox();
        int minX = Mth.floor(box.minX + 1.0E-4);
        int maxX = Mth.floor(box.maxX - 1.0E-4);
        int minZ = Mth.floor(box.minZ + 1.0E-4);
        int maxZ = Mth.floor(box.maxZ - 1.0E-4);
        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                if (!hasBarrierInColumn(level, bx, bz)) {
                    continue;
                }
                double pushLeft = box.maxX - bx;
                double pushRight = (bx + 1.0) - box.minX;
                double pushNorth = box.maxZ - bz;
                double pushSouth = (bz + 1.0) - box.minZ;

                double minPush = pushLeft;
                double dx = -pushLeft - 0.002;
                double dz = 0.0;
                if (pushRight < minPush) {
                    minPush = pushRight;
                    dx = pushRight + 0.002;
                    dz = 0.0;
                }
                if (pushNorth < minPush) {
                    minPush = pushNorth;
                    dx = 0.0;
                    dz = -pushNorth - 0.002;
                }
                if (pushSouth < minPush) {
                    dx = 0.0;
                    dz = pushSouth + 0.002;
                }
                player.setPos(player.getX() + dx, player.getY(), player.getZ() + dz);
                Vec3 vel = player.getDeltaMovement();
                player.setDeltaMovement(dx != 0.0 ? 0.0 : vel.x, vel.y, dz != 0.0 ? 0.0 : vel.z);
                box = player.getBoundingBox();
            }
        }
    }

    private static boolean hasBarrierInColumn(Level level, int bx, int bz) {
        int chunkX = bx >> 4;
        int chunkZ = bz >> 4;
        if (!level.hasChunk(chunkX, chunkZ)) {
            return false;
        }
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        LevelChunkSection[] sections = chunk.getSections();
        int localX = bx & 15;
        int localZ = bz & 15;
        for (LevelChunkSection section : sections) {
            if (section == null || section.hasOnlyAir()) {
                continue;
            }
            if (!section.maybeHas(state -> state.getBlock() instanceof LocationBarrierBlock)) {
                continue;
            }
            for (int localY = 0; localY < 16; localY++) {
                if (section.getBlockState(localX, localY, localZ).getBlock() instanceof LocationBarrierBlock) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final class ClientOnly {
        private static void openColorScreen(BlockPos pos, int currentColor) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new LocationBarrierColorScreen(pos, currentColor));
        }
    }
}
