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
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 摄像机系统
 * <p>
 * 负责扫描场景中的 Camera 组件、按优先级维护活动摄像机列表、计算每台摄像机矩阵、
 * 视口区域、视锥平面缓存与坐标转换。派生矩阵只在系统内部维护，外部通过复制接口读取。
 */
public class CameraSystem {
    private static final Comparator<Camera> PRIORITY_COMPARATOR =
            Comparator.comparingInt(Camera::getPriority).reversed();

    private static class CameraState {
        final Matrix4f view = new Matrix4f();
        final Matrix4f projection = new Matrix4f();
        final Matrix4f viewProjection = new Matrix4f();
        // 6 个视锥平面，每个平面 4 个分量 (nx, ny, nz, d)
        final float[] frustumPlanes = new float[24];
        // 摄像机世界姿态（供音频监听器等系统读取）
        final Vector3f worldPosition = new Vector3f();
        final Quaternionf worldRotation = new Quaternionf();
    }

    private final List<Camera> cameras = new ArrayList<>();
    private final List<Camera> activeCamerasView = Collections.unmodifiableList(cameras);
    private final Map<Camera, CameraState> cameraStates = new IdentityHashMap<>();
    private Camera activeCamera;

    private final Matrix4f view = new Matrix4f();
    private final Matrix4f projection = new Matrix4f();
    private final Matrix4f viewProjection = new Matrix4f();
    private final Matrix4f cameraWorldMatrix = new Matrix4f();
    private final Vector3f cameraWorldPosition = new Vector3f();
    private final Vector3f cameraWorldRotation = new Vector3f();
    private final Quaternionf cameraWorldRotationQuat = new Quaternionf();

    // 临时对象，避免坐标转换/视锥提取时每帧分配
    private final Matrix4f inverseViewProjection = new Matrix4f();
    private final Matrix4f tempModel = new Matrix4f();
    private final Vector4f tempNear = new Vector4f();
    private final Vector4f tempFar = new Vector4f();
    private final Vector4f row0 = new Vector4f();
    private final Vector4f row1 = new Vector4f();
    private final Vector4f row2 = new Vector4f();
    private final Vector4f row3 = new Vector4f();
    private final Vector3f tempRayOrigin = new Vector3f();
    private final Vector3f tempRayDirection = new Vector3f();

    // 逻辑窗口尺寸（用于屏幕坐标转换与宽高比计算）
    private int viewportWidth = 800;
    private int viewportHeight = 600;
    // 帧缓冲像素尺寸（用于 glViewport/glScissor，HiDPI 下可能大于逻辑窗口尺寸）
    private int framebufferWidth = 800;
    private int framebufferHeight = 600;
    private boolean framebufferExplicit = false;

    /**
     * 设置逻辑窗口尺寸，并立即刷新所有摄像机投影
     * <p>
     * 若尚未显式设置过帧缓冲尺寸（无窗口环境/单元测试），帧缓冲尺寸会同步跟随。
     */
    public void setViewportSize(int width, int height) {
        if (width <= 0 || height <= 0)
            return;
        this.viewportWidth = width;
        this.viewportHeight = height;
        if (!framebufferExplicit) {
            this.framebufferWidth = width;
            this.framebufferHeight = height;
        }
        recalculateAll();
    }

    /**
     * 设置实际帧缓冲像素尺寸（HiDPI/缩放屏下由 GLFW framebuffer 回调提供）
     */
    public void setFramebufferSize(int width, int height) {
        if (width <= 0 || height <= 0)
            return;
        this.framebufferWidth = width;
        this.framebufferHeight = height;
        this.framebufferExplicit = true;
        recalculateAll();
    }

    private void recalculateAll() {
        for (Camera camera : cameras) {
            if (camera.getOwner() != null && camera.getOwner().getComponentOrNull(Transform.class) != null)
                recalculate(camera);
        }
        syncActiveMatrices();
    }

    /**
     * 扫描场景摄像机并更新所有摄像机矩阵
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
        // 优先级高者排在前面；相同优先级保持场景顺序
        cameras.sort(PRIORITY_COMPARATOR);

        // 清理已不存在的摄像机状态
        cameraStates.keySet().removeIf(camera -> !cameras.contains(camera));

        for (Camera camera : cameras)
            recalculate(camera);

        activeCamera = cameras.isEmpty() ? null : cameras.get(0);
        syncActiveMatrices();
    }

    private void syncActiveMatrices() {
        if (activeCamera == null) {
            view.identity();
            projection.identity();
            viewProjection.identity();
            return;
        }
        CameraState state = cameraStates.get(activeCamera);
        if (state == null)
            return;
        view.set(state.view);
        projection.set(state.projection);
        viewProjection.set(state.viewProjection);
    }

    /**
     * 清空摄像机状态（场景销毁时调用）
     */
    public void clear() {
        cameras.clear();
        cameraStates.clear();
        activeCamera = null;
        view.identity();
        projection.identity();
        viewProjection.identity();
    }

    private CameraState stateOf(Camera camera) {
        CameraState state = cameraStates.get(camera);
        if (state == null) {
            state = new CameraState();
            cameraStates.put(camera, state);
        }
        return state;
    }

    private void recalculate(Camera camera) {
        CameraState state = stateOf(camera);
        Transform transform = camera.getOwner().getComponent(Transform.class);
        // 摄像机姿态也支持父子层级：先求世界变换
        transform.getModel(cameraWorldMatrix);
        cameraWorldMatrix.getTranslation(cameraWorldPosition);
        cameraWorldMatrix.getNormalizedRotation(cameraWorldRotationQuat)
                .getEulerAnglesXYZ(cameraWorldRotation);

        if (camera.getProjectionType() == Camera.ProjectionType.ORTHOGRAPHIC) {
            float zoom = camera.getZoom();
            state.view.identity()
                    .scale(zoom, zoom, 1f)
                    .rotateZ(-cameraWorldRotation.z)
                    .translate(-cameraWorldPosition.x, -cameraWorldPosition.y, -cameraWorldPosition.z);

            if (camera.hasExplicitOrthoBounds()) {
                state.projection.identity().ortho(
                        camera.getLeft(), camera.getRight(),
                        camera.getBottom(), camera.getTop(),
                        camera.getOrthoNear(), camera.getOrthoFar());
            } else {
                float aspect = aspect(camera);
                float halfHeight = camera.getOrthographicSize();
                float halfWidth = halfHeight * aspect;
                state.projection.identity().ortho(
                        -halfWidth, halfWidth,
                        -halfHeight, halfHeight,
                        -1f, 1f);
            }
        } else {
            if (camera.isUseLookAt()) {
                // JOML 的 lookAt 不会重置已有矩阵，必须先回到单位矩阵
                state.view.identity().lookAt(cameraWorldPosition, camera.getLookAtTarget(), camera.getLookAtUp());
                // lookAt 时相机世界朝向由实际视图矩阵反算，保证 forward/up 与音频监听器朝向一致
                state.view.getNormalizedRotation(cameraWorldRotationQuat).invert();
            } else {
                tempModel.identity()
                        .translate(cameraWorldPosition)
                        .rotateXYZ(cameraWorldRotation);
                state.view.set(tempModel).invert();
            }
            state.projection.identity().perspective(
                    camera.getFovY(), aspect(camera),
                    camera.getNear(), camera.getFar());
        }

        state.viewProjection.set(state.projection).mul(state.view);
        state.worldPosition.set(cameraWorldPosition);
        state.worldRotation.set(cameraWorldRotationQuat);
        extractFrustumPlanes(state);
    }

    private void extractFrustumPlanes(CameraState state) {
        Matrix4f vp = state.viewProjection;
        vp.getRow(0, row0);
        vp.getRow(1, row1);
        vp.getRow(2, row2);
        vp.getRow(3, row3);
        float[] p = state.frustumPlanes;
        // left, right, bottom, top, near, far
        setPlane(p, 0, row3.x + row0.x, row3.y + row0.y, row3.z + row0.z, row3.w + row0.w);
        setPlane(p, 1, row3.x - row0.x, row3.y - row0.y, row3.z - row0.z, row3.w - row0.w);
        setPlane(p, 2, row3.x + row1.x, row3.y + row1.y, row3.z + row1.z, row3.w + row1.w);
        setPlane(p, 3, row3.x - row1.x, row3.y - row1.y, row3.z - row1.z, row3.w - row1.w);
        setPlane(p, 4, row3.x + row2.x, row3.y + row2.y, row3.z + row2.z, row3.w + row2.w);
        setPlane(p, 5, row3.x - row2.x, row3.y - row2.y, row3.z - row2.z, row3.w - row2.w);
    }

    private static void setPlane(float[] planes, int planeIndex,
                                 float nx, float ny, float nz, float d) {
        int i = planeIndex * 4;
        planes[i] = nx;
        planes[i + 1] = ny;
        planes[i + 2] = nz;
        planes[i + 3] = d;
    }

    /**
     * 计算指定摄像机实际渲染视口的宽高比（基于帧缓冲像素与归一化视口）
     */
    private float aspect(Camera camera) {
        float cameraPixelWidth = framebufferWidth * camera.getViewportWidth();
        float cameraPixelHeight = framebufferHeight * camera.getViewportHeight();
        if (cameraPixelWidth > 0f && cameraPixelHeight > 0f)
            return cameraPixelWidth / cameraPixelHeight;
        return (float) viewportWidth / (float) viewportHeight;
    }

    public Camera getActiveCamera() {
        return activeCamera;
    }

    /**
     * 读取当前活动摄像机的世界坐标
     */
    public Vector3f getActiveCameraPosition(Vector3f dest) {
        CameraState state = activeCamera != null ? cameraStates.get(activeCamera) : null;
        if (state == null)
            return dest.set(0f, 0f, 0f);
        return dest.set(state.worldPosition);
    }

    /**
     * 读取当前活动摄像机的世界前方向
     */
    public Vector3f getActiveCameraForward(Vector3f dest) {
        CameraState state = activeCamera != null ? cameraStates.get(activeCamera) : null;
        dest.set(0f, 0f, -1f);
        if (state != null)
            state.worldRotation.transform(dest);
        return dest;
    }

    /**
     * 读取当前活动摄像机的世界上方向
     */
    public Vector3f getActiveCameraUp(Vector3f dest) {
        CameraState state = activeCamera != null ? cameraStates.get(activeCamera) : null;
        dest.set(0f, 1f, 0f);
        if (state != null)
            state.worldRotation.transform(dest);
        return dest;
    }

    /**
     * 读取指定摄像机的世界坐标
     */
    public Vector3f getCameraPosition(Camera camera, Vector3f dest) {
        CameraState state = camera != null ? cameraStates.get(camera) : null;
        if (state == null)
            return dest.set(0f, 0f, 0f);
        return dest.set(state.worldPosition);
    }

    /**
     * 当前所有启用的摄像机（按优先级从高到低）
     */
    public List<Camera> getActiveCameras() {
        return activeCamerasView;
    }

    public Matrix4f getViewProjection(Matrix4f dest) {
        return dest.set(viewProjection);
    }

    public Matrix4f getViewProjection(Camera camera, Matrix4f dest) {
        CameraState state = cameraStates.get(camera);
        if (state == null)
            return dest.identity();
        return dest.set(state.viewProjection);
    }

    public Matrix4f getView(Matrix4f dest) {
        return dest.set(view);
    }

    public Matrix4f getProjection(Matrix4f dest) {
        return dest.set(projection);
    }

    /**
     * 使用缓存的视锥平面判断 AABB 是否可见
     */
    public boolean isBoxVisible(Camera camera,
                                float minX, float minY, float minZ,
                                float maxX, float maxY, float maxZ) {
        CameraState state = cameraStates.get(camera);
        if (state == null)
            return false;
        float[] p = state.frustumPlanes;
        for (int i = 0; i < 6; i++) {
            int o = i * 4;
            float nx = p[o], ny = p[o + 1], nz = p[o + 2], d = p[o + 3];
            float px = nx >= 0f ? maxX : minX;
            float py = ny >= 0f ? maxY : minY;
            float pz = nz >= 0f ? maxZ : minZ;
            if (nx * px + ny * py + nz * pz + d < 0f)
                return false;
        }
        return true;
    }

    /**
     * 屏幕坐标转换为世界 z=0 平面上的点
     */
    public Vector3f screenToWorld(double screenX, double screenY) {
        return screenToWorld(screenX, screenY, 0f, new Vector3f());
    }

    /**
     * 屏幕坐标转换为指定 z 平面上的世界坐标点（考虑活动摄像机归一化视口）
     */
    public Vector3f screenToWorld(double screenX, double screenY, float planeZ, Vector3f dest) {
        if (!computeScreenRay(screenX, screenY, tempRayOrigin, tempRayDirection))
            return dest.set(0f, 0f, planeZ);

        if (Math.abs(tempRayDirection.z) > 1e-6f) {
            float t = (planeZ - tempRayOrigin.z) / tempRayDirection.z;
            dest.set(tempRayOrigin.x + tempRayDirection.x * t,
                    tempRayOrigin.y + tempRayDirection.y * t,
                    planeZ);
        } else {
            dest.set(tempRayOrigin.x, tempRayOrigin.y, planeZ);
        }
        return dest;
    }

    /**
     * 根据屏幕坐标构建世界空间射线（不分配临时对象）
     * <p>
     * 原点位于近裁剪平面上的对应点，方向已归一化，可用于地面/高度层拾取与射线求交。
     *
     * @param screenX 屏幕 x（逻辑窗口坐标，左上角为原点）
     * @param screenY 屏幕 y
     * @param origin  输出射线原点
     * @param direction 输出归一化射线方向
     * @return 是否存在可用的活动摄像机
     */
    public boolean screenRay(double screenX, double screenY, Vector3f origin, Vector3f direction) {
        return computeScreenRay(screenX, screenY, origin, direction);
    }

    /**
     * 屏幕坐标转换为水平平面 y = planeY 上的世界坐标点（用于 3D 地面/高度层拾取）
     * <p>
     * 当射线与平面几乎平行时，返回射线原点在目标高度层上的投影。
     */
    public Vector3f screenToWorldOnPlaneY(double screenX, double screenY, float planeY, Vector3f dest) {
        if (!computeScreenRay(screenX, screenY, tempRayOrigin, tempRayDirection))
            return dest.set(0f, planeY, 0f);

        if (Math.abs(tempRayDirection.y) > 1e-6f) {
            float t = (planeY - tempRayOrigin.y) / tempRayDirection.y;
            dest.set(tempRayOrigin.x + tempRayDirection.x * t,
                    planeY,
                    tempRayOrigin.z + tempRayDirection.z * t);
        } else {
            dest.set(tempRayOrigin.x, planeY, tempRayOrigin.z);
        }
        return dest;
    }

    /**
     * 将屏幕坐标转换为世界空间射线，写入调用方提供的 origin 与 dir
     *
     * @return 是否成功；无活动摄像机时写入原点 (0,0,0)、方向 (0,0,-1) 并返回 false
     */
    private boolean computeScreenRay(double screenX, double screenY, Vector3f origin, Vector3f dir) {
        origin.set(0f, 0f, 0f);
        dir.set(0f, 0f, -1f);
        if (activeCamera == null || viewportWidth <= 0 || viewportHeight <= 0)
            return false;

        float ndcX;
        float ndcY;
        float vpX = activeCamera.getViewportX() * viewportWidth;
        float vpY = activeCamera.getViewportY() * viewportHeight;
        float vpW = activeCamera.getViewportWidth() * viewportWidth;
        float vpH = activeCamera.getViewportHeight() * viewportHeight;
        if (vpW > 0f && vpH > 0f) {
            double localX = screenX - vpX;
            double localY = (viewportHeight - screenY) - vpY;
            ndcX = (float) (localX / vpW) * 2f - 1f;
            ndcY = (float) (localY / vpH) * 2f - 1f;
        } else {
            ndcX = (float) (screenX / viewportWidth) * 2f - 1f;
            ndcY = 1f - (float) (screenY / viewportHeight) * 2f;
        }

        inverseViewProjection.set(viewProjection).invert();

        tempNear.set(ndcX, ndcY, -1f, 1f);
        inverseViewProjection.transform(tempNear);
        if (tempNear.w != 0f)
            tempNear.div(tempNear.w);

        tempFar.set(ndcX, ndcY, 1f, 1f);
        inverseViewProjection.transform(tempFar);
        if (tempFar.w != 0f)
            tempFar.div(tempFar.w);

        origin.set(tempNear.x, tempNear.y, tempNear.z);
        dir.set(tempFar.x - tempNear.x, tempFar.y - tempNear.y, tempFar.z - tempNear.z);
        if (dir.lengthSquared() > 1e-12f)
            dir.normalize();
        else
            dir.set(0f, 0f, -1f);
        return true;
    }

    /**
     * 世界坐标转换为屏幕坐标（像素，左上角为原点，考虑活动摄像机归一化视口）
     */
    public Vector3f worldToScreen(Vector3f world, Vector3f dest) {
        if (activeCamera == null || viewportWidth <= 0 || viewportHeight <= 0)
            return dest.set(0f, 0f, 0f);

        tempNear.set(world.x, world.y, world.z, 1f);
        viewProjection.transform(tempNear);
        if (tempNear.w != 0f)
            tempNear.div(tempNear.w);

        float vpX = activeCamera.getViewportX() * viewportWidth;
        float vpY = activeCamera.getViewportY() * viewportHeight;
        float vpW = activeCamera.getViewportWidth() * viewportWidth;
        float vpH = activeCamera.getViewportHeight() * viewportHeight;
        dest.set(
                vpX + (tempNear.x * 0.5f + 0.5f) * vpW,
                viewportHeight - vpY - (tempNear.y * 0.5f + 0.5f) * vpH,
                tempNear.z * 0.5f + 0.5f);
        return dest;
    }

    public int getViewportWidth() {
        return viewportWidth;
    }

    public int getViewportHeight() {
        return viewportHeight;
    }

    public int getFramebufferWidth() {
        return framebufferWidth;
    }

    public int getFramebufferHeight() {
        return framebufferHeight;
    }
}
