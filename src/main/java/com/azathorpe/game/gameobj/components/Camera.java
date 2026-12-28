package com.azathorpe.game.gameobj.components;

import com.azathorpe.game.gameobj.Component;
import org.joml.Vector3f;

/**
 * 摄像机组件
 * <p>
 * 只保存摄像机配置；摄像机姿态由所属 GameObject 的 {@link Transform} 驱动，
 * 运行时矩阵由 {@code CameraSystem} 统一计算与缓存。
 */
public class Camera extends Component {
    public enum ProjectionType {
        ORTHOGRAPHIC,
        PERSPECTIVE
    }

    ProjectionType projectionType = ProjectionType.ORTHOGRAPHIC;

    // 自动宽高比正交：世界空间可视区域半高
    private float orthographicSize = 1f;
    // 固定正交范围
    private boolean explicitOrthoBounds = false;
    private float left = -1f, right = 1f, bottom = -1f, top = 1f;
    private float orthoNear = -1f, orthoFar = 1f;

    // 透视参数（fovY 使用弧度）
    private float fovY = (float) Math.toRadians(60.0);
    private float near = 0.1f, far = 100f;

    // 2D 正交缩放
    private float zoom = 1f;

    // 多摄像机时的优先级，数值越大越优先
    private int priority = 0;
    private boolean enabled = true;

    // 归一化视口（0..1，原点在左下角）
    float viewportX = 0f, viewportY = 0f, viewportWidth = 1f, viewportHeight = 1f;
    // 渲染层掩码，默认所有层
    int renderMask = -1;

    // 3D 可选 lookAt 覆盖（默认使用 Transform 的旋转）
    private boolean useLookAt = false;
    private final Vector3f lookAtTarget = new Vector3f();
    private final Vector3f lookAtUp = new Vector3f(0f, 1f, 0f);

    /**
     * 设为自动宽高比正交摄像机
     *
     * @param halfHeight 可视区域世界空间半高
     */
    public Camera setOrthographicSize(float halfHeight) {
        this.projectionType = ProjectionType.ORTHOGRAPHIC;
        this.explicitOrthoBounds = false;
        this.orthographicSize = halfHeight;
        return this;
    }

    /**
     * 设为固定范围正交摄像机
     */
    public Camera setOrthographicBounds(float left, float right,
                                        float bottom, float top,
                                        float near, float far) {
        this.projectionType = ProjectionType.ORTHOGRAPHIC;
        this.explicitOrthoBounds = true;
        this.left = left;
        this.right = right;
        this.bottom = bottom;
        this.top = top;
        this.orthoNear = near;
        this.orthoFar = far;
        return this;
    }

    /**
     * 设为透视摄像机，宽高比由 CameraSystem 根据视口自动计算
     *
     * @param fovY 垂直视场角（弧度）
     */
    public Camera setPerspective(float fovY, float near, float far) {
        this.projectionType = ProjectionType.PERSPECTIVE;
        this.fovY = fovY;
        this.near = near;
        this.far = far;
        return this;
    }

    public Camera setZoom(float zoom) {
        this.zoom = zoom;
        return this;
    }

    public Camera setPriority(int priority) {
        this.priority = priority;
        return this;
    }

    public Camera setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * 3D 透视摄像机直接看向目标点，忽略 Transform 旋转
     */
    public Camera lookAt(Vector3f target, Vector3f up) {
        this.lookAtTarget.set(target);
        this.lookAtUp.set(up);
        this.useLookAt = true;
        return this;
    }

    /**
     * 取消 lookAt 覆盖，恢复使用 Transform 旋转
     */
    public Camera clearLookAt() {
        this.useLookAt = false;
        return this;
    }

    public ProjectionType getProjectionType() {
        return projectionType;
    }

    public float getOrthographicSize() {
        return orthographicSize;
    }

    public boolean hasExplicitOrthoBounds() {
        return explicitOrthoBounds;
    }

    public float getLeft() {
        return left;
    }

    public float getRight() {
        return right;
    }

    public float getBottom() {
        return bottom;
    }

    public float getTop() {
        return top;
    }

    public float getOrthoNear() {
        return orthoNear;
    }

    public float getOrthoFar() {
        return orthoFar;
    }

    public float getFovY() {
        return fovY;
    }

    public float getNear() {
        return near;
    }

    public float getFar() {
        return far;
    }

    public float getZoom() {
        return zoom;
    }

    public int getPriority() {
        return priority;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置归一化视口区域（原点在左下角，0..1）
     */
    public Camera setViewport(float x, float y, float width, float height) {
        if (width <= 0f || height <= 0f)
            throw new IllegalArgumentException("Viewport width/height must be positive");
        this.viewportX = x;
        this.viewportY = y;
        this.viewportWidth = width;
        this.viewportHeight = height;
        return this;
    }

    public Camera setViewportFull() {
        return setViewport(0f, 0f, 1f, 1f);
    }

    public float getViewportX() { return viewportX; }
    public float getViewportY() { return viewportY; }
    public float getViewportWidth() { return viewportWidth; }
    public float getViewportHeight() { return viewportHeight; }

    /**
     * 设置渲染层掩码（位掩码，与 GameObject.renderLayer 按位与非零才渲染）
     */
    public Camera setRenderMask(int renderMask) {
        this.renderMask = renderMask;
        return this;
    }

    public int getRenderMask() {
        return renderMask;
    }

    public boolean isUseLookAt() {
        return useLookAt;
    }

    public Vector3f getLookAtTarget() {
        return lookAtTarget;
    }

    public Vector3f getLookAtUp() {
        return lookAtUp;
    }
}
