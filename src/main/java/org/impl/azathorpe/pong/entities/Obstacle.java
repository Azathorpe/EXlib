package org.impl.azathorpe.pong.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.GeometryCache;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexFormat;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.ProgramCache;
import com.azathorpe.game.opengl.shader.Texture;

import java.util.Random;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;

public class Obstacle extends GameObject {
    private static final Program PROGRAM = ProgramCache.getOrCreate(
            "shaders/vertex_v2.GLSL",
            "shaders/frag.GLSL");

    private static final Geometry OBSTACLE_GEOMETRY = GeometryCache.getOrCreate("pong:obstacle", () -> {
        float[] vertex = {
                -1.0f, -1.0f, 0.0f,
                1.0f, -1.0f, 0.0f,
                -1.0f, 1.0f, 0.0f,

                1.0f, 1.0f, 0.0f,
                1.0f, -1.0f, 0.0f,
                -1.0f, 1.0f, 0.0f
        };

        float[] uv = {
                // 三角形 1：左下、右下、左上
                0.0f, 0.0f,
                1.0f, 0.0f,
                0.0f, 1.0f,
                // 三角形 2：右上、右下、左上
                1.0f, 1.0f,
                1.0f, 0.0f,
                0.0f, 1.0f
        };

        return new Geometry(6,
                new VBO(GL_ARRAY_BUFFER, vertex, GL_STATIC_DRAW, VertexFormat.position3()),
                new VBO(GL_ARRAY_BUFFER, uv, GL_STATIC_DRAW, VertexFormat.texCoord2()));
    });

    Random rand = new Random();

    public Obstacle() {
        this.addComponent(new Mesh(OBSTACLE_GEOMETRY));
        this.addComponent(new Material(PROGRAM, new Texture("img/brick.png")));

        float randOfX = rand.nextFloat(0.2f), randOfY = rand.nextFloat(0.1f);
        float randOfPX = rand.nextFloat(2.0f) - 1.0f, randOfPY = rand.nextFloat(2.0f) - 1.0f;

        Transform transform = new Transform(){{
            scale.set(randOfX,randOfY, 0f);
            position.set(randOfPX, randOfPY, 0f);
        }};
        this.addComponent(transform);

        this.addComponent(new BoxCollider2D() {{
            halfWidth = randOfX;
            halfHeight = randOfY;
        }});
    }
}
