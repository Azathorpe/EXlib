package com.azathorpe.game.gameobj;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/**
 * 游戏Object (灵感来自团结 :p )
 *
 * 效率不够高时  尝试List -> HashMap
 */
public class GameObject {
    List<Component> components = new ArrayList<>();

    public <T extends Component> T getComponent(Class<T> componentClass) {
        for (Component component : components) {
            if (componentClass.isInstance(component))
                return componentClass.cast(component);
        }
        throw new IllegalArgumentException("Component " + componentClass.getName() + " not found");
    }

    public <T extends Component> Optional<T> getComponentSafely(Class<T> componentClass) {
        for (Component component : components) {
            if (componentClass.isInstance(component))
                return Optional.of(componentClass.cast(component));
        }
        return Optional.empty();
    }

    public void addComponent(Component component) {
        component.setOwner(this);
        components.add(component);
    }

    public void removeComponent(Component component) {
        component.setOwner(null);
        components.remove(component);
    }
}
