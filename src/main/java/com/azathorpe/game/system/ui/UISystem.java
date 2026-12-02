package com.azathorpe.game.system.ui;

import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.game.manage.game.Window;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * UI系统
 */
public class UISystem {
    /**
     * 全局UI层
     * (Tips: 另一个局部UI层分发到了Scene上)
     */
    List<UILayer> globalLayers = new ArrayList<>();
    private final UIRenderer renderer = new UIRenderer();
    private boolean initialized = false;

    public UISystem() {
    }


    public void init(Window window) {
        int w = window.WINDOW_WIDTH, h = window.WINDOW_HEIGHT;
        renderer.init(w, h);
        initialized = true;
    }

    public void resize(int width, int height) {
        renderer.resize(width, height);
    }

    /**
     * 逻辑上的更新(碰撞判定之类的)
     */
    public void update() {

    }

    /**
     * 渲染
     */
    public void render(Scene curScene) {
        renderer.begin();
        // 依照Layers绘制
        // 这里需要加上Scene内部的Layer一起考虑
        int sceneIndex = 0;
        for (int i = 0; i < globalLayers.size(); i++) {
            // 先把同级的所有Scene级UI渲染出来
            while (curScene.getUiLayers().size() > sceneIndex &&
                    curScene.getUiLayers().get(sceneIndex).priority <= globalLayers.get(i).priority) {
                curScene.getUiLayers().get(sceneIndex).render();
                sceneIndex++;
            }
            // 再渲染一层全局UI
            globalLayers.get(i).render();
        }
        // 把没渲染完的Scene UI渲染出来
        // Render all Scene UI which not finish yet
        while (curScene.getUiLayers().size() > sceneIndex) {
            curScene.getUiLayers().get(sceneIndex).render();
            sceneIndex++;
        }
        renderer.end();
    }

    public void addGlobalLayer(UILayer uiLayer) {
        globalLayers.add(uiLayer);
        // sort
        globalLayers.sort(Comparator.comparingInt(o -> o.priority));
    }
}
