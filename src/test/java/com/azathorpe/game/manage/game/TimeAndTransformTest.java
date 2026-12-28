package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Transform;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * 时间步长与 Transform 层级矩阵正式测试
 */
public class TimeAndTransformTest {
    @Test
    public void timestepConfigurationApi() {
        Game game = new Game() {
            @Override
            protected void init() {
            }
        };

        assertEquals(1f / 60f, game.getDeltaTime(), 1e-6f);
        assertEquals(0f, game.getFixedDeltaTime(), 0f);
        assertFalse(game.isFixedTimestepEnabled());

        game.setFixedTimestep(1f / 120f);
        assertTrue(game.isFixedTimestepEnabled());
        assertEquals(1f / 120f, game.getFixedDeltaTime(), 1e-6f);
        assertEquals(1f / 120f, game.getDeltaTime(), 1e-6f);

        game.setFixedTimestep(-1f);
        assertFalse(game.isFixedTimestepEnabled());
        assertEquals(0f, game.getFixedDeltaTime(), 0f);
    }

    @Test
    public void transformHierarchyModelAndWorldConversion() {
        GameObject parent = new GameObject();
        Transform parentTransform = new Transform();
        parentTransform.position.set(10f, 0f, 0f);
        parentTransform.rotation.set(0f, 0f, (float) Math.PI / 2f);
        parentTransform.scale.set(2f, 2f, 1f);
        parent.addComponent(parentTransform);

        GameObject child = new GameObject();
        Transform childTransform = new Transform();
        childTransform.position.set(1f, 0f, 0f);
        child.addComponent(childTransform);
        child.setParent(parent);

        Vector3f world = childTransform.getWorldPosition(new Vector3f());
        assertEquals(10f, world.x, 1e-4f);
        assertEquals(2f, world.y, 1e-4f);
        assertEquals(0f, world.z, 1e-4f);

        Matrix4f model = childTransform.getModel(new Matrix4f());
        Vector3f localPoint = new Vector3f(1f, 0f, 0f);
        model.transformPosition(localPoint);
        assertEquals(10f, localPoint.x, 1e-4f);
        assertEquals(4f, localPoint.y, 1e-4f);

        // 通过世界坐标反算局部坐标
        childTransform.setWorldPosition(new Vector3f(10f, 4f, 0f));
        assertEquals(2f, childTransform.position.x, 1e-4f);
        assertEquals(0f, childTransform.position.y, 1e-4f);

        // 父子关系循环检测
        assertThrows(IllegalArgumentException.class, () -> parent.setParent(child));
    }
}
