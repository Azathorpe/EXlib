package com.azathorpe.game.gameobj.components.base;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.opengl.shader.Program;

/**
 * 物体的材质
 */
public class Material extends Component {
    Program program;

    public Material() {
    }

    public Material(Program program) {
        this.program = program;
    }

    public Program getProgram() {
        return program;
    }

    public void setProgram(Program program) {
        this.program = program;
    }

}
