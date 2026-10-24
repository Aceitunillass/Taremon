package com.taremon.shores.audio;
import com.taremon.shores.audio.whale.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
class WhaleProtocolTest {
 private WhaleNetwork.Vocal packet(int word,float pitch){return new WhaleNetwork.Vocal(new UUID(1,2),new UUID(3,4),new UUID(5,6),44,word,"minecraft:overworld",100,106,pitch,1);}
 @Test void actualNeoForgePayloadCodecRoundTripsWithLessThan128Bytes(){var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{var v=packet(4,.9f);WhaleNetwork.Vocal.CODEC.encode(b,v);assertTrue(b.readableBytes()<128);assertEquals(v,WhaleNetwork.Vocal.CODEC.decode(b));assertEquals(0,b.readableBytes());}finally{b.release();}}
 @Test void invalidWordsPitchesAndCalendarAreRejected(){assertThrows(IllegalArgumentException.class,()->packet(20,1));assertThrows(IllegalArgumentException.class,()->packet(-2,1));assertThrows(IllegalArgumentException.class,()->packet(0,Float.NaN));assertThrows(IllegalArgumentException.class,()->packet(0,3));assertThrows(IllegalArgumentException.class,()->new WhaleNetwork.Vocal(new UUID(1,2),new UUID(3,4),new UUID(5,6),1,1,"minecraft:overworld",100,99,1,1));}
 @Test void cancellationsTombstoneFutureDuplicateStarts(){var g=new WhaleReception();var id=new UUID(2,3);g.cancel(id,102);assertFalse(g.accept(id,100,106,103));g.clear();assertTrue(g.accept(id,100,106,103));}
}
