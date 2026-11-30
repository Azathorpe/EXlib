package org.impl.azathorpe.pong.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.shader.FragmentShader;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.opengl.shader.VertexShader;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.FarbeN;
import org.joml.Vector4f;

import java.nio.file.Path;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;

public class MenuBar extends GameObject {
    float[] vertex = new float[]{
            // Upper Right
            0.3f, 0.15f, 0f,
            -0.3f, 0.15f, 0f,
            0.3f, -0.15f, 0f,
            // Down Left
            -0.3f, -0.15f, 0f,
            0.3f, -0.15f, 0f,
            -0.3f, 0.15f, 0f
    };

    float[] color = new float[]{
            0.583f, 0.771f, 0.014f,
            0.609f, 0.115f, 0.436f,
            0.327f, 0.483f, 0.844f,
            0.822f, 0.569f, 0.201f,
            0.435f, 0.602f, 0.223f,
            0.310f, 0.747f, 0.185f
    };

    float[] uv = new float[]{
            // 三角形 1
            1.0f, 1.0f,   // 右上
            0.0f, 1.0f,   // 左上
            1.0f, 0.0f,   // 右下
            // 三角形 2
            0.0f, 0.0f,   // 左下
            1.0f, 0.0f,   // 右下
            0.0f, 1.0f,   // 左上
    };

    public MenuBar() {
        this(new Farbe());
    }

    public MenuBar(Farbe farbe) {
        FarbeN normalize = farbe.normalize();
        for (int i = 0; i < color.length; i += 3) {
            color[i] = normalize.r;
            color[i + 1] = normalize.g;
            color[i + 2] = normalize.b;
        }

        this.addComponent(new Mesh(
                vertex.length / 3,
                new VBO(
                        GL_ARRAY_BUFFER, vertex, GL_STATIC_DRAW,
                        new VertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0)
                ),
                new VBO(
                        GL_ARRAY_BUFFER, color, GL_STATIC_DRAW,
                        new VertexAttribPointer(1, 3, GL_FLOAT, false, 0, 0)
                ),
                new VBO(
                        GL_ARRAY_BUFFER, uv, GL_STATIC_DRAW,
                        new VertexAttribPointer(2, 2, GL_FLOAT, false, 0, 0)
                )
        ));

        this.addComponent(new Material(
                new Program(
                        new VertexShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/java/org/impl/azathorpe/pong/resources/vertex.GLSL")),
                        new FragmentShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/java/org/impl/azathorpe/pong/resources/frag.GLSL"))
                )
        ));

        this.addComponent(new Transform());
    }
}
