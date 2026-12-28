package com.azathorpe.game.gameobj;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/**
 * 游戏Object (灵感来自团结 :p )
 * <p>
 * 效率不够高时  尝试List -> HashMap
 */
public class GameObject {
    /**
     * 渲染层位掩码（默认 1 << 0），与 Camera.renderMask 配合过滤摄像机渲染内容
     */
    public int renderLayer = 1;

    GameObject parent;
    List<GameObject> children = new ArrayList<>();
    List<Component> components = new ArrayList<>();

    /**
     * 获取组件
     *
     * @param componentClass 组件类
     * @param <T>            class
     * @return 组件实例
     */
    public <T extends Component> T getComponent(Class<T> componentClass) {
        for (Component component : components) {
            if (componentClass.isInstance(component))
                return componentClass.cast(component);
        }
        throw new IllegalArgumentException("Component " + componentClass.getName() + " not found");
    }

    /**
     * 获取组件(用Optional包装)
     *
     * @param componentClass 组件类
     * @param <T>            class
     * @return 组件实例
     */
    public <T extends Component> Optional<T> getComponentSafely(Class<T> componentClass) {
        return Optional.ofNullable(getComponentOrNull(componentClass));
    }

    /**
     * 获取组件，不存在时返回 null（不分配 Optional，用于高频循环）
     */
    public <T extends Component> T getComponentOrNull(Class<T> componentClass) {
        for (Component component : components) {
            if (componentClass.isInstance(component))
                return componentClass.cast(component);
        }
        return null;
    }

    /**
     * 将指定类型的所有组件收集到目标列表（不分配临时集合）
     */
    public <T extends Component> void getComponentsInto(Class<T> componentClass, List<T> dest) {
        for (Component component : components) {
            if (componentClass.isInstance(component))
                dest.add(componentClass.cast(component));
        }
    }

    /**
     * 挂载组件
     *
     * @param component 组件实例
     */
    public Component addComponent(Component component) {
        component.setOwner(this);
        components.add(component);
        return component;
    }

    /**
     * 挂载组件 且 可链式操作
     * @param component 组件
     * @param componentClass 类
     * @param <T> class
     * @return 链式操作
     */
    public <T extends Component> T addComponent(Component component, Class<T> componentClass) {
        component.setOwner(this);
        components.add(component);
        return componentClass.cast(component);
    }

    /**
     * 移除组件
     *
     * @param component 组件实例
     */
    public void removeComponent(Component component) {
        component.setOwner(null);
        components.remove(component);
    }

    // 子父

    /**
     * 设置父物体；会自动从旧父物体移除并避免重复添加与循环引用
     *
     * @param parent 父物体，null 表示解除父子关系
     */
    public void setParent(GameObject parent) {
        if (this.parent == parent)
            return;
        if (parent != null) {
            GameObject ancestor = parent;
            while (ancestor != null) {
                if (ancestor == this)
                    throw new IllegalArgumentException("Cannot set a GameObject as a child of itself or its descendant");
                ancestor = ancestor.getParent();
            }
        }
        if (this.parent != null)
            this.parent.children.remove(this);
        this.parent = parent;
        if (parent != null && !parent.children.contains(this))
            parent.children.add(this);
    }

    /**
     * 添加子物体
     *
     * @param child 子物体
     */
    public void addChild(GameObject child) {
        if (child == null)
            throw new IllegalArgumentException("Child cannot be null");
        child.setParent(this);
    }

    public GameObject getRoot() {
        while (this.parent != null)
            return getParent().getRoot();
        return this;
    }

    /**
     * 获取父
     *
     * @return 父
     */
    public GameObject getParent() {
        return parent;
    }

    /**
     * 获取孩子
     *
     * @return 孩子
     */
    public List<GameObject> getChildren() {
        return children;
    }
}
