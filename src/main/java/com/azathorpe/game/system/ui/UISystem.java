package com.azathorpe.game.system;

/**
 * UI系统
 */
public class UISystem {

    public UISystem() {
    }

    /**
     * 逻辑上的更新(碰撞判定之类的)
     */
    public void update(){

    }

    /**
     * 渲染
     */
    public void render(Scene curScene) {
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
    }

    public void addGlobalLayer(UILayer uiLayer) {
        globalLayers.add(uiLayer);
        // sort
        globalLayers.sort(Comparator.comparingInt(o -> o.priority));
    }
}
