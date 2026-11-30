package com.azathorpe;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.manage.game.Camera;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.game.opengl.VAO;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.shader.FragmentShader;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.opengl.shader.VertexShader;
import com.azathorpe.utils.io.ObjectLoader;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.*;
import org.lwjgl.glfw.*;
import org.lwjgl.opengl.*;
import org.lwjgl.system.*;


import java.nio.*;
import java.nio.file.Path;

import static org.lwjgl.glfw.Callbacks.*;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL15C.glBufferData;
import static org.lwjgl.opengl.GL15C.glGenBuffers;
import static org.lwjgl.opengl.GL20C.glGetUniformLocation;
import static org.lwjgl.opengl.GL20C.glUniformMatrix4fv;
import static org.lwjgl.opengl.GL20C.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30C.glGenVertexArrays;
import static org.lwjgl.system.MemoryStack.*;
import static org.lwjgl.system.MemoryUtil.*;

public class Main extends Game {
    @Override
    protected void init() {
        getWindow().enableDepthTest = true;
//        getSceneManager().setScene(new TestScene(this));
    }

    class TestScene extends Scene {
        public TestScene(Game game) {
            super(game);
            int height = getWindow().WINDOW_HEIGHT;
            int width = getWindow().WINDOW_WIDTH;
            this.setCamera(new Camera() {{
                Matrix4f projection = new Matrix4f();
                projection.perspective((float) Math.toRadians(45.0f), (float) width / height, 0.1f, 100.0f);
                setProjection(projection);

                Matrix4f view = new Matrix4f();
                view.lookAt(
                        new Vector3f(4, 3, 3),
                        new Vector3f(0, 0, 0),
                        new Vector3f(0, 1, 0)
                );
                setView(view);
            }});
        }

        @Override
        public void putGameObject(Game game) {
            ObjectLoader.ObjModel objModel = ObjectLoader.loadObject("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/monkey.obj");

            GameObject model = new GameObject();
            model.setParent(game);
            model.addComponent(new Mesh(
                    objModel.getVertexCount(),
                    new VBO(GL_ARRAY_BUFFER, objModel.getVerticesArray(), GL_STATIC_DRAW,
                            new VertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0)
                    ),
                    new VBO(GL_ARRAY_BUFFER, objModel.getUvsArray(), GL_STATIC_DRAW,
                            new VertexAttribPointer(1, 2, GL_FLOAT, false, 0, 0)
                    )
            ));
            model.addComponent(new Material(
                    new Program(
                            new VertexShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/java/org/impl/azathorpe/pong/resources/vertex_v2.GLSL")),
                            new FragmentShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/java/org/impl/azathorpe/pong/resources/frag.GLSL"))
                    ),
//                    new Texture("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/quit.png")
                    new Texture()
            ));

            model.addComponent(new Transform(), Transform.class).scale.set(1, 1, 1);

            model.addComponent(new BoxCollider2D() {
                {
                    this.halfHeight = 0.1f;
                    this.halfWidth = 0.1f;
                }
            });

            addGameObject(model);

            GameObject uper = new GameObject();
            uper.setParent(game);

            final float[] yaw = {0f};
            float radius = 5f;
            Vector3f target = new Vector3f(0, 0, 0);
            float speed = 5.0f; // 弧度/秒
            // 每帧
            float dt = 0.016f; // 或真实帧间隔

            uper.addComponent(new UpdateComponent() {
                @Override
                public void input(long window) {
                    Camera camera = ((Game) uper.getRoot()).getCurrentScene().getCamera();

                    yaw[0] += speed * dt;
                    float x = target.x + radius * (float) Math.sin(yaw[0]);
                    float z = target.z + radius * (float) Math.cos(yaw[0]);

                    Vector3f eye = new Vector3f(x, 3f, z);   // y=3 固定高度

                    Matrix4f view = new Matrix4f().lookAt(eye, target, new Vector3f(0, 1, 0));
                    camera.setView(view);
                }
            });

            uper.addComponent(new Transform());

            addGameObject(uper);
        }
    }


    public static void main(String[] args) {
        new Main().initGame();
    }
}