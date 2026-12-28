package com.azathorpe.game.system;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.Rigidbody2D;
import com.azathorpe.game.gameobj.components.base.Transform;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 物理系统
 * <p>
 * 2D 碰撞检测与回调分发：
 * - Sweep-and-Prune Broadphase，按 minX 扫描减少候选对；
 * - 支持碰撞层/掩码过滤；
 * - 使用上一物理帧位置做 Swept AABB 连续碰撞检测，防止高速穿透；
 * - 碰撞对按场景物体顺序排序，回调顺序确定可复现。
 */
public class PhysicsSystem {
    private static final float EPSILON = 1e-7f;
    public static final float DEFAULT_GRAVITY_Y = -9.8f;
    private static final Comparator<CollisionPair> PAIR_ORDER = (p1, p2) -> {
        int c = Integer.compare(p1.orderA, p2.orderA);
        return c != 0 ? c : Integer.compare(p1.orderB, p2.orderB);
    };

    // 上一帧/当前帧确定的碰撞对顺序
    private List<CollisionPair> previousPairs = new ArrayList<>();
    private Set<CollisionPair> previousPairSet = new HashSet<>();
    private List<CollisionPair> currentPairs = new ArrayList<>();
    private Set<CollisionPair> currentPairSet = new HashSet<>();

    // 每帧复用的碰撞体数据与 Broadphase 数组
    private float[] curX = new float[64];
    private float[] curY = new float[64];
    private float[] prevX = new float[64];
    private float[] prevY = new float[64];
    private float[] halfWidths = new float[64];
    private float[] halfHeights = new float[64];
    private float[] minX = new float[64];
    private float[] maxX = new float[64];
    private float[] minY = new float[64];
    private float[] maxY = new float[64];
    private int[] sortedOrder = new int[64];

    private final Vector3f centerScratch = new Vector3f();
    private final Vector3f responsePosition = new Vector3f();

    private int physicsFrame = 0;

    /**
     * 重力加速度（世界坐标，可在场景外部配置）
     */
    public float gravityY = DEFAULT_GRAVITY_Y;

    // 当前窄检测产出的碰撞信息（复用字段，避免临时对象）
    private float hitNormalX;
    private float hitNormalY;
    private float hitTime;
    private float hitPenetration;

    public void update(List<BoxCollider2D> colliders) {
        update(colliders, 0f);
    }

    public void update(List<BoxCollider2D> colliders, float deltaTime) {
        currentPairs.clear();
        currentPairSet.clear();

        int count = colliders.size();
        if (count == 0) {
            dispatchExits();
            swapPairBuffers();
            return;
        }

        if (deltaTime > 0f)
            integrateRigidbodies(colliders, deltaTime);

        ensureCapacity(count);
        int frame = ++physicsFrame;
        fillColliderData(colliders, count, frame);
        sortByMinX(count);

        // 1. Broadphase + 窄检测，收集本帧碰撞对
        for (int p = 0; p < count; p++) {
            int i = sortedOrder[p];
            float maxXi = maxX[i];
            for (int q = p + 1; q < count; q++) {
                int j = sortedOrder[q];
                if (minX[j] > maxXi)
                    break;
                if (maxY[i] < minY[j] || maxY[j] < minY[i])
                    continue;

                // 统一让场景索引较小的一方作为 pair.a，保证与扫描顺序无关
                int ia = Math.min(i, j);
                int ib = Math.max(i, j);
                BoxCollider2D a = colliders.get(ia);
                BoxCollider2D b = colliders.get(ib);
                if (a.getOwner() == b.getOwner())
                    continue;
                if (!a.canCollideWith(b))
                    continue;

                if (!computeHit(ia, ib))
                    continue;

                CollisionPair pair = new CollisionPair(
                        a, b, ia, ib,
                        hitNormalX, hitNormalY, hitTime, hitPenetration);
                currentPairs.add(pair);
                currentPairSet.add(pair);
            }
        }

        // 2. 按场景碰撞体索引排序，保证回调顺序确定
        currentPairs.sort(PAIR_ORDER);

        // 2.5 刚体位置分离与冲量响应
        for (CollisionPair pair : currentPairs) {
            if (!pair.a.isTrigger && !pair.b.isTrigger)
                resolveRigidbodyCollision(pair);
        }

        // 3. 分发 enter / stay
        for (CollisionPair pair : currentPairs) {
            float nbX = pair.hitNormalX == 0f ? 0f : -pair.hitNormalX;
            float nbY = pair.hitNormalY == 0f ? 0f : -pair.hitNormalY;
            if (previousPairSet.contains(pair)) {
                pair.a.onStayCollider2D(pair.b, pair.hitNormalX, pair.hitNormalY, pair.hitTime);
                pair.b.onStayCollider2D(pair.a, nbX, nbY, pair.hitTime);
            } else {
                pair.a.onEnterCollider2D(pair.b, pair.hitNormalX, pair.hitNormalY, pair.hitTime);
                pair.b.onEnterCollider2D(pair.a, nbX, nbY, pair.hitTime);
            }
        }

        // 4. 分发 exit（按上一帧确定的顺序）
        dispatchExits();

        // 5. 记录本帧结束位置，作为下一帧 Swept 检测的起点
        for (int i = 0; i < count; i++) {
            BoxCollider2D collider = colliders.get(i);
            collider.getWorldCenter(centerScratch);
            collider.recordPreviousCenter(centerScratch.x, centerScratch.y, frame);
        }

        swapPairBuffers();
    }

    private void integrateRigidbodies(List<BoxCollider2D> colliders, float deltaTime) {
        for (int i = 0; i < colliders.size(); i++) {
            BoxCollider2D collider = colliders.get(i);
            GameObject owner = collider.getOwner();
            if (owner == null)
                continue;
            Rigidbody2D body = owner.getComponentOrNull(Rigidbody2D.class);
            if (body == null || body.isKinematic)
                continue;
            Transform transform = owner.getComponentOrNull(Transform.class);
            if (transform == null)
                continue;
            if (body.useGravity)
                body.velocity.y += gravityY * body.gravityScale * deltaTime;
            transform.getWorldPosition(responsePosition);
            responsePosition.x += body.velocity.x * deltaTime;
            responsePosition.y += body.velocity.y * deltaTime;
            transform.setWorldPosition(responsePosition);
        }
    }

    private void resolveRigidbodyCollision(CollisionPair pair) {
        GameObject ownerA = pair.a.getOwner();
        GameObject ownerB = pair.b.getOwner();
        if (ownerA == null || ownerB == null)
            return;
        Rigidbody2D bodyA = ownerA.getComponentOrNull(Rigidbody2D.class);
        Rigidbody2D bodyB = ownerB.getComponentOrNull(Rigidbody2D.class);
        if (bodyA == null && bodyB == null)
            return;

        float invMassA = bodyA != null ? bodyA.inverseMass() : 0f;
        float invMassB = bodyB != null ? bodyB.inverseMass() : 0f;
        float totalInvMass = invMassA + invMassB;
        if (totalInvMass <= 0f)
            return;

        float nx = pair.hitNormalX;
        float ny = pair.hitNormalY;

        // 1. 位置分离（仅处理静态重叠穿透）
        if (pair.penetration > 0f) {
            float correction = pair.penetration / totalInvMass;
            if (invMassA > 0f) {
                Transform tfA = ownerA.getComponentOrNull(Transform.class);
                if (tfA != null) {
                    tfA.getWorldPosition(responsePosition);
                    responsePosition.x += nx * correction * invMassA;
                    responsePosition.y += ny * correction * invMassA;
                    tfA.setWorldPosition(responsePosition);
                }
            }
            if (invMassB > 0f) {
                Transform tfB = ownerB.getComponentOrNull(Transform.class);
                if (tfB != null) {
                    tfB.getWorldPosition(responsePosition);
                    responsePosition.x -= nx * correction * invMassB;
                    responsePosition.y -= ny * correction * invMassB;
                    tfB.setWorldPosition(responsePosition);
                }
            }
        }

        // 2. 法线方向冲量响应
        float vAx = bodyA != null ? bodyA.velocity.x : 0f;
        float vAy = bodyA != null ? bodyA.velocity.y : 0f;
        float vBx = bodyB != null ? bodyB.velocity.x : 0f;
        float vBy = bodyB != null ? bodyB.velocity.y : 0f;
        float relativeNormalVelocity = (vAx - vBx) * nx + (vAy - vBy) * ny;
        if (relativeNormalVelocity >= 0f)
            return;

        float restitutionA = bodyA != null ? bodyA.restitution : 0f;
        float restitutionB = bodyB != null ? bodyB.restitution : 0f;
        float restitution = Math.max(restitutionA, restitutionB);
        float impulse = -(1f + restitution) * relativeNormalVelocity / totalInvMass;
        if (bodyA != null && invMassA > 0f) {
            bodyA.velocity.x += impulse * invMassA * nx;
            bodyA.velocity.y += impulse * invMassA * ny;
        }
        if (bodyB != null && invMassB > 0f) {
            bodyB.velocity.x -= impulse * invMassB * nx;
            bodyB.velocity.y -= impulse * invMassB * ny;
        }
    }

    private void dispatchExits() {
        for (CollisionPair pair : previousPairs) {
            if (!currentPairSet.contains(pair)) {
                pair.a.onExitCollider2D(pair.b);
                pair.b.onExitCollider2D(pair.a);
            }
        }
    }

    private void swapPairBuffers() {
        List<CollisionPair> oldList = previousPairs;
        previousPairs = currentPairs;
        currentPairs = oldList;

        Set<CollisionPair> oldSet = previousPairSet;
        previousPairSet = currentPairSet;
        currentPairSet = oldSet;
    }

    private void ensureCapacity(int count) {
        if (count <= curX.length)
            return;
        int capacity = curX.length;
        while (capacity < count)
            capacity <<= 1;
        curX = Arrays.copyOf(curX, capacity);
        curY = Arrays.copyOf(curY, capacity);
        prevX = Arrays.copyOf(prevX, capacity);
        prevY = Arrays.copyOf(prevY, capacity);
        halfWidths = Arrays.copyOf(halfWidths, capacity);
        halfHeights = Arrays.copyOf(halfHeights, capacity);
        minX = Arrays.copyOf(minX, capacity);
        maxX = Arrays.copyOf(maxX, capacity);
        minY = Arrays.copyOf(minY, capacity);
        maxY = Arrays.copyOf(maxY, capacity);
        sortedOrder = Arrays.copyOf(sortedOrder, capacity);
    }

    private void fillColliderData(List<BoxCollider2D> colliders, int count, int frame) {
        for (int i = 0; i < count; i++) {
            BoxCollider2D collider = colliders.get(i);
            collider.getWorldCenter(centerScratch);
            float cx = centerScratch.x;
            float cy = centerScratch.y;
            curX[i] = cx;
            curY[i] = cy;
            halfWidths[i] = collider.halfWidth;
            halfHeights[i] = collider.halfHeight;

            float px;
            float py;
            if (collider.getPreviousCenterFrame() == frame - 1) {
                px = collider.getPreviousCenterX();
                py = collider.getPreviousCenterY();
            } else {
                px = cx;
                py = cy;
            }
            prevX[i] = px;
            prevY[i] = py;

            minX[i] = Math.min(px, cx) - collider.halfWidth;
            maxX[i] = Math.max(px, cx) + collider.halfWidth;
            minY[i] = Math.min(py, cy) - collider.halfHeight;
            maxY[i] = Math.max(py, cy) + collider.halfHeight;
            sortedOrder[i] = i;
        }
    }

    /**
     * 按 minX 插入排序；运动连续时每帧几乎有序，且排序结果用索引稳定打破平局
     */
    private void sortByMinX(int count) {
        for (int i = 1; i < count; i++) {
            int key = sortedOrder[i];
            float keyMinX = minX[key];
            int j = i - 1;
            while (j >= 0) {
                int other = sortedOrder[j];
                float otherMinX = minX[other];
                if (otherMinX < keyMinX || (otherMinX == keyMinX && other < key))
                    break;
                sortedOrder[j + 1] = other;
                j--;
            }
            sortedOrder[j + 1] = key;
        }
    }

    /**
     * 计算碰撞体 ia（作为 a）与 ib（作为 b）的碰撞信息：
     * 先做静态 AABB 重叠检测，再做 Swept AABB 连续检测。
     *
     * @return 是否碰撞；命中时写入 hitNormalX/Y（从 b 指向 a）与 hitTime
     */
    private boolean computeHit(int ia, int ib) {
        float dx = curX[ia] - curX[ib];
        float dy = curY[ia] - curY[ib];
        float expandX = halfWidths[ia] + halfWidths[ib];
        float expandY = halfHeights[ia] + halfHeights[ib];

        float overlapX = expandX - Math.abs(dx);
        float overlapY = expandY - Math.abs(dy);
        if (overlapX > 0f && overlapY > 0f) {
            if (overlapX < overlapY) {
                hitNormalX = dx >= 0f ? 1f : -1f;
                hitNormalY = 0f;
            } else {
                hitNormalX = 0f;
                hitNormalY = dy >= 0f ? 1f : -1f;
            }
            hitTime = 0f;
            hitPenetration = overlapX < overlapY ? overlapX : overlapY;
            return true;
        }
        hitPenetration = 0f;

        // 相对运动：a 相对 b 的起点与位移
        float r0x = prevX[ia] - prevX[ib];
        float r0y = prevY[ia] - prevY[ib];
        // 上一帧已经重叠、本帧不再重叠说明正在分离，不应再次触发碰撞
        if (Math.abs(r0x) < expandX && Math.abs(r0y) < expandY)
            return false;

        float dX = (curX[ia] - prevX[ia]) - (curX[ib] - prevX[ib]);
        float dY = (curY[ia] - prevY[ia]) - (curY[ib] - prevY[ib]);
        if (Math.abs(dX) < EPSILON && Math.abs(dY) < EPSILON)
            return false;

        float tEnter = -Float.MAX_VALUE;
        float tExit = Float.MAX_VALUE;
        boolean entryX = false;
        boolean entryY = false;

        if (Math.abs(dX) < EPSILON) {
            if (r0x < -expandX || r0x > expandX)
                return false;
        } else {
            float t1 = (-expandX - r0x) / dX;
            float t2 = (expandX - r0x) / dX;
            if (t1 > t2) {
                float tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            if (t1 > tEnter) {
                tEnter = t1;
                entryX = true;
                entryY = false;
            }
            if (t2 < tExit)
                tExit = t2;
            if (tEnter > tExit)
                return false;
        }

        if (Math.abs(dY) < EPSILON) {
            if (r0y < -expandY || r0y > expandY)
                return false;
        } else {
            float t1 = (-expandY - r0y) / dY;
            float t2 = (expandY - r0y) / dY;
            if (t1 > t2) {
                float tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            if (t1 > tEnter) {
                tEnter = t1;
                entryX = false;
                entryY = true;
            }
            if (t2 < tExit)
                tExit = t2;
            if (tEnter > tExit)
                return false;
        }

        if (tEnter == -Float.MAX_VALUE || tExit < 0f || tEnter > 1f || tEnter > tExit)
            return false;

        hitTime = Math.max(0f, tEnter);
        hitNormalX = entryX ? (dX > 0f ? -1f : 1f) : 0f;
        hitNormalY = entryY ? (dY > 0f ? -1f : 1f) : 0f;
        return true;
    }
}
