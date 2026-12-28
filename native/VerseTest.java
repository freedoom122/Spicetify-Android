// SPDX-License-Identifier: GPL-3.0-only
package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import static org.junit.Assert.*;
public class VerseTest {
    @Test public void followsLrc(){
        java.util.TreeMap<Long,String> lines=Verse.parse("[ar:test]\n[00:05.5][01:02.30]again\n[00:02.005]start\n[00:60]bad");
        assertEquals(3,lines.size());
        assertNull(lines.floorKey(2004L));
        assertEquals("start",lines.floorEntry(2005L).getValue());
        assertEquals("again",lines.get(5500L));
        assertEquals("again",lines.get(62300L));
        assertTrue(Verse.parse("no tags").isEmpty());
    }
}
