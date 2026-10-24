package com.taremon.shores.audio;
import com.taremon.shores.audio.whale.WhaleHearing;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WhaleHearingTest {
 @Test void missingPrefixCannotCauseReply(){var m=new WhaleHearing();var voice=UUID.randomUUID();var phrase=UUID.randomUUID();assertFalse(m.familiar(voice,0));assertFalse(m.word(voice,phrase,1,2,10));assertTrue(m.familiar(voice,11));}
 @Test void completePhraseAndResponseMustBeActuallyReceived(){var a=new WhaleHearing();var b=new WhaleHearing();var first=UUID.randomUUID();var second=UUID.randomUUID();var phrase=UUID.randomUUID();assertFalse(b.word(first,phrase,0,2,0));assertTrue(b.word(first,phrase,1,2,10));assertFalse(a.familiar(second,11));assertTrue(a.word(second,UUID.randomUUID(),0,1,20));assertTrue(a.familiar(second,21));}
 @Test void unrelatedOrLateWordsCannotFinishAnotherPhrase(){var m=new WhaleHearing();var voice=UUID.randomUUID();var p=UUID.randomUUID();assertFalse(m.word(voice,p,0,2,0));assertFalse(m.word(voice,UUID.randomUUID(),1,2,1));assertFalse(m.word(voice,p,1,2,1300));m.prune(2600);assertFalse(m.familiar(voice,2600));}
}
