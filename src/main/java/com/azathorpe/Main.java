package com.azathorpe;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.Camera;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.game.manage.game.Window;
import com.azathorpe.game.opengl.VAO;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.shader.FragmentShader;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.opengl.shader.VertexShader;
import com.azathorpe.game.system.ui.UILayer;
import com.azathorpe.game.system.ui.uis.*;
import com.azathorpe.utils.io.ObjectLoader;
import org.joml.Vector3f;
import org.lwjgl.*;
import org.lwjgl.glfw.*;
import org.lwjgl.opengl.*;
import org.lwjgl.system.*;


import java.nio.*;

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
        getSceneManager().setScene(new TestScene(this));
    }

    class TestScene extends Scene {
        public TestScene(Game game) {
            super(game);
        }

        @Override
        public void putGameObject(Game game) {
            GameObject gameObject = ObjectLoader.loadGameObject(
                    "img/kraken.obj",
                    "img/brick.png");
            gameObject.setParent(game);
            addGameObject(gameObject);

            // 3D 摄像机实体：透视投影 + lookAt 目标点
            GameObject cameraObject = new GameObject();
            cameraObject.setParent(game);

            Transform cameraTransform = new Transform();
            cameraTransform.position.set(20f, 3f, 0f);
            cameraObject.addComponent(cameraTransform);
            cameraObject.addComponent(new Camera()
                    .setPerspective((float) Math.toRadians(45.0f), 0.1f, 100.0f)
                    .lookAt(new Vector3f(0f, 0f, 0f), new Vector3f(0f, 1f, 0f)));

            final float[] yaw = {0f};
            float radius = 20f;
            Vector3f target = new Vector3f(0, 0, 0);
            float speed = 0.1f; // 弧度/秒
            // 每帧
            float dt = 0.016f; // 或真实帧间隔

            cameraObject.addComponent(new UpdateComponent() {
                @Override
                public void input(Game game) {
                    yaw[0] += speed * dt;
                    float x = target.x + radius * (float) Math.sin(yaw[0]);
                    float z = target.z + radius * (float) Math.cos(yaw[0]);

                    Transform transform = getOwner().getComponent(Transform.class);
                    transform.position.set(x, 3f, z);   // y=3 固定高度
                }
            });

            addGameObject(cameraObject);
        }

        @Override
        public void putGameSceneUI(Game game) {
            UILayer layer = new UILayer("123");

            UISlider us = new UISlider(100, 100, 100, 100);
            us.setRange(0, 1);
            us.setStep(0);
            layer.add(us);

//            UIImage img = new UIImage(100, 100, 100, 100, new Texture("img/brick.png"));
//            layer.add(img);
//            UIText text = new UIText(100, 100, "Test", game.getFont());
//            layer.add(text);
//            UILabelButton ulb = new UILabelButton(200, 200, 200, 200, game.getFont(), "Click me!!!", new Texture("img/brick.png"));
//            ulb.setOnClick(() -> {
//                System.out.println("ok");
//            });
//            layer.add(ulb);

            addSceneUI(layer);
        }
    }


    public static void main(String[] args) {
        new Main().initGame();
    }
}