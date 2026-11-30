package com.azathorpe.game.gameobj.components.base;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;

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

    public Material() {
    }

    public Material(Program program) {
        this.program = program;
    }

    public Material(Program program, Texture texture) {
        this.program = program;
        this.texture = texture;
    }

    public void useMaterial() {
        glUseProgram(getProgram().getProgramId());
        if (texture != null) {
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, getTexture().getTextureId());
            glUniform1i(program.getUniformLocation("uTexture"), 0);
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
}
