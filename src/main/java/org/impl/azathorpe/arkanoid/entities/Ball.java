package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.MeshFactory;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.ProgramCache;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.Pal;
import org.impl.azathorpe.arkanoid.scene.GameScene;
import org.joml.Vector3f;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class Ball extends GameObject {
    // 共享几何体与着色器程序
    private static final Geometry QUAD = MeshFactory.quad();
    private static final Program PROGRAM = ProgramCache.getOrCreate(
            "VertexShader/MainVertexShader.GLSL",
            "FragmentShader/MainFragmentShader.GLSL");

    // 固定初始方向，保证确定性
    private final Vector3f direction = new Vector3f(0.3f, 0.85f, 0f);
    private float ballSpeed = 0.03f;
    private float radius;
    private Farbe color;

    private static final float maxSpeed = 0.1f;
    private static final float minSpeed = 0.01f;

    public boolean freeze = false;

    /**
     * 生成球体顶点位置数组（每顶点 3 float）
     */
    public static float[] generatePositions(float radius, int stacks, int slices) {
        List<Float> out = new ArrayList<>();
        for (int i = 0; i <= stacks; i++) {
            float phi = (float) (-Math.PI / 2 + Math.PI * i / stacks);
            float y = (float) Math.sin(phi);
            float rCosPhi = (float) Math.cos(phi);
            for (int j = 0; j <= slices; j++) {
                float theta = (float) (2 * Math.PI * j / slices);
                float x = rCosPhi * (float) Math.cos(theta);
                float z = rCosPhi * (float) Math.sin(theta);
                // 位置
                out.add(x * radius);
                out.add(y * radius);
                out.add(z * radius);
            }
        }
        // 索引展开成三角形列表（非索引绘制）
        float[] grid = toArray(out);
        List<Float> tris = new ArrayList<>();
        int row = slices + 1;
        for (int i = 0; i < stacks; i++) {
            for (int j = 0; j < slices; j++) {
                int a = (i * row + j) * 3;
                int b = (i * row + j + 1) * 3;
                int c = ((i + 1) * row + j) * 3;
                int d = ((i + 1) * row + j + 1) * 3;
                // 三角形 1: a, c, b
                addVec(tris, grid, a);
                addVec(tris, grid, c);
                addVec(tris, grid, b);
                // 三角形 2: b, c, d
                addVec(tris, grid, b);
                addVec(tris, grid, c);
                addVec(tris, grid, d);
            }
        }
        return toArray(tris);
    }

    private static void addVec(List<Float> list, float[] src, int idx) {
        list.add(src[idx]);
        list.add(src[idx + 1]);
        list.add(src[idx + 2]);
    }

    private static float[] toArray(List<Float> l) {
        float[] a = new float[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }

    public Ball() {
        this(0.02f, 16, 16, Pal.BLUE);
    }

    public Ball(float radius, int stacks, int slices, Farbe color) {
        this.radius = radius;
        this.color = color;
        this.addComponent(new Mesh(QUAD));
        this.addComponent(new Material(PROGRAM, color));

        // 单位四边形按半径缩放，保持原有球体半径视觉大小
        Transform transform = new Transform();
        transform.scale.set(radius * 2f, radius * 2f, 1f);
        this.addComponent(transform);

        this.addComponent(new UpdateComponent() {
            @Override
            public void input(Game game) {
                // 如果暂停渲染时...
                if (freeze)
                    return;
                GameObject owner = getOwner();

                Vector3f pos = owner.getComponent(Transform.class).position;
                // 原每帧移动 direction * ballSpeed，换算为每秒 60 倍
                float step = ballSpeed * 60f * game.getDeltaTime();
                pos.x += direction.x * step;
                pos.y += direction.y * step;

                // 上下边界反弹（可视区 y ∈ [-1, 1]，球半径 0.2 已烘焙进顶点）
                float bound = 1.0f - radius;   // 需要知道球的半径
                if (pos.y > bound) {
                    pos.y = bound;
                    direction.y = -direction.y;
                }
//                if (pos.y < -bound) {
//                    pos.y = -bound;
//                    direction.y = -direction.y;
//                }
                // 左右边界得分/重置（或反弹）
                if (pos.x > 1.0f || pos.x < -1.0f)
                    direction.x = -direction.x;

                // 掉出底部：交给场景处理生命值与重新发球
                if (pos.y < -1.15f) {
                    if (getRoot() instanceof Game root && root.getCurrentScene() instanceof GameScene scene)
                        scene.onBallLost(Ball.this);
                }
            }
        });

        this.addComponent(new BoxCollider2D() {
            @Override
            public void onEnterCollider2D(BoxCollider2D other, float normalX, float normalY, float hitTime) {
                if (!(other.getOwner() instanceof Paddle) && !(other.getOwner() instanceof Block))
                    return;

                // normal 从对方指向自身，沿法线方向反弹
                if (Math.abs(normalX) >= Math.abs(normalY) && normalX != 0f) {
                    direction.x = normalX > 0f ? Math.abs(direction.x) : -Math.abs(direction.x);
                } else if (normalY != 0f) {
                    direction.y = normalY > 0f ? Math.abs(direction.y) : -Math.abs(direction.y);
                }

                if (other.getOwner() instanceof Paddle) {
                    ballSpeed += 0.001f;
                    if (getRoot() instanceof Game game)
                        game.getAudioSystem().playSceneSound(game.getCurrentScene(),
                                "sounds/huh.mp3", 0.5f, 0.8f);
                }
            }
        });

        this.getComponent(BoxCollider2D.class).halfWidth = 0.01f;
        this.getComponent(BoxCollider2D.class).halfHeight = 0.01f;

    }

    public void setBallSpeed(float speed) {
        this.ballSpeed = Math.clamp(speed, minSpeed, maxSpeed);
    }

    public void addBallSpeed(float speed) {
        this.ballSpeed = Math.clamp(ballSpeed + speed, minSpeed, maxSpeed);
    }

    public void mulBallSpeed(float speed) {
        this.ballSpeed = Math.clamp(ballSpeed * speed, minSpeed, maxSpeed);
    }

    public float getBallSpeed() {
        return ballSpeed;
    }

    public float getRadius() {
        return radius;
    }

    public Vector3f getDirection() {
        return direction;
    }

    public Farbe getColor() {
        return color;
    }

    /**
     * 复制当前球并在相同位置按给定角度分裂出新球（用于 MULTI_BALL 道具）
     */
    public Ball spawnSplit(Game game, float angleRadians) {
        if (game == null || game.getCurrentScene() == null)
            return null;
        Ball extra = new Ball(radius, 16, 16, color);
        extra.ballSpeed = this.ballSpeed;
        extra.direction.set(this.direction).rotateZ(angleRadians);
        extra.setParent(game);
        Transform src = getComponent(Transform.class);
        Transform dst = extra.getComponent(Transform.class);
        dst.position.set(src.position);
        dst.scale.set(src.scale);
        game.getCurrentScene().addGameObject(extra);
        return extra;
    }
}
