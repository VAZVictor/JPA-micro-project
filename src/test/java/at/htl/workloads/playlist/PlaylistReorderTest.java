package at.htl.workloads.playlist;

import at.htl.error.InvalidRequestException;
import at.htl.model.playlist.PlaylistDTO;
import at.htl.model.playlist.PlaylistEntryDTO;
import at.htl.model.playlist.ReorderPlaylistRequest;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression test for the composite key {@code (playlist_id, position)}.
 * <p>
 * Reordering rewrites the entries: the old ones are orphan-removed and new ones with the same
 * key values are added. Without the explicit {@code flush()} in
 * {@code PlaylistServiceImpl.rewriteEntries} the removed entries are still in the persistence
 * context, so adding {@code new PlaylistEntryId(1, 1)} again fails with
 * {@code EntityExistsException} ("a different object with the same identifier value was already
 * associated"). Verified by commenting out the flush: two of these tests turn red.
 * <p>
 * Seed playlist 1: position 1 = Bungalow, 2 = Bologna, 3 = Luzia.
 */
@QuarkusTest
class PlaylistReorderTest {

    @Inject
    PlaylistService playlistService;

    @Inject
    EntityManager em;

    @Test
    @TestTransaction
    void reorderRewritesPositionsWithoutKeyCollision() {
        playlistService.reorder(1L, new ReorderPlaylistRequest(List.of(3, 1, 2)));
        em.flush();
        em.clear();

        var playlist = playlistService.getPlaylist(1L);
        assertEquals(List.of(1, 2, 3), positions(playlist));
        assertEquals(List.of("Luzia", "Bungalow", "Bologna"), titles(playlist));
    }

    @Test
    @TestTransaction
    void removingAnEntryClosesTheGap() {
        playlistService.removeEntry(1L, 2);
        em.flush();
        em.clear();

        var playlist = playlistService.getPlaylist(1L);
        assertEquals(List.of(1, 2), positions(playlist));
        assertEquals(List.of("Bungalow", "Luzia"), titles(playlist));
    }

    @Test
    @TestTransaction
    void reorderRejectsIncompletePositionList() {
        assertThrows(InvalidRequestException.class,
                () -> playlistService.reorder(1L, new ReorderPlaylistRequest(List.of(1, 2))));
    }

    private static List<Integer> positions(PlaylistDTO playlist) {
        return playlist.entries().stream().map(PlaylistEntryDTO::position).toList();
    }

    private static List<String> titles(PlaylistDTO playlist) {
        return playlist.entries().stream().map(PlaylistEntryDTO::title).toList();
    }
}
