package com.azathorpe.game.system;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.Camera;
import com.azathorpe.game.gameobj.components.CameraFollow;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * CameraSystem 数学、多摄像机与视锥剔除正式测试
 */
public class CameraSystemTest {
    private Game game;

    @Before
    public void setUp() {
        game = new Game() {
            @Override
            protected void init() {
            }
        };
    }

    private static GameObject addCamera(Scene scene, Transform transform, Camera camera) {
        GameObject go = new GameObject();
        go.addComponent(transform);
        go.addComponent(camera);
        scene.addGameObject(go);
        return go;
    }

    @Test
    public void orthographicProjectionAndScreenConversions() {
        Scene scene = new Scene(game, "camera-ortho");
        Transform transform = new Transform();
        transform.position.set(2f, 3f, 0f);
        Camera camera = new Camera().setOrthographicSize(2f);
        addCamera(scene, transform, camera);

        CameraSystem cs = scene.getCameraSystem();
        cs.setViewportSize(800, 600);
        cs.update(scene, 0f);

        assertSame(camera, cs.getActiveCamera());

        Vector3f center = cs.screenToWorld(400, 300, 0f, new Vector3f());
        assertEquals(2f, center.x, 1e-4f);
        assertEquals(3f, center.y, 1e-4f);

        // 半高 2，宽高比 4:3，半宽 8/3；屏幕右上角对应世界 (2 + 8/3, 3 + 2)
        Vector3f topRight = cs.screenToWorld(800, 0, 0f, new Vector3f());
        assertEquals(2f + 8f / 3f, topRight.x, 1e-4f);
        assertEquals(5f, topRight.y, 1e-4f);

        Vector3f screen = cs.worldToScreen(new Vector3f(2f, 3f, 0f), new Vector3f());
        assertEquals(400f, screen.x, 1e-4f);
        assertEquals(300f, screen.y, 1e-4f);

        Vector3f cornerScreen = cs.worldToScreen(new Vector3f(2f - 8f / 3f, 5f, 0f), new Vector3f());
        assertEquals(0f, cornerScreen.x, 1e-4f);
        assertEquals(0f, cornerScreen.y, 1e-4f);

        Matrix4f vp = cs.getViewProjection(new Matrix4f());
        Vector3f clipCenter = new Vector3f(2f, 3f, 0f);
        vp.transformPosition(clipCenter);
        assertEquals(0f, clipCenter.x, 1e-4f);
        assertEquals(0f, clipCenter.y, 1e-4f);
    }

    @Test
    public void multiCameraPriorityViewportAndRenderMask() {
        Scene scene = new Scene(game, "camera-multi");
        Transform t1 = new Transform();
        t1.position.set(0f, 0f, 0f);
        Camera main = new Camera();
        main.setPriority(1).setRenderMask(1);
        addCamera(scene, t1, main);

        Transform t2 = new Transform();
        t2.position.set(-5f, 0f, 0f);
        Camera secondary = new Camera();
        secondary.setPriority(5).setViewport(0f, 0f, 0.5f, 1f).setRenderMask(2);
        addCamera(scene, t2, secondary);

        CameraSystem cs = scene.getCameraSystem();
        cs.setViewportSize(800, 600);
        cs.update(scene, 0f);

        assertSame(secondary, cs.getActiveCamera());
        assertEquals(2, cs.getActiveCameras().size());
        assertSame(secondary, cs.getActiveCameras().get(0));
        assertSame(main, cs.getActiveCameras().get(1));
        assertEquals(2, secondary.getRenderMask());
        assertEquals(0.5f, secondary.getViewportWidth(), 1e-6f);

        // 活动摄像机（左半屏）中心附近在视锥内，远处不在视锥内
        assertTrue(cs.isBoxVisible(secondary, -5f, -1f, -0.5f, -4f, 1f, 0.5f));
        assertFalse(cs.isBoxVisible(secondary, 5f, 0f, -0.5f, 6f, 1f, 0.5f));
        // 第二台摄像机仍保留独立矩阵与可见性缓存
        assertTrue(cs.isBoxVisible(main, 0f, 0f, -0.5f, 1f, 1f, 0.5f));
        assertFalse(cs.isBoxVisible(main, -20f, 0f, -0.5f, -19f, 1f, 0.5f));

        Vector3f screenCenter = cs.worldToScreen(new Vector3f(-5f, 0f, 0f), new Vector3f());
        assertEquals(200f, screenCenter.x, 1e-4f);
        assertEquals(300f, screenCenter.y, 1e-4f);

        // 禁用摄像机后不参与活动列表
        secondary.setEnabled(false);
        cs.update(scene, 0f);
        assertSame(main, cs.getActiveCamera());
        assertEquals(1, cs.getActiveCameras().size());
    }

    @Test
    public void framebufferAndSubViewportAspectHandling() {
        Scene scene = new Scene(game, "camera-framebuffer");
        Transform transform = new Transform();
        Camera camera = new Camera().setOrthographicSize(2f);
        addCamera(scene, transform, camera);

        CameraSystem cs = scene.getCameraSystem();
        // 模拟 HiDPI：逻辑窗口 800x600，帧缓冲像素 1600x1200
        cs.setViewportSize(800, 600);
        cs.setFramebufferSize(1600, 1200);
        cs.update(scene, 0f);
        assertEquals(1600, cs.getFramebufferWidth());
        assertEquals(1200, cs.getFramebufferHeight());
        assertEquals(800, cs.getViewportWidth());
        assertEquals(600, cs.getViewportHeight());

        // 宽高比仍按帧缓冲实际像素计算，屏幕坐标按逻辑窗口尺寸换算
        Vector3f topRight = cs.screenToWorld(800, 0, 0f, new Vector3f());
        assertEquals(8f / 3f, topRight.x, 1e-4f);
        assertEquals(2f, topRight.y, 1e-4f);

        // 半屏视口的投影宽高比应使用自身像素尺寸：400x600 -> 2/3
        camera.setViewport(0f, 0f, 0.5f, 1f);
        cs.update(scene, 0f);
        Vector3f rightEdge = cs.screenToWorld(400, 300, 0f, new Vector3f());
        assertEquals(2f * (400f / 600f), rightEdge.x, 1e-4f);
        assertEquals(0f, rightEdge.y, 1e-4f);
    }

    @Test
    public void perspectiveLookAtAndCameraFollow() {
        Scene scene = new Scene(game, "camera-follow");
        GameObject targetObj = new GameObject();
        Transform targetTransform = new Transform();
        targetTransform.position.set(10f, 2f, 0f);
        targetObj.addComponent(targetTransform);
        scene.addGameObject(targetObj);

        Transform camTransform = new Transform();
        camTransform.position.set(0f, 2f, 5f);
        Camera camera = new Camera().setPerspective((float) Math.toRadians(60.0), 0.1f, 100f);
        camera.lookAt(new Vector3f(0f, 2f, 0f), new Vector3f(0f, 1f, 0f));
        GameObject camObj = addCamera(scene, camTransform, camera);

        CameraFollow follow = camObj.addComponent(new CameraFollow(), CameraFollow.class);
        follow.target = targetObj;
        follow.offset.set(0f, 0f, 5f);
        follow.smoothTime = 0f;
        follow.deadZoneWidth = 0f;
        follow.deadZoneHeight = 0f;

        CameraSystem cs = scene.getCameraSystem();
        cs.setViewportSize(800, 600);
        cs.update(scene, 1f / 60f);

        assertEquals(10f, camTransform.position.x, 1e-4f);
        assertEquals(2f, camTransform.position.y, 1e-4f);
        assertEquals(5f, camTransform.position.z, 1e-4f);

        Matrix4f vp = cs.getViewProjection(new Matrix4f());
        assertNotEquals(0f, vp.m00(), 1e-6f);
        assertNotEquals(0f, vp.m11(), 1e-6f);
    }

    @Test
    public void perspectiveScreenRayAndPlaneYPicking() {
        Scene scene = new Scene(game, "camera-ray");
        Transform camTransform = new Transform();
        camTransform.position.set(0f, 5f, 10f);
        Camera camera = new Camera().setPerspective((float) Math.toRadians(60.0), 0.1f, 100f);
        camera.lookAt(new Vector3f(0f, 0f, 0f), new Vector3f(0f, 1f, 0f));
        addCamera(scene, camTransform, camera);

        CameraSystem cs = scene.getCameraSystem();
        cs.setViewportSize(800, 600);
        cs.update(scene, 0f);

        // 屏幕中心射线方向应指向相机朝向（从 (0,5,10) 指向原点）
        Vector3f origin = new Vector3f();
        Vector3f dir = new Vector3f();
        assertTrue(cs.screenRay(400, 300, origin, dir));
        assertEquals(1f, dir.length(), 1e-4f);
        assertEquals(0f, dir.x, 1e-4f);
        assertEquals(-5f / (float) Math.sqrt(125f), dir.y, 1e-4f);
        assertEquals(-10f / (float) Math.sqrt(125f), dir.z, 1e-4f);

        // 屏幕中心射线与 y=0 平面交于世界原点
        Vector3f hit = cs.screenToWorldOnPlaneY(400, 300, 0f, new Vector3f());
        assertEquals(0f, hit.x, 1e-3f);
        assertEquals(0f, hit.y, 1e-6f);
        assertEquals(0f, hit.z, 1e-3f);

        // 任取高度层上的世界点，投影回屏幕再拾取应还原同一坐标
        Vector3f worldPoint = new Vector3f(2f, 0f, -1f);
        Vector3f screenPoint = cs.worldToScreen(worldPoint, new Vector3f());
        Vector3f picked = cs.screenToWorldOnPlaneY(screenPoint.x, screenPoint.y, 0f, new Vector3f());
        assertEquals(worldPoint.x, picked.x, 1e-3f);
        assertEquals(worldPoint.y, picked.y, 1e-6f);
        assertEquals(worldPoint.z, picked.z, 1e-3f);

        // 不同高度层：y=2 平面拾取
        Vector3f elevated = new Vector3f(1.5f, 2f, 2f);
        Vector3f elevatedScreen = cs.worldToScreen(elevated, new Vector3f());
        Vector3f pickedElevated = cs.screenToWorldOnPlaneY(
                elevatedScreen.x, elevatedScreen.y, 2f, new Vector3f());
        assertEquals(elevated.x, pickedElevated.x, 1e-3f);
        assertEquals(2f, pickedElevated.y, 1e-6f);
        assertEquals(elevated.z, pickedElevated.z, 1e-3f);

        // 无摄像机时返回 false，并写入默认原点/方向
        CameraSystem empty = new CameraSystem();
        assertFalse(empty.screenRay(400, 300, origin, dir));
        assertEquals(0f, origin.length(), 1e-6f);
        assertEquals(-1f, dir.z, 1e-6f);
    }

    @Test
    public void lookAtCameraForwardAndUpStaySynchronized() {
        Scene scene = new Scene(game, "camera-lookat-orient");
        Transform camTransform = new Transform();
        camTransform.position.set(0f, 5f, 10f);
        // Transform 旋转与 lookAt 目标刻意不同，确保使用的是 lookAt 朝向
        camTransform.rotation.set(0f, 0f, 1.2f);
        Camera camera = new Camera().setPerspective((float) Math.toRadians(60.0), 0.1f, 100f);
        camera.lookAt(new Vector3f(0f, 0f, 0f), new Vector3f(0f, 1f, 0f));
        addCamera(scene, camTransform, camera);

        CameraSystem cs = scene.getCameraSystem();
        cs.setViewportSize(800, 600);
        cs.update(scene, 0f);

        Vector3f forward = cs.getActiveCameraForward(new Vector3f());
        float len = (float) Math.sqrt(125f);
        assertEquals(0f, forward.x, 1e-4f);
        assertEquals(-5f / len, forward.y, 1e-4f);
        assertEquals(-10f / len, forward.z, 1e-4f);

        Vector3f up = cs.getActiveCameraUp(new Vector3f());
        assertEquals(0f, up.x, 1e-4f);
        assertEquals(0.8f / (float) Math.sqrt(0.8f), up.y, 1e-4f);
        assertEquals(-0.4f / (float) Math.sqrt(0.8f), up.z, 1e-4f);
    }
}
