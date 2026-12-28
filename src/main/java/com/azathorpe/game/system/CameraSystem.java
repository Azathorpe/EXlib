package com.azathorpe.game.system;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.Camera;
import com.azathorpe.game.gameobj.components.CameraFollow;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Scene;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 摄像机系统
 * <p>
 * 负责扫描场景中的 Camera 组件、选择活动摄像机、根据窗口尺寸计算投影矩阵与视图矩阵，
 * 并提供屏幕坐标与世界坐标转换。派生矩阵只在系统内部维护，外部通过复制接口读取。
 */
public class CameraSystem {
    private static final Comparator<Camera> PRIORITY_COMPARATOR =
            Comparator.comparingInt(Camera::getPriority).reversed();

    private final List<Camera> cameras = new ArrayList<>();
    private Camera activeCamera;

    private final Matrix4f view = new Matrix4f();
    private final Matrix4f projection = new Matrix4f();
    private final Matrix4f viewProjection = new Matrix4f();
    private final Matrix4f cameraWorldMatrix = new Matrix4f();
    private final Vector3f cameraWorldPosition = new Vector3f();
    private final Vector3f cameraWorldRotation = new Vector3f();
    private final Quaternionf cameraWorldRotationQuat = new Quaternionf();

    // 临时对象，避免坐标转换时每帧分配
    private final Matrix4f inverseViewProjection = new Matrix4f();
    private final Matrix4f tempModel = new Matrix4f();
    private final Vector4f tempNear = new Vector4f();
    private final Vector4f tempFar = new Vector4f();

    private int viewportWidth = 800;
    private int viewportHeight = 600;

    /**
     * 设置视口尺寸，并立即刷新当前活动摄像机的投影
     */
    public void setViewportSize(int width, int height) {
        if (width <= 0 || height <= 0)
            return;
        this.viewportWidth = width;
        this.viewportHeight = height;
        if (activeCamera != null && activeCamera.getOwner() != null
                && activeCamera.getOwner().getComponentOrNull(Transform.class) != null) {
            recalculate(activeCamera);
        }
    }

    /**
     * 扫描场景摄像机并更新活动摄像机矩阵
     */
    public void update(Scene scene, float deltaTime) {
        cameras.clear();
        for (GameObject go : scene.getGameObjectList()) {
            Camera camera = go.getComponentOrNull(Camera.class);
            if (camera == null || !camera.isEnabled() || camera.getOwner() == null)
                continue;
            if (camera.getOwner().getComponentOrNull(Transform.class) == null)
                continue;
            CameraFollow follow = camera.getOwner().getComponentOrNull(CameraFollow.class);
            if (follow != null)
                follow.update(camera, deltaTime);
            cameras.add(camera);
        }
        // 优先级高者胜出；相同优先级保持场景顺序
        cameras.sort(PRIORITY_COMPARATOR);
        activeCamera = cameras.isEmpty() ? null : cameras.get(0);

        if (activeCamera == null) {
            view.identity();
            projection.identity();
            viewProjection.identity();
            return;
        }
        recalculate(activeCamera);
    }

    /**
     * 清空摄像机状态（场景销毁时调用）
     */
    public void clear() {
        cameras.clear();
        activeCamera = null;
        view.identity();
        projection.identity();
        viewProjection.identity();
    }

    private void recalculate(Camera camera) {
        Transform transform = camera.getOwner().getComponent(Transform.class);
        // 摄像机姿态也支持父子层级：先求世界变换
        transform.getModel(cameraWorldMatrix);
        cameraWorldMatrix.getTranslation(cameraWorldPosition);
        cameraWorldMatrix.getNormalizedRotation(cameraWorldRotationQuat)
                .getEulerAnglesXYZ(cameraWorldRotation);

        if (camera.getProjectionType() == Camera.ProjectionType.ORTHOGRAPHIC) {
            float zoom = camera.getZoom();
            view.identity()
                    .scale(zoom, zoom, 1f)
                    .rotateZ(-cameraWorldRotation.z)
                    .translate(-cameraWorldPosition.x, -cameraWorldPosition.y, -cameraWorldPosition.z);

            if (camera.hasExplicitOrthoBounds()) {
                projection.identity().ortho(
                        camera.getLeft(), camera.getRight(),
                        camera.getBottom(), camera.getTop(),
                        camera.getOrthoNear(), camera.getOrthoFar());
            } else {
                float aspect = aspect();
                float halfHeight = camera.getOrthographicSize();
                float halfWidth = halfHeight * aspect;
                projection.identity().ortho(
                        -halfWidth, halfWidth,
                        -halfHeight, halfHeight,
                        -1f, 1f);
            }
        } else {
            if (camera.isUseLookAt()) {
                // JOML 的 lookAt 不会重置已有矩阵，必须先回到单位矩阵
                view.identity().lookAt(cameraWorldPosition, camera.getLookAtTarget(), camera.getLookAtUp());
            } else {
                tempModel.identity()
                        .translate(cameraWorldPosition)
                        .rotateXYZ(cameraWorldRotation);
                view.set(tempModel).invert();
            }
            projection.identity().perspective(
                    camera.getFovY(), aspect(),
                    camera.getNear(), camera.getFar());
        }

        viewProjection.set(projection).mul(view);
    }

    private float aspect() {
        return (float) viewportWidth / (float) viewportHeight;
    }

    public Camera getActiveCamera() {
        return activeCamera;
    }

    public Matrix4f getViewProjection(Matrix4f dest) {
        return dest.set(viewProjection);
    }

    public Matrix4f getView(Matrix4f dest) {
        return dest.set(view);
    }

    public Matrix4f getProjection(Matrix4f dest) {
        return dest.set(projection);
    }

    /**
     * 屏幕坐标转换为世界 z=0 平面上的点
     */
    public Vector3f screenToWorld(double screenX, double screenY) {
        return screenToWorld(screenX, screenY, 0f, new Vector3f());
    }

    /**
     * 屏幕坐标转换为指定 z 平面上的世界坐标点
     */
    public Vector3f screenToWorld(double screenX, double screenY, float planeZ, Vector3f dest) {
        if (activeCamera == null || viewportWidth <= 0 || viewportHeight <= 0)
            return dest.set(0f, 0f, planeZ);

        float ndcX = (float) (screenX / viewportWidth) * 2f - 1f;
        float ndcY = 1f - (float) (screenY / viewportHeight) * 2f;

        inverseViewProjection.set(viewProjection).invert();

        tempNear.set(ndcX, ndcY, -1f, 1f);
        inverseViewProjection.transform(tempNear);
        if (tempNear.w != 0f)
            tempNear.div(tempNear.w);

        tempFar.set(ndcX, ndcY, 1f, 1f);
        inverseViewProjection.transform(tempFar);
        if (tempFar.w != 0f)
            tempFar.div(tempFar.w);

        float dx = tempFar.x - tempNear.x;
        float dy = tempFar.y - tempNear.y;
        float dz = tempFar.z - tempNear.z;

        if (Math.abs(dz) > 1e-6f) {
            float t = (planeZ - tempNear.z) / dz;
            dest.set(tempNear.x + dx * t, tempNear.y + dy * t, planeZ);
        } else {
            dest.set(tempNear.x, tempNear.y, planeZ);
        }
        return dest;
    }

    /**
     * 世界坐标转换为屏幕坐标（像素，左上角为原点）
     */
    public Vector3f worldToScreen(Vector3f world, Vector3f dest) {
        if (activeCamera == null || viewportWidth <= 0 || viewportHeight <= 0)
            return dest.set(0f, 0f, 0f);

        tempNear.set(world.x, world.y, world.z, 1f);
        viewProjection.transform(tempNear);
        if (tempNear.w != 0f)
            tempNear.div(tempNear.w);

        dest.set(
                (tempNear.x * 0.5f + 0.5f) * viewportWidth,
                (0.5f - tempNear.y * 0.5f) * viewportHeight,
                tempNear.z * 0.5f + 0.5f);
        return dest;
    }

    public int getViewportWidth() {
        return viewportWidth;
    }

    public int getViewportHeight() {
        return viewportHeight;
    }
}
