package com.taremon.shores.audio;
import com.taremon.shores.audio.whale.*;
import com.taremon.anchorlib.environment.AnchorGeometry;
import com.taremon.anchorlib.environmentmodule.structure.StructureNetwork;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SpeechProtocol018Test {
 @Test void animalCaptionKeepsSpeakerIdentityAndMessage(){var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{var p=new AnimalSpeechNetwork.Speech("minecraft:overworld",new UUID(3,7),10,"Gull #05","FOOD",123,24,2,4,8);AnimalSpeechNetwork.Speech.CODEC.encode(b,p);assertEquals(p,AnimalSpeechNetwork.Speech.CODEC.decode(b));assertEquals(0,b.readableBytes());}finally{b.release();}}
 @Test void whaleWordCarriesTheActualInspectorLabel(){var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{var p=new WhaleNetwork.Vocal(new UUID(1,2),new UUID(3,4),new UUID(5,6),4,3,"minecraft:overworld",100,106,1,1,"Blue Whale #23");WhaleNetwork.Vocal.CODEC.encode(b,p);assertEquals(p,WhaleNetwork.Vocal.CODEC.decode(b));}finally{b.release();}}
 @Test void largestOpticsPacketFitsClientPayloadLimitAndKeepsUnknownWater(){var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{var g=AnchorGeometry.CUBE_93;float[] data=new float[g.cellCount()*2];Arrays.fill(data,Float.NaN);data[50]=64;data[51]=.8f;var p=new StructureNetwork.Optics("minecraft:overworld",new BlockPos(3,8,4),99,g,data);StructureNetwork.Optics.CODEC.encode(b,p);assertTrue(b.readableBytes()<1048576);var q=StructureNetwork.Optics.CODEC.decode(b);assertEquals(g,q.geometry());assertEquals(p.anchor(),q.anchor());assertArrayEquals(data,q.values());assertEquals(0,b.readableBytes());}finally{b.release();}}
 @Test void readinessProgressCodecDoesNotLoseItsStageOrEpoch(){var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{var p=new StructureNetwork.Progress("minecraft:overworld",BlockPos.ZERO,18,.94f,true,"Preparing underwater light");StructureNetwork.Progress.CODEC.encode(b,p);assertEquals(p,StructureNetwork.Progress.CODEC.decode(b));}finally{b.release();}}
}
