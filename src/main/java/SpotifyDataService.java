import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import se.michaelthelin.spotify.SpotifyApi;
import se.michaelthelin.spotify.model_objects.IPlaylistItem;
import se.michaelthelin.spotify.model_objects.specification.ArtistSimplified;
import se.michaelthelin.spotify.model_objects.specification.Paging;
import se.michaelthelin.spotify.model_objects.specification.PagingCursorbased;
import se.michaelthelin.spotify.model_objects.specification.PlayHistory;
import se.michaelthelin.spotify.model_objects.specification.PlaylistSimplified;
import se.michaelthelin.spotify.model_objects.specification.PlaylistTrack;
import se.michaelthelin.spotify.model_objects.specification.Track;
import se.michaelthelin.spotify.model_objects.specification.User;

public class SpotifyDataService {

    private final SpotifyApi spotifyApi;

    public SpotifyDataService(SpotifyApi spotifyApi) {
        this.spotifyApi = spotifyApi;
    }

    public String getUserDisplayName() {
        try {
            User user = spotifyApi.getCurrentUsersProfile().build().execute();
            return user.getDisplayName();
        } catch (Exception e) {
            System.err.println("Failed to fetch user profile: " + e.getMessage());
            return "Unknown User";
        }
    }

    public List<PlaylistItem> getUserPlaylists() {
        List<PlaylistItem> playlists = new ArrayList<>();
        try {
            Paging<PlaylistSimplified> playlistPaging = spotifyApi
                    .getListOfCurrentUsersPlaylists()
                    .limit(20)
                    .build()
                    .execute();

            for (PlaylistSimplified playlist : playlistPaging.getItems()) {
                playlists.add(new PlaylistItem(playlist.getId(), playlist.getName()));
            }
        } catch (Exception e) {
            System.err.println("Failed to fetch playlists: " + e.getMessage());
        }
        return playlists;
    }

    public List<TrackItem> getPlaylistTracks(String playlistId) {
        List<TrackItem> tracks = new ArrayList<>();
        try {
            Paging<PlaylistTrack> trackPaging = spotifyApi
                    .getPlaylistsItems(playlistId)
                    .limit(50)
                    .build()
                    .execute();

            for (PlaylistTrack item : trackPaging.getItems()) {
                IPlaylistItem raw = item.getTrack();
                if (raw instanceof Track track) {
                    tracks.add(toTrackItem(track, false));
                }
            }
        } catch (Exception e) {
            System.err.println("Failed to fetch playlist tracks: " + e.getMessage());
        }
        return tracks;
    }

    public List<TrackItem> getRecentlyPlayedTracks() {
        List<TrackItem> tracks = new ArrayList<>();
        try {
            PagingCursorbased<PlayHistory> recentPaging = spotifyApi
                    .getCurrentUsersRecentlyPlayedTracks()
                    .limit(20)
                    .build()
                    .execute();

            for (PlayHistory item : recentPaging.getItems()) {
                Track track = item.getTrack();
                if (track != null) {
                    tracks.add(toTrackItem(track, false));
                }
            }
        } catch (Exception e) {
            System.err.println("Failed to fetch recently played: " + e.getMessage());
        }
        return tracks;
    }

    /** Generates recommendations from seed tracks while filtering out recent duplicates. */
    public List<TrackItem> getRecommendations(List<TrackItem> seedTracks, Set<String> historyIds, boolean allowRepeats) {
        List<TrackItem> results = new ArrayList<>();
        if (seedTracks == null || seedTracks.isEmpty()) return results;

        try {
            List<String> seedIds = new ArrayList<>();
            for (int i = 0; i < Math.min(5, seedTracks.size()); i++) {
                seedIds.add(seedTracks.get(i).id());
            }

            var recs = spotifyApi.getRecommendations()
                    .seed_tracks(String.join(",", seedIds))
                    .limit(15)
                    .build()
                    .execute();

            for (Track track : recs.getTracks()) {
                if (!allowRepeats && historyIds.contains(track.getId())) {
                    continue;
                }
                historyIds.add(track.getId());
                results.add(toTrackItem(track, true));
            }
        } catch (Exception e) {
            System.err.println("Failed to generate recommendations: " + e.getMessage());
        }
        return results;
    }

    private TrackItem toTrackItem(Track track, boolean isNewRec) {
        String title = isNewRec ? "[NEW] " + track.getName() : track.getName();
        String artistNames = formatArtists(track.getArtists());
        String albumName = track.getAlbum() != null ? track.getAlbum().getName() : "Unknown Album";
        String releaseDate = track.getAlbum() != null ? track.getAlbum().getReleaseDate() : "Unknown";
        return new TrackItem(
                track.getId(),
                title,
                artistNames,
                albumName,
                track.getDurationMs(),
                releaseDate
        );
    }

    private String formatArtists(ArtistSimplified[] artists) {
        if (artists == null || artists.length == 0) return "Unknown Artist";
        List<String> names = new ArrayList<>();
        for (ArtistSimplified a : artists) {
            names.add(a.getName());
        }
        return String.join(", ", names);
    }
}