package com.azathorpe.game.gameobj.components;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Transform;
import org.joml.Vector3f;

/**
 * 摄像机跟随组件，挂在带 {@link Camera} 与 {@link Transform} 的物体上。
 * <p>
 * 支持目标偏移、平滑跟随、2D 死区与短时震动。由 CameraSystem 在每帧逻辑更新后统一驱动。
 */
public class CameraFollow extends Component {
    /**
     * 跟随目标；为 null 时不更新位置
     */
    public GameObject target;

    /**
     * 目标偏移（世界空间偏移）
     */
    public final Vector3f offset = new Vector3f();

    /**
     * 平滑时间，<= 0 表示立即跟随
     */
    public float smoothTime = 0f;

    /**
     * 2D 死区宽高（以摄像机当前位置为中心；<= 0 表示关闭）
     */
    public float deadZoneWidth = 0f;
    public float deadZoneHeight = 0f;

    private float shakeAmplitude;
    private float shakeDuration;
    private float shakeRemaining;
    private float shakeElapsed;
    private float shakeFrequency = 22f;

    private final Vector3f targetWorld = new Vector3f();
    private final Vector3f cameraWorld = new Vector3f();
    private final Vector3f basePosition = new Vector3f();
    private final Vector3f desired = new Vector3f();
    private final Vector3f finalPosition = new Vector3f();
    private boolean initialized = false;

    /**
     * 触发一次震动
     *
     * @param amplitude 最大偏移幅度（世界单位）
     * @param duration  持续时间（秒）
     */
    public void shake(float amplitude, float duration) {
        if (amplitude <= 0f || duration <= 0f)
            return;
        if (amplitude * duration >= shakeAmplitude * shakeRemaining) {
            shakeAmplitude = amplitude;
            shakeDuration = duration;
            shakeRemaining = duration;
            shakeElapsed = 0f;
        }
    }

    public void setShakeFrequency(float frequency) {
        this.shakeFrequency = frequency;
    }

    public boolean isShaking() {
        return shakeRemaining > 0f;
    }

    /**
     * 由 CameraSystem 调用
     */
    public void update(Camera camera, float deltaTime) {
        GameObject owner = getOwner();
        if (owner == null)
            return;
        Transform cameraTransform = owner.getComponentOrNull(Transform.class);
        if (cameraTransform == null)
            return;

        cameraTransform.getWorldPosition(cameraWorld);
        if (!initialized) {
            basePosition.set(cameraWorld);
            initialized = true;
        }

        if (target != null) {
            Transform targetTransform = target.getComponentOrNull(Transform.class);
            if (targetTransform != null) {
                targetTransform.getWorldPosition(targetWorld);
                desired.set(targetWorld).add(offset);

                // 2D 死区：目标仍在当前摄像机中心附近时保持不动
                if (deadZoneWidth > 0f) {
                    float dx = targetWorld.x - basePosition.x;
                    float half = deadZoneWidth * 0.5f;
                    if (Math.abs(dx) <= half)
                        desired.x = basePosition.x;
                    else
                        desired.x = targetWorld.x + offset.x - Math.signum(dx) * half;
                }
                if (deadZoneHeight > 0f) {
                    float dy = targetWorld.y - basePosition.y;
                    float half = deadZoneHeight * 0.5f;
                    if (Math.abs(dy) <= half)
                        desired.y = basePosition.y;
                    else
                        desired.y = targetWorld.y + offset.y - Math.signum(dy) * half;
                }

                if (smoothTime <= 0f || deltaTime <= 0f) {
                    basePosition.set(desired);
                } else {
                    float alpha = 1f - (float) Math.exp(-deltaTime / smoothTime);
                    basePosition.lerp(desired, alpha);
                }
            }
        }

        finalPosition.set(basePosition);
        if (shakeRemaining > 0f) {
            shakeRemaining -= Math.max(0f, deltaTime);
            shakeElapsed += Math.max(0f, deltaTime);
            float progress = shakeDuration > 0f ? Math.max(0f, shakeRemaining / shakeDuration) : 0f;
            float amp = shakeAmplitude * progress * progress;
            float phase = shakeElapsed * shakeFrequency;
            finalPosition.x += (float) Math.sin(phase) * amp;
            finalPosition.y += (float) Math.cos(phase * 1.37f) * amp * 0.7f;
            if (shakeRemaining <= 0f) {
                shakeRemaining = 0f;
                shakeAmplitude = 0f;
            }
        }
        cameraTransform.setWorldPosition(finalPosition);
    }
}
