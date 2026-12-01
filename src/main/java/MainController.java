import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import se.michaelthelin.spotify.SpotifyApi;

public class MainController {
    @FXML private Label acc_name;
    @FXML private Label playlist_title;
    @FXML private Label song_title;
    @FXML private ListView<PlaylistItem> playlist_list;
    @FXML private ListView<TrackItem> song_list;
    @FXML private ListView<String> data_list;
    @FXML private MenuItem linkSpotify;
    @FXML private MenuItem toggleRepeatsItem;

    private SpotifyDataService dataService;
    private final Set<String> recommendedHistory = new HashSet<>();
    private boolean allowRepeats = false;

    @FXML
    private void initialize() {
        acc_name.setText("Not linked");
        playlist_title.setText("Select a playlist");
        song_title.setText("Song details");

        // Load tracks when a playlist is selected
        playlist_list.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            if (sel == null || dataService == null) return;

            playlist_title.setText("Loading " + sel.name() + "...");
            song_list.getItems().clear();
            data_list.getItems().clear();

            new Thread(() -> {
                List<TrackItem> tracks = dataService.getPlaylistTracks(sel.id());
                for (TrackItem t : tracks) {
                    recommendedHistory.add(t.id()); // Avoid recommending songs already in this playlist
                }
                Platform.runLater(() -> {
                    playlist_title.setText(sel.name() + " (" + tracks.size() + " songs)");
                    song_list.getItems().setAll(tracks);
                });
            }).start();
        });

        // Show song details when a track is selected
        song_list.getSelectionModel().selectedItemProperty().addListener((obs, old, track) -> {
            if (track == null) return;

            song_title.setText(track.name());
            int totalSec = track.durationMs() / 1000;
            String duration = String.format("%d:%02d", totalSec / 60, totalSec % 60);

            data_list.getItems().setAll(
                    "Title: " + track.name(),
                    "Artist: " + track.artists(),
                    "Album: " + track.album(),
                    "Release Date: " + track.releaseDate(),
                    "Duration: " + duration
            );
        });
    }

    @FXML
    private void onLinkSpotify() {
        linkSpotify.setDisable(true);
        acc_name.setText("Opening browser...");

        new Thread(() -> {
            try {
                SpotifyApi api = spotify_auth.link();
                dataService = new SpotifyDataService(api);

                String userName = dataService.getUserDisplayName();
                List<PlaylistItem> playlists = dataService.getUserPlaylists();

                Platform.runLater(() -> {
                    acc_name.setText(userName);
                    playlist_list.getItems().setAll(playlists);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    acc_name.setText("Error: " + ex.getMessage());
                    linkSpotify.setDisable(false);
                });
            }
        }).start();
    }

    @FXML
    private void onToggleRepeats() {
        allowRepeats = !allowRepeats;
        toggleRepeatsItem.setText("Allow Repeats (Currently: " + (allowRepeats ? "ON" : "OFF") + ")");
    }

    @FXML
    private void onRecommendFromPlaylist() {
        if (dataService == null || song_list.getItems().isEmpty()) {
            song_title.setText("Select a playlist first");
            return;
        }
        List<TrackItem> seeds = new ArrayList<>(song_list.getItems());
        runRecommendationMode("Playlist Mode", seeds);
    }

    @FXML
    private void onRecommendFromRecent() {
        if (dataService == null) {
            song_title.setText("Link Spotify first");
            return;
        }
        song_title.setText("Loading recent history...");
        new Thread(() -> {
            List<TrackItem> recentSeeds = dataService.getRecentlyPlayedTracks();
            for (TrackItem t : recentSeeds) {
                recommendedHistory.add(t.id());
            }
            runRecommendationMode("Recently Played Mode", recentSeeds);
        }).start();
    }

    private void runRecommendationMode(String modeLabel, List<TrackItem> seeds) {
        Platform.runLater(() -> song_title.setText("Generating (" + modeLabel + ")..."));
        new Thread(() -> {
            List<TrackItem> recs = dataService.getRecommendations(seeds, recommendedHistory, allowRepeats);
            Platform.runLater(() -> {
                song_title.setText(modeLabel + " (" + recs.size() + " new)");
                data_list.getItems().clear();
                if (recs.isEmpty()) {
                    data_list.getItems().add("No new songs found (duplicates filtered).");
                } else {
                    for (TrackItem t : recs) {
                        data_list.getItems().add(t.name() + " - " + t.artists() + " (" + t.album() + ")");
                    }
                }
            });
        }).start();
    }

    @FXML
    private void onClose() {
        Platform.exit();
    }
}