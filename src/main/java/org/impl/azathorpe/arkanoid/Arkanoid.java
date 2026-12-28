package org.impl.azathorpe.arkanoid;

import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.shader.ProgramCache;
import org.impl.azathorpe.arkanoid.scene.GameScene;

public class Arkanoid extends Game {
    @Override
    protected void init() {
        // 为主着色器注册实例化变体，渲染队列会自动对同几何/程序/纹理的物体合批
        ProgramCache.registerInstancedVariant(
                "VertexShader/MainVertexShader.GLSL",
                "FragmentShader/MainFragmentShader.GLSL",
                "VertexShader/MainVertexShaderInstanced.GLSL",
                "FragmentShader/MainFragmentShaderInstanced.GLSL");
        getSceneManager().switchScene(new GameScene(this));
        getAudioSystem().playMusic("music/bgm.mp3", true, 0.5f);
        System.out.println(this.getCurrentScene().getIdentifier() + " initialized.");
    }

    public static void main(String[] args) {
        new Arkanoid().initGame();
    }
}
