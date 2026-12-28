package com.azathorpe.game.gameobj.components;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.gameobj.components.base.Transform;
import org.joml.Vector3f;

/**
 * 2D 碰撞箱
 */
public abstract class BoxCollider2D extends Component implements MouseInteractive {
    /**
     * 碰撞箱尺寸（局部半宽/半高，不含位置）
     */
    public float halfWidth = 0.2f;
    public float halfHeight = 0.2f;

    /**
     * 是否作为触发器（不阻挡，只回调）
     */
    public boolean isTrigger = false;

    /**
     * 碰撞层位掩码（默认 1 << 0）
     */
    public int layer = 1;

    /**
     * 可碰撞的层位掩码（默认所有层）
     */
    public int mask = -1;

    // 世界中心缓存，避免 getCenterX/getCenterY 反复触发矩阵计算
    private final Vector3f worldCenterCache = new Vector3f();

    // 连续碰撞检测用的上一物理帧中心位置（由 PhysicsSystem 维护）
    private float previousCenterX;
    private float previousCenterY;
    private int previousCenterFrame = -1;

    /**
     * 双方层/掩码是否允许碰撞
     */
    public boolean canCollideWith(BoxCollider2D other) {
        return (layer & other.mask) != 0 && (other.layer & mask) != 0;
    }

    /**
     * 生成指定索引对应的碰撞层位
     */
    public static int layerBit(int index) {
        if (index < 0 || index >= 31)
            throw new IllegalArgumentException("Collision layer index must be in [0, 30]");
        return 1 << index;
    }

    /**
     * 设置碰撞层与掩码，返回自身便于链式配置
     */
    public BoxCollider2D setCollisionLayer(int layer, int mask) {
        this.layer = layer;
        this.mask = mask;
        return this;
    }

    public float getPreviousCenterX() {
        return previousCenterX;
    }

    public float getPreviousCenterY() {
        return previousCenterY;
    }

    public int getPreviousCenterFrame() {
        return previousCenterFrame;
    }

    /**
     * 记录上一物理更新帧的中心位置（内部使用）
     */
    public void recordPreviousCenter(float x, float y, int frame) {
        this.previousCenterX = x;
        this.previousCenterY = y;
        this.previousCenterFrame = frame;
    }

    /**
     * 从 owner 的 Transform 取世界位置，得到 AABB
     */
    public float getCenterX() {
        return getWorldCenter(worldCenterCache).x;
    }

    public float getCenterY() {
        return getWorldCenter(worldCenterCache).y;
    }

    /**
     * 获取考虑父子层级后的世界中心坐标
     */
    public Vector3f getWorldCenter(Vector3f dest) {
        return getOwner().getComponent(Transform.class).getWorldPosition(dest);
    }

    // AABB 相交判断
    public boolean intersects(BoxCollider2D other) {
        return Math.abs(getCenterX() - other.getCenterX()) < (halfWidth + other.halfWidth)
                && Math.abs(getCenterY() - other.getCenterY()) < (halfHeight + other.halfHeight);
    }

    /**
     * 世界坐标点是否在 AABB 内
     */
    public boolean contains(float x, float y) {
        return Math.abs(x - getCenterX()) <= halfWidth
                && Math.abs(y - getCenterY()) <= halfHeight;
    }

    // 回调（子类实现）
    public void onEnterCollider2D(BoxCollider2D other) {
    }

    public void onStayCollider2D(BoxCollider2D other) {
    }

    public void onExitCollider2D(BoxCollider2D other) {
    }

    /**
     * 带碰撞信息的进入回调
     * <p>
     * 默认转调旧回调以保持兼容。normal 从对方指向自身，沿该方向分离；
     * hitTime 为 0..1 的连续碰撞命中时刻，0 表示当前帧静态重叠。
     */
    public void onEnterCollider2D(BoxCollider2D other, float normalX, float normalY, float hitTime) {
        onEnterCollider2D(other);
    }

    /**
     * 带碰撞信息的持续碰撞回调
     */
    public void onStayCollider2D(BoxCollider2D other, float normalX, float normalY, float hitTime) {
        onStayCollider2D(other);
    }
}