package com.orbit.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Path;

/**
 * The "Edit profile" window: a big round picture (click it to choose another one), the name, and
 * Save / Cancel. The picture chosen is previewed at once, but nothing is stored until the user
 * presses Save.
 *
 * <p><b>Java concepts:</b> a custom {@link Dialog} that returns a {@link Result} record (instead of
 * a plain button), {@link FileChooser} with an extension filter, {@code setResultConverter} to turn
 * the pressed button into our result, and an inner state (the chosen file / the "remove" flag) kept
 * in fields while the dialog is open. Like every view it stores nothing: the controller receives the
 * {@code Result} and does the saving.
 */
public final class EditProfileDialog extends Dialog<EditProfileDialog.Result> {

    private static final double PREVIEW_SIZE = 150;

    /**
     * What the user decided.
     * @param displayName the new name (not blank)
     * @param newPhoto    the picture file chosen, or null if the picture was not changed
     * @param removePhoto true if the user asked to go back to the initial (only when no newPhoto)
     */
    public record Result(String displayName, Path newPhoto, boolean removePhoto) {
    }

    private final StackPane previewSlot = new StackPane();
    private final TextField nameField = new TextField();
    private final byte[] currentPicture;
    private Path chosenPhoto;
    private boolean removePhoto;

    public EditProfileDialog(Window owner, String currentName, byte[] currentPicture) {
        this.currentPicture = currentPicture;
        setTitle("Edit profile");
        setHeaderText("Profile details");
        if (owner != null) {
            initOwner(owner);
        }
        getDialogPane().getStylesheets().add(getClass().getResource("/orbit.css").toExternalForm());
        getDialogPane().getStyleClass().add("dark-dialog");

        nameField.setText(currentName);
        nameField.setPromptText("Name");
        nameField.getStyleClass().add("auth-field");
        showPreview(null);

        // Clicking the picture opens the file chooser (like Spotify); the label says so.
        Label hint = new Label("✎  Choose photo");
        hint.getStyleClass().add("avatar-edit-hint");
        StackPane clickable = new StackPane(previewSlot, hint);
        clickable.setCursor(javafx.scene.Cursor.HAND);
        clickable.setMaxSize(PREVIEW_SIZE, PREVIEW_SIZE);
        clickable.setOnMouseClicked(e -> choosePhoto());

        Button choose = new Button("Choose photo");
        choose.getStyleClass().add("pill-outline");
        choose.setOnAction(e -> choosePhoto());
        Button remove = new Button("Remove photo");
        remove.getStyleClass().add("pill-outline");
        remove.setOnAction(e -> {
            chosenPhoto = null;
            removePhoto = true;
            showPreview(null);
        });
        HBox photoButtons = new HBox(8, choose, remove);
        photoButtons.setAlignment(Pos.CENTER);

        Label nameLabel = new Label("Name");
        nameLabel.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
        VBox content = new VBox(14, clickable, photoButtons, nameLabel, nameField);
        content.setAlignment(Pos.TOP_CENTER);
        content.setPadding(new Insets(6, 10, 0, 10));
        content.setPrefWidth(340);
        getDialogPane().setContent(content);
        getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // The Save button is disabled while the name is blank.
        getDialogPane().lookupButton(ButtonType.OK).disableProperty()
                .bind(nameField.textProperty().map(String::isBlank));
        ((Button) getDialogPane().lookupButton(ButtonType.OK)).setText("Save");

        setResultConverter(button -> button == ButtonType.OK
                ? new Result(nameField.getText().strip(), chosenPhoto, removePhoto && chosenPhoto == null)
                : null); // null = cancelled
    }

    private void choosePhoto() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a profile picture");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Pictures", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
        File file = chooser.showOpenDialog(getDialogPane().getScene().getWindow());
        if (file != null) {
            chosenPhoto = file.toPath();
            removePhoto = false;
            showPreview(new Image(file.toURI().toString(), PREVIEW_SIZE * 2, PREVIEW_SIZE * 2, false, true));
        }
    }

    /** @param chosenImage the freshly chosen picture, or null to show the current one (or the initial) */
    private void showPreview(Image chosenImage) {
        String name = nameField.getText() == null || nameField.getText().isBlank() ? "?" : nameField.getText();
        if (chosenImage != null) {
            previewSlot.getChildren().setAll(Avatar.create(name, PREVIEW_SIZE, chosenImage));
        } else if (removePhoto) {
            previewSlot.getChildren().setAll(Avatar.create(name, PREVIEW_SIZE));
        } else {
            previewSlot.getChildren().setAll(Avatar.create(name, PREVIEW_SIZE, currentPicture));
        }
    }
}
