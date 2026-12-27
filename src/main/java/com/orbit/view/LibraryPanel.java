package com.orbit.view;

import com.orbit.model.Playlist;
import com.orbit.model.SearchType;
import com.orbit.model.Track;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Right-hand panel: search online songs, manage playlists, open a local MP3.
 *
 * <p><b>Java concepts:</b>
 * <ul>
 *   <li><b>ObservableList + ListView:</b> the list on screen updates by itself when the
 *       items of the list change (data binding).</li>
 *   <li><b>Cell factory:</b> tells the ListView how to display one item.</li>
 *   <li><b>MVC:</b> the panel reports user intentions to a {@link LibraryActions}
 *       object. It never searches or saves anything itself.</li>
 *   <li><b>Optional</b> in the "new playlist" dialog.</li>
 * </ul>
 */
public class LibraryPanel extends VBox {

    private final ToggleButton searchTab = new ToggleButton("Search");
    private final ToggleButton playlistsTab = new ToggleButton("Playlists");
    private final ToggleButton queueTab = new ToggleButton("Queue");
    private final ComboBox<Playlist> playlistBox = new ComboBox<>();
    private final Button newButton = new Button("+ New");
    private final Button renameButton = new Button("Rename");
    private final Button deleteButton = new Button("Delete");
    private final TextField searchField = new TextField();
    private final Button searchButton = new Button("Go");
    private final HBox typeRow = new HBox(6);                 // "Songs | Artists | Albums" filter chips
    private final ToggleGroup typeGroup = new ToggleGroup();
    private final VBox searchBox = new VBox(8);               // search row + filter chips (hidden outside Search)
    private final ListView<Track> list = new ListView<>();
    private final Label emptyHint = new Label();
    private final Button actionButton = new Button();
    private final Button openButton = new Button("Open MP3...");

    private final ObservableList<Track> searchResults = FXCollections.observableArrayList();
    private final ObservableList<Track> playlistTracks = FXCollections.observableArrayList();
    private final ObservableList<Track> queueTracks = FXCollections.observableArrayList(); // the "Up next" songs
    private final HBox playlistButtons = new HBox(8, newButton, renameButton, deleteButton);
    private final Set<String> likedIds = new HashSet<>(); // ids of the songs in "Liked Songs" (for the hearts)

    private LibraryActions actions = new LibraryActions() { }; // do-nothing default
    private boolean updatingPlaylists; // true while WE fill the combo box (not the user)

    public LibraryPanel() {
        getStyleClass().add("library-panel");
        setSpacing(10);
        setPrefSize(290, 540);
        setMaxSize(290, 540);

        ToggleGroup tabs = new ToggleGroup();
        searchTab.setToggleGroup(tabs);
        playlistsTab.setToggleGroup(tabs);
        queueTab.setToggleGroup(tabs);
        searchTab.setSelected(true);
        HBox tabRow = new HBox(8, searchTab, playlistsTab, queueTab);

        playlistBox.setPromptText("Choose a playlist");
        playlistBox.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(playlistBox, Priority.ALWAYS);
        playlistButtons.setAlignment(Pos.CENTER_LEFT);

        searchField.setPromptText("What do you want to play?");
        for (SearchType type : SearchType.values()) { // one chip per enum constant
            ToggleButton chip = new ToggleButton(type.label());
            chip.setUserData(type);
            chip.setToggleGroup(typeGroup);
            chip.getStyleClass().add("chip");
            chip.setFocusTraversable(false);
            typeRow.getChildren().add(chip);
        }
        typeGroup.getToggles().get(0).setSelected(true);
        typeGroup.selectedToggleProperty().addListener((obs, oldChip, newChip) -> {
            if (newChip == null) {
                oldChip.setSelected(true); // one chip must always stay selected
            } else if (!searchField.getText().isBlank()) {
                search(); // changing the filter repeats the search
            }
        });
        searchBox.getChildren().addAll(new HBox(8, searchField, searchButton), typeRow);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        emptyHint.setWrapText(true);
        emptyHint.setMaxWidth(240);
        emptyHint.setStyle("-fx-text-alignment: center;");
        list.setPlaceholder(emptyHint);
        list.setItems(searchResults);

        list.setCellFactory(view -> new TrackCell());
        VBox.setVgrow(list, Priority.ALWAYS);

        actionButton.setMaxWidth(Double.MAX_VALUE);
        openButton.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(actionButton, Priority.ALWAYS);
        HBox bottomRow = new HBox(8, actionButton);

        getChildren().addAll(tabRow, playlistBox, playlistButtons, searchBox, list, bottomRow, openButton);
        setPadding(new Insets(14));

        wireEvents(tabs);
        updateMode();

        // Keyboard: no focus on buttons (space bar = play/pause everywhere);
        // mouse drags inside the panel must not move the window.
        for (var button : new Button[]{newButton, renameButton, deleteButton, searchButton, actionButton, openButton}) {
            button.setFocusTraversable(false);
        }
        searchTab.setFocusTraversable(false);
        playlistsTab.setFocusTraversable(false);
        queueTab.setFocusTraversable(false);
        WindowDragHandler.ignoreDragOn(list, searchField, playlistBox);
    }

    private void wireEvents(ToggleGroup tabs) {
        // Never allow "no tab selected".
        tabs.selectedToggleProperty().addListener((obs, oldTab, newTab) -> {
            if (newTab == null) {
                oldTab.setSelected(true);
            } else {
                updateMode();
                if (playlistsTab.isSelected() && playlistBox.getValue() != null) {
                    actions.onPlaylistSelected(playlistBox.getValue());
                }
            }
        });

        searchField.setOnAction(e -> search());       // Enter key
        searchButton.setOnAction(e -> search());

        playlistBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!updatingPlaylists && newValue != null) {
                actions.onPlaylistSelected(newValue);
            }
        });
        newButton.setOnAction(e -> askPlaylistName());
        renameButton.setOnAction(e -> askNewName());
        deleteButton.setOnAction(e -> {
            if (playlistBox.getValue() != null) {
                actions.onDeletePlaylist(playlistBox.getValue());
            }
        });

        list.setOnMouseClicked(e -> {
            Track selected = list.getSelectionModel().getSelectedItem();
            if (e.getClickCount() == 2 && selected != null && queueTab.isSelected()) {
                actions.onQueueJump(selected); // play that song, keep the rest of the queue
            } else if (e.getClickCount() == 2 && selected != null) {
                // The whole list becomes the play queue (next / previous / shuffle walk through it).
                actions.onTrackChosen(selected, List.copyOf(list.getItems()));
            }
        });
        actionButton.setOnAction(e -> {
            Track selected = list.getSelectionModel().getSelectedItem();
            if (queueTab.isSelected()) {
                actions.onClearQueue();
            } else if (searchTab.isSelected()) {
                actions.onAddToPlaylist(playlistBox.getValue(), selected);
            } else {
                actions.onRemoveFromPlaylist(playlistBox.getValue(), selected);
            }
        });
        openButton.setOnAction(e -> actions.onOpenFile());
    }

    /**
     * How one track looks in the list: title on the first line, artist (dimmer) on the second,
     * and on the right a heart (like) and a "+" (add to a playlist), like Spotify. The buttons are
     * dim until the mouse is over them; a liked song has a filled purple heart.
     * In the Playlists tab the "+" becomes a cross that removes the song from that playlist.
     *
     * <p><b>Java concept:</b> an inner (non-static) class: it can use the enclosing panel's
     * {@code list}, {@code likedIds} and {@code actions}.
     */
    private final class TrackCell extends ListCell<Track> {
        private final Label titleLabel = new Label();
        private final Label artistLabel = new Label();
        private final Button heartButton = new Button();
        private final Button moreButton = new Button();
        private final HBox box;

        TrackCell() {
            titleLabel.setStyle("-fx-text-fill: white; -fx-font-size: 13px;");
            artistLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 11px;");
            titleLabel.maxWidthProperty().bind(list.widthProperty().subtract(110));
            artistLabel.maxWidthProperty().bind(list.widthProperty().subtract(110));
            setPrefWidth(0); // the cell never asks for more width than the list has

            heartButton.getStyleClass().add("row-icon");
            moreButton.getStyleClass().add("row-icon");
            heartButton.setFocusTraversable(false);
            moreButton.setFocusTraversable(false);
            heartButton.setOnAction(e -> actions.onToggleLike(getItem()));
            moreButton.setOnAction(e -> onMoreClicked(getItem(), moreButton));

            VBox texts = new VBox(2, titleLabel, artistLabel);
            HBox.setHgrow(texts, Priority.ALWAYS);
            box = new HBox(2, texts, heartButton, moreButton);
            box.setAlignment(Pos.CENTER_LEFT);

        }

        @Override
        protected void updateItem(Track track, boolean empty) {
            super.updateItem(track, empty);
            if (empty || track == null) {
                setGraphic(null);
            } else {
                titleLabel.setText(track.getTitle());
                artistLabel.setText(track.getArtist());
                boolean liked = likedIds.contains(track.getId());
                heartButton.setText(liked ? "♥" : "♡");
                heartButton.getStyleClass().remove("heart-on");
                if (liked) {
                    heartButton.getStyleClass().add("heart-on");
                }
                moreButton.setText(searchTab.isSelected() ? "+" : "✕"); // "x" removes (from the playlist or the queue)
                setGraphic(box);
            }
        }
    }

    /** "+" in the Search tab: a small menu with your playlists. "x" in the Playlists tab: remove. */
    private void onMoreClicked(Track track, Button anchor) {
        if (track == null) {
            return;
        }
        if (queueTab.isSelected()) {
            actions.onQueueRemove(track);
            return;
        }
        if (!searchTab.isSelected()) {
            actions.onRemoveFromPlaylist(playlistBox.getValue(), track);
            return;
        }
        ContextMenu menu = new ContextMenu();
        MenuItem playNext = new MenuItem("Play next");
        playNext.setOnAction(e -> actions.onAddToQueue(track, true));
        MenuItem toQueue = new MenuItem("Add to queue");
        toQueue.setOnAction(e -> actions.onAddToQueue(track, false));
        menu.getItems().addAll(playNext, toQueue, new SeparatorMenuItem());
        if (playlistBox.getItems().isEmpty()) {
            MenuItem none = new MenuItem("No playlist yet (create one in the Playlists tab)");
            none.setDisable(true);
            menu.getItems().add(none);
        }
        for (Playlist playlist : playlistBox.getItems()) {
            MenuItem item = new MenuItem("Add to " + playlist.getName());
            item.setOnAction(e -> actions.onAddToPlaylist(playlist, track));
            menu.getItems().add(item);
        }
        menu.show(anchor, javafx.geometry.Side.BOTTOM, 0, 0);
    }

    /** Shows or hides the controls that belong to the selected tab (Search, Playlists or Queue). */
    private void updateMode() {
        boolean searching = searchTab.isSelected();
        boolean queueing = queueTab.isSelected();
        boolean playlists = playlistsTab.isSelected();
        searchBox.setVisible(searching);
        searchBox.setManaged(searching);
        for (var node : new javafx.scene.Node[]{playlistBox, playlistButtons}) { // not needed in the Queue tab
            node.setVisible(!queueing);
            node.setManaged(!queueing);
        }
        for (Button button : new Button[]{renameButton, deleteButton}) { // only in the Playlists tab
            button.setVisible(playlists);
            button.setManaged(playlists);
        }
        list.setItems(searching ? searchResults : queueing ? queueTracks : playlistTracks);
        actionButton.setText(searching ? "Add to playlist" : queueing ? "Clear queue" : "Remove from playlist");
        emptyHint.setText(searching
                ? "Loading the top tracks... or type a song or artist above and press Enter."
                : queueing
                ? "The queue is empty. Play a song from a list, or use \"+\" then \"Add to queue\"."
                : "Nothing here yet. Click \"+ New\" to create a playlist, then add songs from the Search tab.");
        list.refresh(); // the buttons of each row change with the tab
    }

    private void search() {
        String text = searchField.getText().strip();
        if (!text.isEmpty()) {
            SearchType type = (SearchType) typeGroup.getSelectedToggle().getUserData();
            actions.onSearch(type.toQuery(text)); // the controller only sees a ready-to-send query
        }
    }

    private void askPlaylistName() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("New playlist");
        dialog.setHeaderText("Name of the new playlist");
        dialog.setContentText("Name:");
        if (getScene() != null) {
            dialog.initOwner(getScene().getWindow());
        }
        dialog.showAndWait()                      // Optional<String>: empty if the user cancelled
                .map(String::strip)
                .filter(name -> !name.isEmpty())
                .ifPresent(actions::onCreatePlaylist);
    }

    private void askNewName() {
        Playlist selected = playlistBox.getValue();
        if (selected == null) {
            return;
        }
        TextInputDialog dialog = new TextInputDialog(selected.getName());
        dialog.setTitle("Rename playlist");
        dialog.setHeaderText("New name for \"" + selected.getName() + "\"");
        dialog.setContentText("Name:");
        if (getScene() != null) {
            dialog.initOwner(getScene().getWindow());
        }
        dialog.showAndWait()
                .map(String::strip)
                .filter(name -> !name.isEmpty() && !name.equals(selected.getName()))
                .ifPresent(name -> actions.onRenamePlaylist(selected, name));
    }

    // ----- Called by the controller -----

    /** Puts the keyboard cursor in the search field so the user can type right away. */
    public void focusSearch() {
        searchField.requestFocus();
    }

    public void setActions(LibraryActions actions) {
        this.actions = actions;
    }

    public void showSearchResults(List<Track> tracks) {
        searchResults.setAll(tracks);
        searchTab.setSelected(true);
    }

    /**
     * @param selectId the playlist to select, or -1 to keep the current selection
     */
    public void showPlaylists(List<Playlist> playlists, int selectId) {
        int keepId = selectId >= 0 ? selectId
                : (playlistBox.getValue() == null ? -1 : playlistBox.getValue().getId());
        updatingPlaylists = true;
        playlistBox.getItems().setAll(playlists);
        playlists.stream()
                .filter(p -> p.getId() == keepId)
                .findFirst()
                .ifPresentOrElse(playlistBox::setValue, () -> playlistBox.setValue(null));
        updatingPlaylists = false;
    }

    /** Tells the panel which songs are liked, so the hearts in the rows are filled. */
    public void setLikedIds(Set<String> ids) {
        likedIds.clear();
        likedIds.addAll(ids);
        list.refresh();
    }

    /** Switches to the Playlists tab (used when a playlist is opened from the profile). */
    public void showPlaylistsTab() {
        playlistsTab.setSelected(true);
    }

    /** The songs that will play next, in order (called whenever the queue changes). */
    public void showQueue(List<Track> upcoming) {
        queueTracks.setAll(upcoming);
    }

    public void showPlaylistTracks(List<Track> tracks) {
        playlistTracks.setAll(tracks);
    }

    /** @return true if the search list currently contains tracks */
    public boolean hasSearchResults() {
        return !searchResults.isEmpty();
    }

    /** @return the selected playlist, or null */
    public Playlist getSelectedPlaylist() {
        return playlistBox.getValue();
    }
}
