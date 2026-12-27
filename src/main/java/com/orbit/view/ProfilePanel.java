package com.orbit.view;

import com.orbit.audio.PlaybackPosition;
import com.orbit.model.ListeningStats;
import com.orbit.model.Playlist;
import com.orbit.model.ProfileData;
import com.orbit.model.Track;
import com.orbit.model.Theme;
import com.orbit.model.User;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuButton;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.MenuItem;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.List;
import java.util.Optional;

/**
 * The profile page, laid out like the Spotify profile: a big colored header with a round avatar
 * and your name, then your Liked Songs, your playlists and the artists you follow. It covers the
 * whole window; the arrow at the top left goes back to the player.
 *
 * <p><b>Pattern:</b> MVC "View": the page only shows data it is given
 * ({@link #showProfile}) and reports clicks through {@link ProfileActions}.
 *
 * <p><b>Java concepts:</b> building a screen from small private methods (one per section),
 * {@link ScrollPane} for content taller than the window, {@link FlowPane} that wraps cards on
 * several lines, {@link MenuButton} for the "..." menu, custom {@link Dialog}s with {@link Optional}
 * answers ("the user may cancel"), and CSS classes (see {@code orbit.css}) for the dark look.
 */
public class ProfilePanel extends StackPane {

    private final StackPane avatarSlot = new StackPane();
    private byte[] currentAvatar; // the picture shown now (null = initial), given to the edit window
    private final Label nameLabel = new Label();
    private final Label statsLabel = new Label();
    private final VBox likedBox = new VBox(2);
    private final Label likedTitle = new Label("Liked Songs");
    private final FlowPane recentPane = new FlowPane(16, 16);
    private final VBox statsBox = new VBox(14);
    private final FlowPane playlistsPane = new FlowPane(18, 18);
    private final FlowPane artistsPane = new FlowPane(22, 18);
    private final ScrollPane scroll = new ScrollPane();
    private final Label toast = new Label();
    private final PauseTransition toastTimer = new PauseTransition(Duration.seconds(4));

    private ProfileActions actions = new ProfileActions() { };

    public ProfilePanel() {
        setVisible(false);
        setManaged(false);
        getStyleClass().add("profile-page");

        // ----- header: avatar + "Profile" + big name + numbers -----
        Label kind = new Label("Profile");
        kind.setStyle("-fx-text-fill: white; -fx-font-size: 12px; -fx-font-weight: bold;");
        nameLabel.getStyleClass().add("profile-name");
        statsLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.8); -fx-font-size: 13px;");
        VBox titles = new VBox(6, kind, nameLabel, statsLabel);
        titles.setAlignment(Pos.BOTTOM_LEFT);
        // Clicking the big avatar opens "Edit profile", like on Spotify.
        avatarSlot.setCursor(javafx.scene.Cursor.HAND);
        avatarSlot.setOnMouseClicked(e -> askEditProfile());
        Tooltip.install(avatarSlot, new Tooltip("Edit profile"));
        HBox header = new HBox(26, avatarSlot, titles);
        header.setAlignment(Pos.BOTTOM_LEFT);
        header.setPadding(new Insets(64, 36, 26, 36));
        header.getStyleClass().add("profile-header"); // colored with the theme (see orbit.css)

        // ----- the "..." menu: account actions -----
        MenuButton menu = new MenuButton("•••");
        menu.getStyleClass().add("profile-menu");
        menu.setFocusTraversable(false);
        MenuItem edit = new MenuItem("Edit profile");
        edit.setOnAction(e -> askEditProfile());
        MenuItem password = new MenuItem("Change password");
        password.setOnAction(e -> askPasswordChange());
        MenuItem logout = new MenuItem("Log out");
        logout.setOnAction(e -> {
            hidePanel();
            actions.onLogout();
        });
        MenuItem delete = new MenuItem("Delete account");
        delete.setOnAction(e -> askAccountDeletion());
        Menu themeMenu = new Menu("Theme");
        for (Theme theme : Theme.values()) { // one menu item per enum constant
            MenuItem item = new MenuItem(theme.label());
            item.setOnAction(e -> actions.onChangeTheme(theme));
            themeMenu.getItems().add(item);
        }
        menu.getItems().addAll(edit, password, themeMenu, new SeparatorMenuItem(), logout, delete);
        HBox menuRow = new HBox(menu);
        menuRow.setPadding(new Insets(14, 36, 0, 36));

        // ----- sections -----
        likedTitle.getStyleClass().add("profile-section");
        Label recentTitle = new Label("Recently played");
        recentTitle.getStyleClass().add("profile-section");
        Label statsTitle = new Label("Your listening");
        statsTitle.getStyleClass().add("profile-section");
        Label playlistsTitle = new Label("Playlists");
        playlistsTitle.getStyleClass().add("profile-section");
        Label artistsTitle = new Label("Following");
        artistsTitle.getStyleClass().add("profile-section");

        VBox body = new VBox(12, likedTitle, likedBox, spacer(12), recentTitle, recentPane,
                spacer(12), statsTitle, statsBox, spacer(12), playlistsTitle, playlistsPane,
                spacer(12), artistsTitle, artistsPane);
        body.setPadding(new Insets(10, 36, 40, 36));

        VBox page = new VBox(header, menuRow, body);
        scroll.setContent(page);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("profile-scroll");
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        // ----- back arrow and message pill, floating over the page -----
        Button back = new Button("←");
        back.getStyleClass().add("profile-back");
        back.setFocusTraversable(false);
        back.setOnAction(e -> hidePanel());
        StackPane.setAlignment(back, Pos.TOP_LEFT);
        StackPane.setMargin(back, new Insets(18, 0, 0, 22));

        toast.getStyleClass().add("profile-toast");
        toast.setVisible(false);
        toast.setMouseTransparent(true);
        StackPane.setAlignment(toast, Pos.BOTTOM_CENTER);
        StackPane.setMargin(toast, new Insets(0, 0, 22, 0));
        toastTimer.setOnFinished(e -> toast.setVisible(false));

        getChildren().addAll(scroll, back, toast);
        WindowDragHandler.ignoreDragOn(scroll); // dragging the scroll bar must not move the window
    }

    public void setActions(ProfileActions actions) {
        this.actions = actions;
    }

    public void showPanel() {
        toast.setVisible(false);
        scroll.setVvalue(0);
        setVisible(true);
        setManaged(true);
    }

    public void hidePanel() {
        setVisible(false);
        setManaged(false);
    }

    public boolean isShown() {
        return isVisible();
    }

    // ----- Called by the controller -----

    /** Fills the whole page. Called each time the page opens and after each change. */
    public void showProfile(User user, ProfileData data) {
        currentAvatar = data.avatar();
        avatarSlot.getChildren().setAll(Avatar.create(user.displayName(), 150, currentAvatar));
        nameLabel.setText(user.displayName());
        nameLabel.setStyle("-fx-font-size: " + (user.displayName().length() > 16 ? 34 : 54) + "px;");
        statsLabel.setText(user.email() + "  •  " + data.playlists().size() + " playlists  •  "
                + data.likedSongs().size() + " liked songs  •  " + data.artists().size() + " following");
        showLikedSongs(data.likedSongs());
        showRecent(data.recent());
        showStats(data.stats());
        showPlaylists(data.playlists());
        showArtists(data.artists());
    }

    /** A short message at the bottom of the page (errors and confirmations). */
    public void showStatus(String message) {
        toast.setText(message);
        toast.setVisible(true);
        toastTimer.playFromStart();
    }

    // ----- Sections -----

    private void showLikedSongs(List<Track> songs) {
        likedTitle.setText("Liked Songs  ·  " + songs.size());
        likedBox.getChildren().clear();
        if (songs.isEmpty()) {
            likedBox.getChildren().add(hint("Songs you like will appear here. Press the ♡ next to any song to save it."));
            return;
        }
        List<Track> context = List.copyOf(songs);
        for (int i = 0; i < songs.size(); i++) {
            likedBox.getChildren().add(songRow(i + 1, songs.get(i), context));
        }
    }

    private HBox songRow(int number, Track track, List<Track> context) {
        Label index = new Label(String.valueOf(number));
        index.setMinWidth(28);
        index.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 13px;");

        Label title = new Label(track.getTitle());
        title.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");
        Label artist = new Label(track.getArtist());
        artist.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 12px;");
        VBox texts = new VBox(2, title, artist);
        HBox.setHgrow(texts, Priority.ALWAYS);

        Label duration = new Label(PlaybackPosition.format(track.getDurationSeconds()));
        duration.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 12px;");

        Button heart = new Button("♥");
        heart.getStyleClass().add("heart-on");
        heart.setFocusTraversable(false);
        heart.setTooltip(new Tooltip("Remove from Liked Songs"));
        heart.setOnAction(e -> actions.onUnlikeSong(track));

        HBox row = new HBox(14, index, texts, duration, heart);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("song-row");
        row.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                actions.onPlayLikedSong(track, context);
            }
        });
        return row;
    }

    /** "Recently played": cover cards, a click plays the song (the row of cards becomes the queue). */
    private void showRecent(List<Track> recent) {
        recentPane.getChildren().clear();
        if (recent.isEmpty()) {
            recentPane.getChildren().add(hint("Songs you play will show up here."));
            return;
        }
        for (Track track : recent) {
            StackPane cover = new StackPane();
            cover.setPrefSize(130, 130);
            cover.setMaxSize(130, 130);
            Rectangle shape = new Rectangle(130, 130);
            shape.setArcWidth(12);
            shape.setArcHeight(12);
            double hue = Math.floorMod(track.getTitle().toLowerCase().hashCode(), 360);
            shape.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.hsb(hue, 0.45, 0.65)), new Stop(1, Color.hsb(hue, 0.65, 0.3))));
            cover.getChildren().add(shape);
            javafx.scene.image.Image image = track.getCover(); // loads in the background; null if no URL
            if (image != null) {
                javafx.scene.image.ImageView picture = new javafx.scene.image.ImageView(image);
                picture.setFitWidth(130);
                picture.setFitHeight(130);
                Rectangle round = new Rectangle(130, 130);
                round.setArcWidth(12);
                round.setArcHeight(12);
                picture.setClip(round);
                cover.getChildren().add(picture);
            }
            Label title = new Label(track.getTitle());
            title.setMaxWidth(130);
            title.setStyle("-fx-text-fill: white; -fx-font-size: 13px; -fx-font-weight: bold;");
            Label artist = new Label(track.getArtist());
            artist.setMaxWidth(130);
            artist.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 12px;");
            VBox card = new VBox(6, cover, title, artist);
            card.getStyleClass().add("profile-card");
            card.setPrefWidth(154);
            card.setOnMouseClicked(e -> actions.onPlayRecent(track, List.copyOf(recent)));
            recentPane.getChildren().add(card);
        }
    }

    /** The numbers: three big tiles, then the top artists as horizontal bars and the top songs. */
    private void showStats(ListeningStats stats) {
        statsBox.getChildren().clear();
        if (stats.totalPlays() == 0) {
            statsBox.getChildren().add(hint("Play some songs and your statistics will appear here."));
            return;
        }
        HBox tiles = new HBox(14,
                tile(String.valueOf(stats.totalPlays()), "plays"),
                tile(String.valueOf(stats.differentSongs()), "different songs"));
        Label artistsTitle = new Label("Top artists");
        artistsTitle.setStyle("-fx-text-fill: rgba(255,255,255,0.8); -fx-font-size: 14px; -fx-font-weight: bold;");
        VBox artistBars = new VBox(8, artistsTitle);
        int max = stats.topArtists().stream().mapToInt(ListeningStats.ArtistPlays::plays).max().orElse(1);
        for (ListeningStats.ArtistPlays artist : stats.topArtists()) {
            Label name = new Label(artist.name());
            name.setMinWidth(130);
            name.setMaxWidth(130);
            name.setStyle("-fx-text-fill: white; -fx-font-size: 13px;");
            Region bar = new Region();
            bar.getStyleClass().add("stat-bar");
            bar.setPrefHeight(10);
            bar.setPrefWidth(Math.max(8, 220.0 * artist.plays() / max)); // longest bar = most played
            Label count = new Label(String.valueOf(artist.plays()));
            count.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 12px;");
            HBox row = new HBox(10, name, bar, count);
            row.setAlignment(Pos.CENTER_LEFT);
            artistBars.getChildren().add(row);
        }
        Label songsTitle = new Label("Top songs");
        songsTitle.setStyle("-fx-text-fill: rgba(255,255,255,0.8); -fx-font-size: 14px; -fx-font-weight: bold;");
        VBox songList = new VBox(8, songsTitle);
        int rank = 1;
        for (ListeningStats.SongPlays song : stats.topSongs()) {
            Label line = new Label(rank++ + ".  " + song.title() + "  ·  " + song.artist() + "  (" + song.plays() + ")");
            line.setMaxWidth(330);
            line.setStyle("-fx-text-fill: white; -fx-font-size: 13px;");
            songList.getChildren().add(line);
        }
        HBox columns = new HBox(40, artistBars, songList);
        statsBox.getChildren().addAll(tiles, columns);
    }

    private static VBox tile(String number, String caption) {
        Label big = new Label(number);
        big.setStyle("-fx-text-fill: white; -fx-font-size: 30px; -fx-font-weight: bold;");
        Label small = new Label(caption);
        small.setStyle("-fx-text-fill: rgba(255,255,255,0.65); -fx-font-size: 12px;");
        VBox tile = new VBox(2, big, small);
        tile.getStyleClass().add("stat-tile");
        return tile;
    }

    private void showPlaylists(List<Playlist> playlists) {
        playlistsPane.getChildren().clear();
        if (playlists.isEmpty()) {
            playlistsPane.getChildren().add(hint("No playlist yet. Create one in the Playlists tab."));
            return;
        }
        for (Playlist playlist : playlists) {
            Rectangle cover = new Rectangle(140, 140);
            cover.setArcWidth(12);
            cover.setArcHeight(12);
            double hue = Math.floorMod(playlist.getName().toLowerCase().hashCode(), 360);
            cover.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.hsb(hue, 0.5, 0.7)), new Stop(1, Color.hsb(hue, 0.7, 0.35))));
            Label note = new Label("♪");
            note.setStyle("-fx-text-fill: rgba(255,255,255,0.85); -fx-font-size: 54px;");

            Label name = new Label(playlist.getName());
            name.setMaxWidth(140);
            name.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");
            Label caption = new Label("Playlist");
            caption.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 12px;");

            VBox card = new VBox(8, new StackPane(cover, note), name, caption);
            card.getStyleClass().add("profile-card");
            card.setPrefWidth(160);
            card.setOnMouseClicked(e -> {
                hidePanel();
                actions.onOpenPlaylist(playlist);
            });
            playlistsPane.getChildren().add(card);
        }
    }

    private void showArtists(List<String> artists) {
        artistsPane.getChildren().clear();
        for (String artist : artists) {
            Button following = new Button("Following");
            following.getStyleClass().add("pill-outline");
            following.setFocusTraversable(false);
            following.setOnAction(e -> actions.onUnfollowArtist(artist));

            Label name = new Label(artist);
            name.setMaxWidth(130);
            name.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");
            Label caption = new Label("Artist");
            caption.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 12px;");

            VBox card = new VBox(8, Avatar.create(artist, 120), name, caption, following);
            card.setAlignment(Pos.TOP_CENTER);
            card.getStyleClass().add("profile-card");
            card.setPrefWidth(150);
            card.setOnMouseClicked(e -> {
                if (!(e.getTarget() instanceof Button)) { // the "Following" button has its own action
                    hidePanel();
                    actions.onOpenArtist(artist);
                }
            });
            artistsPane.getChildren().add(card);
        }
        // The last card: follow the artist of the song that is playing.
        Label plus = new Label("+");
        plus.setStyle("-fx-text-fill: white; -fx-font-size: 44px;");
        StackPane circle = new StackPane(plus);
        circle.setPrefSize(120, 120);
        circle.setMaxSize(120, 120);
        circle.getStyleClass().add("follow-circle");
        Label label = new Label("Follow current artist");
        label.setWrapText(true);
        label.setMaxWidth(130);
        label.setStyle("-fx-text-fill: rgba(255,255,255,0.8); -fx-font-size: 13px; -fx-text-alignment: center;");
        VBox follow = new VBox(8, circle, label);
        follow.setAlignment(Pos.TOP_CENTER);
        follow.getStyleClass().add("profile-card");
        follow.setPrefWidth(150);
        follow.setOnMouseClicked(e -> actions.onFollowCurrentArtist());
        artistsPane.getChildren().add(follow);
    }

    private static Label hint(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: rgba(255,255,255,0.5); -fx-font-size: 13px;");
        return label;
    }

    private static Region spacer(double height) {
        Region region = new Region();
        region.setMinHeight(height);
        return region;
    }

    // ----- Dialogs (dark, like the rest of the app) -----

    /** Opens the Edit profile window; the answer (or nothing, if cancelled) goes to the controller. */
    private void askEditProfile() {
        Window owner = getScene() == null ? null : getScene().getWindow();
        new EditProfileDialog(owner, nameLabel.getText(), currentAvatar).showAndWait()
                .ifPresent(result -> actions.onSaveProfile(result.displayName(), result.newPhoto(), result.removePhoto()));
    }

    /** Asks for the old and the new password in one small window. */
    private void askPasswordChange() {
        PasswordField oldField = passwordField("Current password");
        PasswordField newField = passwordField("New password (at least 6 characters)");
        PasswordField repeatField = passwordField("Repeat the new password");

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Change password");
        dialog.setHeaderText("Change your password");
        dialog.getDialogPane().setContent(new VBox(10, oldField, newField, repeatField));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        style(dialog);

        Optional<ButtonType> answer = dialog.showAndWait();
        if (answer.isPresent() && answer.get() == ButtonType.OK) {
            if (!newField.getText().equals(repeatField.getText())) {
                showStatus("The two new passwords are not the same");
                return;
            }
            actions.onChangePassword(oldField.getText(), newField.getText());
        }
    }

    /** Deleting is final, so we ask for the password again. */
    private void askAccountDeletion() {
        PasswordField field = passwordField("Your password");

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Delete account");
        dialog.setHeaderText("This deletes your account, your playlists and your followed artists. "
                + "It cannot be undone.");
        dialog.getDialogPane().setContent(new VBox(10, field));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        style(dialog);

        Optional<ButtonType> answer = dialog.showAndWait();
        if (answer.isPresent() && answer.get() == ButtonType.OK) {
            actions.onDeleteAccount(field.getText());
        }
    }

    private static PasswordField passwordField(String prompt) {
        PasswordField field = new PasswordField();
        field.setPromptText(prompt);
        field.getStyleClass().add("auth-field");
        return field;
    }

    /** Same stylesheet as the main window, so the dialogs are dark too. */
    private void style(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(getClass().getResource("/orbit.css").toExternalForm());
        dialog.getDialogPane().getStyleClass().add("dark-dialog");
        if (getScene() != null) {
            dialog.initOwner(getScene().getWindow());
        }
    }
}
