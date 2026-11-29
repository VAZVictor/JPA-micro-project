package at.htl.workloads.playlist;

import at.htl.model.playlist.ReorderPlaylistRequest;
import at.htl.workloads.artist.Artist;
import at.htl.workloads.audioItem.AudioItemRepository;
import at.htl.workloads.audioItem.Track;
import at.htl.workloads.user.User;
import at.htl.workloads.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaylistReorderTest {

    @Mock
    PlaylistRepository playlistRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    AudioItemRepository audioItemRepository;

    private PlaylistServiceImpl playlistService;

    @BeforeEach
    void setUp() {
        playlistService = new PlaylistServiceImpl(
                playlistRepository, userRepository, audioItemRepository, new PlaylistMapper());
    }

    @Test
    void reorderRekeysEntriesAndPreservesAudioItemsAndAddedTimes() {
        var playlist = playlistWithEntries();
        when(playlistRepository.findById(42L)).thenReturn(Optional.of(playlist));

        var result = playlistService.reorder(42L, new ReorderPlaylistRequest(List.of(3, 1, 2)));

        verify(playlistRepository).flush();
        assertEquals(List.of(1, 2, 3), playlist.getEntries().stream()
                .map(entry -> entry.getId().getPosition())
                .toList());
        assertEquals(List.of(13L, 11L, 12L), playlist.getEntries().stream()
                .map(entry -> entry.getAudioItem().getId())
                .toList());
        assertEquals(List.of(
                        LocalDateTime.of(2026, 1, 3, 12, 0),
                        LocalDateTime.of(2026, 1, 1, 12, 0),
                        LocalDateTime.of(2026, 1, 2, 12, 0)),
                playlist.getEntries().stream()
                        .map(PlaylistEntry::getAddedAt)
                        .toList());
        assertEquals(List.of(13L, 11L, 12L), result.entries().stream()
                .map(entry -> entry.audioItemId())
                .toList());
    }

    private static Playlist playlistWithEntries() {
        var playlist = new Playlist();
        playlist.setId(42L);
        playlist.setUser(user(7L, "listener"));
        var entries = new ArrayList<PlaylistEntry>();
        for (int position = 1; position <= 3; position++) {
            var entry = new PlaylistEntry();
            entry.setId(new PlaylistEntryId(42L, position));
            entry.setPlaylist(playlist);
            entry.setAudioItem(track(10L + position, "Track " + position));
            entry.setAddedAt(LocalDateTime.of(2026, 1, position, 12, 0));
            entries.add(entry);
        }
        playlist.setEntries(entries);
        return playlist;
    }

    private static User user(Long id, String username) {
        var user = new User();
        user.setId(id);
        user.setUsername(username);
        return user;
    }

    private static Track track(Long id, String title) {
        var artist = new Artist();
        artist.setId(99L);
        artist.setName("Artist");
        var track = new Track();
        track.setId(id);
        track.setTitle(title);
        track.setDurationSeconds(180);
        track.setArtist(artist);
        return track;
    }
}
