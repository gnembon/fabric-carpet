package carpet.script.utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

public class Tracer
{
    public record AimTarget(Vec3 point, HitResult hit, boolean visible, List<BlockHitResult> blockers) {}

    public static @Nullable AimTarget aimTarget(Entity source, BlockPos target, double reach, @Nullable Vec3 preferred)
    {
        Level level = source.level();
        if (!level.hasChunkAt(target))
        {
            return null;
        }
        List<AABB> boxes = level.getBlockState(target).getShape(level, target, CollisionContext.of(source))
                .toAabbs().stream().map(box -> box.move(target)).toList();
        return aimTarget(source, boxes, hit -> hit.getType() == HitResult.Type.BLOCK &&
                ((BlockHitResult) hit).getBlockPos().equals(target), reach, preferred);
    }

    public static @Nullable AimTarget aimTarget(Entity source, Entity target, double reach, @Nullable Vec3 preferred)
    {
        if (target == source || target.level() != source.level() || target.isRemoved() ||
                target.isSpectator() || !target.isPickable())
        {
            return null;
        }
        return aimTarget(source, List.of(target.getBoundingBox().inflate(target.getPickRadius())),
                hit -> hit instanceof EntityHitResult entityHit && entityHit.getEntity() == target, reach, preferred);
    }

    private static @Nullable AimTarget aimTarget(Entity source, List<AABB> boxes, Predicate<HitResult> matches,
                                                 double reach, @Nullable Vec3 preferred)
    {
        Vec3 eye = source.getEyePosition(1);
        Vec3 view = source.getViewVector(1);
        if (boxes.stream().noneMatch(box -> closestPoint(box, eye).distanceToSqr(eye) <= reach * reach))
        {
            return null;
        }
        HitResult current = traceToward(source, eye.add(view.scale(reach)), reach);
        if (current != null && matches.test(current))
        {
            return new AimTarget(current.getLocation().add(view.scale(0.001)), current, true, List.of());
        }
        if (preferred != null)
        {
            HitResult hit = traceToward(source, preferred, reach);
            if (hit != null && matches.test(hit))
            {
                return new AimTarget(preferred, hit, true, List.of());
            }
        }
        var points = new LinkedHashSet<Vec3>();
        for (AABB box : boxes)
        {
            addAimPoints(points, box, eye);
        }
        List<Vec3> ordered = new ArrayList<>(points);
        ordered.sort(Comparator.comparingDouble((Vec3 point) -> -point.subtract(eye).normalize().dot(view))
                .thenComparingDouble(eye::distanceToSqr));
        AimTarget obstructed = null;
        Map<BlockPos, BlockHitResult> blockers = new LinkedHashMap<>();
        for (Vec3 point : ordered)
        {
            HitResult hit = traceToward(source, point, reach);
            if (hit == null || hit.getType() == HitResult.Type.MISS)
            {
                continue;
            }
            if (matches.test(hit))
            {
                return new AimTarget(point, hit, true, List.of());
            }
            if (obstructed == null)
            {
                obstructed = new AimTarget(point, hit, false, List.of());
            }
            if (hit instanceof BlockHitResult blockHit)
            {
                blockers.putIfAbsent(blockHit.getBlockPos(), blockHit);
            }
        }
        return obstructed == null ? null :
                new AimTarget(obstructed.point(), obstructed.hit(), false, List.copyOf(blockers.values()));
    }

    private static Vec3 closestPoint(AABB box, Vec3 point)
    {
        return new Vec3(Math.clamp(point.x, box.minX, box.maxX),
                Math.clamp(point.y, box.minY, box.maxY), Math.clamp(point.z, box.minZ, box.maxZ));
    }

    // Aim points stay this far inside a face (at most a quarter of its size), so a look direction that is rounded
    // slightly, or a point viewed along a shared edge, still lands on the target instead of the neighbouring block.
    private static final double AIM_PADDING = 0.1;

    private static void addAimPoints(Set<Vec3> points, AABB box, Vec3 eye)
    {
        double[] low = {box.minX, box.minY, box.minZ};
        double[] high = {box.maxX, box.maxY, box.maxZ};
        double[] eyes = {eye.x, eye.y, eye.z};
        double[] padded = new double[3];
        double[] inside = new double[3];
        boolean outside = false;
        for (int axis = 0; axis < 3; axis++)
        {
            double size = high[axis] - low[axis];
            double padding = Math.min(AIM_PADDING, size / 4);
            padded[axis] = Math.clamp(eyes[axis], low[axis] + padding, high[axis] - padding);
            inside[axis] = Math.min(0.001, size / 4);
            outside |= eyes[axis] < low[axis] || eyes[axis] > high[axis];
        }
        if (!outside)
        {
            points.add(new Vec3(padded[0], padded[1], padded[2]));
            return;
        }
        for (int axis = 0; axis < 3; axis++)
        {
            if (eyes[axis] >= low[axis] && eyes[axis] <= high[axis])
            {
                continue;
            }
            // The face toward the eye: the point nearest to the eye first, then a grid across the face.
            double face = eyes[axis] < low[axis] ? low[axis] + inside[axis] : high[axis] - inside[axis];
            double[] nearest = padded.clone();
            nearest[axis] = face;
            points.add(new Vec3(nearest[0], nearest[1], nearest[2]));
            int first = (axis + 1) % 3;
            int second = (axis + 2) % 3;
            for (double a : new double[]{0.15, 0.5, 0.85})
            {
                for (double b : new double[]{0.15, 0.5, 0.85})
                {
                    double[] point = nearest.clone();
                    point[first] = Mth.lerp(a, low[first], high[first]);
                    point[second] = Mth.lerp(b, low[second], high[second]);
                    points.add(new Vec3(point[0], point[1], point[2]));
                }
            }
        }
    }

    private static @Nullable HitResult traceToward(Entity source, Vec3 point, double reach)
    {
        Vec3 start = source.getEyePosition(1);
        Vec3 delta = point.subtract(start);
        Vec3 end = start.add(delta.normalize().scale(Math.min(reach, delta.length() + 0.001)));
        // Planning must not synchronously load chunks along hypothetical sight lines.
        for (int x = Mth.floor(Math.min(start.x, end.x)) >> 4; x <= Mth.floor(Math.max(start.x, end.x)) >> 4; x++)
        {
            for (int z = Mth.floor(Math.min(start.z, end.z)) >> 4; z <= Mth.floor(Math.max(start.z, end.z)) >> 4; z++)
            {
                if (!source.level().hasChunkAt(new BlockPos(x << 4, Mth.floor(start.y), z << 4)))
                {
                    return null;
                }
            }
        }
        BlockHitResult blockHit = source.level().clip(new ClipContext(start, end,
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, source));
        double distance = blockHit.getType() == HitResult.Type.MISS ? start.distanceToSqr(end) :
                start.distanceToSqr(blockHit.getLocation());
        EntityHitResult entityHit = rayTraceEntities(source, start, end,
                source.getBoundingBox().expandTowards(end.subtract(start)).inflate(1),
                entity -> !entity.isSpectator() && entity.isPickable(), distance);
        return entityHit == null ? blockHit : entityHit;
    }

    public static HitResult rayTrace(Entity source, float partialTicks, double reach, boolean fluids)
    {
        BlockHitResult blockHit = rayTraceBlocks(source, partialTicks, reach, fluids);
        double maxSqDist = reach * reach;
        if (blockHit != null)
        {
            maxSqDist = blockHit.getLocation().distanceToSqr(source.getEyePosition(partialTicks));
        }
        EntityHitResult entityHit = rayTraceEntities(source, partialTicks, reach, maxSqDist);
        return entityHit == null ? blockHit : entityHit;
    }

    public static BlockHitResult rayTraceBlocks(Entity source, float partialTicks, double reach, boolean fluids)
    {
        Vec3 pos = source.getEyePosition(partialTicks);
        Vec3 rotation = source.getViewVector(partialTicks);
        Vec3 reachEnd = pos.add(rotation.x * reach, rotation.y * reach, rotation.z * reach);
        return source.level().clip(new ClipContext(pos, reachEnd, ClipContext.Block.OUTLINE, fluids ?
                ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, source));
    }

    public static EntityHitResult rayTraceEntities(Entity source, float partialTicks, double reach, double maxSqDist)
    {
        Vec3 pos = source.getEyePosition(partialTicks);
        Vec3 reachVec = source.getViewVector(partialTicks).scale(reach);
        AABB box = source.getBoundingBox().expandTowards(reachVec).inflate(1);
        return rayTraceEntities(source, pos, pos.add(reachVec), box, e -> !e.isSpectator() && e.isPickable(), maxSqDist);
    }

    public static EntityHitResult rayTraceEntities(Entity source, Vec3 start, Vec3 end, AABB box, Predicate<Entity> predicate, double maxSqDistance)
    {
        Level world = source.level();
        double targetDistance = maxSqDistance;
        Entity target = null;
        Vec3 targetHitPos = null;
        for (Entity current : world.getEntities(source, box, predicate))
        {
            AABB currentBox = current.getBoundingBox().inflate(current.getPickRadius());
            Optional<Vec3> currentHit = currentBox.clip(start, end);
            if (currentBox.contains(start))
            {
                if (targetDistance >= 0)
                {
                    target = current;
                    targetHitPos = currentHit.orElse(start);
                    targetDistance = 0;
                }
            }
            else if (currentHit.isPresent())
            {
                Vec3 currentHitPos = currentHit.get();
                double currentDistance = start.distanceToSqr(currentHitPos);
                if (currentDistance < targetDistance || targetDistance == 0)
                {
                    if (current.getRootVehicle() == source.getRootVehicle())
                    {
                        if (targetDistance == 0)
                        {
                            target = current;
                            targetHitPos = currentHitPos;
                        }
                    }
                    else
                    {
                        target = current;
                        targetHitPos = currentHitPos;
                        targetDistance = currentDistance;
                    }
                }
            }
        }
        return target == null ? null : new EntityHitResult(target, targetHitPos);
    }
}
