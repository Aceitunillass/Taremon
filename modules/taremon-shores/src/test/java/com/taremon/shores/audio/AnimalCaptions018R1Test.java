package com.taremon.shores.audio;
import com.taremon.shores.audio.whale.WhaleLanguage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnimalCaptions018R1Test {
 @Test void everyWhaleWordHasAnEnglishNaturalCaption(){for(var word:WhaleLanguage.Word.values()){var c=AnimalCaptions.whale(word);assertFalse(c.text().isBlank());assertFalse(c.line("Whale #05").contains(word.name()));}assertEquals("Whale #05 asks \"Anyone there?\"",AnimalCaptions.whale(WhaleLanguage.Word.CONTACTO).line("Whale #05"));assertEquals("Where are you all?",AnimalCaptions.whale(WhaleLanguage.Word.BUSCAR).text());}
 @Test void mechanicalSoundsAreNeverPresentedAsSpeech(){for(String cue:new String[]{"bubbles","burrowing","shell movement","clicks"}){var c=AnimalCaptions.sound(cue);assertEquals("",c.verb());assertFalse(c.line("Clam #05").contains("says"));}assertEquals("Clam #05: Shell rattles",AnimalCaptions.sound("shell movement").line("Clam #05"));}
}
