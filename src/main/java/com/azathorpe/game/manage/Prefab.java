package com.azathorpe.game.manage;

import com.azathorpe.game.gameobj.GameObject;

import java.util.ArrayList;
import java.util.List;

public abstract class Prefab {
    List<GameObject> placeObjects = new ArrayList<>();

    abstract public void init();

    public GameObject[] getGameObjects() {
        return placeObjects.toArray(new GameObject[0]);
    }

    public void addGameObject(GameObject gameObject) {
        this.placeObjects.add(gameObject);
    }
}
