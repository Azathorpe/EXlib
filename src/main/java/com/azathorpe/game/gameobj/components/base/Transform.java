package com.azathorpe.game.gameobj.components.base;

import com.azathorpe.game.gameobj.Component;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 定义物体的位置
 */
public class Transform extends Component {
    public final Vector3f position = new Vector3f();   // 世界坐标，逻辑直接用
    public final Vector3f rotation = new Vector3f();   // 欧拉角/弧度
    public final Vector3f scale    = new Vector3f(1, 1, 1);

    public Matrix4f getModel() {
        return getModel(new Matrix4f());
    }

    /**
     * 将模型矩阵写入目标矩阵，避免每帧为每个物体分配新对象
     */
    public Matrix4f getModel(Matrix4f dest) {
        return dest.identity()
                .translate(position)
                .rotateXYZ(rotation)
                .scale(scale);
    }
}
