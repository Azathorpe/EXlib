package com.azathorpe.game.system;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.Rigidbody2D;
import com.azathorpe.game.gameobj.components.base.Transform;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * PhysicsSystem 碰撞检测、层过滤、Swept AABB 与刚体解算正式测试
 */
public class PhysicsSystemTest {
    private static class Recorder extends BoxCollider2D {
        int enter, stay, exit;

        @Override
        public void onEnterCollider2D(BoxCollider2D other) {
            enter++;
        }

        @Override
        public void onStayCollider2D(BoxCollider2D other) {
            stay++;
        }

        @Override
        public void onExitCollider2D(BoxCollider2D other) {
            exit++;
        }
    }

    private static GameObject makeBody(float x, float y, float half, boolean trigger) {
        GameObject go = new GameObject();
        Transform transform = new Transform();
        transform.position.set(x, y, 0f);
        go.addComponent(transform);
        Recorder collider = new Recorder();
        collider.halfWidth = half;
        collider.halfHeight = half;
        collider.isTrigger = trigger;
        go.addComponent(collider);
        return go;
    }

    @Test
    public void enterStayExitAndDeterministicOrder() {
        GameObject a = makeBody(0f, 0f, 1f, true);
        GameObject b = makeBody(1.5f, 0f, 1f, true);
        List<BoxCollider2D> colliders = new ArrayList<>();
        colliders.add(a.getComponent(BoxCollider2D.class));
        colliders.add(b.getComponent(BoxCollider2D.class));

        PhysicsSystem physics = new PhysicsSystem();
        physics.update(colliders, 0f);
        assertEquals(1, ((Recorder) colliders.get(0)).enter);
        assertEquals(1, ((Recorder) colliders.get(1)).enter);

        physics.update(colliders, 0f);
        assertEquals(1, ((Recorder) colliders.get(0)).stay);
        assertEquals(1, ((Recorder) colliders.get(1)).stay);

        b.getComponent(Transform.class).position.set(10f, 0f, 0f);
        physics.update(colliders, 0f);
        assertEquals(1, ((Recorder) colliders.get(0)).exit);
        assertEquals(1, ((Recorder) colliders.get(1)).exit);
        assertEquals(1, ((Recorder) colliders.get(0)).enter);
    }

    @Test
    public void collisionLayerAndMaskFilter() {
        GameObject a = makeBody(0f, 0f, 1f, true);
        GameObject b = makeBody(1f, 0f, 1f, true);
        Recorder ca = (Recorder) a.getComponent(BoxCollider2D.class);
        Recorder cb = (Recorder) b.getComponent(BoxCollider2D.class);
        ca.setCollisionLayer(BoxCollider2D.layerBit(1), BoxCollider2D.layerBit(2));
        cb.setCollisionLayer(BoxCollider2D.layerBit(3), BoxCollider2D.layerBit(0));

        List<BoxCollider2D> colliders = List.of(ca, cb);
        PhysicsSystem physics = new PhysicsSystem();
        physics.update(colliders, 0f);
        assertEquals(0, ca.enter);
        assertEquals(0, cb.enter);

        cb.setCollisionLayer(BoxCollider2D.layerBit(2), BoxCollider2D.layerBit(1));
        physics.update(colliders, 0f);
        assertEquals(1, ca.enter);
        assertEquals(1, cb.enter);
    }

    @Test
    public void sweptAabbCatchesFastMovingCollider() {
        GameObject wall = makeBody(0f, 0f, 1f, true);
        GameObject fast = makeBody(-5f, 0f, 0.5f, true);
        List<BoxCollider2D> colliders = List.of(
                wall.getComponent(BoxCollider2D.class),
                fast.getComponent(BoxCollider2D.class));
        PhysicsSystem physics = new PhysicsSystem();
        physics.update(colliders, 0f);
        assertEquals(0, ((Recorder) colliders.get(0)).enter);

        // 一帧内从 -5 直接跳到 +5，普通静态 AABB 检测会漏掉，Swept AABB 应捕获
        fast.getComponent(Transform.class).position.set(5f, 0f, 0f);
        physics.update(colliders, 0f);
        assertEquals(1, ((Recorder) colliders.get(0)).enter);
        assertEquals(1, ((Recorder) colliders.get(1)).enter);
    }

    @Test
    public void rigidbodyGravityIntegrationAndSeparationImpulse() {
        PhysicsSystem physics = new PhysicsSystem();
        physics.gravityY = -10f;

        GameObject faller = makeBody(0f, 10f, 0.5f, false);
        Rigidbody2D fallBody = faller.addComponent(new Rigidbody2D(), Rigidbody2D.class);
        fallBody.useGravity = true;

        physics.update(List.of(faller.getComponent(BoxCollider2D.class)), 0.5f);
        assertEquals(-5f, fallBody.velocity.y, 1e-4f);
        assertEquals(7.5f, faller.getComponent(Transform.class).position.y, 1e-4f);

        // 动态物体 A 与静态障碍 B 重叠 0.2：A 沿法线 -x 分离，向右速度被抵消
        GameObject dynamic = makeBody(0f, 0f, 0.5f, false);
        GameObject staticWall = makeBody(0.8f, 0f, 0.5f, false);
        Rigidbody2D body = dynamic.addComponent(new Rigidbody2D(), Rigidbody2D.class);
        body.velocity.set(2f, 0f);
        body.mass = 1f;

        physics.update(List.of(
                dynamic.getComponent(BoxCollider2D.class),
                staticWall.getComponent(BoxCollider2D.class)), 0f);
        assertEquals(-0.2f, dynamic.getComponent(Transform.class).position.x, 1e-4f);
        assertEquals(0.8f, staticWall.getComponent(Transform.class).position.x, 1e-4f);
        assertEquals(0f, body.velocity.x, 1e-4f);
    }
}
