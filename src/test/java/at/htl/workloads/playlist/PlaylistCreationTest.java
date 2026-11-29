package at.htl.workloads.playlist;

import at.htl.model.playlist.CreatePlaylistRequest;
import at.htl.workloads.artist.Artist;
import at.htl.workloads.audioItem.AudioItemRepository;
import at.htl.workloads.audioItem.Track;
import at.htl.workloads.user.User;
import at.htl.workloads.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaylistCreationTest {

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
    void createPlaylistKeepsDuplicateItemsAtDistinctPositions() {
        var user = user(7L, "listener");
        var firstTrack = track(11L, "First");
        var secondTrack = track(12L, "Second");
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(audioItemRepository.findById(11L)).thenReturn(Optional.of(firstTrack));
        when(audioItemRepository.findById(12L)).thenReturn(Optional.of(secondTrack));
        doAnswer(invocation -> {
            ((Playlist) invocation.getArgument(0)).setId(42L);
            return null;
        }).when(playlistRepository).add(any(Playlist.class));

        var result = playlistService.createPlaylist(
                new CreatePlaylistRequest(7L, "Mix", null, List.of(11L, 12L, 11L)));

        var captor = ArgumentCaptor.forClass(Playlist.class);
        verify(playlistRepository).add(captor.capture());
        var playlist = captor.getValue();
        assertSame(user, playlist.getUser());
        assertEquals(List.of(1, 2, 3), playlist.getEntries().stream()
                .map(entry -> entry.getId().getPosition())
                .toList());
        assertEquals(List.of(11L, 12L, 11L), playlist.getEntries().stream()
                .map(entry -> entry.getAudioItem().getId())
                .toList());
        assertEquals(List.of(42L, 42L, 42L), playlist.getEntries().stream()
                .map(entry -> entry.getId().getPlaylistId())
                .toList());
        playlist.getEntries().forEach(entry -> assertNotNull(entry.getAddedAt()));
        assertEquals(List.of(1, 2, 3), result.entries().stream()
                .map(entry -> entry.position())
                .toList());
        assertEquals(List.of(11L, 12L, 11L), result.entries().stream()
                .map(entry -> entry.audioItemId())
                .toList());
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
