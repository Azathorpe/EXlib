package com.azathorpe.game.system.ui.debug;

import imgui.ImGui;
import imgui.gl3.ImGuiImplGl3;
import imgui.glfw.ImGuiImplGlfw;

public class DebugUI {
    private final ImGuiImplGlfw imGuiGlfw = new ImGuiImplGlfw();
    private final ImGuiImplGl3 imGuiGl3 = new ImGuiImplGl3();

    private float fps, tps;
    private boolean visible = true;

    public void init(long windowHandle) {
        ImGui.createContext();
        imGuiGlfw.init(windowHandle, true);
        imGuiGl3.init("#version 330 core");
    }

    public void beginFrame() {
        imGuiGlfw.newFrame();
        ImGui.newFrame();
    }

    public void render(float fps, float tps, int drawCalls, int gameObjects) {
        this.fps = fps;
        this.tps = tps;
        if (visible) {
            ImGui.begin("Debug");
            ImGui.text("FPS: " + String.format("%.1f", fps));
            ImGui.text("TPS: " + String.format("%.1f", tps));
            ImGui.text("Draw Calls: " + drawCalls);
            ImGui.text("GameObjects: " + gameObjects);
            ImGui.separator();
            ImGui.checkbox("Visible", visible);
            ImGui.end();
        }
    }

    public void endFrame() {
        ImGui.render();
        imGuiGl3.renderDrawData(ImGui.getDrawData());
    }

    public void toggle() { visible = !visible; }
    public boolean isVisible() { return visible; }

    public void dispose() {
        imGuiGl3.dispose();
        imGuiGlfw.dispose();
        ImGui.destroyContext();
    }
}