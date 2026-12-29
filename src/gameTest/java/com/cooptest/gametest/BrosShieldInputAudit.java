package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.bros.BrosHandler;
import com.cooptest.bros.BrosPayloads;
import com.cooptest.bros.BrosShield;
import com.cooptest.bros.client.BrosClientHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.HighFiveClientHandler;
import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.google.gson.Gson;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Native shield exhaustion, early rejoin, real apart regeneration and resumed Rush. */
public final class BrosShieldInputAudit {
    private static final boolean HOST="host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final Set<UUID> ready=new HashSet<>(),ack=new HashSet<>();
    private static final Set<Integer> startsSeen=new HashSet<>(),endsSeen=new HashSet<>();
    private static final Map<UUID,Long> savedAt=new HashMap<>();
    private static final Map<UUID,Float> savedFraction=new HashMap<>(),reads=new HashMap<>();
    private static final List<Arrow> arrows=new ArrayList<>();
    private static int phase,pending,pendingTicks,matchingTicks,clientTicks,serverTicks,starts,shatters,memories,lookups;
    private static boolean listening,sentReady,pulsed,released,walked;
    private static long releaseAt,endClock=-1,endDuration=-1,apartAt,apartWait;
    private static double rushX,rushZ,approachBefore,rushTravel;
    private static BrosPayloads.State latest;

    public static boolean enabled(){return Boolean.getBoolean("coopmoves.brosShieldInputAudit");}
    private static void record(String label,Object value){System.out.println("[Bros Shield Input] "+label+": "+new Gson().toJson(value));}
    private static void keys(Minecraft client,boolean g,boolean h,boolean forward,boolean sneak){
        ChargedDapClientHandler.getChargedDapKey().setDown(g);HighFiveClientHandler.getHighFiveKey().setDown(h);
        client.options.keyUp.setDown(forward);client.options.keyShift.setDown(sneak);
    }
    public static void sent(CustomPacketPayload packet){
        if(!enabled())return;
        if(packet instanceof BrosPayloads.Arm arm)record("Arm",Map.of("phase",pending,"armed",arm.armed()));
        else if(packet instanceof BrosPayloads.Ability ability)record("Ability",Map.of("phase",pending,"kind",ability.kind(),"down",ability.down()));
        else if(packet instanceof BrosPayloads.End)record("End",Map.of("phase",pending));
    }
    public static void damage(LivingEntity entity,DamageSource source,float amount,Boolean result){
        if(enabled()&&entity instanceof ServerPlayer)record(result==null?"Damage before":"Damage after",Map.of(
            "phase",phase,"player",entity.getName().getString(),"source",source.getMsgId(),"amount",amount,"health",entity.getHealth(),"accepted",result==null?"pending":result.toString()));
    }
    public static void memory(UUID id,float fraction){
        if(!enabled())return;
        Object m=((Map<?,?>)field(BrosShield.class,"memory")).get(id);
        if(m==null)throw new AssertionError("Expected real partial Bros memory");
        long at=((Number)value(m,"atMs")).longValue();float actual=((Number)value(m,"frac")).floatValue();
        savedAt.put(id,at);savedFraction.put(id,actual);memories++;
        record("Remember",Map.of("phase",phase,"player",id.toString(),"requested",fraction,"fraction",actual,"at",at));
    }
    public static void remembered(UUID id,float actual){
        if(!enabled())return;
        lookups++;long elapsed=savedAt.containsKey(id)?System.currentTimeMillis()-savedAt.get(id):0;
        float expected=savedAt.containsKey(id)?Math.min(1,savedFraction.get(id)+elapsed/45000F):1;
        if(Math.abs(actual-expected)>.002)throw new AssertionError("Native Bros memory fraction differs from original real-time regeneration");
        reads.put(id,actual);
        record("Remembered",Map.of("phase",phase,"player",id.toString(),"actual",actual,"expected",expected,"elapsed",elapsed,
            "memoryPresent",((Map<?,?>)field(BrosShield.class,"memory")).containsKey(id)));
    }
    public static void started(LivingEntity a,LivingEntity b){
        if(!enabled())return;
        Object s=((Map<?,?>)field(BrosHandler.class,"byEntity")).get(a.getUUID());starts++;
        float expected=40*Math.min(reads.get(a.getUUID()),reads.get(b.getUUID()));
        if(s==null||Math.abs(number(s,"shieldHp")-expected)>.002)throw new AssertionError("Reformed Bros shield did not use the actual remembered fraction");
        record("Start",Map.of("index",starts,"phase",phase,"shield",number(s,"shieldHp"),"expected",expected,"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));
    }
    public static void shattered(Object s,boolean penalty,boolean before){
        if(!enabled())return;
        var a=(LivingEntity)value(s,"a");var b=(LivingEntity)value(s,"b");
        record(before?"Shatter before":"Shatter after",Map.of("penalty",penalty,"shield",number(s,"shieldHp"),"ended",value(s,"ended"),
            "aHealth",a.getHealth(),"bHealth",b.getHealth(),"aMotion",a.getDeltaMovement().toString(),"bMotion",b.getDeltaMovement().toString()));
        if(!before){shatters++;if(!penalty||a.getHealth()!=2||b.getHealth()!=2||BrosHandler.isEngaged(a.getUUID())||BrosHandler.isEngaged(b.getUUID()))
            throw new AssertionError("Native exhausted-shield shatter penalty/ownership differs");}
    }
    public static <T extends CustomPacketPayload> ClientPlayNetworking.PlayPayloadHandler<T> observeReceiver(
            CustomPacketPayload.Type<T> type,ClientPlayNetworking.PlayPayloadHandler<T> delegate){
        if(!enabled())return delegate;
        return(packet,context)->{delegate.receive(packet,context);context.client().execute(()->{
            if(packet instanceof BrosPayloads.State state){
                if(latest==null||latest.phase()!=state.phase())record("State",state);latest=state;
            }else if(packet instanceof PoseNetworking.AnimStateSyncPayload animation&&context.client().player!=null
                    &&animation.playerId().equals(context.client().player.getUUID())&&(animation.animStateOrdinal()==131||animation.animStateOrdinal()==134)){
                var clock=((Map<?,?>)field(CoopAnimationHandler.class,"chargeStartTime")).get(animation.playerId());
                endClock=clock instanceof Long n?n:-1;endDuration=-1;
                record("End clock",Map.of("phase",pending,"ordinal",animation.animStateOrdinal(),"clock",endClock));
            }
        });};
    }
    public static void init(){
        PayloadTypeRegistry.playS2C().register(Request.TYPE,Request.CODEC);PayloadTypeRegistry.playC2S().register(Reply.TYPE,Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE,(packet,context)->context.client().execute(()->{
            if(packet.phase==10){keys(context.client(),false,false,false,false);System.out.println("[Bros Shield Input] COMPLETE on "+(HOST?"host":"guest"));context.client().stop();}
            else{pending=packet.phase;pendingTicks=matchingTicks=0;pulsed=released=false;}
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE,(packet,context)->{
            if(!packet.success)throw new AssertionError("Bros shield client "+context.player().getName().getString()+": "+packet.detail);
            if(packet.phase==0)ready.add(context.player().getUUID());
            else if(packet.phase==phase){ack.add(context.player().getUUID());System.out.println("[Bros Shield Input] Verified phase "+phase+" on "+context.player().getName().getString()+": "+packet.detail);}
        });
        ClientTickEvents.START_CLIENT_TICK.register(BrosShieldInputAudit::input);ClientTickEvents.END_CLIENT_TICK.register(BrosShieldInputAudit::client);
        if(HOST)ServerTickEvents.END_SERVER_TICK.register(BrosShieldInputAudit::server);
    }
    private static void input(Minecraft client){
        if(pending!=3||client.player==null||client.level==null)return;
        var peer=client.level.players().stream().filter(p->p!=client.player).findFirst().orElse(null);if(peer==null)return;
        double dx=peer.getX()-client.player.getX(),dz=peer.getZ()-client.player.getZ();
        client.player.setYRot((float)(Math.toDegrees(Math.atan2(dz,dx))-90));client.player.setXRot(0);
        boolean move=Math.hypot(dx,dz)>1.9;client.options.keyUp.setDown(move);
        if(move&&!walked){walked=true;record("Approach input",Map.of("distance",Math.hypot(dx,dz)));}
    }
    private static void client(Minecraft client){
        client.options.pauseOnLostFocus=false;if(++clientTicks>6000)throw new AssertionError("Bros shield client timed out at "+pending);
        if(client.player==null||client.level==null)return;
        if(HOST&&!listening&&client.getSingleplayerServer()!=null){listening=true;client.getSingleplayerServer().execute(()->{
            try{var s=client.getSingleplayerServer();s.setUsesAuthentication(false);s.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"),Integer.getInteger("coopmoves.networkAuditPort",25579));
                System.out.println("[Bros Shield Input] Listening on loopback");}catch(java.io.IOException e){throw new IllegalStateException(e);}
        });}
        if(!sentReady){sentReady=true;ClientPlayNetworking.send(new Reply(0,true,"ready"));}
        if(releaseAt!=0&&System.currentTimeMillis()>=releaseAt){keys(client,false,false,false,false);releaseAt=0;}
        var actors=client.level.players().stream().filter(p->Set.of("AuditHost","AuditGuest").contains(p.getName().getString())).toList();
        var clips=actors.stream().map(p->StrongSlapInputNetworkAudit.animation(client,p.getUUID())).toList();var set=new HashSet<>(clips);
        if(set.equals(Set.of("bros_start","bros_start_mirror")))startsSeen.add(pending);
        if(set.equals(Set.of("bros_end","bros_end_mirror")))endsSeen.add(pending);
        boolean fp=FirstPersonAnimationTest.isActive(),engaged=BrosClientHandler.isEngaged();
        if(endClock>=0&&endDuration<0&&!fp&&CoopAnimationHandler.getAnimState(client.player.getUUID())==CoopAnimationHandler.AnimState.NONE){
            endDuration=client.level.getGameTime()-endClock;record("End retired",Map.of("phase",pending,"ticks",endDuration));
        }
        if(pending==0)return;pendingTicks++;
        if(pending==1||pending==4||pending==7){
            if(!pulsed){keys(client,true,true,false,false);pulsed=true;}
            if(engaged&&!released){keys(client,false,false,false,false);released=true;}
        }else if((pending==5||pending==9)&&!pulsed){keys(client,false,false,false,HOST);pulsed=true;releaseAt=System.currentTimeMillis()+150;}
        else if(pending==8&&!pulsed){keys(client,true,false,false,false);pulsed=true;releaseAt=System.currentTimeMillis()+100;}
        boolean idle=actors.size()==2&&engaged&&fp&&set.equals(Set.of("bros_idle","bros_idle_mirror"));
        boolean recovered=actors.size()==2&&!engaged&&!fp&&clips.stream().allMatch(String::isEmpty)&&actors.stream().allMatch(p->p.onGround()&&p.isAlive()
            &&CoopAnimationHandler.getAnimState(p.getUUID())==CoopAnimationHandler.AnimState.NONE)&&ClientAccess.screen(client)==null;
        double distance=actors.size()==2?actors.get(0).distanceTo(actors.get(1)):-1;
        float shield=latest==null?-1:latest.shield()*latest.shieldMax();
        boolean matched=switch(pending){
            case -2->client.level.getBlockState(new BlockPos(0,80,0)).is(Blocks.GRASS_BLOCK);
            case -1->recovered&&client.player.getHealth()==20;
            case 1->idle&&released&&startsSeen.contains(1)&&latest!=null&&latest.phase()==2&&Math.abs(shield-40)<.002;
            case 2->recovered&&endsSeen.contains(2)&&endDuration>=10&&endDuration<=14&&client.player.getHealth()==2;
            case 3->recovered&&walked&&!client.options.keyUp.isDown()&&distance<2.2;
            case 4->idle&&released&&startsSeen.contains(4)&&shield>0&&shield<20;
            case 5->recovered&&endsSeen.contains(5)&&endDuration>=10&&endDuration<=14&&releaseAt==0;
            case 6->recovered;
            case 7->idle&&released&&startsSeen.contains(7)&&Math.abs(shield-40)<.002;
            case 8->idle&&releaseAt==0&&latest!=null&&latest.rushCd()>0&&Math.abs(shield-34)<.002;
            case 9->recovered&&endsSeen.contains(9)&&endDuration>=10&&endDuration<=14&&releaseAt==0;
            default->throw new AssertionError(pending);
        };
        matchingTicks=matched?matchingTicks+1:0;
        if(matchingTicks>=4||pendingTicks>600){
            boolean inputChecked=matched&&Set.of(2,5,9).contains(pending);
            if(inputChecked){client.options.keyUp.setDown(true);client.player.input.tick();boolean moves=client.player.input.keyPresses.forward();client.options.keyUp.setDown(false);client.player.input.tick();if(!moves)throw new AssertionError("Shatter/reformation retained movement freeze");}
            String detail="engaged="+engaged+", pal="+clips+", firstPerson="+fp+", health="+client.player.getHealth()+", shield="+shield+", distance="+distance
                +", starts="+startsSeen+", ends="+endsSeen+", ground="+client.player.onGround()+", endDuration="+endDuration+", observedTicks="+matchingTicks+", inputChecked="+inputChecked;
            ClientPlayNetworking.send(new Reply(pending,matched,detail));pending=0;if(!matched)throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server){
        if(++serverTicks>6000)throw new AssertionError("Bros shield server timed out at "+phase);
        var a=server.getPlayerList().getPlayerByName("AuditHost");var b=server.getPlayerList().getPlayerByName("AuditGuest");
        if(a==null||b==null||ready.size()!=2)return;
        Object s=((Map<?,?>)field(BrosHandler.class,"byEntity")).get(a.getUUID());
        if(phase==0){
            server.setDifficulty(Difficulty.NORMAL,true);
            if(!CoopMovesConfig.get().noGriefMode||BrosShield.SHIELD_HP!=40||BrosShield.SHATTER_DAMAGE!=18||BrosShield.REGEN_APART_SECONDS!=45)throw new AssertionError("Unexpected Bros shield fixture defaults");
            for(int x=-24;x<=40;x++)for(int z=-24;z<=40;z++){
                a.level().setBlock(new BlockPos(x,80,z),Blocks.GRASS_BLOCK.defaultBlockState(),3);
                for(int y=81;y<=90;y++)a.level().setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),3);
            }
            for(var p:List.of(a,b)){
                PlayerCleanupHandler.cleanup(p);p.setGameMode(GameType.SURVIVAL);com.cooptest.platform.EntityActions.invulnerable(p,false);
                p.removeAllEffects();p.setHealth(20);p.setAbsorptionAmount(0);p.getFoodData().setFoodLevel(16);p.getFoodData().setSaturation(0);p.getInventory().clearContent();
                for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.setItemSlot(slot,ItemStack.EMPTY);p.setDeltaMovement(0,0,0);
            }
            a.connection.teleport(.5,81,.5,0,0);b.connection.teleport(1.9,81,.5,0,0);expect(server,-2);
        }else if(ack.size()==2)switch(phase){
            case -2->expect(server,-1);
            case -1->expect(server,1);
            case 1->{
                if(s==null||starts!=1||number(s,"shieldHp")!=40)throw new AssertionError("No full native Bros entry");expect(server,2);
                for(int i=0;i<20;i++){
                    Arrow arrow=new Arrow(a.level(),number(s,"cx")+5,82.1,number(s,"cz"),new ItemStack(Items.ARROW),new ItemStack(Items.BOW));
                    arrow.setBaseDamage(2);arrow.setDeltaMovement(-1,0,0);if(!a.level().addFreshEntity(arrow))throw new AssertionError("Shield volley arrow not world-managed");arrows.add(arrow);
                }
                record("Volley",Map.of("count",arrows.size(),"ids",arrows.stream().map(Arrow::getId).toList(),"shield",number(s,"shieldHp")));
            }
            case 2->{
                if(shatters!=1||s!=null||a.getHealth()!=2||b.getHealth()!=2||arrows.stream().anyMatch(p->!p.isRemoved()||p.getRemovalReason()!=net.minecraft.world.entity.Entity.RemovalReason.DISCARDED))
                    throw new AssertionError("Native projectile exhaustion/shatter did not complete");
                approachBefore=a.distanceTo(b);record("Shatter recovered",Map.of("hostHealth",a.getHealth(),"guestHealth",b.getHealth(),"distance",approachBefore,"removed",arrows.size()));expect(server,3);
            }
            case 3->{if(a.distanceTo(b)>=2.5||a.distanceTo(b)>=approachBefore-.2)throw new AssertionError("No real walking return after shatter push");record("Approach",Map.of("before",approachBefore,"after",a.distanceTo(b)));expect(server,4);}
            case 4->{if(starts!=2||s==null||number(s,"shieldHp")<=0||number(s,"shieldHp")>=20)throw new AssertionError("Early rejoin lost partial shield memory");record("Partial",Map.of("shield",number(s,"shieldHp")));expect(server,5);}
            case 5->{
                if(s!=null||memories!=4)throw new AssertionError("Partial rejoin did not exit/remember normally");apartAt=Math.max(savedAt.get(a.getUUID()),savedAt.get(b.getUUID()));
                record("Apart start",Map.of("at",apartAt,"durationMs",45050));expect(server,6);
            }
            case 6->{if(System.currentTimeMillis()-apartAt<45050)return;apartWait=System.currentTimeMillis()-apartAt;record("Apart complete",Map.of("elapsed",apartWait));expect(server,7);}
            case 7->{
                if(starts!=3||s==null||number(s,"shieldHp")!=40||!((Map<?,?>)field(BrosShield.class,"memory")).isEmpty())throw new AssertionError("Natural apart wait did not restore full shield");
                rushX=number(s,"cx");rushZ=number(s,"cz");expect(server,8);
            }
            case 8->{
                if(s==null||Math.abs(number(s,"shieldHp")-34)>.002)throw new AssertionError("Reformed shield could not perform native Rush");if(number(s,"rushTicksLeft")>0)return;
                rushTravel=Math.hypot(number(s,"cx")-rushX,number(s,"cz")-rushZ);if(rushTravel<4.5)throw new AssertionError("Reformed Bros did not resume native Rush movement");
                record("Resumed Rush",Map.of("travel",rushTravel,"shield",number(s,"shieldHp"),"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));expect(server,9);
            }
            case 9->{
                if(s!=null||BrosHandler.isEngaged(b.getUUID())||starts!=3||shatters!=1||memories!=6||lookups!=6||a.getHealth()<2||b.getHealth()<2)throw new AssertionError("Bros shield recovery retained ownership or lost actors");
                record("PASS",Map.of("starts",starts,"shatters",shatters,"memories",memories,"lookups",lookups,"arrows",arrows.size(),"apartMs",apartWait,"rushTravel",rushTravel,"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));expect(server,10);
            }
            default->throw new AssertionError(phase);
        }
    }
    private static Object field(Class<?> type,String name){return get(null,type,name);}
    private static Object value(Object object,String name){return get(object,object.getClass(),name);}
    private static double number(Object object,String name){return((Number)value(object,name)).doubleValue();}
    private static Object get(Object object,Class<?> type,String name){try{var f=type.getDeclaredField(name);f.setAccessible(true);return f.get(object);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    private static void expect(MinecraftServer server,int next){phase=next;ack.clear();for(var p:server.getPlayerList().getPlayers())ServerPlayNetworking.send(p,new Request(next));}
    public record Request(int phase)implements CustomPacketPayload{
        static final Type<Request>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","bros_shield_input_request"));
        static final StreamCodec<FriendlyByteBuf,Request>CODEC=StreamCodec.ofMember((p,b)->b.writeVarInt(p.phase),b->new Request(b.readVarInt()));
        @Override public Type<Request>type(){return TYPE;}
    }
    public record Reply(int phase,boolean success,String detail)implements CustomPacketPayload{
        static final Type<Reply>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","bros_shield_input_reply"));
        static final StreamCodec<FriendlyByteBuf,Reply>CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.phase);b.writeBoolean(p.success);b.writeUtf(p.detail);},b->new Reply(b.readVarInt(),b.readBoolean(),b.readUtf()));
        @Override public Type<Reply>type(){return TYPE;}
    }
    private BrosShieldInputAudit(){}
}
