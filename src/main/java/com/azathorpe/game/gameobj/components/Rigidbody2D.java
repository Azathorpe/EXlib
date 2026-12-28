package com.azathorpe.game.gameobj.components;

import com.azathorpe.game.gameobj.Component;
import org.joml.Vector2f;

/**
 * 2D 刚体组件
 * <p>
 * 挂在带有 Transform 与 BoxCollider2D 的物体上，由 PhysicsSystem 驱动速度积分、
 * 非触发器碰撞的位置分离与冲量响应。未挂载该组件的物体保持纯回调/静态行为。
 */
public class Rigidbody2D extends Component {
    /**
     * 世界空间线速度（单位/秒）
     */
    public final Vector2f velocity = new Vector2f();

    /**
     * 质量（<= 0 视为静态/无穷大质量）
     */
    public float mass = 1f;

    /**
     * 运动学刚体：不受冲量和位置分离影响，但速度/位置可由外部驱动
     */
    public boolean isKinematic = false;

    /**
     * 弹性系数 0..1
     */
    public float restitution = 0f;

    /**
     * 是否受重力影响
     */
    public boolean useGravity = false;
    public float gravityScale = 1f;

    public float inverseMass() {
        if (isKinematic || mass <= 0f)
            return 0f;
        return 1f / mass;
    }
}
