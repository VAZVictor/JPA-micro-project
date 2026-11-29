package at.htl.workloads.artist;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ArtistTest {

    @Test
    void noArgConstructorAndScalarAccessorsWork() {
        var artist = new Artist();

        assertNull(artist.getId());
        assertNull(artist.getName());
        assertNull(artist.getCountry());

        artist.setId(17L);
        artist.setName("Artist");
        artist.setCountry("Austria");

        assertEquals(17L, artist.getId());
        assertEquals("Artist", artist.getName());
        assertEquals("Austria", artist.getCountry());
    }
}
