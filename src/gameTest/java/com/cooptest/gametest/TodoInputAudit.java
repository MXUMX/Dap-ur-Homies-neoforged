package com.cooptest.gametest;

import com.cooptest.ClapHandler;
import com.cooptest.GrabInputHandler;
import com.cooptest.GrabMechanic;
import com.cooptest.ModEffects;
import com.cooptest.PoseNetworking;
import com.cooptest.PoseState;
import com.cooptest.blackflash.BlackFlashConfig;
import com.cooptest.blackflash.BlackFlashSlideClient;
import com.cooptest.blackflash.BlackFlashTodo;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.GrabClientState;
import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Earned Black Flash reward handoff; real grab/throw/V and native picked-target attack. */
public final class TodoInputAudit {
    private static final boolean HOST="host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final Set<UUID> ready=new HashSet<>(),ack=new HashSet<>();
    private static final Map<UUID,Integer> grants=new HashMap<>();
    private static boolean active,sentReady,pulsed,rightDown,leftDown,attackSent,slideSeen,auraOn,auraOff,cameraSeen;
    private static int phase,pending,pendingTicks,matchingTicks,inputTicks,targetId,claps,swaps,kicks,damageRequests,slideSamples;
    private static long releaseAt,kickAt,slideAt;
    private static double baseStep,slideDistance;
    private static Vec3 slideStart;
    private static Zombie victim;

    public static boolean enabled(){return Boolean.getBoolean("coopmoves.todoInputAudit");}
    private static void record(String label,Object value){System.out.println("[Todo Input] "+label+": "+new Gson().toJson(value));}
    private static KeyMapping key(String name){return (KeyMapping)field(GrabInputHandler.class,name);}
    public static Boolean rawKeyOverride(int code){
        if(!enabled()||Minecraft.getInstance().player==null) return null;
        for(var key:new KeyMapping[]{key("grabKey"),key("shieldKey")}) if(key!=null&&KeyBindingHelper.getBoundKeyOf(key).getValue()==code) return key.isDown();
        return null;
    }
    public static Boolean mouseOverride(int button){
        if(!enabled()) return null;
        return button==InputConstants.MOUSE_BUTTON_RIGHT?rightDown:button==InputConstants.MOUSE_BUTTON_LEFT?leftDown:null;
    }
    public static void sent(CustomPacketPayload packet){
        if(!enabled()) return;
        if(packet instanceof ClapHandler.ClapRequestPayload){claps++;record("V send",Map.of("phase",pending,"count",claps));}
        if(packet instanceof BlackFlashTodo.SlideMissPayload) record("Miss send",Map.of("phase",pending));
    }
    public static void rewarded(ServerPlayer player){
        if(!enabled()) return;
        int count=grants.merge(player.getUUID(),1,Integer::sum);
        record("Reward",Map.of("player",player.getName().getString(),"count",count,"todo",player.getEffect(ModEffects.TODO).getDuration(),
            "health",player.getHealth(),"absorption",player.getAbsorptionAmount(),"active",active));
    }
    public static void aimed(ServerPlayer player,Entity target){
        if(enabled()&&active) record("Ray",Map.of("actor",player.getName().getString(),"target",target==null?"none":target.getName().getString(),
            "distance",target==null?-1:player.distanceTo(target)));
    }
    public static void swap(ServerPlayer player,Entity target,boolean airborne,Vec3 velocity,Boolean accepted){
        if(!enabled()||!active) return;
        if(accepted==null){
            record("Swap before",Map.of("actor",player.getName().getString(),"target",target.getName().getString(),"airborne",airborne,
                "thrown",GrabMechanic.isPlayerThrown(target.getUUID()),"hasTodo",player.hasEffect(ModEffects.TODO),"velocity",velocity.toString(),
                "testPartnersEmpty",((Map<?,?>)field(BlackFlashTodo.class,"TEST_SPAWNS")).isEmpty()));
            if(!(target instanceof ServerPlayer)||!airborne||!player.hasEffect(ModEffects.TODO)) throw new AssertionError("Todo bypassed earned airborne-player entry");
        }else{
            swaps++;slideAt=System.currentTimeMillis();
            record("Swap after",Map.of("accepted",accepted,"step",player.getAttributeValue(Attributes.STEP_HEIGHT),"position",player.position().toString()));
            if(!accepted) throw new AssertionError("Earned airborne Todo swap did not start slide");
        }
    }
    public static void kick(ServerPlayer player,LivingEntity target,UUID partner){
        if(!enabled()||!active) return;
        kicks++;kickAt=System.currentTimeMillis();
        record("Kick start",Map.of("target",target.getId(),"partner",partner==null?"none":partner.toString(),"distance",player.distanceTo(target)));
        if(target!=victim||partner==null) throw new AssertionError("Todo kick lost its native target/partner");
    }
    public static void damage(LivingEntity entity,DamageSource source,float amount,Boolean result){
        if(!enabled()||!active||entity!=victim) return;
        if(result==null) damageRequests++;
        record(result==null?"Damage before":"Damage after",Map.of("amount",amount,"health",entity.getHealth(),"accepted",result==null?"pending":result.toString(),
            "source",source.getMsgId(),"elapsed",System.currentTimeMillis()-kickAt));
    }
    public static <T extends CustomPacketPayload> ClientPlayNetworking.PlayPayloadHandler<T> observeReceiver(
            CustomPacketPayload.Type<T> type,ClientPlayNetworking.PlayPayloadHandler<T> delegate){
        if(!enabled()) return delegate;
        return (packet,context)->{
            delegate.receive(packet,context);
            context.client().execute(()->{
                if(packet instanceof BlackFlashTodo.SlidePayload slide){
                    record("Slide packet",slide); if(slide.active()) slideSeen=true;
                }else if(packet instanceof BlackFlashTodo.SlideAuraPayload aura){
                    record("Aura packet",aura);if(aura.active()) auraOn=true;else auraOff=true;
                }else if(packet instanceof BlackFlashTodo.KickCameraPayload camera) record("Camera packet",camera);
            });
        };
    }
    public static void init(){
        PayloadTypeRegistry.playS2C().register(Request.TYPE,Request.CODEC);PayloadTypeRegistry.playC2S().register(Reply.TYPE,Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE,(packet,context)->context.client().execute(()->{
            if(packet.phase==7){clear(context.client());System.out.println("[Todo Input] COMPLETE on "+(HOST?"host":"guest"));context.client().stop();}
            else{active=true;pending=packet.phase;targetId=packet.target;pendingTicks=matchingTicks=inputTicks=0;pulsed=false;if(pending==4)rightDown=false;}
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE,(packet,context)->{
            if(!packet.success)throw new AssertionError("Todo client "+context.player().getName().getString()+": "+packet.detail);
            if(packet.phase==0)ready.add(context.player().getUUID());
            else if(packet.phase==phase){ack.add(context.player().getUUID());System.out.println("[Todo Input] Verified phase "+phase+" on "+context.player().getName().getString()+": "+packet.detail);}
        });
        ClientTickEvents.START_CLIENT_TICK.register(TodoInputAudit::input);ClientTickEvents.END_CLIENT_TICK.register(TodoInputAudit::client);
        if(HOST)ServerTickEvents.END_SERVER_TICK.register(TodoInputAudit::server);
    }
    public static void begin(MinecraftServer server){
        active=true;
        for(var p:server.getPlayerList().getPlayers()) if(!p.hasEffect(ModEffects.TODO)||grants.getOrDefault(p.getUUID(),0)!=1)throw new AssertionError("Todo was not earned from the native Black Flash entry");
        record("Earned handoff",Map.of("players",server.getPlayerList().getPlayerCount()));
    }
    private static void clear(Minecraft client){key("grabKey").setDown(false);key("shieldKey").setDown(false);client.options.keyAttack.setDown(false);rightDown=leftDown=false;}
    private static void input(Minecraft client){
        if(!enabled()||!active||pending==0||client.player==null||client.level==null)return;
        inputTicks++;
        if(HOST&&pending==4){
            var peer=client.level.players().stream().filter(p->p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
            if(!BlackFlashSlideClient.isSliding()&&peer!=null&&!peer.isPassenger()) aim(client,peer);
            else if(BlackFlashSlideClient.isSliding()){client.player.setYRot(-90);client.player.setXRot(0);}
            if(!pulsed&&inputTicks>4&&peer!=null&&!peer.isPassenger()&&peer.getY()>83
                &&CoopAnimationHandler.getAnimState(client.player.getUUID())==CoopAnimationHandler.AnimState.NONE
                &&PoseNetworking.poseStates.getOrDefault(client.player.getUUID(),PoseState.NONE)==PoseState.NONE){
                key("shieldKey").setDown(true);pulsed=true;releaseAt=System.currentTimeMillis()+150;
            }
        }
        if(HOST&&pending==5){
            Entity target=client.level.getEntity(targetId);if(target!=null)aim(client,target);
            if(!attackSent&&target instanceof LivingEntity living&&BlackFlashSlideClient.isSliding()
                &&client.hitResult instanceof EntityHitResult hit&&hit.getEntity()==target&&client.player.distanceTo(target)<3){
                leftDown=true;client.options.keyAttack.setDown(true);attackSent=true;releaseAt=System.currentTimeMillis()+100;
                record("Native attack",Map.of("target",targetId,"picked",true,"distance",client.player.distanceTo(target),"sliding",true));
                client.gameMode.attack(client.player,living);
            }
        }
    }
    private static void client(Minecraft client){
        if(client.player==null||client.level==null)return;
        if(!sentReady){sentReady=true;ClientPlayNetworking.send(new Reply(0,true,"ready"));}
        if(!active)return;
        if(releaseAt!=0&&System.currentTimeMillis()>=releaseAt){key("grabKey").setDown(false);key("shieldKey").setDown(false);leftDown=false;client.options.keyAttack.setDown(false);releaseAt=0;}
        if(pending==0)return;
        pendingTicks++;
        var h=client.level.players().stream().filter(p->p.getName().getString().equals("AuditHost")).findFirst().orElse(null);
        var r=client.level.players().stream().filter(p->p.getName().getString().equals("AuditGuest")).findFirst().orElse(null);
        if(h==null||r==null)return;
        if(!pulsed){
            if(HOST&&pending==1){key("grabKey").setDown(true);pulsed=true;releaseAt=System.currentTimeMillis()+240;}
            if(!HOST&&pending==2){NormalFacingNetworkAudit.interact(client,h);pulsed=true;}
            if(HOST&&pending==3){rightDown=true;pulsed=true;}
        }
        String hc=StrongSlapInputNetworkAudit.animation(client,h.getUUID()),rc=StrongSlapInputNetworkAudit.animation(client,r.getUUID());
        if(HOST&&BlackFlashSlideClient.isSliding()){
            slideSamples++;if(slideStart==null)slideStart=client.player.position();slideDistance=Math.max(slideDistance,client.player.position().distanceTo(slideStart));
        }
        cameraSeen|=HOST&&pending==5&&!client.options.getCameraType().isFirstPerson();
        boolean maps=GrabClientState.isHolding(h.getUUID())||GrabClientState.isBeingHeld(r.getUUID());
        var target=client.level.getEntity(targetId)instanceof LivingEntity living?living:null;
        boolean fp=FirstPersonAnimationTest.isActive();
        boolean matched=switch(pending){
            case 1 -> PoseNetworking.poseStates.get(h.getUUID())==PoseState.GRAB_READY&&hc.startsWith("grab_ready")&&fp==HOST&&releaseAt==0;
            case 2 -> maps&&r.getVehicle()==h&&hc.equals("grab_holding");
            case 3 -> maps&&GrabInputHandler.getChargeProgressFor(h.getUUID())>=(HOST?1:.9);
            case 4 -> !maps&&hc.equals("todo_pose")&&auraOn&&fp==HOST&&h.getX()>4&&(!HOST||slideSeen&&BlackFlashSlideClient.isSliding()
                &&client.player.getAttributeValue(Attributes.STEP_HEIGHT)>baseStep+.49&&BlackFlashSlideClient.fovMultiplier()>1);
            case 5 -> !maps&&hc.equals("drop_kick")&&auraOff&&target!=null&&target.getMaxHealth()==100&&target.getHealth()<99
                &&(!HOST||attackSent&&cameraSeen&&!BlackFlashSlideClient.isSliding()&&slideSamples>=4&&slideDistance>2);
            case 6 -> !maps&&h.isAlive()&&r.isAlive()&&h.onGround()&&r.onGround()&&hc.isEmpty()&&rc.isEmpty()&&!fp&&ClientAccess.screen(client)==null
                &&client.options.getCameraType().isFirstPerson()&&(!HOST||!BlackFlashSlideClient.isSliding()&&Math.abs(client.player.getAttributeValue(Attributes.STEP_HEIGHT)-baseStep)<.001);
            default -> throw new AssertionError(pending);
        };
        matchingTicks=matched?matchingTicks+1:0;
        if(matchingTicks>=4||pendingTicks>500){
            boolean inputChecked=matched&&pending==6;
            if(inputChecked){client.options.keyUp.setDown(true);client.player.input.tick();boolean moves=client.player.input.keyPresses.forward();client.options.keyUp.setDown(false);client.player.input.tick();if(!moves)throw new AssertionError("Todo retained movement freeze");}
            String detail="pal=["+hc+", "+rc+"], firstPerson="+fp+", health="+client.player.getHealth()+", absorption="+client.player.getAbsorptionAmount()
                +", maps="+maps+", slide="+BlackFlashSlideClient.isSliding()+", auraOn="+auraOn+", auraOff="+auraOff+", camera="+client.options.getCameraType()
                +", samples="+slideSamples+", distance="+slideDistance+", ground="+client.player.onGround()+", observedTicks="+matchingTicks+", inputChecked="+inputChecked;
            ClientPlayNetworking.send(new Reply(pending,matched,detail));pending=0;if(!matched)throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server){
        if(!active||ready.size()!=2)return;
        var h=server.getPlayerList().getPlayerByName("AuditHost");var r=server.getPlayerList().getPlayerByName("AuditGuest");if(h==null||r==null)return;
        if(phase==0){
            if(!BlackFlashConfig.get().slideRequiresYeetedPlayer||BlackFlashConfig.get().slideDurationMs!=6000||BlackFlashConfig.get().kickDamageMob!=30)throw new AssertionError("Unexpected Todo fixture defaults");
            baseStep=h.getAttributeValue(Attributes.STEP_HEIGHT);expect(server,1);
        }else if(ack.size()==2){switch(phase){
            case 1 -> expect(server,2);
            case 2 -> {if(r.getVehicle()!=h)throw new AssertionError("No native Todo partner pickup");expect(server,3);}
            case 3 -> expect(server,4);
            case 4 -> {
                if(swaps!=1||!((Map<?,?>)field(BlackFlashTodo.class,"SLIDES")).containsKey(h.getUUID()))throw new AssertionError("No earned native Todo slide");
                victim=new Zombie(h.level());victim.setPersistenceRequired();victim.setSilent(true);victim.setCustomName(Component.literal("TodoTarget"));
                ((GoalSelector)get(victim,Mob.class,"goalSelector")).removeAllGoals(goal->true);((GoalSelector)get(victim,Mob.class,"targetSelector")).removeAllGoals(goal->true);
                victim.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);victim.setHealth(100);
                victim.setPos(h.getX()+12,81,h.getZ()+4);if(!h.level().addFreshEntity(victim))throw new AssertionError("Todo target was not world-managed");
                record("Target",Map.of("id",victim.getId(),"position",victim.position().toString()));expect(server,5);
            }
            case 5 -> {if(kicks!=1||damageRequests!=1||victim.getHealth()>=99||grants.getOrDefault(h.getUUID(),0)!=2||grants.getOrDefault(r.getUUID(),0)!=2)throw new AssertionError("Earned Todo kick/reward loop incomplete");expect(server,6);}
            case 6 -> {
                if(!((Map<?,?>)field(BlackFlashTodo.class,"SLIDES")).isEmpty()||!((List<?>)field(BlackFlashTodo.class,"KICKS")).isEmpty())throw new AssertionError("Todo retained action ownership");
                record("PASS",Map.of("swaps",swaps,"kicks",kicks,"damageRequests",damageRequests,"hostGrants",grants.get(h.getUUID()),"guestGrants",grants.get(r.getUUID()),
                    "hostHealth",h.getHealth(),"guestHealth",r.getHealth(),"elapsed",System.currentTimeMillis()-slideAt));victim.discard();expect(server,7);
            }
            default -> throw new AssertionError(phase);
        }}
    }
    private static void aim(Minecraft client,Entity target){var d=target.getBoundingBox().getCenter().subtract(client.player.getEyePosition());client.player.setYRot((float)(Math.toDegrees(Math.atan2(d.z,d.x))-90));client.player.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));}
    private static Object field(Class<?> type,String name){return get(null,type,name);}
    private static Object get(Object object,Class<?> type,String name){try{var f=type.getDeclaredField(name);f.setAccessible(true);return f.get(object);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    private static void expect(MinecraftServer server,int next){phase=next;ack.clear();for(var p:server.getPlayerList().getPlayers())ServerPlayNetworking.send(p,new Request(next,victim==null?-1:victim.getId()));}
    public record Request(int phase,int target)implements CustomPacketPayload{
        static final Type<Request>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","todo_input_request"));
        static final StreamCodec<FriendlyByteBuf,Request>CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.phase);b.writeInt(p.target);},b->new Request(b.readVarInt(),b.readInt()));
        @Override public Type<Request>type(){return TYPE;}
    }
    public record Reply(int phase,boolean success,String detail)implements CustomPacketPayload{
        static final Type<Reply>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","todo_input_reply"));
        static final StreamCodec<FriendlyByteBuf,Reply>CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.phase);b.writeBoolean(p.success);b.writeUtf(p.detail);},b->new Reply(b.readVarInt(),b.readBoolean(),b.readUtf()));
        @Override public Type<Reply>type(){return TYPE;}
    }
    private TodoInputAudit(){}
}
