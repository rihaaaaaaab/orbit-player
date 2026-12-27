package com.orbit.view;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * The first screen: log in, or sign up. The layout follows the Spotify login page: a logo, a big
 * title, labeled fields, one round main button, a line, and a link to switch to the other mode.
 *
 * <p><b>Pattern:</b> MVC "View": it checks nothing about accounts. It only collects what the
 * user typed and reports it through {@link LoginActions}. The one check done here is "the two
 * passwords typed are the same", because that is about the form, not about accounts.
 *
 * <p><b>Java concepts:</b> {@link PasswordField} (hides what is typed), one boolean
 * ({@code registering}) that switches the same form between two modes, {@link Hyperlink} used as
 * a text button, and {@code setVisible/setManaged} to hide the fields that only sign-up needs.
 */
public class LoginView extends StackPane {

    private final Label titleLabel = new Label();
    private final TextField emailField = new TextField();
    private final TextField displayNameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final PasswordField confirmField = new PasswordField();
    private final Button submitButton = new Button();
    private final Label switchText = new Label();
    private final Hyperlink switchLink = new Hyperlink();
    private final Label statusLabel = new Label();
    private final VBox displayNameBox;
    private final VBox confirmBox;

    private LoginActions actions = new LoginActions() { }; // do-nothing default, like LibraryPanel
    private boolean registering;

    public LoginView() {
        setPrefSize(MainView.WIDTH, MainView.HEIGHT);
        // A purple glow at the top fading into the near-black of the cards (like Spotify's gradients).
        setStyle("-fx-background-color: linear-gradient(to bottom, #3b2a8f 0%, #15122e 45%, #0b0b12 100%);"
                + "-fx-background-radius: 40;");
        MainView.clipRounded(this);

        emailField.setPromptText("name@example.com");
        displayNameField.setPromptText("This name appears on your profile");
        passwordField.setPromptText("Password");
        confirmField.setPromptText("Password again");
        for (TextField field : new TextField[]{emailField, displayNameField, passwordField, confirmField}) {
            field.getStyleClass().add("auth-field");
        }
        displayNameBox = labeled("What should we call you?", displayNameField);
        confirmBox = labeled("Confirm password", confirmField);

        titleLabel.getStyleClass().add("auth-title");
        titleLabel.setWrapText(true);
        titleLabel.setAlignment(Pos.CENTER);
        titleLabel.setMaxWidth(Double.MAX_VALUE);

        submitButton.getStyleClass().add("auth-button");
        submitButton.setMaxWidth(Double.MAX_VALUE);

        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(Double.MAX_VALUE);
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);

        switchText.setStyle("-fx-text-fill: rgba(255,255,255,0.65); -fx-font-size: 13px;");
        switchLink.getStyleClass().add("auth-link");
        HBox switchRow = new HBox(6, switchText, switchLink);
        switchRow.setAlignment(Pos.CENTER);

        // Enter key in the last field = click on the main button.
        passwordField.setOnAction(e -> submit());
        confirmField.setOnAction(e -> submit());
        submitButton.setOnAction(e -> submit());
        switchLink.setOnAction(e -> setRegistering(!registering));

        Separator line = new Separator();
        line.setStyle("-fx-opacity: 0.25;");

        VBox card = new VBox(12, logo(), titleLabel, statusLabel,
                labeled("Email", emailField), displayNameBox,
                labeled("Password", passwordField), confirmBox,
                submitButton, line, switchRow);
        card.getStyleClass().add("auth-card");
        card.setAlignment(Pos.TOP_CENTER);
        card.setPadding(new Insets(28, 44, 26, 44));
        card.setMaxSize(430, USE_PREF_SIZE);
        card.setPrefWidth(430);

        Label close = new Label("✕");
        close.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 18px; -fx-cursor: hand;");
        close.setOnMouseClicked(e -> Platform.exit());
        StackPane.setAlignment(close, Pos.TOP_RIGHT);
        StackPane.setMargin(close, new Insets(22, 28, 0, 0));

        getChildren().addAll(card, close);

        WindowDragHandler.ignoreDragOn(emailField, displayNameField, passwordField, confirmField);
        setRegistering(false);
    }

    /** The Orbit logo: a white ring with a small planet on it. */
    private static StackPane logo() {
        Circle ring = new Circle(17, Color.TRANSPARENT);
        ring.setStroke(Color.WHITE);
        ring.setStrokeWidth(3);
        Circle planet = new Circle(5.5, Color.web("#9b82ff"));
        planet.setTranslateX(14);
        planet.setTranslateY(-12);
        StackPane logo = new StackPane(ring, planet);
        logo.setPrefSize(44, 44);
        logo.setMaxSize(44, 44);
        return logo;
    }

    /** A small bold label above a field, like the Spotify forms. */
    private static VBox labeled(String text, TextField field) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: white; -fx-font-size: 13px; -fx-font-weight: bold;");
        VBox box = new VBox(6, label, field);
        field.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    public void setActions(LoginActions actions) {
        this.actions = actions;
    }

    private void setRegistering(boolean registering) {
        this.registering = registering;
        for (VBox box : new VBox[]{displayNameBox, confirmBox}) {
            box.setVisible(registering);
            box.setManaged(registering); // not managed = takes no space in the layout
        }
        titleLabel.setText(registering ? "Sign up to start listening" : "Log in to Orbit");
        submitButton.setText(registering ? "Sign Up" : "Log In");
        switchText.setText(registering ? "Already have an account?" : "Don't have an account?");
        switchLink.setText(registering ? "Log in here." : "Sign up for Orbit");
        passwordField.setPromptText(registering ? "At least 6 characters" : "Password");
        clearStatus();
    }

    private void submit() {
        String email = emailField.getText();
        String password = passwordField.getText();
        if (registering) {
            if (!password.equals(confirmField.getText())) {
                showError("The two passwords are not the same");
                return;
            }
            actions.onRegister(email, displayNameField.getText(), password);
        } else {
            actions.onLogin(email, password);
        }
    }

    // ----- Called by the controller -----

    public void showError(String message) {
        statusLabel.getStyleClass().setAll("label", "auth-error");
        show(message);
    }

    public void showInfo(String message) {
        statusLabel.getStyleClass().setAll("label", "auth-info");
        show(message);
    }

    private void show(String message) {
        statusLabel.setText(message);
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void clearStatus() {
        statusLabel.setText("");
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
    }

    /** Disables the form while a request is running in the background. */
    public void setBusy(boolean busy) {
        submitButton.setDisable(busy);
        switchLink.setDisable(busy);
        for (TextField field : new TextField[]{emailField, displayNameField, passwordField, confirmField}) {
            field.setDisable(busy);
        }
    }

    public void clearPasswords() {
        passwordField.clear();
        confirmField.clear();
    }

    public void focusEmail() {
        emailField.requestFocus();
    }
}
