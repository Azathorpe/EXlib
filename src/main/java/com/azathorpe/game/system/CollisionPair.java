package com.azathorpe.game.system;

import com.azathorpe.game.gameobj.components.BoxCollider2D;

/**
 * 碰撞对
 */
public class CollisionPair {
    final BoxCollider2D a, b;
    // 场景碰撞体列表中的顺序索引，用于确定性排序
    final int orderA, orderB;
    // 碰撞法线（从 b 指向 a）、连续碰撞命中时刻与静态穿透深度
    final float hitNormalX, hitNormalY, hitTime, penetration;

    CollisionPair(BoxCollider2D a, BoxCollider2D b, int orderA, int orderB,
                  float hitNormalX, float hitNormalY, float hitTime, float penetration) {
        this.a = a;
        this.b = b;
        this.orderA = orderA;
        this.orderB = orderB;
        this.hitNormalX = hitNormalX;
        this.hitNormalY = hitNormalY;
        this.hitTime = hitTime;
        this.penetration = penetration;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof CollisionPair p))
            return false;
        return (a == p.a && b == p.b) || (a == p.b && b == p.a);
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(a) ^ System.identityHashCode(b);
    }
}
