package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
import com.cooptest.DuoPoseHandler;
import com.cooptest.HuddleHandler;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.DuoPoseClientHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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

/** Earned post-dap F entry, native pose clocks and real release/recovery. */
public final class DuoPoseInputAudit {
    private static final boolean HOST="host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final boolean ONE_SIDED=Boolean.getBoolean("coopmoves.duoOneSided");
    private static final Set<UUID> ready=new HashSet<>(),ack=new HashSet<>();
    private static final Map<UUID,Long> holds=new HashMap<>();
    private static final List<Map<String,Object>> receipts=new ArrayList<>();
    private static int phase,pending,pendingTicks,matchingTicks,ticks,clientTicks,windows,starts,ends,gStarts,gReleases,fSends,steady;
    private static boolean listening,sentReady,pulsed,fDown,sawEntry,sawEnd,guestReleaseRequested;
    private static long releaseAt,startAt,endAt,firstReleaseAt,phaseAt,lastTickAt,pendingAt,stableSince;
    private static String stage="";
    public static boolean enabled(){return Boolean.getBoolean("coopmoves.duoInputAudit");}
    private static void record(String label,Object value){System.out.println("[Duo Input] "+label+": "+new Gson().toJson(value));}
    public static Boolean rawKeyOverride(int code){if(!enabled())return null;if(code==InputConstants.KEY_F)return fDown;var key=ChargedDapClientHandler.getChargedDapKey();return key!=null&&KeyBindingHelper.getBoundKeyOf(key).getValue()==code?key.isDown():null;}
    public static void sent(CustomPacketPayload p){if(!enabled())return;if(p instanceof ChargedDapHandler.ChargeStartPayload)gStarts++;else if(p instanceof ChargedDapHandler.ChargeReleasePayload)gReleases++;else if(p instanceof HuddleHandler.HuddleFHoldPayload hold){fSends++;record("F send",Map.of("holding",hold.holding(),"phase",pending));}}
    public static void window(ServerPlayer a,ServerPlayer b){if(enabled()){windows++;record("Earned window",Map.of("a",a.getName().getString(),"b",b.getName().getString(),"index",windows));}}
    public static void releaseReceipt(String stage,ServerPlayer p){if(!enabled()||receipts.size()>=8)return;receipts.add(Map.of("stage",stage,"player",p.getName().getString(),"uuid",p.getUUID().toString(),"at",System.currentTimeMillis(),"charge",ChargedDapHandler.getChargePercent(p.getUUID()),"pos",p.position().toString(),"yaw",p.getYRot(),"pose",com.cooptest.PoseNetworking.poseStates.getOrDefault(p.getUUID(),com.cooptest.PoseState.NONE).name(),"waiting",new HashMap<>(ChargedDapHandler.waitingForPartner),"releaseTimes",new HashMap<>(ChargedDapHandler.releaseTime)));}
    private static void dumpReceipts(){record("Release observations",Map.of("events",List.copyOf(receipts)));}
    public static void paired(float chargeA,float chargeB,float fireA,float fireB,long releaseA,long releaseB){if(!enabled())return;long delta=Math.abs(releaseA-releaseB);record("Native pair",Map.of("chargeA",chargeA,"chargeB",chargeB,"fireA",fireA,"fireB",fireB,"deltaMs",delta,"perfectMs",ChargedDapHandler.perfectWindowMs()));if(chargeA<.99||chargeB<.99||fireA>=.9||fireB>=.9||delta<=ChargedDapHandler.perfectWindowMs()||delta>200){dumpReceipts();throw new AssertionError("Duo fixture did not enter the native clean tier");}}
    public static void held(ServerPlayer p,boolean down){if(!enabled())return;if(down)holds.putIfAbsent(p.getUUID(),System.currentTimeMillis());else if(firstReleaseAt==0)firstReleaseAt=System.currentTimeMillis();record("Native hold",Map.of("player",p.getName().getString(),"down",down));}
    public static void started(ServerPlayer a,ServerPlayer b){
        if(!enabled())return;starts++;startAt=System.currentTimeMillis();var open=(Map<?,?>)field("windowOpenAt");long ageA=startAt-holds.get(a.getUUID()),ageB=startAt-holds.get(b.getUUID());
        if(windows!=1||ageA<200||ageB<200||startAt-((Number)open.get(a.getUUID())).longValue()>3000)throw new AssertionError("Duo bypassed earned window/normal F hold gates");
        record("Start",Map.of("holdA",ageA,"holdB",ageB,"windowAge",startAt-((Number)open.get(a.getUUID())).longValue()));
    }
    public static void tickSession(Object session){if(!enabled())return;String next=value(session,"stage").toString();if(!next.equals(stage)){stage=next;record("Stage",Map.of("name",next,"elapsed",System.currentTimeMillis()-startAt));}}
    public static void ended(Object session){if(!enabled())return;ends++;endAt=System.currentTimeMillis();boolean simultaneous=(boolean)value(session,"simultaneous");long releaseMs=endAt-firstReleaseAt;if(firstReleaseAt==0||simultaneous==ONE_SIDED||ONE_SIDED&&releaseMs<=500)throw new AssertionError("Duo ending did not follow original release branch");record("End",Map.of("simultaneous",simultaneous,"elapsed",endAt-startAt,"releaseMs",releaseMs));}
    public static void init(){
        PayloadTypeRegistry.playS2C().register(Request.TYPE,Request.CODEC);PayloadTypeRegistry.playC2S().register(Reply.TYPE,Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE,(p,ctx)->ctx.client().execute(()->{if(p.phase==9){if(HOST||pending!=2)throw new AssertionError("Unexpected release fence");releaseAt=System.currentTimeMillis()+50;}else if(p.phase==8){fDown=false;ChargedDapClientHandler.getChargedDapKey().setDown(false);System.out.println("[Duo Input] COMPLETE on "+(HOST?"host":"guest"));ctx.client().stop();}else{pending=p.phase;pendingAt=System.currentTimeMillis();pendingTicks=matchingTicks=0;pulsed=false;}}));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE,(p,ctx)->{if(!p.success)throw new AssertionError("Duo client "+ctx.player().getName().getString()+": "+p.detail);if(p.phase==0)ready.add(ctx.player().getUUID());else if(p.phase==phase){ack.add(ctx.player().getUUID());System.out.println("[Duo Input] Verified phase "+phase+" on "+ctx.player().getName().getString()+": "+p.detail);}});
        ClientTickEvents.END_CLIENT_TICK.register(DuoPoseInputAudit::client);if(HOST)ServerTickEvents.END_SERVER_TICK.register(DuoPoseInputAudit::server);
    }
    private static void client(Minecraft c){
        long now=System.currentTimeMillis(),tickGap=lastTickAt==0?50:now-lastTickAt;lastTickAt=now;
        c.options.pauseOnLostFocus=false;if(++clientTicks>3600)throw new AssertionError("Duo client timed out at "+pending);if(c.player==null||c.level==null)return;
        if(HOST&&!listening&&c.getSingleplayerServer()!=null){listening=true;c.getSingleplayerServer().execute(()->{try{var s=c.getSingleplayerServer();s.setUsesAuthentication(false);s.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"),Integer.getInteger("coopmoves.networkAuditPort",25579));System.out.println("[Duo Input] Listening on loopback");}catch(java.io.IOException e){throw new IllegalStateException(e);}});}
        if(!sentReady){sentReady=true;ClientPlayNetworking.send(new Reply(0,true,"ready"));}
        if(releaseAt!=0&&System.currentTimeMillis()>=releaseAt){ChargedDapClientHandler.getChargedDapKey().setDown(false);releaseAt=0;}
        if(pending==0)return;pendingTicks++;
        if(!pulsed){if(pending==1){ChargedDapClientHandler.getChargedDapKey().setDown(true);pulsed=true;}else if(pending==2){if(HOST)releaseAt=System.currentTimeMillis();pulsed=true;}else if(pending==3){fDown=true;pulsed=true;}else if(pending==6){fDown=ONE_SIDED&&!HOST;pulsed=true;}else if(pending==7){fDown=false;pulsed=true;}}
        var actors=c.level.players().stream().filter(p->Set.of("AuditHost","AuditGuest").contains(p.getName().getString())).toList();var clips=actors.stream().map(p->StrongSlapInputNetworkAudit.animation(c,p.getUUID())).toList();
        boolean fp=FirstPersonAnimationTest.isActive(),duo=DuoPoseClientHandler.isLocalPlayerFrozen();
        sawEntry|=clips.size()==2&&clips.stream().allMatch("duo_pose"::equals);sawEnd|=clips.size()==2&&clips.stream().allMatch("duo_pose_end"::equals);
        if(pending==1){if(ChargedDapClientHandler.getLocalChargePercent()>=.99&&tickGap>=25&&tickGap<=100){if(stableSince==0)stableSince=now;steady++;}else{steady=0;stableSince=0;}}
        boolean matched=switch(pending){
            case -2->c.level.getBlockState(new BlockPos(0,80,0)).is(Blocks.GRASS_BLOCK);
            case -1->actors.size()==2&&actors.stream().allMatch(p->p.onGround()&&p.getHealth()==20)&&!fp;
            case 1->steady>=20&&stableSince!=0&&now-stableSince>=1500&&now-pendingAt>=5000&&ChargedDapClientHandler.isLocalPlayerCharging();
            case 2->gStarts==1&&gReleases==1&&releaseAt==0&&!ChargedDapClientHandler.isLocalPlayerCharging();
            case 3->duo&&fp&&sawEntry&&clips.stream().allMatch("duo_pose"::equals);
            case 4->duo&&fp&&clips.size()==2&&clips.stream().allMatch("duo_pose_idle"::equals);
            case 5->duo&&fp&&clips.size()==2&&clips.stream().allMatch("duo_pose_idle"::equals)&&pendingTicks>=30;
            case 6->duo&&fp&&sawEnd&&clips.stream().allMatch("duo_pose_end"::equals);
            case 7->actors.size()==2&&clips.stream().allMatch(String::isEmpty)&&!duo&&!fp&&!ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen()&&actors.stream().allMatch(p->p.onGround()&&p.getHealth()==20)&&ClientAccess.screen(c)==null;
            default->throw new AssertionError(pending);
        };
        matchingTicks=matched?matchingTicks+1:0;if(matchingTicks>=4||pendingTicks>500){
            boolean checked=matched&&Set.of(3,4,5,6,7).contains(pending);if(checked){c.options.keyUp.setDown(true);c.player.input.tick();boolean moves=c.player.input.keyPresses.forward();c.options.keyUp.setDown(false);c.player.input.tick();if(moves!=(pending==7))throw new AssertionError("Duo movement lock differs from native state");}
            String detail="pal="+clips+", firstPerson="+fp+", duoFrozen="+duo+", health="+c.player.getHealth()+", starts="+gStarts+", releases="+gReleases+", fSends="+fSends+", ground="+c.player.onGround()+", entry="+sawEntry+", end="+sawEnd+", observedTicks="+matchingTicks+", inputChecked="+checked+", stableMs="+(stableSince==0?0:now-stableSince)+", steadyTicks="+steady;
            ClientPlayNetworking.send(new Reply(pending,matched,detail));pending=0;if(!matched)throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer s){
        if(++ticks>3600)throw new AssertionError("Duo server timed out at "+phase);var a=s.getPlayerList().getPlayerByName("AuditHost");var b=s.getPlayerList().getPlayerByName("AuditGuest");if(a==null||b==null||ready.size()!=2)return;
        if(phase==2&&windows==0&&System.currentTimeMillis()-phaseAt>5000){dumpReceipts();throw new AssertionError("Duo fixture failed to earn a qualifying dap window");}
        if(phase==2&&!guestReleaseRequested&&ChargedDapHandler.releaseTime.containsKey(a.getUUID())){guestReleaseRequested=true;record("Release fence",Map.of("nativeHostReleaseAgeMs",System.currentTimeMillis()-ChargedDapHandler.releaseTime.get(a.getUUID())));ServerPlayNetworking.send(b,new Request(9));}
        if(phase==0){
            if(!CoopMovesConfig.get().noGriefMode)throw new AssertionError("Missing no-grief fixture");for(int x=-8;x<=16;x++)for(int z=-8;z<=8;z++)a.level().setBlock(new BlockPos(x,80,z),Blocks.GRASS_BLOCK.defaultBlockState(),3);
            for(var p:List.of(a,b)){PlayerCleanupHandler.cleanup(p);p.setGameMode(GameType.SURVIVAL);com.cooptest.platform.EntityActions.invulnerable(p,false);p.removeAllEffects();p.setHealth(20);p.setAbsorptionAmount(0);p.getFoodData().setFoodLevel(16);p.getFoodData().setSaturation(0);p.getInventory().clearContent();for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.setItemSlot(slot,ItemStack.EMPTY);p.setDeltaMovement(0,0,0);}
            a.connection.teleport(.5,81,.5,-90,0);b.connection.teleport(1.9,81,.5,90,0);expect(s,-2);
        }else if(ack.size()==2)switch(phase){
            case -2->expect(s,-1);case -1->expect(s,1);case 1->expect(s,2);
            case 2->{if(windows==0)return;if(windows!=1)throw new AssertionError("Unexpected duo window count");expect(s,3);}
            case 3->{if(starts!=1||!DuoPoseHandler.isInDuoPose(a.getUUID())||!DuoPoseHandler.isInDuoPose(b.getUUID()))throw new AssertionError("No native duo entry");expect(s,4);}
            case 4->expect(s,5);case 5->expect(s,6);
            case 6->{if(ends!=1)throw new AssertionError("No native release ending");expect(s,7);}
            case 7->{if(DuoPoseHandler.isInDuoPose(a.getUUID())||DuoPoseHandler.isInDuoPose(b.getUUID())||!((Map<?,?>)field("sessions")).isEmpty()||a.getHealth()!=20||b.getHealth()!=20||System.currentTimeMillis()-endAt<1625)throw new AssertionError("Duo recovery bypassed original ending clock");dumpReceipts();record("PASS",Map.of("windows",windows,"starts",starts,"ends",ends,"endMs",System.currentTimeMillis()-endAt,"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));expect(s,8);}
            default->throw new AssertionError(phase);
        }
    }
    private static Object field(String n){return get(null,DuoPoseHandler.class,n);}private static Object value(Object o,String n){return get(o,o.getClass(),n);}private static Object get(Object o,Class<?> t,String n){try{var f=t.getDeclaredField(n);f.setAccessible(true);return f.get(o);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    private static void expect(MinecraftServer s,int n){phase=n;phaseAt=System.currentTimeMillis();ack.clear();for(var p:s.getPlayerList().getPlayers())ServerPlayNetworking.send(p,new Request(n));}
    public record Request(int phase)implements CustomPacketPayload{static final Type<Request>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","duo_request"));static final StreamCodec<FriendlyByteBuf,Request>CODEC=StreamCodec.ofMember((p,b)->b.writeVarInt(p.phase),b->new Request(b.readVarInt()));@Override public Type<Request>type(){return TYPE;}}
    public record Reply(int phase,boolean success,String detail)implements CustomPacketPayload{static final Type<Reply>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","duo_reply"));static final StreamCodec<FriendlyByteBuf,Reply>CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.phase);b.writeBoolean(p.success);b.writeUtf(p.detail);},b->new Reply(b.readVarInt(),b.readBoolean(),b.readUtf()));@Override public Type<Reply>type(){return TYPE;}}
    private DuoPoseInputAudit(){}
}
