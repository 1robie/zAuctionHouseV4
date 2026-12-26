package fr.maxlego08.zauctionhouse.api.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests de {@link SearchTextNormalizer#normalize} : NFKC, petites capitales et minuscules.
 */
class SearchTextNormalizerTest {

    @Test
    @DisplayName("null et chaine vide donnent une chaine vide")
    void normalize_nullOrEmpty_isEmpty() {
        assertEquals("", SearchTextNormalizer.normalize(null));
        assertEquals("", SearchTextNormalizer.normalize(""));
    }

    @Test
    @DisplayName("les petites capitales sont converties en ASCII minuscule")
    void normalize_smallCaps() {
        assertEquals("sandaly", SearchTextNormalizer.normalize("sᴀɴᴅᴀʟʏ"));
        assertEquals("sandaly poslanca", SearchTextNormalizer.normalize("Sᴀɴᴅᴀʟʏ Pᴏsʟᴀɴᴄᴀ"));
    }

    @Test
    @DisplayName("tout l'alphabet en petites capitales (sauf x) est reconnu")
    void normalize_fullSmallCapsAlphabet() {
        assertEquals("abcdefghijklmnopqrstuvwyz", SearchTextNormalizer.normalize("ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘꞯʀꜱᴛᴜᴠᴡʏᴢ"));
    }

    @Test
    @DisplayName("le texte ASCII est simplement mis en minuscules")
    void normalize_ascii_lowerCased() {
        assertEquals("epic sword", SearchTextNormalizer.normalize("Epic SWORD"));
        assertEquals("diamond_sword", SearchTextNormalizer.normalize("DIAMOND_SWORD"));
    }

    @Test
    @DisplayName("NFKC replie les caracteres de compatibilite (pleine chasse)")
    void normalize_nfkc() {
        assertEquals("sword", SearchTextNormalizer.normalize("ＳＷＯＲＤ"));
    }
}
