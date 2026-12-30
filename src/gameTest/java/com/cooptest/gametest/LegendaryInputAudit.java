package com.cooptest.gametest;

import com.cooptest.ChargedDapHandler;
import com.cooptest.CoopMovesConfig;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Granted Speed/terrain are fixtures; entry uses real movement history and G release. */
public final class LegendaryInputAudit {
    private static final boolean HOST="host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final Set<UUID> ready=new HashSet<>(),ack=new HashSet<>();
    private static int phase,pending,pendingTicks,matchingTicks,ticks,clientTicks,entries,starts,releases;
    private static boolean listening,sentReady,pulsed;
    private static ServerPlayer oldHost,oldGuest;
    public static boolean enabled(){return Boolean.getBoolean("coopmoves.legendaryInputAudit");}
    private static void record(String label,Object value){System.out.println("[Legendary Input] "+label+": "+new Gson().toJson(value));}
    public static Boolean rawKeyOverride(int code){
        if(!enabled()||Minecraft.getInstance().player==null)return null;
        var c=Minecraft.getInstance();for(var k:List.of(ChargedDapClientHandler.getChargedDapKey(),c.options.keyUp,c.options.keySprint))
            if(KeyBindingHelper.getBoundKeyOf(k).getValue()==code)return k.isDown();return null;
    }
    private static void keys(Minecraft c,boolean g,boolean walk){ChargedDapClientHandler.getChargedDapKey().setDown(g);c.options.keyUp.setDown(walk);c.options.keySprint.setDown(walk);}
    public static void sent(CustomPacketPayload p){if(!enabled())return;if(p instanceof ChargedDapHandler.ChargeStartPayload){starts++;record("Charge start",Map.of("count",starts));}else if(p instanceof ChargedDapHandler.ChargeReleasePayload){releases++;record("Charge release",Map.of("count",releases));}}
    public static void entry(ServerPlayer a,ServerPlayer b,boolean perfect,boolean both,double speedA,double speedB){
        if(!enabled())return;entries++;
        var heaven=(Set<?>)field("heavenReady");
        record("Entry",Map.of("bothCharging",both,"perfect",perfect,"speedA",speedA,"speedB",speedB,"chargeA",ChargedDapHandler.getChargePercent(a.getUUID()),"chargeB",ChargedDapHandler.getChargePercent(b.getUUID()),
            "fireA",ChargedDapHandler.getFireLevel(a.getUUID()),"fireB",ChargedDapHandler.getFireLevel(b.getUUID()),"heavenReady",heaven.contains(a.getUUID())&&heaven.contains(b.getUUID())));
        if(!both||speedA+speedB<25||heaven.contains(a.getUUID())&&heaven.contains(b.getUUID()))throw new AssertionError("Legendary did not use ordinary native charged/speed entry");
    }
    public static void init(){
        PayloadTypeRegistry.playS2C().register(Request.TYPE,Request.CODEC);PayloadTypeRegistry.playC2S().register(Reply.TYPE,Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE,(p,ctx)->ctx.client().execute(()->{
            if(p.phase==7){keys(ctx.client(),false,false);System.out.println("[Legendary Input] COMPLETE on "+(HOST?"host":"guest"));ctx.client().stop();}
            else{pending=p.phase;pendingTicks=matchingTicks=0;pulsed=false;}
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE,(p,ctx)->{if(!p.success)throw new AssertionError("Legendary client "+ctx.player().getName().getString()+": "+p.detail);
            if(p.phase==0)ready.add(ctx.player().getUUID());else if(p.phase==phase){ack.add(ctx.player().getUUID());System.out.println("[Legendary Input] Verified phase "+phase+" on "+ctx.player().getName().getString()+": "+p.detail);}});
        ClientTickEvents.START_CLIENT_TICK.register(LegendaryInputAudit::input);ClientTickEvents.END_CLIENT_TICK.register(LegendaryInputAudit::client);
        if(HOST)ServerTickEvents.END_SERVER_TICK.register(LegendaryInputAudit::server);
    }
    private static void input(Minecraft c){
        if(c.player==null||c.level==null)return;
        if(pending==3){keys(c,true,false);var peer=c.level.players().stream().filter(p->p!=c.player).findFirst().orElse(null);
            if(peer!=null){double dx=peer.getX()-c.player.getX(),dz=peer.getZ()-c.player.getZ();c.player.setYRot((float)(Math.toDegrees(Math.atan2(dz,dx))-90));c.player.setXRot(0);}}
    }
    private static void client(Minecraft c){
        c.options.pauseOnLostFocus=false;if(++clientTicks>3600)throw new AssertionError("Legendary client timed out at "+pending);if(c.player==null||c.level==null)return;
        if(HOST&&!listening&&c.getSingleplayerServer()!=null){listening=true;c.getSingleplayerServer().execute(()->{
            try{var s=c.getSingleplayerServer();s.setUsesAuthentication(false);s.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"),Integer.getInteger("coopmoves.networkAuditPort",25579));System.out.println("[Legendary Input] Listening on loopback");}
            catch(java.io.IOException e){throw new IllegalStateException(e);}});}
        if(!sentReady){sentReady=true;ClientPlayNetworking.send(new Reply(0,true,"ready"));}if(pending==0)return;pendingTicks++;
        if(!pulsed){
            if(pending==1||pending==2){keys(c,true,pending==2);pulsed=true;}
            else if(pending==4){keys(c,false,false);pulsed=true;}
            else if(pending==6&&c.player.isDeadOrDying()){keys(c,false,false);c.player.respawn();ClientAccess.setScreen(c,null);pulsed=true;record("Respawn",Map.of("requested",true));}
        }
        var actors=c.level.players().stream().filter(p->Set.of("AuditHost","AuditGuest").contains(p.getName().getString())).toList();
        var clips=actors.stream().map(p->StrongSlapInputNetworkAudit.animation(c,p.getUUID())).toList();boolean fp=FirstPersonAnimationTest.isActive(),frozen=ChargedDapClientHandler.isLocalPlayerPerfectDapFrozen();
        boolean matched=switch(pending){
            case -2->c.level.getBlockState(new BlockPos(0,80,0)).is(Blocks.GRASS_BLOCK);
            case -1->actors.size()==2&&c.player.onGround()&&c.player.getHealth()==20&&clips.stream().allMatch(String::isEmpty)&&!fp;
            case 1->ChargedDapClientHandler.isLocalPlayerCharging()&&ChargedDapClientHandler.getLocalChargePercent()>=.99;
            case 2->pendingTicks>=10&&c.player.getZ()>5;
            case 3->actors.size()==2&&actors.get(0).distanceTo(actors.get(1))<2.1&&c.player.getDeltaMovement().horizontalDistance()<.02&&ChargedDapClientHandler.isLocalPlayerCharging();
            case 4->releases==1&&c.player.isDeadOrDying();
            case 5->c.player.isDeadOrDying()&&ClientAccess.screen(c)instanceof DeathScreen&&c.player.getOffhandItem().isEmpty();
            case 6->actors.size()==2&&c.player.isAlive()&&c.player.getHealth()==20&&c.player.onGround()&&ClientAccess.screen(c)==null&&clips.stream().allMatch(String::isEmpty)&&!fp&&!frozen&&!ChargedDapClientHandler.isLocalPlayerCharging();
            default->throw new AssertionError(pending);
        };
        matchingTicks=matched?matchingTicks+1:0;if(matchingTicks>=4||pendingTicks>500){
            boolean input=matched&&pending==6;if(input){c.options.keyUp.setDown(true);c.player.input.tick();boolean moves=c.player.input.keyPresses.forward();c.options.keyUp.setDown(false);c.player.input.tick();if(!moves)throw new AssertionError("Legendary respawn retained input freeze");}
            String detail="pal="+clips+", firstPerson="+fp+", frozen="+frozen+", health="+c.player.getHealth()+", alive="+c.player.isAlive()+", position="+c.player.position()+", starts="+starts+", releases="+releases+", ground="+c.player.onGround()+", observedTicks="+matchingTicks+", inputChecked="+input;
            ClientPlayNetworking.send(new Reply(pending,matched,detail));pending=0;if(!matched)throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer s){
        if(++ticks>3600)throw new AssertionError("Legendary server timed out at "+phase);var a=s.getPlayerList().getPlayerByName("AuditHost");var b=s.getPlayerList().getPlayerByName("AuditGuest");if(a==null||b==null||ready.size()!=2)return;
        if(phase==0){
            if(!CoopMovesConfig.get().noGriefMode)throw new AssertionError("Missing no-grief fixture");
            for(int x=-12;x<=20;x++)for(int z=-12;z<=64;z++){a.level().setBlock(new BlockPos(x,80,z),Blocks.GRASS_BLOCK.defaultBlockState(),3);for(int y=81;y<=86;y++)a.level().setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),3);}
            for(var p:List.of(a,b)){PlayerCleanupHandler.cleanup(p);p.setGameMode(GameType.SURVIVAL);com.cooptest.platform.EntityActions.invulnerable(p,false);p.removeAllEffects();p.setHealth(20);p.setAbsorptionAmount(0);p.getFoodData().setFoodLevel(16);p.getFoodData().setSaturation(0);p.getInventory().clearContent();
                for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.setItemSlot(slot,ItemStack.EMPTY);p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.TOTEM_OF_UNDYING));p.addEffect(new MobEffectInstance(MobEffects.SPEED,1200,9));p.setDeltaMovement(0,0,0);}
            a.connection.teleport(.5,81,.5,0,0);b.connection.teleport(1.9,81,.5,0,0);oldHost=a;oldGuest=b;expect(s,-2);
        }else if(ack.size()==2)switch(phase){
            case -2->expect(s,-1);
            case -1->expect(s,1);
            case 1->expect(s,2);
            case 2->expect(s,3);
            case 3->{double sa=ChargedDapHandler.speedHistory.get(a.getUUID()).stream().mapToDouble(Double::doubleValue).max().orElse(0),sb=ChargedDapHandler.speedHistory.get(b.getUUID()).stream().mapToDouble(Double::doubleValue).max().orElse(0);if(sa+sb<25)throw new AssertionError("No actual qualifying native speed history");record("Ready",Map.of("speedA",sa,"speedB",sb,"fireA",ChargedDapHandler.getFireLevel(a.getUUID()),"fireB",ChargedDapHandler.getFireLevel(b.getUUID())));expect(s,4);}
            case 4->{if(entries!=1||a.isAlive()||b.isAlive())throw new AssertionError("Legendary fatal outcome did not occur natively");record("Deaths",Map.of("hostHealth",a.getHealth(),"guestHealth",b.getHealth()));expect(s,5);}
            case 5->expect(s,6);
            case 6->{if(a==oldHost||b==oldGuest||!a.isAlive()||!b.isAlive()||ChargedDapHandler.chargeStartTime.containsKey(a.getUUID())||ChargedDapHandler.chargeStartTime.containsKey(b.getUUID()))throw new AssertionError("Legendary retained old player/charge ownership");record("PASS",Map.of("entries",entries,"hostHealth",a.getHealth(),"guestHealth",b.getHealth(),"newHost",a.getId(),"newGuest",b.getId(),"oldHost",oldHost.getId(),"oldGuest",oldGuest.getId()));expect(s,7);}
            default->throw new AssertionError(phase);
        }
    }
    private static Object field(String n){try{var f=ChargedDapHandler.class.getDeclaredField(n);f.setAccessible(true);return f.get(null);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
    private static void expect(MinecraftServer s,int n){phase=n;ack.clear();for(var p:s.getPlayerList().getPlayers())ServerPlayNetworking.send(p,new Request(n));}
    public record Request(int phase)implements CustomPacketPayload{static final Type<Request>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","legendary_request"));static final StreamCodec<FriendlyByteBuf,Request>CODEC=StreamCodec.ofMember((p,b)->b.writeVarInt(p.phase),b->new Request(b.readVarInt()));@Override public Type<Request>type(){return TYPE;}}
    public record Reply(int phase,boolean success,String detail)implements CustomPacketPayload{static final Type<Reply>TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","legendary_reply"));static final StreamCodec<FriendlyByteBuf,Reply>CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.phase);b.writeBoolean(p.success);b.writeUtf(p.detail);},b->new Reply(b.readVarInt(),b.readBoolean(),b.readUtf()));@Override public Type<Reply>type(){return TYPE;}}
    private LegendaryInputAudit(){}
}
