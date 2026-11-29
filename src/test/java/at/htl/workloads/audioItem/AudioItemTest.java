package at.htl.workloads.audioItem;

import at.htl.workloads.artist.Artist;
import at.htl.workloads.genre.Genre;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class AudioItemTest {

    @Test
    void inheritedIdAccessorsRoundTripForBothSubtypes() {
        var track = new Track();
        var episode = new PodcastEpisode();

        assertNull(track.getId());
        assertNull(episode.getId());
        track.setId(31L);
        episode.setId(32L);

        assertEquals(31L, track.getId());
        assertEquals(32L, episode.getId());
    }

    @Test
    void inheritedScalarAccessorsRoundTripForBothSubtypes() {
        var track = new Track();
        var episode = new PodcastEpisode();

        track.setTitle("Track title");
        track.setDurationSeconds(210);
        episode.setTitle("Episode title");
        episode.setDurationSeconds(1800);

        assertEquals("Track title", track.getTitle());
        assertEquals(210, track.getDurationSeconds());
        assertEquals("Episode title", episode.getTitle());
        assertEquals(1800, episode.getDurationSeconds());
    }

    @Test
    void artistReferenceAccessorsRoundTrip() {
        var track = new Track();
        var artist = new Artist();
        artist.setName("Artist");

        assertNull(track.getArtist());
        track.setArtist(artist);

        assertSame(artist, track.getArtist());
    }

    @Test
    void genreLinksCanBeReplaced() {
        var track = new Track();
        var firstGenre = new Genre();
        firstGenre.setName("Rock");
        var secondGenre = new Genre();
        secondGenre.setName("Pop");

        track.setGenres(Set.of(firstGenre));
        assertEquals(Set.of(firstGenre), track.getGenres());

        track.setGenres(Set.of(secondGenre));
        assertEquals(Set.of(secondGenre), track.getGenres());
    }
}
