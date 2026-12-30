package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.NormalFacingDapHandler;
import com.cooptest.PactHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.google.gson.Gson;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Native charged mutual interaction, original hold/seal clocks and real command/stat writes. */
public final class PactInputAudit {
    private static final boolean HOST="host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final Set<UUID> ready=new HashSet<>(),ack=new HashSet<>();
    private static final Set<String> messages=new HashSet<>();
    private static int phase,pending,pendingTicks,matchingTicks,ticks,clientTicks,starts,seals,counts,declares,loopSends,chargeSends;
    private static boolean listening,sentReady,pulsed,gDown,sawEnd;
    private static volatile int audioLoaded;
    private static volatile String audioFailure="";
    private static Map<String,Integer> baseline;

    public static boolean enabled(){return Boolean.getBoolean("coopmoves.pactInputAudit");}
    private static void record(String label,Object value){System.out.println("[Pact Input] "+label+": "+new Gson().toJson(value));}
    public static Boolean rawKeyOverride(int code){var key=ChargedDapClientHandler.getChargedDapKey();return enabled()&&key!=null&&KeyBindingHelper.getBoundKeyOf(key).getValue()==code?gDown:null;}
    private static void key(boolean down){gDown=down;ChargedDapClientHandler.getChargedDapKey().setDown(down);}
    public static void sent(CustomPacketPayload packet){
        if(!enabled())return;
        if(packet instanceof ChargedDapHandler.ChargeStartPayload){chargeSends++;record("Charge send",Map.of("phase",pending,"count",chargeSends));}
        else if(packet instanceof NormalFacingDapHandler.DapLoopHoldPayload)loopSends++;
    }
    public static void message(String text,boolean overlay){
        if(!enabled())return;
        String plain=ChatFormatting.stripFormatting(text);messages.add(plain);
        if(!overlay||plain.contains("PACT"))record("Message",Map.of("phase",pending,"text",plain,"overlay",overlay));
    }
    public static void audio(Identifier resource,boolean loaded,Throwable failure){
        if(!enabled())return;
        if(loaded)audioLoaded++;else audioFailure=String.valueOf(failure);
        record("Audio",Map.of("resource",resource.toString(),"loaded",loaded,"failure",failure==null?"":failure.toString()));
    }
    public static void counted(ServerPlayer a,ServerPlayer b){
        if(!enabled())return;counts++;record("Counted",Map.of("index",counts,"bond",bond(a,b)));
    }
    public static void handshake(ServerPlayer a,ServerPlayer b){
        if(!enabled())return;starts++;Object p=pacts().get(a.getUUID());
        record("Handshake",Map.of("index",starts,"hasPact",p!=null,"confirmed",p!=null&&(boolean)value(p,"confirmed"),"bond",bond(a,b)));
    }
    public static void sealed(ServerPlayer a,ServerPlayer b){
        if(!enabled())return;seals++;Object p=pacts().get(a.getUUID()),s=((Map<?,?>)field("sealing")).get(a.getUUID());
        long start=Math.max(((Number)value(s,"startedA")).longValue(),((Number)value(s,"startedB")).longValue());
        long elapsed=System.currentTimeMillis()-start;
        if(elapsed<2000||p==null||p!=pacts().get(b.getUUID()))throw new AssertionError("Pact bypassed original paired hold/seal entry");
        record("Sealed",Map.of("index",seals,"elapsed",elapsed,"confirmed",value(p,"confirmed"),"bond",bond(a,b)));
    }
    public static void declared(ServerPlayer a,ServerPlayer b){
        if(!enabled())return;declares++;record("Declared",Map.of("index",declares,"hasPact",pacts().containsKey(a.getUUID()),"bond",bond(a,b),"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));
    }
    public static void init(){
        PayloadTypeRegistry.playS2C().register(Request.TYPE,Request.CODEC);PayloadTypeRegistry.playC2S().register(Reply.TYPE,Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE,(packet,context)->context.client().execute(()->{
            if(packet.phase==15){key(false);System.out.println("[Pact Input] COMPLETE on "+(HOST?"host":"guest"));context.client().stop();}
            else{pending=packet.phase;pendingTicks=matchingTicks=0;pulsed=false;if(Set.of(7,12,13,14).contains(pending))messages.clear();if(pending==5||pending==11)sawEnd=false;}
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE,(packet,context)->{
            if(!packet.success)throw new AssertionError("Pact client "+context.player().getName().getString()+": "+packet.detail);
            if(packet.phase==0)ready.add(context.player().getUUID());
            else if(packet.phase==phase){ack.add(context.player().getUUID());System.out.println("[Pact Input] Verified phase "+phase+" on "+context.player().getName().getString()+": "+packet.detail);}
        });
        ClientTickEvents.END_CLIENT_TICK.register(PactInputAudit::client);
        if(HOST)ServerTickEvents.END_SERVER_TICK.register(PactInputAudit::server);
    }
    private static void client(Minecraft client){
        client.options.pauseOnLostFocus=false;if(++clientTicks>3600)throw new AssertionError("Pact client timed out at "+pending);
        if(client.player==null||client.level==null)return;
        if(HOST&&!listening&&client.getSingleplayerServer()!=null){listening=true;client.getSingleplayerServer().execute(()->{
            try{var s=client.getSingleplayerServer();s.setUsesAuthentication(false);s.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"),Integer.getInteger("coopmoves.networkAuditPort",25579));
                System.out.println("[Pact Input] Listening on loopback");}catch(java.io.IOException e){throw new IllegalStateException(e);}
        });}
        if(!sentReady){sentReady=true;ClientPlayNetworking.send(new Reply(0,true,"ready"));}
        if(pending==0)return;pendingTicks++;
        var actors=client.level.players().stream().filter(p->Set.of("AuditHost","AuditGuest").contains(p.getName().getString())).toList();
        if(actors.size()!=2)return;
        var peer=actors.stream().filter(p->p!=client.player).findFirst().orElseThrow();
        var clips=actors.stream().map(p->StrongSlapInputNetworkAudit.animation(client,p.getUUID())).toList();
        boolean frozen=ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen(),face=ChargedDapClientHandler.isInFaceDapSession(),fp=FirstPersonAnimationTest.isActive();
        if(!pulsed){
            if(pending==1||pending==8){key(true);pulsed=true;}
            else if(HOST&&pending==2||!HOST&&pending==3||pending==9){NormalFacingNetworkAudit.interact(client,peer);pulsed=true;record("Native interact",Map.of("phase",pending,"target",peer.getName().getString()));}
            else if(pending==5||pending==11){key(false);pulsed=true;}
            else if(pending==7){command(client,"handshake");command(client,"handshake "+peer.getName().getString());pulsed=true;}
            else if(pending==12&&HOST){command(client,"handshake AuditGuest broken");pulsed=true;}
            else if(pending==13){command(client,HOST?"handshake AuditGuest broken":"handshake");pulsed=true;}
            else if(pending==14){command(client,"handshake "+peer.getName().getString());pulsed=true;}
        }
        if((pending==4||pending==10)&&!audioFailure.isEmpty())throw new AssertionError("Friendship sound failed native decode: "+audioFailure);
        if(clips.stream().allMatch("dap_hold_end"::equals))sawEnd=true;
        boolean recovered=clips.stream().allMatch(String::isEmpty)&&!face&&!frozen&&!fp&&!ChargedDapClientHandler.isLocalPlayerCharging()
            &&actors.stream().allMatch(p->p.isAlive()&&p.onGround())&&ClientAccess.screen(client)==null;
        boolean loop=clips.stream().allMatch("dap_loop"::equals)&&face&&frozen&&fp;
        boolean matched=switch(pending){
            case -2->client.level.getBlockState(new BlockPos(0,80,0)).is(Blocks.GRASS_BLOCK);
            case -1->recovered&&client.player.getHealth()==20;
            case 1,2,8->ChargedDapClientHandler.isLocalPlayerCharging()&&ChargedDapClientHandler.getLocalChargePercent()>=.99&&fp;
            case 3,9->face&&frozen&&fp&&clips.stream().allMatch("dap_hit_face"::equals);
            case 4->loop&&contains("PACT SEALED")&&audioLoaded>0;
            case 5->sawEnd&&!face&&!frozen;
            case 6->recovered;
            case 7->contains("Not confirmed")&&contains("Handshakes")&&contains(peer.getName().getString()+"'s record");
            case 10->loop&&contains("PACT CONFIRMED")&&audioLoaded>0;
            case 11->recovered&&sawEnd;
            case 12->contains(HOST?"PACT BROKEN":"YOU BROKE THE PACT")&&recovered;
            case 13->contains(HOST?"You have no pact with":"No active pact")&&recovered;
            case 14->contains("With you:")&&contains("Betrayed")&&recovered;
            default->throw new AssertionError(pending);
        };
        matchingTicks=matched?matchingTicks+1:0;
        if(matchingTicks>=4||pendingTicks>500){
            boolean inputChecked=matched&&Set.of(6,11,14).contains(pending);
            if(inputChecked){client.options.keyUp.setDown(true);client.player.input.tick();boolean moves=client.player.input.keyPresses.forward();client.options.keyUp.setDown(false);client.player.input.tick();if(!moves)throw new AssertionError("Pact retained movement freeze");}
            String detail="pal="+clips+", firstPerson="+fp+", frozen="+frozen+", face="+face+", health="+client.player.getHealth()+", audio="+audioLoaded
                +", loopSends="+loopSends+", charges="+chargeSends+", ground="+client.player.onGround()+", end="+sawEnd+", observedTicks="+matchingTicks+", inputChecked="+inputChecked;
            ClientPlayNetworking.send(new Reply(pending,matched,detail));pending=0;if(!matched)throw new AssertionError(detail);
        }
    }
    private static boolean contains(String text){return messages.stream().anyMatch(message->message.contains(text));}
    private static void command(Minecraft client,String text){record("Command",Map.of("phase",pending,"text",text));client.getConnection().sendCommand(text);}
    private static void server(MinecraftServer server){
        if(++ticks>3600)throw new AssertionError("Pact server timed out at "+phase);
        var a=server.getPlayerList().getPlayerByName("AuditHost");var b=server.getPlayerList().getPlayerByName("AuditGuest");if(a==null||b==null||ready.size()!=2)return;
        if(phase==0){
            var c=CoopMovesConfig.get();if(!c.enablePact||!c.noGriefMode||c.pactSealHoldMs!=2000||c.pactHoldTimeoutMs!=400||c.pactDurationMs!=1800000)throw new AssertionError("Pact fixture changed original timings");
            for(int x=-8;x<=16;x++)for(int z=-8;z<=8;z++)a.level().setBlock(new BlockPos(x,80,z),Blocks.GRASS_BLOCK.defaultBlockState(),3);
            for(var p:List.of(a,b)){
                PlayerCleanupHandler.cleanup(p);p.setGameMode(GameType.SURVIVAL);com.cooptest.platform.EntityActions.invulnerable(p,false);p.removeAllEffects();p.setHealth(20);p.setAbsorptionAmount(0);
                p.getFoodData().setFoodLevel(16);p.getFoodData().setSaturation(0);p.getInventory().clearContent();for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.setItemSlot(slot,ItemStack.EMPTY);
                p.setDeltaMovement(0,0,0);
            }
            a.connection.teleport(.5,81,.5,-90,0);b.connection.teleport(1.9,81,.5,90,0);baseline=bond(a,b);record("Baseline",baseline);expect(server,-2);
        }else if(ack.size()==2)switch(phase){
            case -2->expect(server,-1);
            case -1->expect(server,1);
            case 1->{if(ChargedDapHandler.getChargePercent(a.getUUID())<.95||ChargedDapHandler.getChargePercent(b.getUUID())<.95)throw new AssertionError("No native full paired charge");expect(server,2);}
            case 2->{if(!NormalFacingDapHandler.isConfirmedOneSide(a.getUUID(),b.getUUID()))throw new AssertionError("No native one-sided right-click confirmation");expect(server,3);}
            case 3->expect(server,4);
            case 4->{check(a,b,1,1,0,0);if(seals!=1||starts!=1||counts!=1||!PactHandler.hasPact(a.getUUID())||!PactHandler.hasPact(b.getUUID()))throw new AssertionError("No native paired seal");expect(server,5);}
            case 5->expect(server,6);
            case 6->{if(NormalFacingDapHandler.isActive(a.getUUID())||!((Map<?,?>)field("sealing")).isEmpty()||!PactHandler.hasPact(a.getUUID()))throw new AssertionError("Pact/handshake cleanup differs");expect(server,7);}
            case 7->{if(System.currentTimeMillis()<Math.max(ChargedDapHandler.cooldowns.getOrDefault(a.getUUID(),0L),ChargedDapHandler.cooldowns.getOrDefault(b.getUUID(),0L)))return;expect(server,8);}
            case 8->expect(server,9);
            case 9->expect(server,10);
            case 10->{check(a,b,2,1,1,0);if(starts!=2||seals!=1||!confirmed(a)||!confirmed(b))throw new AssertionError("Second native handshake did not confirm existing pact");expect(server,11);}
            case 11->{check(a,b,2,1,1,0);if(!confirmed(a)||!confirmed(b)||!((Map<?,?>)field("sealing")).isEmpty())throw new AssertionError("Normal release lost confirmation or left sealing state");expect(server,12);}
            case 12->{check(a,b,2,1,1,1);if(declares!=1||!pacts().isEmpty())throw new AssertionError("Native declaration failed to retire pact");expect(server,13);}
            case 13->{check(a,b,2,1,1,1);if(declares!=2)throw new AssertionError("Repeated native declaration control did not run");expect(server,14);}
            case 14->{
                check(a,b,2,1,1,1);if(!pacts().isEmpty()||!((Map<?,?>)field("sealing")).isEmpty()||a.getHealth()!=20||b.getHealth()!=20)throw new AssertionError("Pact did not recover cleanly");
                record("PASS",Map.of("starts",starts,"seals",seals,"counts",counts,"declares",declares,"baseline",baseline,"bond",bond(a,b),"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));expect(server,15);
            }
            default->throw new AssertionError(phase);
        }
    }
    private static boolean confirmed(ServerPlayer p){Object pact=pacts().get(p.getUUID());return pact!=null&&(boolean)value(pact,"confirmed");}
    private static Map<?,?> pacts(){return(Map<?,?>)field("pacts");}
    private static Map<String,Integer> bond(ServerPlayer a,ServerPlayer b){
        String key=a.getUUID().compareTo(b.getUUID())<=0?a.getUUID()+"_"+b.getUUID():b.getUUID()+"_"+a.getUUID();
        var bond=(PactHandler.Bond)((Map<?,?>)field("bonds")).get(key);
        return bond==null?Map.of("daps",0,"sealed",0,"confirmed",0,"broken",0,"kept",0,"dissolved",0):Map.of(
            "daps",bond.daps,"sealed",bond.sealed,"confirmed",bond.confirmed,"broken",bond.broken,"kept",bond.kept,"dissolved",bond.dissolved);
    }
    private static void check(ServerPlayer a,ServerPlayer b,int daps,int sealed,int confirmed,int broken){
        var bond=bond(a,b);for(var e:Map.of("daps",daps,"sealed",sealed,"confirmed",confirmed,"broken",broken,"kept",0,"dissolved",0).entrySet())
            if(bond.get(e.getKey())!=baseline.get(e.getKey())+e.getValue())throw new AssertionError("Native pact counter differs: "+bond+" baseline="+baseline);
    }
    private static Object field(String name){return get(null,PactHandler.class,name);}
    private static Object value(Object object,String name){return get(object,object.getClass(),name);}
    private static Object get(Object object,Class<?> type,String name){try{var f=type.getDeclaredField(name);f.setAccessible(true);return f.get(object);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    private static void expect(MinecraftServer server,int next){phase=next;ack.clear();for(var p:server.getPlayerList().getPlayers())ServerPlayNetworking.send(p,new Request(next));}
    public record Request(int phase)implements CustomPacketPayload{
        static final Type<Request>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","pact_input_request"));
        static final StreamCodec<FriendlyByteBuf,Request>CODEC=StreamCodec.ofMember((p,b)->b.writeVarInt(p.phase),b->new Request(b.readVarInt()));
        @Override public Type<Request>type(){return TYPE;}
    }
    public record Reply(int phase,boolean success,String detail)implements CustomPacketPayload{
        static final Type<Reply>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","pact_input_reply"));
        static final StreamCodec<FriendlyByteBuf,Reply>CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.phase);b.writeBoolean(p.success);b.writeUtf(p.detail);},b->new Reply(b.readVarInt(),b.readBoolean(),b.readUtf()));
        @Override public Type<Reply>type(){return TYPE;}
    }
    private PactInputAudit(){}
}
