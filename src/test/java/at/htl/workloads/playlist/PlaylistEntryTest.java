package at.htl.workloads.playlist;

import at.htl.workloads.audioItem.Track;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class PlaylistEntryTest {

    @Test
    void noArgConstructorAndPropertyAccessorsWork() {
        var entry = new PlaylistEntry();
        var id = new PlaylistEntryId(21L, 3);
        var playlist = new Playlist();
        var track = new Track();
        var addedAt = LocalDateTime.of(2025, 1, 2, 3, 4);

        assertNull(entry.getId());
        assertNull(entry.getPlaylist());
        assertNull(entry.getAudioItem());
        assertNull(entry.getAddedAt());

        entry.setId(id);
        entry.setPlaylist(playlist);
        entry.setAudioItem(track);
        entry.setAddedAt(addedAt);

        assertSame(id, entry.getId());
        assertSame(playlist, entry.getPlaylist());
        assertSame(track, entry.getAudioItem());
        assertEquals(3, entry.getId().getPosition());
        assertEquals(addedAt, entry.getAddedAt());
    }
}
