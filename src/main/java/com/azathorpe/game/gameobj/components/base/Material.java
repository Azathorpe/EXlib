package com.azathorpe.game.gameobj.components.base;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.Pal;

import static org.lwjgl.opengl.GL11C.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11C.glBindTexture;
import static org.lwjgl.opengl.GL13C.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13C.glActiveTexture;
import static org.lwjgl.opengl.GL20C.*;

/**
 * 物体的材质
 */
public class Material extends Component {
    Program program;
    Texture texture;

    Farbe defaultFarbe = Pal.WHITE;

    // 透明渲染控制：透明物体在非透明物体之后按距离由远到近绘制
    boolean transparent = false;
    float opacity = 1f;

    public Material() {
    }

    public Material(Program program) {
        this.program = program;
    }

    public Material(Program program, Farbe defaultFarbe) {
        this.program = program;
        this.defaultFarbe = defaultFarbe;
    }

    public Material(Program program, Texture texture) {
        this.program = program;
        this.texture = texture;
    }

    public void useMaterial() {
        glUseProgram(getProgram().getProgramId());
        int opacityLoc = program.getUniformLocation("opacity");
        if (opacityLoc >= 0)
            glUniform1f(opacityLoc, opacity);
        if (texture != null) {
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, texture.getTextureId());
            glUniform1i(program.getUniformLocation("uTexture"), 0);
            glUniform1i(program.getUniformLocation("useTexture"), 1);
        } else {
            glUniform1i(program.getUniformLocation("useTexture"), 0);
            glUniform3f(program.getUniformLocation("baseColor"),
                    defaultFarbe.r / 255f, defaultFarbe.g / 255f, defaultFarbe.b / 255f);
        }
    }

    public Program getProgram() {
        return program;
    }

    public void setProgram(Program program) {
        this.program = program;
    }

    public Texture getTexture() {
        return texture;
    }

    public void setTexture(Texture texture) {
        this.texture = texture;
    }

    public Farbe getDefaultFarbe() {
        return defaultFarbe;
    }

    public boolean isTransparent() {
        return transparent;
    }

    public Material setTransparent(boolean transparent) {
        this.transparent = transparent;
        return this;
    }

    public float getOpacity() {
        return opacity;
    }

    public Material setOpacity(float opacity) {
        this.opacity = Math.max(0f, Math.min(1f, opacity));
        return this;
    }
}
