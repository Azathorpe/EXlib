package com.azathorpe.game.gameobj.components.base;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.gameobj.GameObject;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 定义物体的位置（局部变换）
 * <p>
 * position / rotation / scale 相对于最近的带 Transform 的父物体；
 * 没有父 Transform 时等同于世界坐标。
 */
public class Transform extends Component {
    public final Vector3f position = new Vector3f();   // 局部坐标
    public final Vector3f rotation = new Vector3f();   // 欧拉角/弧度
    public final Vector3f scale    = new Vector3f(1, 1, 1);

    private final Matrix4f worldPositionScratch = new Matrix4f();

    public Matrix4f getModel() {
        return getModel(new Matrix4f());
    }

    /**
     * 将包含父子层级的世界模型矩阵写入目标矩阵，避免每帧为每个物体分配新对象
     */
    public Matrix4f getModel(Matrix4f dest) {
        dest.identity();
        GameObject owner = getOwner();
        if (owner != null)
            applyAncestors(owner.getParent(), dest);
        applyLocal(dest);
        return dest;
    }

    /**
     * 世界坐标位置（考虑所有带 Transform 的祖先）
     */
    public Vector3f getWorldPosition(Vector3f dest) {
        getModel(worldPositionScratch);
        return worldPositionScratch.getTranslation(dest);
    }

    public Vector3f getWorldPosition() {
        return getWorldPosition(new Vector3f());
    }

    private static void applyAncestors(GameObject parent, Matrix4f dest) {
        if (parent == null)
            return;
        applyAncestors(parent.getParent(), dest);
        Transform parentTransform = parent.getComponentOrNull(Transform.class);
        if (parentTransform != null)
            parentTransform.applyLocal(dest);
    }

    private void applyLocal(Matrix4f dest) {
        dest.translate(position)
                .rotateXYZ(rotation)
                .scale(scale);
    }
}
