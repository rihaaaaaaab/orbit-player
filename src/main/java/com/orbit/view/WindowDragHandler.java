package com.orbit.view;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;

/**
 * Lets the user move a borderless window by dragging any part of it.
 *
 * <p>A window without a title bar cannot be moved by the OS, so we do it
 * ourselves: remember where the mouse grabbed the window, then follow the
 * mouse on screen.
 *
 * <p><b>Java concept:</b> a small helper with state (the two offsets) captured
 * by lambdas. Variables used inside a lambda must be final, so we keep them in
 * an object's fields.
 */
public final class WindowDragHandler {

    private double offsetX;
    private double offsetY;

    private WindowDragHandler() {
    }

    /**
     * Stops mouse drags on these nodes from reaching the window-drag handler, so dragging a
     * slider or selecting text in a field does not move the whole window.
     * Only the DRAG is consumed, not the press: a consumed press never gives the keyboard
     * focus to a text field, and the user could not click into it to type.
     * (Varargs: you can pass any number of nodes.)
     */
    public static void ignoreDragOn(Node... nodes) {
        for (Node node : nodes) {
            node.addEventHandler(MouseEvent.MOUSE_DRAGGED, Event::consume);
        }
    }

    public static void install(Node root, Stage stage) {
        WindowDragHandler handler = new WindowDragHandler();
        root.setOnMousePressed(e -> {
            handler.offsetX = e.getScreenX() - stage.getX();
            handler.offsetY = e.getScreenY() - stage.getY();
        });
        root.setOnMouseDragged(e -> {
            stage.setX(e.getScreenX() - handler.offsetX);
            stage.setY(e.getScreenY() - handler.offsetY);
        });
    }
}
